package be.sensible.scorebook;

/** Original synthetic artwork. Only the image pixels and setup taps reach the reader. */
final class PracticeBoard {
    static final int SIZE = 720, C = SIZE / 2, R = 275;
    static final float[] MARKS = {C,C-R, C+R,C, C,C+R, C-R,C};
    private final int[] clean = new int[SIZE*SIZE];
    private static final int RED = 0xffc93642, GREEN = 0xff139768;
    private static final int[] FLIGHTS = {0xff3299ff, 0xffcd6efc, 0xffffac28};

    PracticeBoard() {
        for (int p = 0; p < clean.length; p++) {
            double x = p%SIZE - C, y = p/SIZE - C;
            double radius = Math.hypot(x, y), r = radius / R;
            double t = Math.atan2(x, -y) / Dartboard.STEP;
            long sector = Math.round(t);
            boolean dark = (sector & 1) == 0;
            int color = r > 1.28 ? 0xff0a352e : r > 1 ? 0xff222623 :
                    r < .0374 ? RED : r < .0935 ? GREEN :
                    r > .953 || (r > .582 && r < .629) ? (dark ? RED : GREEN) :
                    dark ? 0xff202222 : 0xfff1debb;
            if (Math.abs(radius - 10.3) < 1 || Math.abs(radius - 25.7) < 1
                    || Math.abs(radius - 160) < 1 || Math.abs(radius - 173) < 1
                    || Math.abs(radius - 262) < 1 || Math.abs(radius - R) < 1
                    || (r > .0935 && r <= 1 && (.5-Math.abs(t-sector))*radius*.314 < .87)) {
                color = 0xffadb7af;
            }
            clean[p] = color;
        }
    }

    int[] render(int count, int turn) {
        int[] frame = clean.clone();
        int n = turn % 3;
        if (count > 0) drawDart(frame, 0, -.606 + n*.08, .74, 0);
        if (count > 1) drawDart(frame, .976 - n*.08, 0, -2.29, 1);
        if (count > 2) drawDart(frame, -.31*n, .0 + .22*n, 2.45, 2);
        return frame;
    }

    static void drawDart(int[] frame, double x, double y, double direction, int style) {
        double ux = Math.cos(direction), uy = Math.sin(direction);
        int startX = (int)Math.round(C + R*x), startY = (int)Math.round(C + R*y);
        for (int row = Math.max(0, startY-134); row < Math.min(SIZE, startY+135); row++) {
            for (int col = Math.max(0, startX-134); col < Math.min(SIZE, startX+135); col++) {
                double d = (col - startX)*ux + (row - startY)*uy;
                double w = (row - startY)*ux - (col - startX)*uy;
                if (d < 0 || d > 128) continue;
                int color;
                if (d > 79 && Math.abs(w) < Math.min((d-79)*.56, Math.min(20,(129-d)*2))) {
                    color = Math.abs(w) < 1.3 || d > 122 ? 0xff20355f : FLIGHTS[style];
                } else if (d < 18 && Math.abs(w) < 1.7) {
                    color = 0xff8795a6;
                } else if (d >= 18 && d < 56 && Math.abs(w) < 5) {
                    color = (int)d % 5 == 0 ? 0xff444879 : 0xff8a91a1;
                } else if (d <= 102 && Math.abs(w) < 3) {
                    color = 0xff4c68ca;
                } else continue;
                frame[row * SIZE + col] = color;
            }
        }
    }
}
