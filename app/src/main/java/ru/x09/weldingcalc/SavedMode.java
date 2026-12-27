package ru.x09.weldingcalc;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.UUID;

/** A user's independent settings, never silently recomputed from a newer table. */
public final class SavedMode {
    public final String id, name, note;
    public final WeldingCalculator.Process process;
    public final double diameter, thickness, voltage;
    public final int current;
    public final Double feed;

    public SavedMode(String id, String name, String note, WeldingCalculator.Process process,
                     double diameter, double thickness, int current, double voltage, Double feed) {
        if (name == null || name.trim().isEmpty() || name.trim().length() > 80)
            throw new IllegalArgumentException("Название должно содержать от 1 до 80 символов.");
        if (note == null || note.length() > 2000)
            throw new IllegalArgumentException("Заметка — не более 2000 символов.");
        WeldingCalculator.calculate(process, diameter, thickness); // Supported inputs only.
        if (current < 1 || current > 1000)
            throw new IllegalArgumentException("Укажите ток от 1 до 1000 А.");
        if (process == WeldingCalculator.Process.MAG && (!Double.isFinite(voltage) || voltage <= 0 || voltage > 100))
            throw new IllegalArgumentException("Укажите напряжение больше 0 и не более 100 В.");
        if (feed != null && (!Double.isFinite(feed) || feed <= 0 || feed > 100))
            throw new IllegalArgumentException("Укажите подачу больше 0 и не более 100 м/мин.");
        this.id = id == null ? UUID.randomUUID().toString() : id;
        this.name = name.trim();
        this.note = note.trim();
        this.process = process;
        this.diameter = diameter;
        this.thickness = thickness;
        this.current = current;
        this.voltage = process == WeldingCalculator.Process.MAG ? voltage : 0;
        this.feed = process == WeldingCalculator.Process.MAG ? feed : null;
    }

    public String encode() {
        try {
            return new JSONObject().put("id", id).put("name", name).put("note", note)
                    .put("process", process.name()).put("diameter", diameter).put("thickness", thickness)
                    .put("current", current).put("voltage", voltage)
                    .put("feed", feed == null ? JSONObject.NULL : feed).toString();
        } catch (JSONException e) { throw new IllegalStateException("Не удалось подготовить режим к сохранению.", e); }
    }

    public static SavedMode decode(String data) {
        try {
            JSONObject json = new JSONObject(data);
            return new SavedMode(json.getString("id"), json.getString("name"), json.getString("note"),
                    WeldingCalculator.Process.valueOf(json.getString("process")), json.getDouble("diameter"),
                    json.getDouble("thickness"), json.getInt("current"), json.getDouble("voltage"),
                    json.isNull("feed") ? null : json.getDouble("feed"));
        } catch (JSONException | IllegalArgumentException e) {
            throw new IllegalStateException("Не удалось прочитать сохранённый режим. Данные не изменены.", e);
        }
    }
}
