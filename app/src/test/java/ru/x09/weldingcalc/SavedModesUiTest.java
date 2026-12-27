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
import android.app.AlertDialog;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "ru-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SavedModesUiTest {
    @Before public void clear() {
        Context app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("saved_modes", 0).edit().clear().commit();
        app.getSharedPreferences("settings", 0).edit().clear().commit();
    }

    @Test public void mainLaunchesEditorWithCurrentResultAndOptionalFeed() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            ((View)find(root(activity), "Полуавтомат").getParent()).performClick();
            click(activity, "Рассчитать режим →");
            click(activity, "Сохранить режим");
            Intent intent = shadowOf(activity).getNextStartedActivity();
            assertEquals(ModeEditorActivity.class.getName(), intent.getComponent().getClassName());
            SavedMode mode = SavedMode.decode(intent.getStringExtra(ModeEditorActivity.EXTRA_MODE));
            assertEquals(110, mode.current);
            assertEquals(21, mode.voltage, .0001);
            assertNull(mode.feed);
            click(activity, "Показать подачу проволоки");
            click(activity, "Сохранить режим");
            SavedMode withFeed = SavedMode.decode(shadowOf(activity).getNextStartedActivity().getStringExtra(ModeEditorActivity.EXTRA_MODE));
            assertEquals(8, withFeed.feed, .0001);
        }
    }

    @Test public void editedDraftSurvivesRotationSavesAndCanBeSharedEditedDeleted() throws Exception {
        SavedMode seed = new SavedMode(null, "Полуавтомат · 3 мм", "", WeldingCalculator.Process.MAG, .8, 3, 110, 21, null);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), ModeEditorActivity.class)
                .putExtra(ModeEditorActivity.EXTRA_MODE, seed.encode());
        try (ActivityController<ModeEditorActivity> editor = Robolectric.buildActivity(ModeEditorActivity.class, intent).setup()) {
            set(editor.get(), R.id.mode_name, "Профиль · мой аппарат");
            set(editor.get(), R.id.mode_current, "117");
            set(editor.get(), R.id.mode_voltage, "20,4");
            set(editor.get(), R.id.mode_note, "Профиль 3 мм\nПосле пробного шва");
            editor.recreate();
            assertEquals("117", input(editor.get(), R.id.mode_current).getText().toString());
            assertTrue(input(editor.get(), R.id.mode_note).getText().toString().contains("После пробного"));
            screenshot(editor.get(), "06-mode-editor");
            click(editor.get(), "Сохранить");
            assertTrue(editor.get().isFinishing());
        }
        ModeStore store = new ModeStore(RuntimeEnvironment.getApplication());
        assertEquals(1, store.all().size());
        assertEquals(117, store.get(seed.id).current);
        try (ActivityController<SavedModesActivity> library = Robolectric.buildActivity(SavedModesActivity.class).setup()) {
            SavedModesActivity activity = library.get();
            screenshot(activity, "07-my-modes");
            click(activity, "Открыть режим");
            assertNotNull(find(root(activity), "117 А"));
            assertNotNull(find(root(activity), "20,4 В"));
            screenshot(activity, "08-mode-detail");
            click(activity, "Поделиться расчётом");
            Intent send = shadowOf(activity).getNextStartedActivity().getParcelableExtra(Intent.EXTRA_INTENT);
            String shared = send.getStringExtra(Intent.EXTRA_TEXT);
            assertTrue(shared.contains("МОИ НАСТРОЙКИ"));
            assertTrue(shared.contains("117 А"));
            assertFalse(shared.contains("м/мин"));
            assertTrue(shared.contains("После пробного шва"));
            assertTrue(shared.endsWith("Расчёт сделан в welding-calc.\nhttps://github.com/x09/welding-calc"));
            click(activity, "Изменить режим");
            Intent editIntent = shadowOf(activity).getNextStartedActivity();
            library.pause().stop();
            try (ActivityController<ModeEditorActivity> edit = Robolectric.buildActivity(ModeEditorActivity.class, editIntent).setup()) {
                set(edit.get(), R.id.mode_current, "122");
                ((Switch)edit.get().findViewById(R.id.mode_feed_switch)).setChecked(true);
                set(edit.get(), R.id.mode_feed, "7,2");
                click(edit.get(), "Сохранить");
            }
            library.start().resume();
            assertEquals(1, store.all().size());
            assertNotNull(find(root(activity), "122 А"));
            assertNotNull(find(root(activity), "Подача проволоки: 7,2 м/мин"));
            click(activity, "Удалить режим");
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(1, store.all().size());
            click(activity, "Удалить режим");
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue(store.all().isEmpty());
            assertNotNull(find(root(activity), activity.getString(R.string.no_modes)));
        }
    }

    @Test public void invalidInputDoesNotCloseEditorOrSaveAndBackAsksToDiscard() {
        SavedMode seed = new SavedMode(null, "Электрод", "", WeldingCalculator.Process.MMA, 3, 3, 95, 0, null);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), ModeEditorActivity.class).putExtra(ModeEditorActivity.EXTRA_MODE, seed.encode());
        try (ActivityController<ModeEditorActivity> editor = Robolectric.buildActivity(ModeEditorActivity.class, intent).setup()) {
            ModeEditorActivity activity = editor.get();
            assertNull(activity.findViewById(R.id.mode_voltage));
            set(activity, R.id.mode_name, " ");
            click(activity, "Сохранить");
            assertFalse(activity.isFinishing());
            assertTrue(new ModeStore(activity).all().isEmpty());
            assertNotNull(find(root(activity), "Название должно содержать от 1 до 80 символов."));
            set(activity, R.id.mode_name, "Электрод");
            set(activity, R.id.mode_current, "95,5");
            click(activity, "Сохранить");
            assertTrue(new ModeStore(activity).all().isEmpty());
            activity.onBackPressed();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertFalse(activity.isFinishing());
            activity.onBackPressed();
            ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertTrue(activity.isFinishing());
        }
    }

    @Test public void aboutShowsInstalledVersionMethodAndVerifiedLinks() throws Exception {
        try (ActivityController<AboutActivity> controller = Robolectric.buildActivity(AboutActivity.class).setup()) {
            AboutActivity activity = controller.get();
            String version = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
            assertNotNull(find(root(activity), "Версия " + version));
            assertNotNull(find(root(activity), activity.getString(R.string.method_text)));
            screenshot(activity, "09-about");
            click(activity, "Сообщить об ошибке на GitHub ↗");
            assertEquals(ProjectInfo.PROJECT + "/issues/new", shadowOf(activity).getNextStartedActivity().getDataString());
            click(activity, "Таблицы полуавтомата · Kemppi ↗");
            assertEquals(ProjectInfo.MAG_SOURCE, shadowOf(activity).getNextStartedActivity().getDataString());
            click(activity, "Паспорт электродов · ESAB ↗");
            assertEquals(ProjectInfo.MMA_SOURCE, shadowOf(activity).getNextStartedActivity().getDataString());
        }
    }

    private View root(android.app.Activity activity) { return activity.findViewById(android.R.id.content); }
    private EditText input(android.app.Activity activity, int id) { return activity.findViewById(id); }
    private void set(android.app.Activity activity, int id, String value) { input(activity, id).setText(value); }
    private void click(android.app.Activity activity, String label) {
        TextView view = find(root(activity), label);
        assertNotNull("Missing: " + label, view);
        view.performClick();
    }
    private TextView find(View view, String value) {
        if (view instanceof TextView && ((TextView)view).getText().toString().equals(value)) return (TextView)view;
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup)view).getChildCount(); i++) {
            TextView result = find(((ViewGroup)view).getChildAt(i), value);
            if (result != null) return result;
        }
        return null;
    }
    private void screenshot(android.app.Activity activity, String name) throws Exception {
        android.widget.ScrollView scroll = (android.widget.ScrollView)((ViewGroup)root(activity)).getChildAt(0);
        View content = scroll.getChildAt(0);
        content.measure(View.MeasureSpec.makeMeasureSpec(822, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        content.layout(0, 0, 822, content.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(822, content.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(android.graphics.Color.rgb(17,23,25));
        content.draw(canvas);
        File folder = new File("build/screenshots");
        folder.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(folder, name + ".png"))) { bitmap.compress(Bitmap.CompressFormat.PNG, 100, out); }
        bitmap.recycle();
    }
}
