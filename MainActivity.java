package com.rioagent.app;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Phase 1: control panel. Start / stop / agent status. */
public class MainActivity extends Activity {
    private static final int REQ_CAPTURE = 4102, REQ_NOTIF = 4103;
    private static final int BG = 0xFF081321, PANEL = 0xFF122337, CYAN = 0xFF32D6E5,
        WHITE = 0xFFF2F7FC, MUTED = 0xFF9DB1C5, GREEN = 0xFF3DDC84, RED = 0xFFFF5C5C;

    private TextView statusView, detailView, controlView;
    private Button toggle;
    private boolean receiverRegistered = false;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
        refresh();
    }

    @Override protected void onStart() {
        super.onStart();
        if (!receiverRegistered) {
            IntentFilter f = new IntentFilter(CaptureService.ACTION_UPDATE);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(receiver, f);
            receiverRegistered = true;
        }
        refresh();
    }

    @Override protected void onStop() {
        // The agent keeps running when the app goes to the background (the game is in front).
        if (receiverRegistered) { unregisterReceiver(receiver); receiverRegistered = false; }
        super.onStop();
    }

    private void buildUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(24), dp(18), dp(24));
        page.setBackgroundColor(BG);

        TextView brand = text("RIO AGENT", 30, WHITE, true);
        brand.setGravity(Gravity.CENTER);
        page.addView(brand, lp());
        TextView sub = text("وكيل معالجة الحقول — المرحلة 1", 13, CYAN, true);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(18));
        page.addView(sub, lp());

        page.addView(text("حالة الوكيل", 16, CYAN, true), lp());
        statusView = card(24, WHITE, true);
        page.addView(statusView, lp());
        detailView = card(13, MUTED, false);
        page.addView(detailView, lp());

        page.addView(text("الصلاحيات", 16, CYAN, true), lp());
        controlView = card(14, WHITE, false);
        page.addView(controlView, lp());
        addButton(page, "فتح إعدادات إمكانية الوصول", false,
            v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        toggle = addButton(page, "تشغيل الوكيل", true, v -> onToggle());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.addView(page);
        setContentView(scroll);
    }

    private void onToggle() {
        if (AgentState.running) {
            stopService(new Intent(this, CaptureService.class));
            AgentState.running = false;
            AgentState.status = "متوقف";
            AgentState.detail = "";
            refresh();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            return;
        }
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), REQ_CAPTURE);
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == REQ_NOTIF) onToggle(); // proceed whether granted or not; the service works without the notification being visible
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != REQ_CAPTURE) return;
        if (result == RESULT_OK && data != null) {
            Intent s = new Intent(this, CaptureService.class);
            s.putExtra(CaptureService.EXTRA_RESULT_CODE, result);
            s.putExtra(CaptureService.EXTRA_RESULT_DATA, data);
            AgentState.status = "جارٍ البدء...";
            AgentState.detail = "";
            startForegroundService(s);
        } else {
            AgentState.status = "لم تتم الموافقة على التقاط الشاشة";
            AgentState.detail = "";
        }
        refresh();
    }

    private void refresh() {
        if (statusView == null) return;
        boolean on = AgentState.running;
        statusView.setText((on ? "● " : "○ ") + AgentState.status);
        statusView.setTextColor(on ? GREEN : WHITE);
        detailView.setText(AgentState.detail.isEmpty() ? "—" : AgentState.detail);
        boolean ctl = GameControlService.isReady();
        controlView.setText("التحكم باللمس: " + (ctl ? "مفعّل ✓" : "غير مفعّل ✗ (فعّل خدمة RIOAgent من إعدادات إمكانية الوصول)"));
        controlView.setTextColor(ctl ? GREEN : RED);
        toggle.setText(on ? "إيقاف الوكيل" : "تشغيل الوكيل");
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private TextView card(int size, int color, boolean bold) {
        TextView v = text("", size, color, bold);
        v.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable d = new GradientDrawable();
        d.setColor(PANEL); d.setCornerRadius(dp(14));
        v.setBackground(d);
        return v;
    }
    private Button addButton(LinearLayout page, String label, boolean primary, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false); b.setTextSize(15);
        b.setTextColor(primary ? 0xFF06151F : WHITE);
        GradientDrawable d = new GradientDrawable();
        d.setColor(primary ? CYAN : 0xFF192F46); d.setCornerRadius(dp(12));
        b.setBackground(d);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = lp();
        p.height = dp(54);
        page.addView(b, p);
        return b;
    }
    private LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(10);
        return p;
    }
    private int dp(int n) { return (int) (n * getResources().getDisplayMetrics().density + .5f); }
}
