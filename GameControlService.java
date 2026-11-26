package com.rioagent.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

/** Touch injection. Phase 5 will extend this with multi-stroke gestures. */
public class GameControlService extends AccessibilityService {
    private static volatile GameControlService instance;

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(android.content.Intent intent) {
        if (instance == this) instance = null;
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    public static boolean isReady() { return instance != null; }

    public static boolean tap(float x, float y, long durationMs) {
        GameControlService s = instance;
        if (s == null) return false;
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription g = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, Math.max(40, Math.min(durationMs, 1000))))
            .build();
        return s.dispatchGesture(g, null, null);
    }

    public static boolean swipe(float x1, float y1, float x2, float y2, long durationMs) {
        GameControlService s = instance;
        if (s == null) return false;
        Path path = new Path();
        path.moveTo(x1, y1);
        path.lineTo(x2, y2);
        GestureDescription g = new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(path, 0, Math.max(80, Math.min(durationMs, 3000))))
            .build();
        return s.dispatchGesture(g, null, null);
    }
}
