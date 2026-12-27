package ru.x09.weldingcalc;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(17,23,25), PANEL = Color.rgb(27,35,38),
            BORDER = Color.rgb(53,65,69), INK = Color.rgb(242,243,234),
            MUTED = Color.rgb(169,182,185), ACCENT = Color.rgb(249,171,85);
    private static final String PROJECT = ProjectInfo.PROJECT;
    private final Locale russian = new Locale("ru", "RU");
    private SharedPreferences preferences;
    private WeldingCalculator.Process process;
    private double diameter;
    private EditText thickness;
    private LinearLayout page, resultArea, diameterRow;
    private ScrollView scroll;
    private boolean hasResult;
    private boolean showWireFeed;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences("settings", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::navigateBack);
        }
        if (state != null && state.containsKey("process")) {
            showCalculator(WeldingCalculator.Process.valueOf(state.getString("process")));
            if (state.getBoolean("result")) calculate(false);
        } else showHome();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        saveInputs();
        if (process != null) state.putString("process", process.name());
        state.putBoolean("result", hasResult);
        super.onSaveInstanceState(state);
    }

    @Override protected void onPause() { saveInputs(); super.onPause(); }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { navigateBack(); }

    private void navigateBack() {
        if (process != null) { saveInputs(); showHome(); } else finish();
    }

    private void scaffold() {
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout frame = new LinearLayout(this);
        frame.setGravity(Gravity.CENTER_HORIZONTAL);
        page = column();
        page.setPadding(dp(24), dp(24), dp(24), dp(32));
        int maxWidth = Math.min(getResources().getDisplayMetrics().widthPixels, dp(600));
        frame.addView(page, new LinearLayout.LayoutParams(maxWidth, -2));
        scroll.addView(frame, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);
    }

    private void showHome() {
        process = null;
        thickness = null;
        hasResult = false;
        scaffold();
        TextView brand = text(getString(R.string.brand), 12, ACCENT, true);
        brand.setLetterSpacing(0.14f);
        page.addView(brand);
        addGap(page, 28);
        page.addView(text(getString(R.string.home_title), 44, INK, true));
        addGap(page, 12);
        page.addView(text(getString(R.string.home_subtitle), 16, MUTED, false));
        View sketch = new ArcSketch();
        sketch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(sketch, new LinearLayout.LayoutParams(-1, dp(112)));
        modeCard("01 / MMA", R.string.mma_title, R.string.mma_desc, WeldingCalculator.Process.MMA);
        addGap(page, 14);
        modeCard("02 / MAG", R.string.mag_title, R.string.mag_desc, WeldingCalculator.Process.MAG);
        addGap(page, 18);
        page.addView(button(getString(R.string.my_modes), false,
                () -> startActivity(new Intent(this, SavedModesActivity.class))));
        addGap(page, 24);
        page.addView(text(getString(R.string.base_conditions), 14, MUTED, false));
        addGap(page, 18);
        page.addView(text(getString(R.string.offline), 12, ACCENT, false));
        addGap(page, 8);
        page.addView(button(getString(R.string.project), false, this::openProject));
        addGap(page, 10);
        page.addView(button(getString(R.string.about), false,
                () -> startActivity(new Intent(this, AboutActivity.class))));
    }

    private void modeCard(String code, int title, int description, WeldingCalculator.Process kind) {
        LinearLayout card = column();
        card.setPadding(dp(22), dp(20), dp(22), dp(20));
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33F9AB55), shape(PANEL, BORDER, 20), null));
        card.addView(text(code + "   ↗", 12, ACCENT, true));
        addGap(card, 10);
        card.addView(text(getString(title), 25, INK, true));
        addGap(card, 8);
        card.addView(text(getString(description), 14, MUTED, false));
        card.setFocusable(true);
        card.setContentDescription(getString(title) + ". " + getString(description));
        for (int i = 0; i < card.getChildCount(); i++) {
            card.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        card.setOnClickListener(v -> showCalculator(kind));
        page.addView(card, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showCalculator(WeldingCalculator.Process kind) {
        process = kind;
        hasResult = false;
        showWireFeed = preferences.getBoolean("show_wire_feed", false);
        diameter = Double.parseDouble(preferences.getString(key("diameter"), kind == WeldingCalculator.Process.MMA ? "2.5" : "0.8"));
        scaffold();
        page.addView(button(getString(R.string.back), false, () -> { saveInputs(); showHome(); }));
        addGap(page, 12);
        page.addView(text(kind == WeldingCalculator.Process.MMA ? "01 / MMA" : "02 / MAG · CO₂", 12, ACCENT, true));
        addGap(page, 10);
        page.addView(text(getString(kind == WeldingCalculator.Process.MMA ? R.string.mma_title : R.string.mag_title), 32, INK, true));
        addGap(page, 10);
        page.addView(text(getString(kind == WeldingCalculator.Process.MMA ? R.string.mma_scope : R.string.mag_scope), 14, MUTED, false));
        addGap(page, 28);
        page.addView(text(getString(R.string.parameters), 20, INK, true));
        addGap(page, 20);
        page.addView(text(getString(kind == WeldingCalculator.Process.MMA ? R.string.electrode_diameter : R.string.wire_diameter), 14, MUTED, false));
        addGap(page, 8);
        HorizontalScrollView chips = new HorizontalScrollView(this);
        chips.setHorizontalScrollBarEnabled(false);
        diameterRow = new LinearLayout(this);
        chips.addView(diameterRow);
        page.addView(chips);
        renderDiameters();
        addGap(page, 20);
        TextView label = text(getString(R.string.thickness), 14, MUTED, false);
        page.addView(label);
        addGap(page, 8);
        thickness = new EditText(this);
        thickness.setId(View.generateViewId());
        thickness.setSaveEnabled(false);
        label.setLabelFor(thickness.getId());
        thickness.setTextSize(24);
        thickness.setTextColor(INK);
        thickness.setHintTextColor(MUTED);
        thickness.setSingleLine(true);
        thickness.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        thickness.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789,."));
        thickness.setImeOptions(EditorInfo.IME_ACTION_DONE);
        thickness.setHint(R.string.thickness_hint);
        thickness.setPadding(dp(18), dp(14), dp(18), dp(14));
        thickness.setBackground(shape(PANEL, BORDER, 12));
        thickness.setText(preferences.getString(key("thickness"), "3"));
        page.addView(thickness, new LinearLayout.LayoutParams(-1, -2));
        addGap(page, 8);
        page.addView(text(getString(kind == WeldingCalculator.Process.MMA ? R.string.thickness_limits_mma : R.string.thickness_limits_mag), 12, MUTED, false));
        if (kind == WeldingCalculator.Process.MAG) {
            addGap(page, 18);
            Switch feedSwitch = new Switch(this);
            feedSwitch.setText(R.string.show_feed);
            feedSwitch.setTextColor(INK);
            feedSwitch.setTextSize(14);
            feedSwitch.setMinHeight(dp(48));
            feedSwitch.setSwitchPadding(dp(12));
            feedSwitch.setChecked(showWireFeed);
            feedSwitch.setOnCheckedChangeListener((button, checked) -> {
                showWireFeed = checked;
                preferences.edit().putBoolean("show_wire_feed", checked).apply();
                if (checked || hasResult) calculate(checked);
            });
            page.addView(feedSwitch, new LinearLayout.LayoutParams(-1, -2));
            page.addView(text(getString(R.string.show_feed_hint), 12, MUTED, false));
        }
        addGap(page, 20);
        page.addView(button(getString(R.string.calculate), true, () -> calculate(true)));
        addGap(page, 24);
        resultArea = column();
        resultArea.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        page.addView(resultArea);
        clearResult();
        thickness.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { clearResult(); thickness.setError(null); }
            public void afterTextChanged(Editable s) {}
        });
        thickness.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { calculate(true); return true; }
            return false;
        });
        addGap(page, 16);
        page.addView(button(getString(R.string.method), false, this::showMethod));
        if (kind == WeldingCalculator.Process.MAG && showWireFeed) calculate(false);
    }

    private void renderDiameters() {
        diameterRow.removeAllViews();
        double[] options = process == WeldingCalculator.Process.MMA ? new double[]{1.6,2,2.5,3.0,3.2,4,5} : new double[]{0.8,1};
        for (double option : options) {
            boolean selected = Math.abs(option - diameter) < 0.001;
            Button chip = button(decimal(option), selected, () -> {
                diameter = option;
                renderDiameters();
                clearResult();
                if (thickness != null) thickness.setError(null);
            });
            chip.setSelected(selected);
            chip.setContentDescription(decimal(option) + " мм");
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(68), -2);
            params.setMarginEnd(dp(8));
            diameterRow.addView(chip, params);
        }
    }

    private void calculate(boolean focusResult) {
        resultArea.removeAllViews();
        hasResult = false;
        try {
            double metal = WeldingCalculator.parseThickness(thickness.getText().toString());
            WeldingCalculator.Result result = WeldingCalculator.calculate(process, diameter, metal);
            thickness.setError(null);
            saveInputs();
            hasResult = true;
            LinearLayout card = column();
            card.setPadding(dp(22), dp(22), dp(22), dp(22));
            card.setBackground(shape(PANEL, BORDER, 20));
            card.addView(text(getString(R.string.result_label), 12, ACCENT, true));
            addGap(card, 18);
            card.addView(text(getString(R.string.current), 14, MUTED, false));
            card.addView(text(getString(R.string.amps, result.current), 48, INK, true));
            card.addView(text(getString(R.string.amp_range, result.currentMin, result.currentMax), 14, MUTED, false));
            if (process == WeldingCalculator.Process.MAG) {
                addGap(card, 20);
                card.addView(text(getString(R.string.voltage), 14, MUTED, false));
                card.addView(text(getString(R.string.volts, decimal(result.voltage)), 36, INK, true));
                card.addView(text(getString(R.string.volt_range, decimal(result.voltageMin), decimal(result.voltageMax)), 14, MUTED, false));
                if (showWireFeed) {
                    addGap(card, 16);
                    card.addView(text(getString(R.string.feed) + "  " + getString(R.string.feed_value, decimal(result.wireFeed)), 16, ACCENT, true));
                }
            }
            resultArea.addView(card);
            for (String note : result.notes) {
                addGap(resultArea, 14);
                resultArea.addView(text(note, 14, ACCENT, false));
            }
            addGap(resultArea, 18);
            resultArea.addView(text(getString(process == WeldingCalculator.Process.MMA ? R.string.mma_note : R.string.mag_note), 14, MUTED, false));
            addGap(resultArea, 12);
            resultArea.addView(text(getString(R.string.estimate), 13, MUTED, false));
            addGap(resultArea, 10);
            resultArea.addView(text(getString(process == WeldingCalculator.Process.MMA ? R.string.mma_basis : R.string.mag_basis), 12, MUTED, false));
            addGap(resultArea, 16);
            resultArea.addView(button(getString(R.string.save_mode), true, () -> {
                SavedMode mode = new SavedMode(null,
                        getString(process == WeldingCalculator.Process.MMA ? R.string.mma_title : R.string.mag_title)
                                + " · " + decimal(metal) + " мм", "", process, diameter, metal,
                        result.current, result.voltage,
                        process == WeldingCalculator.Process.MAG && showWireFeed ? result.wireFeed : null);
                startActivity(new Intent(this, ModeEditorActivity.class)
                        .putExtra(ModeEditorActivity.EXTRA_MODE, mode.encode()));
            }));
            addGap(resultArea, 12);
            resultArea.addView(button(getString(R.string.my_modes), false,
                    () -> startActivity(new Intent(this, SavedModesActivity.class))));
            addGap(resultArea, 12);
            resultArea.addView(button(getString(R.string.share), false, () -> share(result, metal)));
            if (focusResult) {
                ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(thickness.getWindowToken(), 0);
                thickness.clearFocus();
                scroll.post(() -> scroll.smoothScrollTo(0, resultArea.getTop() - dp(16)));
            }
        } catch (IllegalArgumentException error) {
            thickness.setError(error.getMessage());
            resultArea.addView(text(error.getMessage(), 15, ACCENT, false));
        }
    }

    private void clearResult() {
        hasResult = false;
        if (resultArea == null) return;
        resultArea.removeAllViews();
        resultArea.addView(text(getString(R.string.empty_result), 14, MUTED, false));
    }

    private void share(WeldingCalculator.Result result, double metal) {
        String name = getString(process == WeldingCalculator.Process.MMA ? R.string.mma_title : R.string.mag_title);
        StringBuilder value = new StringBuilder(getString(R.string.share_header, name, decimal(diameter), decimal(metal)));
        value.append(getString(process == WeldingCalculator.Process.MMA ? R.string.mma_scope : R.string.mag_scope)).append('\n');
        value.append(getString(R.string.amps, result.current)).append(" · ")
                .append(getString(R.string.amp_range, result.currentMin, result.currentMax));
        if (process == WeldingCalculator.Process.MAG) {
            value.append('\n').append(getString(R.string.volts, decimal(result.voltage)))
                    .append(" · ").append(getString(R.string.volt_range, decimal(result.voltageMin), decimal(result.voltageMax)));
            if (showWireFeed) value.append('\n').append(getString(R.string.feed)).append(": ")
                    .append(getString(R.string.feed_value, decimal(result.wireFeed)));
        }
        for (String note : result.notes) value.append("\n\n").append(note);
        value.append("\n\n").append(getString(R.string.estimate));
        value.append("\n").append(getString(process == WeldingCalculator.Process.MMA ? R.string.mma_basis : R.string.mag_basis));
        value.append("\n\n").append(getString(R.string.share_footer, PROJECT));
        Intent intent = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, value.toString());
        startActivity(Intent.createChooser(intent, getString(R.string.share_chooser)));
    }

    private void showMethod() {
        startActivity(new Intent(this, AboutActivity.class));
    }

    private void openProject() {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT));
        try { startActivity(intent); }
        catch (android.content.ActivityNotFoundException ignored) {
            new AlertDialog.Builder(this).setMessage(PROJECT).setPositiveButton(R.string.close, null).show();
        }
    }

    private String key(String field) { return process.name() + "_" + field; }
    private void saveInputs() {
        if (process == null || thickness == null) return;
        preferences.edit().putString(key("diameter"), Double.toString(diameter))
                .putString(key("thickness"), thickness.getText().toString()).apply();
    }
    private String decimal(double value) { return String.format(russian, "%.1f", value); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setFontFeatureSettings("kern");
        view.setLineSpacing(dp(3), 1);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }
    private Button button(String title, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(primary ? BG : INK);
        button.setMinHeight(dp(52));
        button.setMinimumHeight(dp(52));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888),
                shape(primary ? ACCENT : PANEL, primary ? ACCENT : BORDER, 12), null));
        button.setOnClickListener(v -> action.run());
        return button;
    }
    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }
    private void addGap(LinearLayout parent, int height) {
        parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private final class ArcSketch extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ArcSketch() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float x = getWidth() * 0.63f, y = getHeight() * 0.67f;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dp(2));
            paint.setColor(BORDER);
            canvas.drawLine(dp(6), y + dp(10), getWidth() - dp(6), y + dp(10), paint);
            canvas.drawLine(dp(6), y + dp(18), getWidth() - dp(6), y + dp(18), paint);
            paint.setColor(MUTED);
            paint.setStrokeWidth(dp(7));
            canvas.drawLine(x + dp(18), y - dp(28), x + dp(57), y - dp(65), paint);
            paint.setColor(ACCENT);
            paint.setStrokeWidth(dp(3));
            canvas.drawLine(x + dp(4), y - dp(9), x + dp(22), y - dp(31), paint);
            canvas.drawCircle(x, y, dp(4), paint);
            for (int i = 0; i < 7; i++) {
                double angle = Math.PI + i * Math.PI / 6;
                float inner = dp(13), outer = dp(i % 2 == 0 ? 29 : 22);
                canvas.drawLine(x + (float)Math.cos(angle) * inner, y + (float)Math.sin(angle) * inner,
                        x + (float)Math.cos(angle) * outer, y + (float)Math.sin(angle) * outer, paint);
            }
        }
    }
}
