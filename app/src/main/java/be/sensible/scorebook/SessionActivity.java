package be.sensible.scorebook;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.StringJoiner;

public final class SessionActivity extends PineActivity {
    private DemoStore store;
    static final String KEY = "demo_id";
    private DemoSession session;
    private Dialog editorDialog;
    private Dialog photoDialog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new DemoStore(this);
        page(R.layout.session);
        findViewById(R.id.history).setOnClickListener(v -> finish());
        findViewById(R.id.other).setOnClickListener(v -> {
            show(session == DemoSession.PORTRAIT ? DemoSession.LANDSCAPE : DemoSession.PORTRAIT);
            ((ScrollView)findViewById(R.id.scroll)).scrollTo(0, 0);
        });
        findViewById(R.id.edit).setOnClickListener(v -> editTitle(store.title(session)));
        findViewById(R.id.rename).setOnClickListener(v -> editTitle(store.title(session)));
        findViewById(R.id.photo_frame).setOnClickListener(v -> viewPhoto());
        show(DemoSession.forKey(state == null ? getIntent().getStringExtra(KEY) : state.getString(KEY)));
        if (state != null && state.containsKey("draft")) editTitle(state.getString("draft"));
        if (state != null && state.getBoolean("zoom")) viewPhoto();
    }

    private void show(DemoSession item) {
        session = item;
        boolean portrait = session == DemoSession.PORTRAIT;
        Button other = findViewById(R.id.other);
        other.setText(portrait ? R.string.next : R.string.previous);
        other.setCompoundDrawablesRelativeWithIntrinsicBounds(
                portrait ? 0 : R.drawable.ic_left, 0, portrait ? R.drawable.ic_right : 0, 0);
        text(R.id.title, store.title(session));
        text(R.id.date, description(session, true));
        ((ImageView)findViewById(R.id.photo)).setImageResource(session.photo);
        View frame = findViewById(R.id.photo_frame);
        frame.setContentDescription(getString(R.string.photo_action, getString(session.orientation)));
        frame.getLayoutParams().height = dp(portrait ? 300 : 218);
        frame.requestLayout();
        text(R.id.score, session.total());
        text(R.id.average, session.average());
        renderPoints();
    }

    private void renderPoints() {
        GridLayout grid = findViewById(R.id.points);
        grid.removeAllViews();
        int[] points = session.points();
        float scale = getResources().getConfiguration().fontScale;
        int available = getResources().getConfiguration().screenWidthDp - 36;
        int columns = available >= points.length * (23 * scale + 5) ? points.length : 5;
        grid.setColumnCount(columns);
        StringJoiner summary = new StringJoiner(", ");
        for (int i = 0; i < points.length; i++) {
            String value = Integer.toString(points[i]);
            summary.add(value);
            TextView chip = new TextView(this);
            chip.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            chip.setGravity(Gravity.CENTER);
            chip.setText(value);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setTextSize(13);
            chip.setTextColor(getColor(R.color.green));
            chip.setBackgroundResource(R.drawable.chip);
            chip.setMinHeight(dp(32));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(i / columns),
                    GridLayout.spec(i % columns, GridLayout.FILL, 1f));
            lp.width = 0;
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            grid.addView(chip, lp);
        }
        grid.setContentDescription(getString(R.string.point_list, summary.toString()));
    }

    private void editTitle(String draft) {
        Dialog dialog = new Dialog(this);
        editorDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.edit_title);
        dialog.setTitle(R.string.edit_title);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        EditText editor = dialog.findViewById(R.id.editor);
        TextView hint = dialog.findViewById(R.id.hint);
        Button save = dialog.findViewById(R.id.save);
        editor.setText(draft);
        editor.requestFocus();
        editor.selectAll();
        dialog.findViewById(R.id.cancel).setOnClickListener(v -> dialog.dismiss());
        save.setOnClickListener(v -> {
            String title = editor.getText().toString().trim();
            if (title.isEmpty()) {
                hint.setText(R.string.blank_error);
                editor.requestFocus();
                return;
            }
            save.setEnabled(false);
            editor.setEnabled(false);
            dialog.findViewById(R.id.cancel).setEnabled(false);
            dialog.setCancelable(false);
            store.rename(session, title, ok -> {
                if (isFinishing() || isDestroyed()) return;
                if (ok) {
                    text(R.id.title, title);
                    dialog.dismiss();
                    Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show();
                } else {
                    save.setEnabled(true);
                    editor.setEnabled(true);
                    dialog.findViewById(R.id.cancel).setEnabled(true);
                    dialog.setCancelable(true);
                    hint.setText(R.string.save_error);
                }
            });
        });
        editor.setOnEditorActionListener((field, actionId, event) ->
                actionId == EditorInfo.IME_ACTION_DONE && save.performClick());
        dialog.show();
        int width = Math.min(dp(430), getWindow().getDecorView().getWidth() - dp(36));
        if (width > 0) window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        editor.post(() -> {
            if (dialog.isShowing()) {
                getSystemService(InputMethodManager.class).showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void viewPhoto() {
        Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        photoDialog = dialog;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setImageResource(session.photo);
        photo.setContentDescription(store.title(session));
        root.addView(photo, new FrameLayout.LayoutParams(-1, -1));
        ImageButton close = new ImageButton(this);
        close.setImageResource(R.drawable.ic_close);
        close.setBackgroundResource(R.drawable.expand_bg);
        close.setContentDescription(getString(R.string.close_photo));
        close.setOnClickListener(v -> dialog.dismiss());
        FrameLayout.LayoutParams pos = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.END);
        pos.setMargins(dp(12), dp(12), dp(12), dp(12));
        root.addView(close, pos);
        root.setFitsSystemWindows(true);
        dialog.setContentView(root);
        dialog.show();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(KEY, session.key);
        if (editorDialog != null && editorDialog.isShowing()) {
            EditText input = editorDialog.findViewById(R.id.editor);
            state.putString("draft", input.getText().toString());
        }
        state.putBoolean("zoom", photoDialog != null && photoDialog.isShowing());
    }

    @Override protected void onDestroy() {
        if (editorDialog != null) editorDialog.dismiss();
        if (photoDialog != null) photoDialog.dismiss();
        super.onDestroy();
    }
}
