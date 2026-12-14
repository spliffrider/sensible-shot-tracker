package be.sensible.scorebook;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.ScrollView;
import android.widget.TextView;

abstract class PineActivity extends Activity {
    DemoStore store;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new DemoStore(this);
    }

    final int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    final void page(int layout) {
        setContentView(layout);
        ScrollView scroll = findViewById(R.id.scroll);
        View content = findViewById(R.id.content);
        // Keep a comfortable line length in landscape and split-screen windows.
        scroll.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            int side = Math.max(dp(18), (r - l - dp(540)) / 2);
            if (content.getPaddingLeft() != side) {
                content.setPadding(side, content.getPaddingTop(), side, content.getPaddingBottom());
            }
        });
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            int flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(getResources().getBoolean(R.bool.light_ui) ? flags : 0, flags);
            }
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
            scroll.setClipToPadding(true);
            scroll.requestApplyInsets();
        }
    }

    final void text(int id, String value) {
        ((TextView) findViewById(id)).setText(value);
    }

    final String description(DemoSession session, boolean full) {
        return getString(R.string.details_date, session.date(full), getString(session.orientation));
    }
}
