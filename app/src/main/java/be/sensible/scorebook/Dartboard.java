package be.sensible.scorebook;

import java.util.Locale;

/** Standard 20-bed clock board. Coordinates are fractions of the outside double wire. */
final class Dartboard {
    static final int[] CLOCK = {20, 1, 18, 4, 13, 6, 10, 15, 2, 17, 3, 19, 7, 16, 8, 11, 14, 9, 12, 5};
    static final double STEP = Math.PI / 10;
    static final double INNER = 6.35 / 170, OUTER = 15.9 / 170;
    static final double TREBLE_IN = 99.0 / 170, TREBLE_OUT = 107.0 / 170, DOUBLE_IN = 162.0 / 170;

    static String bed(double x, double y) {
        double r = Math.hypot(x, y);
        if (r > 1) return "Miss";
        if (r < INNER) return "Bull";
        if (r < OUTER) return "25";
        int index = Math.floorMod((int) Math.round(Math.atan2(x, -y) / STEP), CLOCK.length);
        String band = r >= DOUBLE_IN ? "D" : r >= TREBLE_IN && r < TREBLE_OUT ? "T" : "S";
        return band + CLOCK[index];
    }

    static int points(String bed) {
        switch (bed) {
            case "Miss": return 0;
            case "Bull": return 50;
            case "25": return 25;
            default:
                if (!bed.matches("[SDT]([1-9]|1[0-9]|20)")) throw new IllegalArgumentException(bed);
                int number = Integer.parseInt(bed.substring(1));
                return number * (bed.startsWith("T") ? 3 : bed.startsWith("D") ? 2 : 1);
        }
    }

    static String average(int points, int count) {
        return String.format(Locale.getDefault(), "%.1f", points / (double) Math.max(1, count));
    }
}
