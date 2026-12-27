package ru.x09.weldingcalc;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.content.Intent;
import org.robolectric.RuntimeEnvironment;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Run the real Activity and both calculation paths on Android 6, 8 and 9. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {23, 26, 28}, qualifiers = "ru-w320dp-h640dp")
public class OlderAndroidTest {
    @Test public void bothProcessesWorkOnOlderAndroid() {
        try (ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            ((View)find(root, "Ручная дуговая").getParent()).performClick();
            find(root, "Рассчитать режим →").performClick();
            assertNotNull(find(root, "80 А"));
            find(root, "3,0").performClick();
            find(root, "Рассчитать режим →").performClick();
            assertNotNull(find(root, "95 А"));
            activity.onBackPressed();
            ((View)find(root, "Полуавтомат").getParent()).performClick();
            find(root, "Рассчитать режим →").performClick();
            assertNotNull(find(root, "110 А"));
            assertNotNull(find(root, "21,0 В"));
            assertNull(find(root, "Подача проволоки  ≈ 8,0 м/мин"));
            activity.onBackPressed();
            ((View)find(root, "Полуавтомат").getParent()).performClick();
            find(root, "Показать подачу проволоки").performClick();
            assertNotNull(find(root, "Подача проволоки  ≈ 8,0 м/мин"));
            find(root, "Показать подачу проволоки").performClick();
            assertNull(find(root, "Подача проволоки  ≈ 8,0 м/мин"));
            activity.onBackPressed();
            assertNotNull(find(root, "Настройте\nсварку"));
        }
    }

    @Test public void newScreensAndSavingWorkOnOlderAndroid() {
        RuntimeEnvironment.getApplication().getSharedPreferences("saved_modes", 0).edit().clear().commit();
        SavedMode mode = new SavedMode(null, "Старый телефон", "", WeldingCalculator.Process.MMA, 3, 3, 95, 0, null);
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), ModeEditorActivity.class)
                .putExtra(ModeEditorActivity.EXTRA_MODE, mode.encode());
        try (ActivityController<ModeEditorActivity> editor = Robolectric.buildActivity(ModeEditorActivity.class, intent).setup()) {
            ((EditText)editor.get().findViewById(R.id.mode_current)).setText("99");
            find(editor.get().findViewById(android.R.id.content), "Сохранить").performClick();
            assertEquals(99, new ModeStore(editor.get()).get(mode.id).current);
        }
        try (ActivityController<SavedModesActivity> library = Robolectric.buildActivity(SavedModesActivity.class).setup()) {
            View root = library.get().findViewById(android.R.id.content);
            find(root, "Открыть режим").performClick();
            assertNotNull(find(root, "99 А"));
        }
        try (ActivityController<AboutActivity> about = Robolectric.buildActivity(AboutActivity.class).setup()) {
            assertNotNull(find(about.get().findViewById(android.R.id.content), "welding-calc"));
        }
    }

    private TextView find(View view, String value) {
        if (view instanceof TextView && ((TextView)view).getText().toString().equals(value)) return (TextView)view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView match = find(group.getChildAt(i), value);
                if (match != null) return match;
            }
        }
        return null;
    }
}
