package ru.x09.weldingcalc;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

public final class ModeStore {
    private final SharedPreferences storage;
    public ModeStore(Context context) { storage = context.getSharedPreferences("saved_modes", Context.MODE_PRIVATE); }

    public List<SavedMode> all() {
        List<SavedMode> result = new ArrayList<>();
        try {
            JSONArray values = new JSONArray(storage.getString("modes_v1", "[]"));
            for (int i = 0; i < values.length(); i++) result.add(SavedMode.decode(values.getString(i)));
        } catch (JSONException e) {
            throw new IllegalStateException("Не удалось прочитать список режимов. Данные не изменены.", e);
        }
        return result;
    }

    public SavedMode get(String id) {
        for (SavedMode mode : all()) if (mode.id.equals(id)) return mode;
        return null;
    }

    public void save(SavedMode mode) {
        List<SavedMode> modes = all();
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).id.equals(mode.id)) { modes.set(i, mode); write(modes); return; }
        }
        modes.add(0, mode);
        write(modes);
    }

    public void delete(String id) {
        List<SavedMode> modes = all();
        for (int i = modes.size() - 1; i >= 0; i--) if (modes.get(i).id.equals(id)) modes.remove(i);
        write(modes);
    }

    private void write(List<SavedMode> modes) {
        JSONArray values = new JSONArray();
        for (SavedMode mode : modes) values.put(mode.encode());
        if (!storage.edit().putString("modes_v1", values.toString()).commit())
            throw new IllegalStateException("Не удалось записать режимы на устройство. Проверьте свободное место.");
    }
}
