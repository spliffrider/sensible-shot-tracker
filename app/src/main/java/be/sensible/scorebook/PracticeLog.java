package be.sensible.scorebook;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

final class PracticeLog {
    static final String DRAFT = "active";
    private static final String SAVED = "game:";
    final ArrayList<String> darts = new ArrayList<>();
    String id = UUID.randomUUID().toString();
    long started = System.currentTimeMillis();
    String title = "", notes = "", tags = "";
    int turn = 0;

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("darts_v1", Context.MODE_PRIVATE);
    }

    String name() { return title.isEmpty() ? "Darts practice" : title; }
    String date() {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(started));
    }
    int total(int start) {
        int sum = 0;
        for (int i = start; i < darts.size(); i++) sum += Dartboard.points(darts.get(i));
        return sum;
    }
    int best() {
        int high = 0;
        for (int i=0; i+2<darts.size(); i+=3) {
            high = Math.max(high,Dartboard.points(darts.get(i)) + Dartboard.points(darts.get(i+1))
                    + Dartboard.points(darts.get(i+2)));
        }
        return high;
    }
    File photo(Context context) { return new File(context.getFilesDir(),id+".jpg"); }

    String encode() {
        try {
            return new JSONObject().put("id",id).put("time",started).put("title",title)
                    .put("notes",notes).put("tags",tags).put("turn",turn)
                    .put("darts",new JSONArray(darts)).toString();
        } catch (JSONException ex) { throw new IllegalStateException(ex); }
    }

    static PracticeLog decode(String value) {
        PracticeLog log = new PracticeLog();
        if (value == null) return log;
        try {
            JSONObject data = new JSONObject(value);
            log.id = UUID.fromString(data.getString("id")).toString();
            log.started = data.getLong("time");
            log.title = data.optString("title");
            log.notes = data.optString("notes");
            log.tags = data.optString("tags");
            log.turn = data.getInt("turn");
            JSONArray list = data.getJSONArray("darts");
            for (int i=0; i<list.length(); i++) {
                String dart = list.getString(i);
                Dartboard.points(dart);
                log.darts.add(dart);
            }
            if (log.turn < 0 || log.turn%3 != 0 || log.turn > log.darts.size() || log.darts.size()-log.turn > 3)
                throw new JSONException("Invalid turn");
            return log;
        } catch (JSONException | IllegalArgumentException ex) { return new PracticeLog(); }
    }

    void store(Context context, boolean draft) {
        SharedPreferences.Editor edit = prefs(context).edit();
        if (draft) edit.putString(DRAFT,encode());
        else edit.putString(SAVED+id,encode());
        edit.apply();
    }

    void finish(Context context) {
        prefs(context).edit().remove(DRAFT).putString(SAVED+id,encode()).apply();
    }

    static PracticeLog resume(Context context) {
        return decode(prefs(context).getString(DRAFT,null));
    }

    static ArrayList<PracticeLog> history(Context context) {
        ArrayList<PracticeLog> all = new ArrayList<>();
        for (Map.Entry<String,?> entry : prefs(context).getAll().entrySet()) {
            if (!entry.getKey().startsWith(SAVED)) continue;
            PracticeLog log = decode((String)entry.getValue());
            if (!log.darts.isEmpty()) all.add(log);
        }
        all.sort(Comparator.comparingLong((PracticeLog a) -> a.started).reversed());
        return all;
    }
}
