package be.sensible.scorebook;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.util.function.BiConsumer;
import static be.sensible.scorebook.PracticeBoard.SIZE;

final class DartPreview extends View {
    private final Bitmap image = Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF square = new RectF(0,0,SIZE,SIZE);
    private final Path clip = new Path(), wire = new Path();
    private final boolean simulated;
    private final BiConsumer<Float,Float> mark;
    private float[] marks;
    private int count;
    private float cx,cy;
    private boolean pen, hasFrame;
    private DartReader.Reading dart;

    public DartPreview(Context context) {
        this(context, false, (x,y) -> {});
    }

    DartPreview(Context context, boolean simulated, BiConsumer<Float,Float> mark) {
        super(context);
        this.simulated = simulated;
        this.mark = mark;
        brush.setTypeface(Typeface.DEFAULT_BOLD);
        brush.setTextAlign(Paint.Align.CENTER);
        clip.addRoundRect(square,32,32,Path.Direction.CW);
        setContentDescription(simulated ? "Simulated dartboard" : "Camera view for dartboard setup");
        image.eraseColor(0xff10352c);
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int side = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(side,side);
    }

    void update(int[] frame) {
        image.setPixels(frame,0,SIZE,0,0,SIZE,SIZE);
        hasFrame=true;
        invalidate();
    }

    int[] snapshot() {
        int[] pixels=new int[SIZE*SIZE];
        image.getPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
        return pixels;
    }

    void marks(float[] points, int n) {
        marks=points;
        count=n;
        wire.rewind();
        dart=null;
        invalidate();
    }

    void guide(DartsCalibration board) {
        marks=null;
        wire.rewind();
        for (int i=0;i<=120;i++) {
            double t = i*Math.PI/60;
            float x=board.px(Math.sin(t),-Math.cos(t)), y=board.py(Math.sin(t),-Math.cos(t));
            if (i==0) wire.moveTo(x,y); else wire.lineTo(x,y);
        }
        invalidate();
    }

    void indicate(DartReader.Reading reading) {
        dart=reading;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.scale(getWidth()/(float)SIZE,getHeight()/(float)SIZE);
        canvas.clipPath(clip);
        brush.setAlpha(255);
        brush.setStyle(Paint.Style.FILL);
        canvas.drawBitmap(image,0,0,brush);
        if (simulated) {
            brush.setColor(0xfffaf8ee);
            brush.setTextSize(34);
            for (int i=0;i<20;i++) {
                double angle=i*Dartboard.STEP;
                canvas.drawText(String.valueOf(Dartboard.CLOCK[i]),360+(float)Math.sin(angle)*311,
                        372-(float)Math.cos(angle)*311,brush);
            }
        }
        brush.setColor(0x99d7fc98);
        brush.setStrokeWidth(3);
        brush.setStyle(Paint.Style.STROKE);
        canvas.drawPath(wire,brush);
        if (dart!=null) {
            brush.setStrokeWidth(5);
            brush.setColor(0xff122f29);
            canvas.drawCircle(dart.x,dart.y,17,brush);
            brush.setColor(0xffd7fc98);
            canvas.drawCircle(dart.x,dart.y,14,brush);
        }
        if (marks!=null && hasFrame) {
            for (int i=0;i<count;i++) circle(canvas,marks[i*2],marks[i*2+1],i+1);
            if (pen) {
                float destX=cx<360 ? 591 : 129;
                canvas.save();
                canvas.clipRect(destX-100,29,destX+100,229);
                canvas.drawColor(0xff0f1a18);
                canvas.translate(destX,129);
                canvas.scale(2.4f,2.4f);
                canvas.drawBitmap(image,-cx,-cy,brush);
                canvas.restore();
                brush.setColor(0xffd7fc98);
                brush.setStyle(Paint.Style.STROKE);
                brush.setStrokeWidth(3);
                canvas.drawRect(destX-100,29,destX+100,229,brush);
                canvas.drawCircle(destX,129,10,brush);
                canvas.drawLine(destX-22,129,destX+22,129,brush);
                canvas.drawLine(destX,107,destX,151,brush);
            }
        }
        canvas.restore();
    }

    private void circle(Canvas c,float x,float y,int index) {
        brush.setStyle(Paint.Style.FILL);
        brush.setColor(0xffd7fc98);
        c.drawCircle(x,y,18,brush);
        brush.setColor(0xff0c3d30);
        brush.setTextSize(24);
        c.drawText(String.valueOf(index),x,y+8,brush);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (marks==null || count>=4 || !hasFrame || simulated) return false;
        cx=Math.max(0,Math.min(SIZE-1,SIZE*event.getX()/getWidth()));
        cy=Math.max(0,Math.min(SIZE-1,SIZE*event.getY()/getHeight()));
        int type=event.getActionMasked();
        if (type==MotionEvent.ACTION_DOWN) {
            pen=true;
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (type==MotionEvent.ACTION_UP || type==MotionEvent.ACTION_CANCEL) {
            pen=false;
            getParent().requestDisallowInterceptTouchEvent(false);
            if (type==MotionEvent.ACTION_UP) performClick();
        }
        invalidate();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        mark.accept(cx,cy);
        return true;
    }
}
