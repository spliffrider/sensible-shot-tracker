package be.sensible.scorebook;

import static be.sensible.scorebook.Dartboard.STEP;

/** Map the edge of doubles 20, 6, 3 and 11 onto a standard clock face. */
final class DartsCalibration {
    private final int size;
    private double a, b, c, d, e, f, g, h;
    private final float[] taps;

    private DartsCalibration(int size, float[] taps) {
        this.size = size;
        this.taps = taps.clone();
        project();
    }

    static DartsCalibration fit(int[] image, int size, float[] taps) {
        if (image.length != size * size || taps.length != 8) return null;
        if (taps[5] - taps[1] < size * .4 || taps[2] - taps[6] < size * .4) return null;
        DartsCalibration map = new DartsCalibration(size, taps);
        if (!map.plausible() || map.quality(image) < 14) return null;
        // Correct small touch errors by anchoring all forty coloured beds at once.
        double best = map.quality(image);
        for (double step : new double[]{.020, .012, .007, .004, .002}) {
            for (int i = 0; i < 8; i++) {
                float start = map.taps[i], chosen = start;
                for (int sign : new int[]{-1, 1}) {
                    map.taps[i] = start + (float)(sign * step * size);
                    map.project();
                    double score = map.quality(image);
                    if (score > best) {
                        best = score;
                        chosen = map.taps[i];
                    }
                }
                map.taps[i] = chosen;
                map.project();
            }
        }
        return map.plausible() && map.matches(image, true) ? map : null;
    }

    private void project() {
        double x0 = taps[0], y0 = taps[1], x1 = taps[2], y1 = taps[3];
        double x2 = taps[4], y2 = taps[5], x3 = taps[6], y3 = taps[7];
        double dx = x0 - x1 + x2 - x3, dy = y0 - y1 + y2 - y3;
        double det = (x1 - x2) * (y3 - y2) - (x3 - x2) * (y1 - y2);
        g = (dx * (y3 - y2) - dy * (x3 - x2)) / det;
        h = (dy * (x1 - x2) - dx * (y1 - y2)) / det;
        a = (1 + g) * x1 - x0;
        b = (1 + h) * x3 - x0;
        c = x0;
        d = (1 + g) * y1 - y0;
        e = (1 + h) * y3 - y0;
        f = y0;
    }

    private boolean plausible() {
        if (!(Math.abs(g) < .85 && Math.abs(h) < .85 && g + h > -.8)) return false;
        for (int i = 0; i < 40; i++) {
            double t = i * STEP / 2;
            if (index(Math.sin(t), -Math.cos(t)) < 0) return false;
        }
        return true;
    }

    float px(double x, double y) {
        double u = (1 + y + x) / 2, v = (1 + y - x) / 2;
        return (float)((a * u + b * v + c) / (g * u + h * v + 1));
    }

    float py(double x, double y) {
        double u = (1 + y + x) / 2, v = (1 + y - x) / 2;
        return (float)((d * u + e * v + f) / (g * u + h * v + 1));
    }

    int index(double x, double y) {
        int col = Math.round(px(x, y)), row = Math.round(py(x, y));
        return col < 0 || col >= size || row < 0 || row >= size ? -1 : row * size + col;
    }

    private int sample(int[] frame, double x, double y) {
        int p = index(x, y);
        return p < 0 ? 0 : frame[p];
    }

    // Positive for red, negative for green. Exclude cream, wire and black.
    private static int colour(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        if (r > g * 1.33 && r > b * 1.18 && r - g > 26) return 1;
        if (g > r * 1.16 && g > b * .91 && g - r > 14) return -1;
        return 0;
    }

    static int light(int rgb) {
        return (((rgb >> 16) & 255) + 2 * ((rgb >> 8) & 255) + (rgb & 255)) / 4;
    }

    private double quality(int[] frame) {
        double total = 0;
        for (int i = 0; i < 20; i++) {
            int sign = (i & 1) == 0 ? 1 : -1;
            for (int j = -2; j <= 2; j++) {
                double angle = (i + j * .19) * STEP;
                double x = Math.sin(angle), y = -Math.cos(angle);
                for (int k = -1; k <= 1; k++) {
                    double outer = .976 + k * .014, inner = .606 + k * .014;
                    total += sign * (colour(sample(frame, outer*x, outer*y))
                            + colour(sample(frame, inner*x, inner*y)));
                }
                // The colour changes at each wire, including between 5 and 20.
                double edge = (i + .46) * STEP;
                total += sign * .5 * colour(sample(frame, .976*Math.sin(edge), -.976*Math.cos(edge)));
                edge = (i - .46) * STEP;
                total += sign * .5 * colour(sample(frame, .976*Math.sin(edge), -.976*Math.cos(edge)));
            }
        }
        return total;
    }

    boolean matches(int[] frame, boolean setup) {
        int triples = 0, doubles = 0, contrast = 0, green = 0, red = 0;
        for (int i = 0; i < 20; i++) {
            double x = Math.sin(i * STEP), y = -Math.cos(i * STEP);
            int colour = (i & 1) == 0 ? 1 : -1;
            if (colour(sample(frame, x*.976, y*.976)) == colour) doubles++;
            if (colour(sample(frame, x*.606, y*.606)) == colour) triples++;
            double nx = Math.sin((i+1)*STEP), ny = -Math.cos((i+1)*STEP);
            if (colour * (light(sample(frame, nx*.78, ny*.78)) - light(sample(frame, x*.78, y*.78))) > 32) contrast++;
            if (colour(sample(frame, x*.065, y*.065)) == -1) green++;
            if (colour(sample(frame, x*.018, y*.018)) == 1) red++;
        }
        int min = setup ? 15 : 12;
        return triples >= min && doubles >= min && contrast >= min
                && (!setup || (green >= 10 && red >= 7));
    }
}
