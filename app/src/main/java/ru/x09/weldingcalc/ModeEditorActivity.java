package ru.x09.weldingcalc;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;

public final class ModeEditorActivity extends ScreenActivity {
    public static final String EXTRA_MODE = "mode";
    private SavedMode original;
    private EditText name, note, current, voltage, feed;
    private Switch feedSwitch;
    private TextView formError, feedLabel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try { original = SavedMode.decode(getIntent().getStringExtra(EXTRA_MODE)); }
        catch (RuntimeException e) { finish(); return; }
        screen(getString(R.string.save_mode));
        page.addView(text(processName(original.process) + " · Ø " + decimal(original.diameter)
                + " мм · сталь " + decimal(original.thickness) + " мм", 15, ACCENT, false));
        gap(12);
        page.addView(text(getString(R.string.mode_editor_hint), 14, MUTED, false));
        name = field(R.string.mode_name, R.id.mode_name, original.name, false, 80);
        current = field(R.string.actual_current, R.id.mode_current, Integer.toString(original.current), true, 8);
        if (original.process == WeldingCalculator.Process.MAG) {
            voltage = field(R.string.actual_voltage, R.id.mode_voltage, decimal(original.voltage), true, 8);
            gap(16);
            feedSwitch = new Switch(this);
            feedSwitch.setId(R.id.mode_feed_switch);
            feedSwitch.setSaveEnabled(false);
            feedSwitch.setText(R.string.save_feed);
            feedSwitch.setTextColor(INK);
            feedSwitch.setMinHeight(dp(48));
            feedSwitch.setChecked(original.feed != null);
            page.addView(feedSwitch);
            feedLabel = text(getString(R.string.actual_feed), 14, MUTED, false);
            page.addView(feedLabel);
            feed = input(R.id.mode_feed, original.feed == null ? "" : decimal(original.feed), true, 8);
            feedLabel.setLabelFor(feed.getId());
            page.addView(feed);
            feedSwitch.setOnCheckedChangeListener((v, checked) -> updateFeed());
            updateFeed();
        }
        note = field(R.string.mode_note, R.id.mode_note, original.note, false, 2000);
        note.setSingleLine(false);
        note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setMinLines(3);
        formError = text("", 14, ACCENT, false);
        formError.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        gap(12);
        page.addView(formError);
        gap(12);
        page.addView(button(getString(R.string.save), true, this::save));
        if (state != null) {
            name.setText(state.getString("name"));
            note.setText(state.getString("note"));
            current.setText(state.getString("current"));
            if (voltage != null) {
                voltage.setText(state.getString("voltage"));
                feed.setText(state.getString("feed"));
                feedSwitch.setChecked(state.getBoolean("feed_enabled"));
            }
        }
    }

    private EditText field(int label, int id, String value, boolean numeric, int max) {
        gap(20);
        TextView title = text(getString(label), 14, MUTED, false);
        title.setLabelFor(id);
        page.addView(title);
        gap(8);
        EditText input = input(id, value, numeric, max);
        page.addView(input);
        return input;
    }

    private EditText input(int id, String value, boolean numeric, int max) {
        EditText input = new EditText(this);
        input.setId(id);
        input.setSaveEnabled(false);
        input.setTextColor(INK);
        input.setTextSize(18);
        input.setSingleLine(true);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        input.setBackground(shape(PANEL, BORDER));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
        if (numeric) {
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789,."));
        }
        input.setText(value);
        return input;
    }

    private void updateFeed() {
        int visibility = feedSwitch.isChecked() ? View.VISIBLE : View.GONE;
        feed.setVisibility(visibility);
        feedLabel.setVisibility(visibility);
    }

    private double number(EditText field, int label) {
        try { return WeldingCalculator.parseThickness(field.getText().toString()); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException(getString(label) + ": введите положительное число."); }
    }

    private void save() {
        try {
            double amps = number(current, R.string.actual_current);
            if (amps != Math.rint(amps) || amps > 1000) throw new IllegalArgumentException("Укажите ток целым числом от 1 до 1000 А.");
            SavedMode value = new SavedMode(original.id, name.getText().toString(), note.getText().toString(),
                    original.process, original.diameter, original.thickness, (int)amps,
                    voltage == null ? 0 : number(voltage, R.string.actual_voltage),
                    feedSwitch != null && feedSwitch.isChecked() ? number(feed, R.string.actual_feed) : null);
            new ModeStore(this).save(value);
            android.widget.Toast.makeText(this, R.string.mode_saved, android.widget.Toast.LENGTH_SHORT).show();
            setResult(RESULT_OK);
            finish();
        } catch (IllegalArgumentException | IllegalStateException e) {
            formError.setText(e.getMessage());
            formError.requestRectangleOnScreen(new android.graphics.Rect(0, 0, formError.getWidth(), formError.getHeight()), false);
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (original == null) return;
        state.putString("name", name.getText().toString());
        state.putString("note", note.getText().toString());
        state.putString("current", current.getText().toString());
        if (voltage != null) {
            state.putString("voltage", voltage.getText().toString());
            state.putString("feed", feed.getText().toString());
            state.putBoolean("feed_enabled", feedSwitch.isChecked());
        }
    }

    @Override protected void goBack() {
        if (original == null) { finish(); return; }
        boolean changed = !name.getText().toString().equals(original.name)
                || !note.getText().toString().equals(original.note)
                || !current.getText().toString().equals(Integer.toString(original.current));
        if (voltage != null) changed |= !voltage.getText().toString().equals(decimal(original.voltage))
                || feedSwitch.isChecked() != (original.feed != null)
                || !feed.getText().toString().equals(original.feed == null ? "" : decimal(original.feed));
        if (!changed) { finish(); return; }
        new AlertDialog.Builder(this).setMessage(R.string.discard_changes)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard, (d, w) -> finish()).show();
    }
}
