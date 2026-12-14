package be.sensible.scorebook;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Demo data has its own private file. Only titles vary between installations. */
final class DemoStore {
    private static final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final SharedPreferences titles;

    DemoStore(Context context) {
        titles = context.getSharedPreferences("demo_sessions_v1", Context.MODE_PRIVATE);
        if (!titles.contains("initialized")) {
            SharedPreferences.Editor seed = titles.edit();
            for (DemoSession session : DemoSession.values()) {
                seed.putString(session.key, session.initialTitle);
            }
            seed.putBoolean("initialized", true).apply();
        }
    }

    String title(DemoSession session) {
        return titles.getString(session.key, session.initialTitle);
    }

    void rename(DemoSession session, String value, Consumer<Boolean> onSaved) {
        Handler main = new Handler(Looper.getMainLooper());
        writer.execute(() -> {
            String previous = title(session);
            boolean saved = titles.edit().putString(session.key, value).commit();
            // A failed disk write can still change the in-memory preference.
            if (!saved) titles.edit().putString(session.key, previous).apply();
            main.post(() -> onSaved.accept(saved));
        });
    }
}
