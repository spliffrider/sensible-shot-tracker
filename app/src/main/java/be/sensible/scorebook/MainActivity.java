package be.sensible.scorebook;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.EnumMap;

public final class MainActivity extends PineActivity {
    private DemoStore store;
    private final EnumMap<DemoSession, View> rows = new EnumMap<>(DemoSession.class);
    private final DemoSession latest = DemoSession.PORTRAIT;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new DemoStore(this);
        page(R.layout.main);
        findViewById(R.id.latest).setClipToOutline(true);
        findViewById(R.id.latest).setOnClickListener(v -> open(latest));
        text(R.id.latest_score, latest.total());
        text(R.id.latest_date, latest.date(true));

        LinearLayout list = findViewById(R.id.session_list);
        for (DemoSession s : DemoSession.values()) {
            View row = getLayoutInflater().inflate(R.layout.history_row, list, false);
            if (!rows.isEmpty()) {
                ((LinearLayout.LayoutParams)row.getLayoutParams()).topMargin = dp(12);
            }
            ((ImageView)row.findViewById(R.id.thumb)).setImageResource(s.photo);
            row.findViewById(R.id.thumb).setClipToOutline(true);
            ((TextView)row.findViewById(R.id.date)).setText(description(s, false));
            ((TextView)row.findViewById(R.id.score)).setText(s.total());
            row.setOnClickListener(v -> open(s));
            list.addView(row);
            rows.put(s, row);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        for (DemoSession session : DemoSession.values()) {
            String title = store.title(session);
            View row = rows.get(session);
            ((TextView)row.findViewById(R.id.title)).setText(title);
            String action = getString(R.string.open_session, title, description(session, true), session.total());
            row.setContentDescription(action);
            if (session == latest) {
                text(R.id.latest_title, title);
                findViewById(R.id.latest).setContentDescription(action);
            }
        }
    }

    private void open(DemoSession session) {
        startActivity(new Intent(this, SessionActivity.class).putExtra(SessionActivity.KEY, session.key));
    }
}
