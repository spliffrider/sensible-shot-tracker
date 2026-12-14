package be.sensible.scorebook;

import java.util.Arrays;
import java.util.Random;
import static be.sensible.scorebook.DartReader.State.*;
import static be.sensible.scorebook.PracticeBoard.*;

public final class DartsTest {
    private static int checked;
    // Simulate reduced colour contrast on a fine silver dart point after video resampling.
    private static int[] softPoints(PracticeBoard board, int n) {
        int[] original = board.render(0,0), frame = board.render(n,0);
        for (int p=0; p<frame.length; p++) {
            if (frame[p]!=0xff8795a6) continue;
            int mixed=0xff000000;
            for (int bit=0;bit<=16;bit+=8) {
                int bg=(original[p]>>bit)&255, dart=(frame[p]>>bit)&255;
                mixed|=((bg*2+dart*3)/5)<<bit;
            }
            frame[p]=mixed;
        }
        return frame;
    }
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checked++;
    }

    private static DartReader.Reading steady(DartReader r, int[] frame, boolean clearing) {
        DartReader.Reading last = null;
        for (int i = 0; i < 3; i++) {
            last = r.read(frame, clearing);
            if (i < 2) check(last.state != SCORED, "Premature score");
        }
        return last;
    }

    public static void main(String[] args) {
        int[] numbers = {20,1,18,4,13,6,10,15,2,17,3,19,7,16,8,11,14,9,12,5};
        for (int i=0; i<20; i++) {
            double x = Math.sin(i*Math.PI/10), y = -Math.cos(i*Math.PI/10);
            for (double r : new double[]{.3,.606,.82,.976}) {
                int times = r == .606 ? 3 : r == .976 ? 2 : 1;
                check(Dartboard.points(Dartboard.bed(x*r, y*r)) == numbers[i]*times, "Bed " + i);
            }
        }
        check(Dartboard.points(Dartboard.bed(.12,-1)) == 0, "Outside");
        check(Dartboard.points(Dartboard.bed(0,0)) == 50, "Bull");
        check(Dartboard.points(Dartboard.bed(.07,0)) == 25, "Outer");
        PracticeBoard board = new PracticeBoard();
        int[] base = board.render(0,0);
        DartsCalibration map = DartsCalibration.fit(base,SIZE,MARKS);
        check(map != null,"Board");
        check(DartsCalibration.fit(new int[SIZE*SIZE],SIZE,MARKS) == null, "Blank");
        int[] gray = Arrays.stream(base).map(c -> 0xff000000 | DartsCalibration.light(c)*0x10101).toArray();
        check(DartsCalibration.fit(gray,SIZE,MARKS) == null,"Monochrome");
        check(DartsCalibration.fit(base,SIZE,new float[]{85,360,360,85,635,360,360,635}) == null,"Order");
        float[] off = {365,89,632,364,366,631,80,360};
        check(DartsCalibration.fit(base,SIZE,off) != null,"Touch tolerance");
        DartReader reader = new DartReader(map,base);
        check(steady(reader,base,false).state == READY,"Idle");
        check(steady(reader,gray,false).state == HOLD,"Moved");
        int[] noise = base.clone();
        Random random = new Random(9);
        for (int i=0; i<2000; i++) noise[random.nextInt(noise.length)] = 0xffaaaaaa;
        check(steady(reader,noise,false).state != SCORED,"Noise");
        int[] hand = base.clone();
        for (int row=140;row<520;row++) Arrays.fill(hand,row*SIZE+184,row*SIZE+465,0xffcb9466);
        check(steady(reader,hand,false).state == HOLD, "Obstruction");
        int[] plainBand = base.clone();
        for (int row=380; row<396; row++) Arrays.fill(plainBand,row*SIZE+260,row*SIZE+365,0xff4444dd);
        check(steady(reader,plainBand,false).state != SCORED,"Uniform strip has no dart flight");
        check(steady(reader,base,false).state == READY,"Idle again");
        int[] flash = board.render(1,0);
        reader.read(flash,false);
        reader.read(flash,false);
        check(steady(reader,base,false).state == READY,"Short appearance");
        for (int i=0;i<20;i++) {
            double angle = i*Math.PI/10;
            for (double r : new double[]{.43,.606,.976}) {
                double x = r*Math.sin(angle), y = -r*Math.cos(angle);
                int[] one = base.clone();
                drawDart(one,x,y,angle + Math.PI/2 + .24,i%3);
                DartReader.Reading result = steady(reader,one,false);
                String expectedBed = (r < .60 ? "S" : r < .95 ? "T" : "D") + numbers[i];
                check(expectedBed.equals(result.bed),expectedBed+" read as "+result.bed);
                check(steady(reader,base,true).state == CLEARED,"New board");
            }
        }
        String[][] expected = {{"T20","D6","Bull"},{"S20","S6","S16"},{"S20","S6","S16"}};
        for (int turn=0; turn<3; turn++) {
            for (int i=0; i<3; i++) {
                int[] frame = board.render(i+1,turn);
                DartReader.Reading result = steady(reader,frame,false);
                System.out.printf("Turn %d, dart %d   %s   %s%n",turn+1,i+1,result.state,result.bed);
                check(result.state == SCORED && expected[turn][i].equals(result.bed),"Result " + i);
                check(steady(reader,frame,false).state == READY,"Duplicate");
            }
            check(steady(reader,board.render(1,turn),true).state == REMOVE,"Dart remains");
            check(steady(reader,base,true).state == CLEARED,"Clear board");
        }
        for (int i=0;i<3;i++) {
            DartReader.Reading result=steady(reader,softPoints(board,i+1),false);
            check(expected[0][i].equals(result.bed),"Faint point "+i+" read as "+result.bed);
        }
        System.out.println(checked + " checks passed");
    }
}
