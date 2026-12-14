package be.sensible.scorebook;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;

public final class PracticeActivity extends DartsPage {
    private PracticeLog detail;
    private static final int PICK_PHOTO = 41;

    @Override protected void onResume() {
        super.onResume();
        root.removeAllViews();
        String id = getIntent().getStringExtra("log");
        ArrayList<PracticeLog> logs = PracticeLog.history(this);
        if (id != null) {
            for (PracticeLog entry : logs) {
                if (entry.id.equals(id)) { show(entry); return; }
            }
            finish();
            return;
        }
        home(logs);
    }

    private void home(ArrayList<PracticeLog> logs) {
        LinearLayout brand = row(root,0);
        TextView title = label(brand,"Sensible",23,R.color.ink,true,0);
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_layers,0,0,0);
        title.setCompoundDrawablePadding(dp(9));
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setMinHeight(dp(46));
        label(brand,"DARTS    /    0.2",12,R.color.green,true,0).setGravity(Gravity.END);
        PracticeLog draft = PracticeLog.resume(this);
        boolean active = !draft.darts.isEmpty();

        LinearLayout hero = stack(root,12,R.drawable.hero,21);
        label(hero,active ? "PRACTICE IN PROGRESS" : "SINGLE PLAYER    /    OFFLINE",12,R.color.lime,true,0);
        label(hero,active ? draft.total(0)+" points" : "Darts practice",32,R.color.white,true,8);
        label(hero,active ? draft.darts.size()+" darts saved on this phone. Resume with an empty board."
                        : "Let your phone count each dart. Review the score after every three.",
                16,R.color.mist,false,5);
        TextView start = action(hero,active ? "Resume live practice" : "Start live camera",19,() -> open(false));
        start.setBackground(rounded(R.color.lime,13));
        start.setTextColor(0xff103d32);
        if (active) {
            label(hero,"Save and finish",15,R.color.white,true,8).setOnClickListener(v -> {
                draft.finish(this);
                openDetails(draft);
            });
        }
        action(root,"Try a simulated turn",10,() -> open(true));
        label(root,"No board needed for the simulation. Its scores stay out of your history.",
                13,R.color.quiet,false,9);
        if (!logs.isEmpty()) {
            int sum=0, count=0, best=0;
            for (PracticeLog game : logs) {
                sum+=game.total(0);
                count+=game.darts.size();
                best=Math.max(best,game.best());
            }
            LinearLayout stats = row(root,20);
            stat(stats,"Darts",String.valueOf(count),0);
            stat(stats,"Per dart",Dartboard.average(sum,count),8);
            stat(stats,"Best turn",best > 0 ? String.valueOf(best) : "–",8);
        }
        label(root,"Practice history",21,R.color.ink,true,24);
        if (logs.isEmpty()) {
            LinearLayout empty = stack(root,12,R.drawable.panel,17);
            label(empty,"Your first session will appear here",16,R.color.ink,true,0);
            label(empty,"Scores, averages and optional photos stay on this device.",14,R.color.quiet,false,5);
            label(root,"Before you start",18,R.color.ink,true,23);
            label(root,"Use a standard red and green dartboard with 20 at the top. Keep the phone still, with the whole double ring visible and the flights clearly in view.",15,R.color.quiet,false,7);
            label(root,"Camera scoring is experimental. Check each turn and tap any score to correct it.",14,R.color.green,true,13);
        }
        for (PracticeLog entry : logs) {
            LinearLayout card = stack(root,10,R.drawable.row,16);
            label(card,entry.name(),18,R.color.ink,true,0);
            label(card,entry.date(),13,R.color.quiet,false,3);
            label(card,entry.total(0)+" pts     ·     "+entry.darts.size()+" darts     ·     "
                    + Dartboard.average(entry.total(0),entry.darts.size())+" avg",15,R.color.green,true,8);
            card.setFocusable(true);
            card.setOnClickListener(v -> openDetails(entry));
        }
        if (getSharedPreferences("demo_sessions_v1",MODE_PRIVATE).getAll().size() > 0) {
            TextView archive = action(root,"Open previous demo samples",24,
                    () -> startActivity(new Intent(this, MainActivity.class)));
            archive.setBackground(null);
            archive.setTextSize(13);
        }
    }

    private void stat(LinearLayout parent, String key, String value, int gap) {
        LinearLayout tile = stack(parent,gap,R.drawable.panel,12);
        label(tile,value,22,R.color.green,true,0);
        label(tile,key,12,R.color.quiet,false,1);
    }

    private void open(boolean simulated) {
        startActivity(new Intent(this,DartsActivity.class).putExtra("simulation",simulated));
    }

    private void openDetails(PracticeLog entry) {
        startActivity(new Intent(this,PracticeActivity.class).putExtra("log",entry.id));
    }

    private void show(PracticeLog log) {
        detail = log;
        root.removeAllViews();
        LinearLayout nav = row(root,0);
        action(nav,"‹   Home",0,this::finish).setBackground(null);
        action(nav,"Edit details",8,() -> edit(log,() -> show(log)));
        LinearLayout hero = stack(root,12,R.drawable.hero,19);
        label(hero,log.date(),13,R.color.lime,true,0);
        label(hero,log.name(),25,R.color.white,true,5);
        LinearLayout stats = row(hero,16);
        metric(stats,"Points",String.valueOf(log.total(0)));
        metric(stats,"Darts",String.valueOf(log.darts.size()));
        metric(stats,"Per dart",Dartboard.average(log.total(0),log.darts.size()));
        if (!log.notes.isEmpty()) label(root,log.notes,16,R.color.ink,false,14);
        if (!log.tags.isEmpty()) label(root,log.tags,14,R.color.green,true,10);
        if (log.photo(this).exists()) {
            ImageView image = add(root,new ImageView(this),14);
            image.setAdjustViewBounds(true);
            image.setImageBitmap(BitmapFactory.decodeFile(log.photo(this).getPath()));
            image.setContentDescription("Practice photo");
        } else action(root,"Add a photo",12,() -> startActivityForResult(
                new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PICK_PHOTO));
        label(root,"Turn by turn",20,R.color.ink,true,20);
        for (int i=0; i<log.darts.size(); i+=3) {
            int sum=0;
            StringBuilder list = new StringBuilder();
            for (int j=i;j<Math.min(i+3,log.darts.size());j++) {
                String dart=log.darts.get(j);
                sum+=Dartboard.points(dart);
                if (j>i) list.append("   ·   ");
                list.append(dart);
            }
            LinearLayout line = stack(root,8,R.drawable.panel,14);
            label(line,"Turn "+(1+i/3)+"     /     "+sum+" pts",14,R.color.green,true,0);
            label(line,list.toString(),18,R.color.ink,true,4);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PICK_PHOTO || result!=RESULT_OK || data==null || data.getData()==null) return;
        if (detail==null) {
            for (PracticeLog log : PracticeLog.history(this))
                if (log.id.equals(getIntent().getStringExtra("log"))) detail=log;
        }
        if (detail==null) return;
        Uri uri=data.getData();
        PracticeLog destination=detail;
        new Thread(() -> {
            try {
                Bitmap bitmap = loadPhoto(uri);
                if (bitmap == null) throw new IOException("Image");
                try (FileOutputStream stream = new FileOutputStream(destination.photo(this))) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG,90,stream)) throw new IOException("JPEG");
                }
                runOnUiThread(() -> { if (!isDestroyed()) show(destination); });
            } catch (IOException | RuntimeException ex) {
                destination.photo(this).delete();
                runOnUiThread(() -> Toast.makeText(this,"Couldn’t open photo. Scores are saved.",Toast.LENGTH_LONG).show());
            }
        },"Practice photo").start();
    }

    private Bitmap loadPhoto(Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,s) -> {
                int side = Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                decoder.setTargetSampleSize(Math.max(1,(side+1599)/1600));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try (InputStream input=getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input,null,options);
        }
        options.inSampleSize=Math.max(1,(Math.max(options.outWidth,options.outHeight)+1599)/1600);
        options.inJustDecodeBounds=false;
        try (InputStream input=getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(input,null,options);
        }
    }
}
