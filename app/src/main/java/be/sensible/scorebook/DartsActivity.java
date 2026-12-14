package be.sensible.scorebook;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.concurrent.atomic.AtomicBoolean;
import static be.sensible.scorebook.PracticeBoard.SIZE;

public final class DartsActivity extends DartsPage {
    private static final String[] MARKS = {"20 at the top", "6 on the right", "3 at the bottom", "11 on the left"};
    private final float[] taps = new float[8];
    private final int[] render = new int[SIZE*SIZE];
    private final TextView[] slots = new TextView[3];
    private final AtomicBoolean posted = new AtomicBoolean();
    private PracticeLog log;
    private DartPreview preview;
    private TextView headline, hint, summary, next, back, end, reset;
    private boolean simulated, permissionAsked, offline;
    private int count;
    private HandlerThread thread;
    private Handler worker;
    private DartCamera camera;
    private PracticeBoard board;
    private volatile DartReader reader;
    private volatile boolean paused, clearing, editing, full;
    private volatile int generation;
    private DartReader.State lastStatus;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        simulated = getIntent().getBooleanExtra("simulation",false);
        log = simulated ? PracticeLog.decode(state==null ? null : state.getString("practice")) : PracticeLog.resume(this);
        permissionAsked = state!=null && state.getBoolean("asked");
        thread = new HandlerThread("Darts reader");
        thread.start();
        worker = new Handler(thread.getLooper());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout nav = row(root,0);
        back = action(nav,"‹   Home",0,this::finish);
        back.setBackground(null);
        back.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        end = action(nav,simulated ? "End demo" : "Finish",8,this::finishPractice);
        LinearLayout header = stack(root,9,R.drawable.hero,14);
        label(header,simulated ? "SIMULATION    /    NO CAMERA" : "LIVE DARTS    /    OFFLINE",12,R.color.lime,true,0);
        summary = label(header,"",18,R.color.white,true,4);
        preview = add(root,new DartPreview(this,simulated,this::place),12);
        headline = label(root,"",19,R.color.ink,true,12);
        headline.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        hint = label(root,"",14,R.color.quiet,false,4);
        hint.setMinLines(2);
        LinearLayout scores = row(root,9);
        for (int i=0;i<3;i++) {
            int index=i;
            slots[i]=action(scores,"",i>0?8:0,() -> choose(index));
        }
        next=primary(root,"",11,this::advance);
        reset=action(root,"Restart setup",7,this::restart);
        reset.setBackground(null);
        refresh();
    }

    private int used() { return log.darts.size()-log.turn; }

    private void refresh() {
        full=used()==3;
        summary.setText(getString(R.string.dart_turn,1+log.turn/3,log.total(log.turn),log.total(0)));
        for (int i=0;i<3;i++) {
            boolean filled=i<used();
            String bed=filled ? log.darts.get(log.turn+i) : "";
            slots[i].setText(filled ? bed+"   "+Dartboard.points(bed) : "Dart "+(i+1));
            slots[i].setContentDescription(filled ? "Edit dart "+(i+1)+", "+bed+", "+Dartboard.points(bed)+" points"
                    : "Enter dart "+(i+1));
            boolean allowed=!clearing && (filled || (!simulated && i==used() && reader!=null));
            slots[i].setEnabled(allowed);
            slots[i].setAlpha(allowed ? 1f : .52f);
        }
        end.setEnabled(simulated || !log.darts.isEmpty());
        end.setAlpha(end.isEnabled()?1f:.45f);
        reset.setVisibility(simulated || offline ? View.GONE : View.VISIBLE);
        next.setVisibility(View.VISIBLE);
        next.setEnabled(true);
        if (offline) return;
        if (clearing) {
            next.setVisibility(View.GONE);
            status("Checking for an empty board","Remove all three darts. The next turn starts when the board is clear.");
        } else if (reader==null) {
            next.setVisibility(View.GONE);
            if (!simulated && count<4) {
                status("Setup "+(count+1)+" of 4   ·   "+MARKS[count],
                        "On an empty board, touch the outside edge of the double ring under "+MARKS[count].split(" ")[0]+". Hold to magnify.");
            }
        } else if (full) {
            next.setText(simulated ? "Clear board and start next turn" : "Check empty board for next turn");
            status("Turn complete   ·   "+log.total(log.turn)+" points",
                    "Tap any score to correct it. "+(simulated ? "Try another turn or finish the demo." : "Remove the darts before starting the next turn."));
        } else if (simulated) {
            next.setText(getString(R.string.show_dart,used()+1));
            status(used()==0 ? "Ready for a simulated turn" : "Dart "+used()+" counted",
                    "The reader scores the picture. Tap a score to change it. Demo turns stay out of history.");
        } else {
            next.setVisibility(View.GONE);
            status("Watching for dart "+(used()+1),"Wait for each score. Tap a score to correct it or the next slot to add a missed dart.");
        }
    }

    private void status(String title, String detail) {
        headline.setText(title);
        hint.setText(detail);
    }

    @Override protected void onResume() {
        super.onResume();
        paused=false;
        if (simulated) { simulate(); return; }
        if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
            if (!permissionAsked) {
                permissionAsked=true;
                requestPermissions(new String[]{Manifest.permission.CAMERA},7);
            } else unavailable(true);
            return;
        }
        open();
    }

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if (code!=7 || paused) return;
        if (results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) open();
        else unavailable(true);
    }

    private void open() {
        if (camera!=null) return;
        offline=false;
        restart();
        int stamp=generation;
        camera=new DartCamera(worker,this::receive,() -> {
            if (!paused && generation>=stamp) unavailable(false);
        });
        camera.open(this,getWindowManager().getDefaultDisplay().getRotation()*90);
    }

    private void unavailable(boolean permission) {
        camera=null;
        generation++;
        reader=null;
        offline=true;
        preview.marks(null,0);
        refresh();
        status(permission ? "Camera permission is off" : "Camera unavailable",
                permission ? "Allow camera access in Android settings, or go home to try a simulated turn."
                        : "Check camera access and close other camera apps. Your scores are still here.");
        next.setText(permission ? "Open app settings" : "Retry camera");
    }

    @Override protected void onPause() {
        paused=true;
        generation++;
        if (camera!=null) { camera.close(); camera=null; }
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("asked",permissionAsked);
        if (simulated) out.putString("practice",log.encode());
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        thread.quitSafely();
        super.onDestroy();
    }

    private void restart() {
        generation++;
        reader=null;
        clearing=false;
        lastStatus=null;
        count=0;
        preview.marks(taps,0);
        refresh();
    }

    private void place(float x,float y) {
        if (count>=4 || camera==null || paused) return;
        taps[2*count]=x;
        taps[2*count+1]=y;
        preview.marks(taps,++count);
        if (count<4) { refresh(); return; }
        status("Checking your dartboard","Keep the phone still while the reader checks the double and treble rings.");
        int stamp=++generation;
        int[] sample=preview.snapshot();
        float[] marks=taps.clone();
        worker.post(() -> {
            DartsCalibration map=DartsCalibration.fit(sample,SIZE,marks);
            DartReader calibrated=map==null ? null : new DartReader(map,sample);
            runOnUiThread(() -> {
                if (stamp!=generation || paused) return;
                if (calibrated==null) {
                    restart();
                    status("Board not recognised   ·   Retry 20","Fit the whole red and green double ring in view. Start at its top edge below 20.");
                } else {
                    reader=calibrated;
                    preview.guide(map);
                    if (full) beginNext();
                    else refresh();
                }
            });
        });
    }

    // One UI delivery in flight. Drop stale results whenever the activity or setup changes.
    private void receive(int[] frame) {
        int stamp=generation;
        if (paused || !posted.compareAndSet(false,true)) return;
        DartReader active=reader;
        DartReader.Reading result=active==null || editing || (full && !clearing) ? null : active.read(frame,clearing);
        System.arraycopy(frame,0,render,0,render.length);
        runOnUiThread(() -> {
            try {
                if (paused || stamp!=generation) return;
                preview.update(render);
                if (result!=null && active==reader && !editing) apply(result);
            } finally { posted.set(false); }
        });
    }

    private void apply(DartReader.Reading result) {
        if (result.state==DartReader.State.SCORED && !full) {
            log.darts.add(result.bed);
            if (!simulated) log.store(this,true);
            preview.indicate(result);
            lastStatus=DartReader.State.READY;
            refresh();
            return;
        }
        if (result.state==DartReader.State.CLEARED) { beginNext(); return; }
        if (lastStatus==result.state) return;
        lastStatus=result.state;
        if (result.state==DartReader.State.HOLD) {
            status("Scoring paused","Make sure the board is visible. If the phone moved, restart setup with an empty board.");
        } else if (result.state==DartReader.State.CHECK) {
            status("Checking dart "+(used()+1),"Keep the board in view. If the reading stalls, tap the next slot to enter the score.");
        } else refresh();
    }

    private void beginNext() {
        clearing=false;
        log.turn=log.darts.size();
        if (!simulated) log.store(this,true);
        lastStatus=null;
        preview.indicate(null);
        refresh();
    }

    private void simulate() {
        int stamp=++generation;
        int n=used(), turn=log.turn/3;
        next.setEnabled(false);
        worker.post(() -> {
            if (board==null) board=new PracticeBoard();
            int[] blank=board.render(0,turn);
            DartsCalibration map=DartsCalibration.fit(blank,SIZE,PracticeBoard.MARKS);
            int[] frame=n==0 ? blank : board.render(n,turn);
            if (map==null) return;
            DartReader test=new DartReader(map,frame);
            runOnUiThread(() -> {
                if (paused || stamp!=generation) return;
                reader=test;
                preview.update(frame);
                preview.guide(map);
                refresh();
            });
        });
    }

    private void advance() {
        if (offline) {
            if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName())));
            } else open();
            return;
        }
        if (full) {
            if (simulated) {
                beginNext();
                simulate();
            } else {
                clearing=true;
                lastStatus=null;
                refresh();
            }
            return;
        }
        if (!simulated || reader==null) return;
        int n=used()+1, turn=log.turn/3, stamp=++generation;
        next.setEnabled(false);
        for (TextView slot : slots) slot.setEnabled(false);
        DartReader test=reader;
        worker.post(() -> {
            int[] frame=board.render(n,turn);
            runOnUiThread(() -> {
                if (stamp==generation && !paused) {
                    preview.update(frame);
                    status("Reading dart "+n,"Checking the simulated board image…");
                }
            });
            for (int i=1;i<=3;i++) {
                int sample=i;
                worker.postDelayed(() -> {
                    if (stamp!=generation || paused) return;
                    DartReader.Reading result=test.read(frame,false);
                    if (sample==3) runOnUiThread(() -> {
                        if (stamp!=generation || paused) return;
                        apply(result);
                        if (result.state!=DartReader.State.SCORED) {
                            refresh();
                            status("Couldn’t read this dart","Try again or return home.");
                        }
                    });
                },i*130L);
            }
        });
    }

    private void choose(int slot) {
        int index=log.turn+slot;
        boolean add=index==log.darts.size();
        if (index>log.darts.size() || clearing || editing) return;
        editing=true;
        LinearLayout body=new LinearLayout(this);
        body.setPadding(dp(15),dp(10),dp(15),dp(10));
        body.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle((add ? "Enter dart " : "Correct dart ")+(slot+1))
                .setView(scroll).setNegativeButton("Cancel",null).create();
        dialog.setOnDismissListener(d -> { editing=false; lastStatus=null; });
        java.util.function.Consumer<String> save=bed -> {
            if (add) log.darts.add(bed);
            else if (bed==null) log.darts.remove(index);
            else log.darts.set(index,bed);
            if (!simulated) {
                if (log.darts.isEmpty()) PracticeLog.prefs(this).edit().remove(PracticeLog.DRAFT).apply();
                else log.store(this,true);
                DartReader current=reader;
                if (add && current!=null) worker.post(current::acceptBoard);
            }
            dialog.dismiss();
            preview.indicate(null);
            refresh();
        };
        String original=add ? "S" : log.darts.get(index);
        String[] multipliers={"Single","Double","Treble"};
        int[] selected={original.startsWith("T") ? 2 : original.startsWith("D") ? 1 : 0};
        TextView[] tabs=new TextView[3];
        Runnable select=() -> {
            for (int i=0;i<3;i++) {
                boolean on=i==selected[0];
                tabs[i].setBackgroundResource(on ? R.drawable.primary : R.drawable.row);
                tabs[i].setTextColor(getColor(on ? R.color.ink_on_green : R.color.green));
            }
        };
        LinearLayout options=row(body,0);
        for (int i=0;i<3;i++) {
            int value=i;
            tabs[i]=action(options,multipliers[i],i==0 ? 0 : 4,() -> { selected[0]=value; select.run(); });
        }
        select.run();
        for (int j=0;j<4;j++) {
            LinearLayout line=row(body,5);
            for (int i=1;i<=5;i++) {
                int digit=5*j+i;
                action(line,String.valueOf(digit),i==1?0:4,() -> save.accept(""+"SDT".charAt(selected[0])+digit));
            }
        }
        LinearLayout line=row(body,7);
        action(line,"Miss",0,() -> save.accept("Miss"));
        action(line,"25",4,() -> save.accept("25"));
        action(line,"Bull 50",4,() -> save.accept("Bull"));
        if (!simulated && index==log.darts.size()-1) action(body,"Undo last dart",8,() -> save.accept(null));
        dialog.show();
    }

    private void finishPractice() {
        if (simulated) { finish(); return; }
        if (log.darts.isEmpty()) return;
        editing=true;
        new AlertDialog.Builder(this).setTitle("Save practice?")
                .setMessage(log.total(0)+" points from "+log.darts.size()+" darts. Add a photo or notes from history.")
                .setPositiveButton("Save practice",(dialog,which) -> {
                    log.finish(this);
                    startActivity(new Intent(this,PracticeActivity.class).putExtra("log",log.id));
                    finish();
                }).setNegativeButton("Keep playing",null)
                .setOnDismissListener(dialog -> editing=false).show();
    }
}
