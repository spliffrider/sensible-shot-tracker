package be.sensible.scorebook;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Four independently readable fixtures for a local Android virtual camera test. */
public final class DartFrames {
    public static void main(String[] args) throws Exception {
        File folder = new File(args[0]);
        folder.mkdirs();
        PracticeBoard board = new PracticeBoard();
        for (int i=0; i<4; i++) {
            BufferedImage image = new BufferedImage(720,720,BufferedImage.TYPE_INT_RGB);
            image.setRGB(0,0,720,720,board.render(i,0),0,720);
            Graphics2D g = image.createGraphics();
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD,30));
            for (int j=0;j<20;j++) {
                String label = String.valueOf(Dartboard.CLOCK[j]);
                int half = g.getFontMetrics().stringWidth(label)/2;
                g.drawString(label,(int)(360+310*Math.sin(j*Math.PI/10))-half,
                        (int)(370-310*Math.cos(j*Math.PI/10)));
            }
            g.dispose();
            ImageIO.write(image,"png",new File(folder,"board"+i+".png"));
        }
    }
}
