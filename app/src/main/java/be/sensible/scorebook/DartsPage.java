package be.sensible.scorebook;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

abstract class DartsPage extends PineActivity {
    LinearLayout root;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        page(R.layout.darts);
        root = findViewById(R.id.content);
    }

    <T extends View> T add(LinearLayout parent, T view, int gap) {
        boolean row = parent.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(row ? 0 : -1, -2, row ? 1 : 0);
        if (row) lp.setMarginStart(dp(gap)); else lp.topMargin = dp(gap);
        parent.addView(view, lp);
        return view;
    }

    LinearLayout stack(LinearLayout parent, int gap, int background, int padding) {
        LinearLayout v = add(parent, new LinearLayout(this), gap);
        v.setOrientation(LinearLayout.VERTICAL);
        if (background != 0) v.setBackgroundResource(background);
        int p = dp(padding);
        v.setPadding(p,p,p,p);
        return v;
    }

    LinearLayout row(LinearLayout parent, int gap) {
        LinearLayout v = stack(parent,gap,0,0);
        v.setOrientation(LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    TextView label(LinearLayout parent, String value, int size, int color, boolean bold, int gap) {
        TextView view = add(parent, new TextView(this), gap);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    TextView action(LinearLayout parent, String name, int gap, Runnable run) {
        TextView view = label(parent,name,15,R.color.green,true,gap);
        view.setBackgroundResource(R.drawable.row);
        view.setMinHeight(dp(50));
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(6),dp(6),dp(6),dp(6));
        view.setFocusable(true);
        view.setOnClickListener(v -> run.run());
        return view;
    }

    TextView primary(LinearLayout parent, String name, int gap, Runnable run) {
        TextView view = action(parent,name,gap,run);
        view.setBackgroundResource(R.drawable.primary);
        view.setTextColor(getColor(R.color.ink_on_green));
        return view;
    }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(getColor(color));
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    void metric(LinearLayout parent, String key, String value) {
        LinearLayout v = stack(parent,0,0,0);
        label(v,value,24,R.color.white,true,0);
        label(v,key,12,R.color.mist,false,1);
    }

    void edit(PracticeLog log, Runnable done) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText name = field(box,"Session title",log.title,60);
        EditText notes = field(box,"Notes",log.notes,1000);
        notes.setSingleLine(false);
        notes.setMaxLines(5);
        EditText tags = field(box,"Tags, separated by commas",log.tags,180);
        new AlertDialog.Builder(this).setTitle("Practice details").setView(box)
                .setPositiveButton("Save", (d,w) -> {
                    log.title = name.getText().toString().trim();
                    log.notes = notes.getText().toString().trim();
                    log.tags = tags.getText().toString().trim();
                    log.store(this,false);
                    done.run();
                }).setNegativeButton("Cancel",null).show();
    }

    private EditText field(LinearLayout parent, String hint, String actual, int max) {
        EditText input = add(parent,new EditText(this),6);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setText(actual);
        input.setMinHeight(dp(50));
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        return input;
    }
}
