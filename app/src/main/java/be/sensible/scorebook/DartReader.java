package be.sensible.scorebook;

import java.util.Arrays;

/**
 * One fixed phone, one calibrated bristle board. Only a new, stationary dart
 * with a visible broad flight and a tapered shaft can produce a score.
 * All frame storage belongs to the camera worker.
 */
final class DartReader {
    private static final int WIDTH = 480, RADIUS = 185, MID = WIDTH / 2;
    private static final int N = WIDTH * WIDTH;
    final DartsCalibration map;
    private final int[] pixels = new int[N], empty = new int[N], prior = new int[N], now = new int[N];
    private final int[] group = new int[N], biggest = new int[6500];
    private final byte[] mask = new byte[N];
    private double lastX, lastY;
    private int repeats, clearFrames;
    private boolean shifted;
    private String pending;

    enum State { READY, CHECK, HOLD, REMOVE, CLEARED, SCORED }
    static final class Reading {
        final State state;
        final String bed;
        final float x, y;
        Reading(State state) { this(state, null, 0, 0); }
        Reading(State state, String bed, float x, float y) {
            this.state = state;
            this.bed = bed;
            this.x = x;
            this.y = y;
        }
    }

    DartReader(DartsCalibration map, int[] frame) {
        this.map = map;
        for (int p = 0; p < N; p++) {
            double x = (p % WIDTH - MID) / (double)RADIUS, y = (p / WIDTH - MID) / (double)RADIUS;
            pixels[p] = x*x + y*y > 1.57 ? -1 : map.index(x, y);
        }
        sample(frame);
        System.arraycopy(now, 0, empty, 0, N);
        acceptBoard();
    }

    private void sample(int[] frame) {
        for (int p = 0; p < N; p++) now[p] = pixels[p] < 0 ? 0 : frame[pixels[p]];
    }

    // Only called after a stable dart or when the player explicitly enters a missed reading.
    void acceptBoard() {
        System.arraycopy(now, 0, prior, 0, N);
        reset();
    }

    private void reset() {
        pending = null;
        repeats = 0;
        clearFrames = 0;
    }

    private static boolean differs(int a, int b) {
        return contrast(a,b) > 7100;
    }

    private static int contrast(int a, int b) {
        int dr = ((a >> 16) & 255) - ((b >> 16) & 255);
        int dg = ((a >> 8) & 255) - ((b >> 8) & 255);
        int db = (a & 255) - (b & 255);
        return dr*dr + dg*dg + db*db;
    }

    Reading read(int[] frame, boolean clearing) {
        if (!map.matches(frame, false)) {
            reset();
            return new Reading(State.HOLD);
        }
        sample(frame);
        int[] reference = clearing ? empty : prior;
        int changed = 0, removed = 0;
        Arrays.fill(mask, (byte)0);
        // Ignore small movements of the wires, lens noise and compression speckles.
        for (int p = WIDTH + 1; p < N - WIDTH - 1; p++) {
            int v = now[p];
            if (v == 0 || !differs(v, reference[p])) continue;
            if (!differs(v, reference[p-1]) || !differs(v, reference[p+1])
                    || !differs(v, reference[p-WIDTH]) || !differs(v, reference[p+WIDTH])) continue;
            mask[p] = 1;
            changed++;
            if (!clearing && differs(empty[p], prior[p]) && !differs(v, empty[p])) removed++;
        }
        if (clearing) {
            if (changed < 210 && largestFlight() < 65) {
                if (++clearFrames >= 3) {
                    acceptBoard();
                    shifted = false;
                    return new Reading(State.CLEARED);
                }
            } else clearFrames = 0;
            return new Reading(State.REMOVE);
        }
        if (changed > 7500) {
            reset();
            return new Reading(State.HOLD);
        }
        if (changed < 100) {
            reset();
            shifted = false;
            return new Reading(State.READY);
        }
        if (removed > changed / 3) shifted = true;
        if (shifted) {
            reset();
            return new Reading(State.HOLD);
        }
        int count = largestFlight();
        if (count < 100 || count > 4400 || count * 2 < changed) {
            reset();
            return new Reading(count >= 65 ? State.CHECK : State.READY);
        }
        double[] end = dartEnd(count);
        if (end == null) {
            reset();
            return new Reading(State.CHECK);
        }
        String bed = Dartboard.bed(end[0], end[1]);
        if (bed.equals(pending) && Math.hypot(lastX - end[0], lastY - end[1]) < .02) repeats++;
        else repeats = 1;
        pending = bed;
        lastX = end[0];
        lastY = end[1];
        if (repeats < 3) return new Reading(State.CHECK);
        acceptBoard();
        return new Reading(State.SCORED, bed, map.px(lastX, lastY), map.py(lastX, lastY));
    }

