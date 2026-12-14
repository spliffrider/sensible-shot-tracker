package be.sensible.scorebook;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;

/** Fixed examples. The JPEG resources are illustrations only. */
enum DemoSession {
    PORTRAIT("portrait", "Sunday club", LocalDate.of(2026, 12, 13),
            R.drawable.demo_portrait, R.string.portrait, 9, 8, 9, 10, 8, 9, 7, 9, 8, 10),
    LANDSCAPE("landscape", "Thursday practice", LocalDate.of(2026, 12, 10),
            R.drawable.demo_landscape, R.string.landscape, 7, 8, 6, 9, 7, 8, 7, 6, 8, 7);

    final String key;
    final String initialTitle;
    final int photo;
    final int orientation;
    final LocalDate date;
    private final int[] samplePoints;

    DemoSession(String key, String title, LocalDate date, int photo, int orientation, int... points) {
        this.key = key;
        this.initialTitle = title;
        this.date = date;
        this.photo = photo;
        this.orientation = orientation;
        this.samplePoints = points;
    }

    static DemoSession forKey(String key) {
        for (DemoSession session : values()) {
            if (session.key.equals(key)) return session;
        }
        throw new IllegalArgumentException("Invalid demo session");
    }

    String date(boolean includeYear) {
        String pattern = includeYear ? "d MMM uuuu" : "d MMM";
        return date.format(DateTimeFormatter.ofPattern(pattern, Locale.UK));
    }

    int[] points() {
        return samplePoints.clone();
    }

    String total() {
        return Integer.toString(Arrays.stream(samplePoints).sum());
    }

    String average() {
        return String.format(Locale.UK, "%.1f", Arrays.stream(samplePoints).average().orElse(0));
    }
}
