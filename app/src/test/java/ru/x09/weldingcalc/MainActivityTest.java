package ru.x09.weldingcalc;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "ru-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MainActivityTest {
    private ActivityController<MainActivity> controller;
    private MainActivity activity;

    @Before public void start() {
        RuntimeEnvironment.getApplication().getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit();
        controller = Robolectric.buildActivity(MainActivity.class).setup().visible();
        activity = controller.get();
    }

    @After public void stop() { controller.pause().stop().destroy(); }

    @Test public void magShowsOnlyCurrentAndVoltageByDefaultAndSharesSame() throws Exception {
        screenshot("01-home");
        clickCard("Полуавтомат");
        assertFalse(find(Switch.class).isChecked());
        click("Рассчитать режим →");
        assertNotNull(findText("110 А"));
        assertNotNull(findText("21,0 В"));
        assertFalse(allText(root()).contains("м/мин"));
        screenshot("02-mag");
        click("Поделиться расчётом");
        Intent chooser = shadowOf(activity).getNextStartedActivity();
        Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT);
        String shared = send.getStringExtra(Intent.EXTRA_TEXT);
        assertTrue(shared.contains("110 А"));
        assertTrue(shared.contains("CO₂"));
        assertFalse(shared.contains("м/мин"));
    }

    @Test public void enablingWireFeedBeforeFirstCalculationShowsResultImmediately() throws Exception {
        clickCard("Полуавтомат");
        assertNull(findText("110 А"));
        find(Switch.class).performClick();
        assertNotNull(findText("110 А"));
        assertTrue(allText(root()).contains("≈ 8,0 м/мин"));
        screenshot("04-mag-wire-feed");
    }

    @Test public void enablingWireFeedAfterEditingRecalculatesAndInvalidInputShowsError() {
        clickCard("Полуавтомат");
        click("Рассчитать режим →");
        find(EditText.class).setText("2,5");
        find(Switch.class).performClick();
        assertNotNull(findText("95 А"));
        assertTrue(allText(root()).contains("≈ 6,5 м/мин"));
        assertFalse(allText(root()).contains("≈ 8,0 м/мин"));
        find(Switch.class).performClick();
        find(EditText.class).setText("");
        find(Switch.class).performClick();
        assertNotNull(find(EditText.class).getError());
        assertFalse(allText(root()).contains("м/мин"));
    }

    @Test public void optionalWireFeedPersistsAndIsIncludedOnlyWhenEnabled() {
        clickCard("Полуавтомат");
        click("Рассчитать режим →");
        find(Switch.class).setChecked(true);
        assertTrue(allText(root()).contains("м/мин"));
        click("Поделиться расчётом");
        Intent send = shadowOf(activity).getNextStartedActivity().getParcelableExtra(Intent.EXTRA_INTENT);
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT).contains("м/мин"));
        click("‹ Назад");
        clickCard("Полуавтомат");
        assertTrue(find(Switch.class).isChecked());
        assertTrue(allText(root()).contains("≈ 8,0 м/мин"));
        controller.recreate();
        activity = controller.get();
        assertTrue(find(Switch.class).isChecked());
        assertTrue(allText(root()).contains("≈ 8,0 м/мин"));
        find(Switch.class).setChecked(false);
        click("Рассчитать режим →");
        assertFalse(allText(root()).contains("м/мин"));
    }

    @Test public void changingInputRemovesOldResultAndInvalidInputCannotShare() {
        clickCard("Полуавтомат");
        click("Рассчитать режим →");
        assertNotNull(findText("110 А"));
        find(EditText.class).setText("0");
        assertNull(findText("110 А"));
        click("Рассчитать режим →");
        assertNotNull(find(EditText.class).getError());
        assertNull(findText("Поделиться расчётом"));
        find(EditText.class).setText("2,5");
        click("Рассчитать режим →");
        assertNotNull(findText("95 А"));
    }

    @Test public void mmaRestoresAfterRecreationAndKeepsSeparateInputs() throws Exception {
        clickCard("Ручная дуговая");
        find(EditText.class).setText("4");
        click("Рассчитать режим →");
        assertNotNull(findText("90 А"));
        screenshot("03-mma");
        controller.recreate();
        activity = controller.get();
        assertEquals("4", find(EditText.class).getText().toString());
        assertNotNull(findText("90 А"));
        click("‹ Назад");
        clickCard("Полуавтомат");
        assertEquals("3", find(EditText.class).getText().toString());
        click("‹ Назад");
        clickCard("Ручная дуговая");
        assertEquals("4", find(EditText.class).getText().toString());
    }

    @Test public void threeMillimeterElectrodeCanBeSelectedSharedAndRestored() throws Exception {
        clickCard("Ручная дуговая");
        click("3,0");
        assertTrue(findText("3,0").isSelected());
        assertFalse(findText("3,2").isSelected());
        click("Рассчитать режим →");
        assertNotNull(findText("95 А"));
        screenshot("05-mma-3mm");
        click("Поделиться расчётом");
        Intent send = shadowOf(activity).getNextStartedActivity().getParcelableExtra(Intent.EXTRA_INTENT);
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT).contains("Диаметр: 3,0 мм"));
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT).contains("95 А"));
        controller.recreate();
        activity = controller.get();
        assertTrue(findText("3,0").isSelected());
        assertNotNull(findText("95 А"));
        click("‹ Назад");
        clickCard("Ручная дуговая");
        assertTrue(findText("3,0").isSelected());
        click("3,2");
        click("Рассчитать режим →");
        assertNotNull(findText("100 А"));
    }

    private View root() { return activity.findViewById(android.R.id.content); }
    private void click(String text) {
        TextView view = findText(text);
        assertNotNull("Missing control: " + text, view);
        view.performClick();
    }
    private void clickCard(String title) {
        View view = findText(title);
        assertNotNull(view);
        ((View) view.getParent()).performClick();
    }
    private TextView findText(String text) { return findText(root(), text); }
    private TextView findText(View view, String text) {
        if (view instanceof TextView && ((TextView) view).getText().toString().equals(text)) return (TextView)view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView match = findText(group.getChildAt(i), text);
                if (match != null) return match;
            }
        }
        return null;
    }
    private <T extends View> T find(Class<T> type) { return find(root(), type); }
    private <T extends View> T find(View view, Class<T> type) {
        if (type.isInstance(view)) return type.cast(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) {
                T match = find(group.getChildAt(i), type);
                if (match != null) return match;
            }
        }
        return null;
    }
    private String allText(View view) {
        StringBuilder text = new StringBuilder();
        if (view instanceof TextView) text.append(((TextView)view).getText()).append('\n');
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) text.append(allText(group.getChildAt(i)));
        }
        return text.toString();
    }
    private void screenshot(String name) throws Exception {
        android.widget.ScrollView scroll = find(android.widget.ScrollView.class);
        View content = scroll.getChildAt(0);
        int width = 822;
        content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        content.layout(0, 0, width, content.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(width, content.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(android.graphics.Color.rgb(17,23,25));
        content.draw(canvas);
        File folder = new File("build/screenshots");
        folder.mkdirs();
        try (FileOutputStream output = new FileOutputStream(new File(folder, name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output);
        }
        bitmap.recycle();
    }
}