    private int largestFlight() {
        int best = 0;
        for (int i = 0; i < N; i++) {
            if (mask[i] != 1) continue;
            group[0] = i;
            mask[i] = 2;
            int n = 1;
            for (int j = 0; j < n; j++) {
                int point = group[j];
                // The board mask leaves a margin of at least five pixels.
                for (int row = point - WIDTH * 4; row <= point + WIDTH * 4; row += WIDTH) {
                    for (int k = row - 4; k <= row + 4; k++) {
                        if (mask[k] == 1) {
                            group[n++] = k;
                            mask[k] = 2;
                        }
                    }
                }
            }
            if (n > best) {
                best = n;
                if (n <= biggest.length) System.arraycopy(group, 0, biggest, 0, n);
            }
        }
        return best;
    }

    private double[] dartEnd(int n) {
        double x = 0, y = 0;
        for (int i = 0; i < n; i++) {
            x += biggest[i] % WIDTH;
            y += biggest[i] / WIDTH;
        }
        x /= n;
        y /= n;
        double xx = 0, xy = 0, yy = 0;
        for (int i = 0; i < n; i++) {
            double dx = biggest[i] % WIDTH - x, dy = biggest[i] / WIDTH - y;
            xx += dx*dx;
            yy += dy*dy;
            xy += dx*dy;
        }
        double angle = .5 * Math.atan2(2*xy, xx-yy);
        double ux = Math.cos(angle), uy = Math.sin(angle);
        double lo = 0, hi = 0, width = 0;
        for (int i = 0; i < n; i++) {
            double dx = biggest[i] % WIDTH - x, dy = biggest[i] / WIDTH - y;
            double along = ux*dx + uy*dy;
            lo = Math.min(lo, along);
            hi = Math.max(hi, along);
            width = Math.max(width, Math.abs(ux*dy - uy*dx));
        }
        double len = hi - lo;
        if (len < 25 || len > 178 || width < 4 || width > 30 || len < 2.4*width) return null;
        boolean left = -lo > hi;
        int shaft = 0, flight = 0, tip = 0;
        double sx = 0, sy = 0, shaftWidth = 0, flightWidth = 0;
        for (int i = 0; i < n; i++) {
            double dx = biggest[i] % WIDTH - x, dy = biggest[i] / WIDTH - y;
            double along = ux*dx + uy*dy, across = Math.abs(ux*dy - uy*dx);
            double distance = left ? along-lo : hi-along;
            if (distance < 3) {
                sx += biggest[i] % WIDTH;
                sy += biggest[i] / WIDTH;
                tip++;
            }
            if (distance < len * .42) {
                shaft++;
                shaftWidth += across;
            } else if (distance > len * .58) {
                flight++;
                flightWidth += across;
            }
        }
        if (tip < 2 || shaft < len * .38 || flight < shaft * 1.45
                || flightWidth / flight < 2.6 || flightWidth / flight < 1.25 * shaftWidth / shaft) return null;
        // A thin silver dart point may blend with the paint or a wire after YUV
        // subsampling. Only follow faint pixels attached to the verified shaft.
        double vx = left ? -ux : ux, vy = left ? -uy : uy;
        double startX = sx / tip, startY = sy / tip;
        double endX = startX + vx, endY = startY + vy;
        int gap = 0;
        for (int step=1; step<=Math.min(27,len*.44); step++) {
            double tx = startX + step*vx, ty = startY + step*vy;
            if (tx < 4 || ty < 4 || tx >= WIDTH-4 || ty >= WIDTH-4) break;
            double mass = 0, offset = 0;
            int support = 0;
            for (int j=-3;j<=3;j++) {
                int p = (int)Math.round(ty+j*vx)*WIDTH + (int)Math.round(tx-j*vy);
                int diff = contrast(now[p],prior[p]);
                if (diff < 42*42 || now[p]==0) continue;
                support++;
                mass += diff;
                offset += j * diff;
            }
            if (support<2 || Math.abs(offset)>mass*2.7) {
                if (++gap > 1) break;
                continue;
            }
            gap = 0;
            endX = tx - vy * offset / mass;
            endY = ty + vx * offset / mass;
        }
        double bx = (endX - MID) / RADIUS;
        double by = (endY - MID) / RADIUS;
        return Math.hypot(bx, by) <= 1.10 ? new double[]{bx, by} : null;
    }
}
