package ru.x09.weldingcalc;

import android.content.Context;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class ModeStoreTest {
    private Context context;
    private ModeStore store;
    @Before public void setup() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("saved_modes", 0).edit().clear().commit();
        store = new ModeStore(context);
    }
    private SavedMode example(String id, String name, int amps, Double feed) {
        return new SavedMode(id, name, "Мой аппарат\nПроверен на профиле", WeldingCalculator.Process.MAG,
                .8, 3, amps, 20.4, feed);
    }
    @Test public void savesActualSettingsAndPersistsAcrossInstances() {
        SavedMode mode = example(null, " Профиль 3 мм ", 117, null);
        store.save(mode);
        SavedMode loaded = new ModeStore(context).get(mode.id);
        assertEquals("Профиль 3 мм", loaded.name);
        assertEquals(117, loaded.current);
        assertEquals(20.4, loaded.voltage, .0001);
        assertNull(loaded.feed);
        assertEquals(mode.note, loaded.note);
        assertNotEquals(WeldingCalculator.calculate(mode.process, mode.diameter, mode.thickness).current, loaded.current);
    }
    @Test public void editsByIdWithoutDuplicateAndDeletesOnlySelectedMode() {
        SavedMode first = example(null, "Одинаковое имя", 115, 7.2);
        SavedMode second = example(null, "Одинаковое имя", 119, null);
        store.save(first);
        store.save(second);
        store.save(example(first.id, "Уточнённый", 123, null));
        assertEquals(2, store.all().size());
        assertEquals(123, store.get(first.id).current);
        assertNull(store.get(first.id).feed);
        store.delete(first.id);
        assertNull(store.get(first.id));
        assertEquals(second.id, store.all().get(0).id);
    }
    @Test public void invalidValuesAreRejectedWithoutOverwritingSavedData() {
        store.save(example(null, "Валидный", 120, null));
        assertThrows(IllegalArgumentException.class, () -> example(null, " ", 120, null));
        assertThrows(IllegalArgumentException.class, () -> example(null, "Ток", 0, null));
        assertThrows(IllegalArgumentException.class, () -> example(null, "Подача", 120, Double.NaN));
        assertEquals(1, store.all().size());
    }
    @Test public void corruptStorageIsNotSilentlyDiscardedOnNextSave() {
        context.getSharedPreferences("saved_modes", 0).edit().putString("modes_v1", "broken data").commit();
        assertThrows(IllegalStateException.class, () -> store.save(example(null, "Новый", 120, null)));
        assertEquals("broken data", context.getSharedPreferences("saved_modes", 0).getString("modes_v1", ""));
    }
}
