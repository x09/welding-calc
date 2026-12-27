package ru.x09.weldingcalc;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

/** Shared native styling for the library, editor and About screens. */
public abstract class ScreenActivity extends Activity {
    protected static final int BG = Color.rgb(17,23,25), PANEL = Color.rgb(27,35,38),
            BORDER = Color.rgb(53,65,69), INK = Color.rgb(242,243,234),
            MUTED = Color.rgb(169,182,185), ACCENT = Color.rgb(249,171,85);
    protected LinearLayout page;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
    }
    @Override public void onBackPressed() { goBack(); }
    protected void goBack() { finish(); }

    protected void screen(String title) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        LinearLayout frame = new LinearLayout(this);
        frame.setGravity(Gravity.CENTER_HORIZONTAL);
        page = column();
        page.setPadding(dp(24), dp(24), dp(24), dp(32));
        frame.addView(page, new LinearLayout.LayoutParams(Math.min(getResources().getDisplayMetrics().widthPixels, dp(600)), -2));
        scroll.addView(frame);
        setContentView(scroll);
        page.addView(button(getString(R.string.back), false, this::goBack));
        gap(24);
        page.addView(text(title, 30, INK, true));
        gap(16);
    }
    protected LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }
    protected TextView text(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setLineSpacing(dp(3), 1);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }
    protected Button button(String title, boolean primary, Runnable action) {
        Button v = new Button(this);
        v.setText(title);
        v.setTextSize(14);
        v.setAllCaps(false);
        v.setTextColor(primary ? BG : INK);
        v.setMinHeight(dp(52));
        v.setMinimumHeight(dp(52));
        v.setPadding(dp(14), dp(8), dp(14), dp(8));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888),
                shape(primary ? ACCENT : PANEL, primary ? ACCENT : BORDER), null));
        v.setOnClickListener(view -> action.run());
        return v;
    }
    protected GradientDrawable shape(int color, int border) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(color);
        result.setCornerRadius(dp(12));
        result.setStroke(dp(1), border);
        return result;
    }
    protected void gap(int height) { page.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    protected int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    protected String decimal(double value) {
        return new java.text.DecimalFormat("0.0######",
                java.text.DecimalFormatSymbols.getInstance(new Locale("ru", "RU"))).format(value);
    }
    protected String processName(WeldingCalculator.Process process) {
        return getString(process == WeldingCalculator.Process.MMA ? R.string.mma_title : R.string.mag_title);
    }
    protected void error(String message) {
        new AlertDialog.Builder(this).setMessage(message).setPositiveButton(R.string.close, null).show();
    }
    protected void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException ignored) { error(url); }
    }
}
