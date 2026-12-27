package ru.x09.weldingcalc;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import java.util.List;

public final class SavedModesActivity extends ScreenActivity {
    private String selectedId;
    private ModeStore store;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new ModeStore(this);
        if (state != null) selectedId = state.getString("selected");
    }
    @Override protected void onResume() { super.onResume(); render(); }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("selected", selectedId);
    }
    @Override protected void goBack() {
        if (selectedId != null) { selectedId = null; render(); } else finish();
    }

    private void render() {
        try {
            if (selectedId != null) {
                SavedMode mode = store.get(selectedId);
                if (mode != null) { detail(mode); return; }
                selectedId = null;
            }
            screen(getString(R.string.my_modes));
            List<SavedMode> modes = store.all();
            if (modes.isEmpty()) {
                page.addView(text(getString(R.string.no_modes), 16, MUTED, false));
                return;
            }
            page.addView(text(getString(R.string.mode_count, modes.size()), 14, MUTED, false));
            for (SavedMode mode : modes) {
                gap(16);
                LinearLayout card = column();
                card.setPadding(dp(18), dp(18), dp(18), dp(18));
                card.setBackground(shape(PANEL, BORDER));
                card.addView(text(mode.name, 22, INK, true));
                card.addView(text(summary(mode), 14, MUTED, false));
                card.addView(text(settings(mode), 18, ACCENT, true));
                if (!mode.note.isEmpty()) {
                    android.widget.TextView note = text(mode.note, 14, MUTED, false);
                    note.setMaxLines(3);
                    note.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    card.addView(note);
                }
                android.widget.Button open = button(getString(R.string.open_mode), false,
                        () -> { selectedId = mode.id; render(); });
                open.setContentDescription(getString(R.string.open_mode) + ": " + mode.name);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                params.topMargin = dp(12);
                card.addView(open, params);
                page.addView(card);
            }
        } catch (IllegalStateException e) {
            screen(getString(R.string.my_modes));
            page.addView(text(e.getMessage(), 15, ACCENT, false));
        }
    }

    private void detail(SavedMode mode) {
        screen(mode.name);
        page.addView(text(summary(mode), 15, MUTED, false));
        gap(20);
        page.addView(text(getString(R.string.user_settings), 12, ACCENT, true));
        gap(16);
        page.addView(text(getString(R.string.current), 14, MUTED, false));
        page.addView(text(getString(R.string.amps, mode.current), 44, INK, true));
        if (mode.process == WeldingCalculator.Process.MAG) {
            gap(12);
            page.addView(text(getString(R.string.voltage), 14, MUTED, false));
            page.addView(text(getString(R.string.volts, decimal(mode.voltage)), 34, INK, true));
            if (mode.feed != null) {
                gap(12);
                page.addView(text(getString(R.string.feed) + ": " + decimal(mode.feed) + " м/мин", 17, ACCENT, true));
            }
        }
        if (!mode.note.isEmpty()) {
            gap(24);
            page.addView(text(getString(R.string.mode_note), 17, INK, true));
            gap(8);
            page.addView(text(mode.note, 15, MUTED, false));
        }
        gap(20);
        page.addView(text(getString(R.string.saved_mode_note), 13, MUTED, false));
        gap(20);
        page.addView(button(getString(R.string.edit_mode), true, () -> startActivity(
                new Intent(this, ModeEditorActivity.class).putExtra(ModeEditorActivity.EXTRA_MODE, mode.encode()))));
        gap(12);
        page.addView(button(getString(R.string.share), false, () -> share(mode)));
        gap(12);
        page.addView(button(getString(R.string.delete_mode), false, () -> new AlertDialog.Builder(this)
                .setMessage(getString(R.string.confirm_delete_mode, mode.name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete_mode, (d, w) -> {
                    try { store.delete(mode.id); selectedId = null; render(); }
                    catch (IllegalStateException e) { error(e.getMessage()); }
                }).show()));
    }

    private String summary(SavedMode mode) {
        return processName(mode.process) + " · Ø " + decimal(mode.diameter) + " мм · сталь " + decimal(mode.thickness) + " мм";
    }
    private String settings(SavedMode mode) {
        String value = getString(R.string.amps, mode.current);
        if (mode.process == WeldingCalculator.Process.MAG) value += " · " + getString(R.string.volts, decimal(mode.voltage));
        if (mode.feed != null) value += " · " + decimal(mode.feed) + " м/мин";
        return value;
    }
    private void share(SavedMode mode) {
        String value = mode.name + "\n" + getString(R.string.user_settings) + "\n"
                + getString(R.string.share_header, processName(mode.process), decimal(mode.diameter), decimal(mode.thickness))
                + getString(mode.process == WeldingCalculator.Process.MMA ? R.string.mma_scope : R.string.mag_scope)
                + "\n" + getString(R.string.current) + ": " + getString(R.string.amps, mode.current);
        if (mode.process == WeldingCalculator.Process.MAG) value += "\n" + getString(R.string.voltage) + ": " + getString(R.string.volts, decimal(mode.voltage));
        if (mode.feed != null) value += "\n" + getString(R.string.feed) + ": " + decimal(mode.feed) + " м/мин";
        if (!mode.note.isEmpty()) value += "\n\n" + getString(R.string.mode_note) + ":\n" + mode.note;
        value += "\n\n" + getString(R.string.saved_mode_note) + "\n\n" + getString(R.string.share_footer, ProjectInfo.PROJECT);
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, value), getString(R.string.share_chooser)));
    }
}
