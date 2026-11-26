package com.rioagent.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.SystemClock;

/** Phase 2 base: user-approved screen capture. Phase 3 adds red-marker detection per frame. */
public class CaptureService extends Service {
    public static final String ACTION_UPDATE = "com.rioagent.app.AGENT_UPDATE";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";
    private static final String CHANNEL = "rioagent_capture";
    private static final int NOTIF_ID = 71;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private HandlerThread thread;
    private Handler handler;
    private boolean stopped = false;
    private long frames = 0, lastReport = 0, windowStart = 0;
    private long windowFrames = 0;

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (projection != null) return START_NOT_STICKY;
        if (intent == null || !intent.hasExtra(EXTRA_RESULT_DATA)) {
            publish("لا يوجد إذن لالتقاط الشاشة", "اضغط تشغيل ووافق على نافذة النظام.", false);
            stopSelf();
            return START_NOT_STICKY;
        }
        createChannel();
        Notification n = notification("RIO Agent يعمل");
        // Must be in the foreground with the mediaProjection type BEFORE getMediaProjection (Android 14+).
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(NOTIF_ID, n);

        try {
            int code = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent data = Build.VERSION.SDK_INT >= 33
                ? intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class)
                : intent.getParcelableExtra(EXTRA_RESULT_DATA);
            if (data == null) throw new IllegalStateException("بيانات الإذن مفقودة");
            projection = ((MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE))
                .getMediaProjection(code, data);
            if (projection == null) throw new IllegalStateException("تعذر إنشاء MediaProjection");

            thread = new HandlerThread("RIOFrames");
            thread.start();
            handler = new Handler(thread.getLooper());

            // Required on Android 14+: register BEFORE createVirtualDisplay.
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() {
                    publish("توقفت مشاركة الشاشة", "أوقفها النظام أو المستخدم. اضغط تشغيل للبدء من جديد.", false);
                    stopCapture();
                }
            }, handler);

            android.util.DisplayMetrics m = getResources().getDisplayMetrics();
            reader = ImageReader.newInstance(m.widthPixels, m.heightPixels, PixelFormat.RGBA_8888, 2);
            reader.setOnImageAvailableListener(this::onFrame, handler);
            display = projection.createVirtualDisplay("RIOAgent", m.widthPixels, m.heightPixels,
                m.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.getSurface(), null, handler);
            if (display == null) throw new IllegalStateException("تعذر إنشاء VirtualDisplay");
            windowStart = SystemClock.uptimeMillis();
            publish("يعمل", "بانتظار أول إطار...", true);
        } catch (Exception e) {
            publish("فشل بدء الالتقاط", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), false);
            stopCapture();
        }
        return START_NOT_STICKY;
    }

    private void onFrame(ImageReader r) {
        Image image = null;
        try {
            image = r.acquireLatestImage();
            if (image == null || stopped) return;
            frames++;
            windowFrames++;
            long now = SystemClock.uptimeMillis();
            // Phase 3 hooks in here: analyze `image` for red markers.
            if (now - lastReport >= 1000) {
                float fps = windowFrames * 1000f / Math.max(1, now - windowStart);
                publish("يعمل", "الإطارات: " + frames + "\nالدقة: " + image.getWidth() + "×" + image.getHeight()
                    + "\nالمعدل: " + String.format(java.util.Locale.US, "%.1f", fps) + " إطار/ث", true);
                lastReport = now; windowStart = now; windowFrames = 0;
            }
        } catch (Exception ignored) {
        } finally {
            if (image != null) image.close();
        }
    }

    private void publish(String status, String detail, boolean running) {
        AgentState.status = status;
        AgentState.detail = detail;
        AgentState.running = running;
        sendBroadcast(new Intent(ACTION_UPDATE).setPackage(getPackageName()));
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && running) nm.notify(NOTIF_ID, notification(status));
    }

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "RIO Agent", NotificationManager.IMPORTANCE_LOW));
    }

    private Notification notification(String text) {
        return new Notification.Builder(this, CHANNEL)
            .setContentTitle("RIO Agent").setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build();
    }

    private void stopCapture() {
        if (stopped) return;
        stopped = true;
        AgentState.running = false;
        try { if (display != null) display.release(); } catch (Exception ignored) { }
        try { if (reader != null) reader.close(); } catch (Exception ignored) { }
        try { if (projection != null) projection.stop(); } catch (Exception ignored) { }
        display = null; reader = null; projection = null;
        if (thread != null) { thread.quitSafely(); thread = null; }
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() {
        boolean wasRunning = AgentState.running;
        stopCapture();
        if (wasRunning) publish("متوقف", "", false);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
