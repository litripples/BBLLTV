package com.damon.bblab.playbacktest;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import java.util.concurrent.atomic.AtomicReference;

/** Run on a configured emulator with the first-run dialog already dismissed. */
public final class SidebarNavigationProbe extends Instrumentation {
    private static final String[] BUTTONS = {
        "button_search", "button_home", "button_category", "button_dynamic",
        "button_live", "button_me", "image_avatar", "button_setting"
    };
    private final StringBuilder failures = new StringBuilder();
    private View sidebar;

    private int id(String name) {
        return getTargetContext().getResources()
                .getIdentifier(name, "id", getTargetContext().getPackageName());
    }

    private static int top(View view) {
        int[] location = new int[2];
        view.getLocationInWindow(location);
        return location[1];
    }

    private void checkGeometry() {
        int previousBottom = top(sidebar);
        for (int i = 0; i < BUTTONS.length; i++) {
            View button = sidebar.findViewById(id(BUTTONS[i]));
            TextView label = sidebar.findViewById(id("tv_nav_label_" + i));
            if (!button.isShown() || !label.isShown() || top(button) < previousBottom
                    || top(label) < top(button) + button.getHeight()
                    || button.getHeight() <= button.getPaddingTop() + button.getPaddingBottom()
                    || label.getLineCount() != 1 || label.getLayout().getHeight() > label.getHeight()) {
                failures.append(" invalid bounds: ").append(BUTTONS[i]);
            }
            previousBottom = top(label) + label.getHeight();
        }
        if (previousBottom > top(sidebar) + sidebar.getHeight()) failures.append(" clipped settings");
    }

    private void press(int key) {
        SystemClock.sleep(80);
        sendKeyDownUpSync(key);
        waitForIdleSync();
    }

    private View awaitView(Activity host, String name) {
        int viewId = id(name);
        AtomicReference<View> ready = new AtomicReference<>();
        long deadline = SystemClock.uptimeMillis() + 10000;
        do {
            runOnMainSync(() -> {
                View view = host.findViewById(viewId);
                if (view != null && view.isShown() && view.isLaidOut() && view.hasWindowFocus()) {
                    ready.set(view);
                }
            });
            if (ready.get() != null) return ready.get();
            SystemClock.sleep(50);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("Window not ready for " + name);
    }

    private void checkFocus(int index) {
        runOnMainSync(() -> {
            if (!sidebar.findViewById(id(BUTTONS[index])).isFocused()) {
                failures.append(" missed focus: ").append(BUTTONS[index]);
            }
        });
    }

    @Override
    public void onCreate(Bundle args) {
        super.onCreate(args);
        start();
    }

    @Override
    public void onStart() {
        Bundle result = new Bundle();
        try {
            Activity host = startActivitySync(new Intent()
                    .setClassName(getTargetContext(), "com.xx.blbl.ui.MainActivity")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            setInTouchMode(false);
            sidebar = awaitView(host, "myTabView");
            runOnMainSync(() -> {
                checkGeometry();
                sidebar.findViewById(id(BUTTONS[0])).requestFocus();
            });
            checkFocus(0);
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 1; i < BUTTONS.length; i++) {
                    press(KeyEvent.KEYCODE_DPAD_DOWN);
                    checkFocus(i);
                }
                if (pass == 0) {
                    for (int i = BUTTONS.length - 2; i >= 0; i--) {
                        press(KeyEvent.KEYCODE_DPAD_UP);
                        checkFocus(i);
                    }
                }
            }
            if (failures.length() == 0) {
                press(KeyEvent.KEYCODE_DPAD_CENTER);
                awaitView(host, "button_setting_common");
            }
        } catch (Throwable error) {
            failures.append(' ').append(error);
        }
        boolean passed = failures.length() == 0;
        result.putString("stream", passed ? "SIDEBAR_PASS" : "SIDEBAR_FAIL" + failures);
        finish(passed ? Activity.RESULT_OK : Activity.RESULT_CANCELED, result);
    }
}
