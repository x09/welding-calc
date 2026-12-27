package ru.x09.weldingcalc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Pure Java calculation model. Assumptions and provenance: docs/CALCULATIONS.md. */
public final class WeldingCalculator {
    private WeldingCalculator() {}

    public enum Process { MMA, MAG }

    public static final class Result {
        public final int current, currentMin, currentMax;
        public final double voltage, voltageMin, voltageMax, wireFeed;
        public final List<String> notes;

        private Result(int current, int min, int max, double volts, double feed,
                       double minVoltage, double maxVoltage, List<String> notes) {
            this.current = current;
            this.currentMin = min;
            this.currentMax = max;
            this.voltage = volts;
            this.voltageMin = minVoltage;
            this.voltageMax = maxVoltage;
            this.wireFeed = feed;
            this.notes = Collections.unmodifiableList(new ArrayList<>(notes));
        }
    }

    public static double parseThickness(String input) {
        String value = input == null ? "" : input.trim();
        if (!value.matches("[0-9]+([.,][0-9]+)?")) {
            throw new IllegalArgumentException("Введите толщину числом, например 2,5.");
        }
        double parsed = Double.parseDouble(value.replace(',', '.'));
        if (!Double.isFinite(parsed) || parsed <= 0) {
            throw new IllegalArgumentException("Толщина должна быть больше нуля.");
        }
        return parsed;
    }

    public static Result calculate(Process process, double diameter, double thickness) {
        if (process == null) throw new IllegalArgumentException("Выберите способ сварки.");
        if (!Double.isFinite(thickness) || !Double.isFinite(diameter)) {
            throw new IllegalArgumentException("Параметры должны быть конечными числами.");
        }
        return process == Process.MMA ? mma(diameter, thickness) : mag(diameter, thickness);
    }

    private static Result mma(double diameter, double thickness) {
        if (thickness < 1.5 || thickness > 12) {
            throw new IllegalArgumentException("Для ручной дуговой укажите толщину от 1,5 до 12 мм.");
        }
        // ESAB OK 46.00, fact sheet 410003-en_GB-FactSheet_Main-01, 2022-03-08.
        // One consistent edition; 4.0 mm values cover both listed lengths.
        double[][] electrodes = {{1.6,30,60},{2.0,50,70},{2.5,60,100},
                {3.0,70,140},{3.2,80,150},{4.0,100,200},{5.0,150,290}};
        double[] electrode = null;
        for (double[] row : electrodes) if (Math.abs(row[0] - diameter) < 0.0001) electrode = row;
        if (electrode == null) throw new IllegalArgumentException("Выберите доступный диаметр электрода.");
        if (diameter > thickness * 1.5) {
            throw new IllegalArgumentException("Электрод слишком крупный для этой толщины. Выберите меньший диаметр.");
        }
        int min = (int) electrode[1], max = (int) electrode[2];
        // Application heuristic, not a manufacturer thickness-to-current prescription.
        double fraction = clamp((thickness / diameter - 0.5) / 1.5, 0, 1);
        int current = round5(min + fraction * (max - min));
        List<String> notes = new ArrayList<>();
        if (thickness < 2) notes.add("Тонкий металл: повышен риск прожога. Начните с коротких швов на образце.");
        if (thickness > diameter * 2 || thickness > 5) {
            notes.add("Для этой толщины могут потребоваться разделка кромок и несколько проходов. Ток указан для одного прохода.");
        }
        return new Result(current, Math.max(min, current - 10), Math.min(max, current + 10),
                0, 0, 0, 0, notes);
    }

    private static Result mag(double diameter, double thickness) {
        if (thickness < 1 || thickness > 6) {
            throw new IllegalArgumentException("Для полуавтомата укажите толщину от 1 до 6 мм.");
        }
        boolean small = Math.abs(diameter - 0.8) < 0.0001;
        if (!small && Math.abs(diameter - 1.0) >= 0.0001) {
            throw new IllegalArgumentException("Выберите проволоку 0,8 или 1,0 мм.");
        }
        if (!small && thickness < 1.2) {
            throw new IllegalArgumentException("Для проволоки 1,0 мм таблица начинается с толщины 1,2 мм. Выберите проволоку 0,8 мм.");
        }
        // Kemppi X3 MIG Welder, 1920840 R03 (2021), printed page 20, pure CO2.
        // Columns: steel thickness mm, current A, voltage V, wire feed m/min.
        double[][] table = small
                ? new double[][]{{1,45,14.5,2.8},{1.5,60,17,4},{2,80,18,5},
                    {3,110,21,8},{4,140,24,11.5},{6,160,26.5,14}}
                : new double[][]{{1.2,60,16.5,2.2},{1.5,85,18,3},{2,120,19.5,4.3},
                    {3,150,22.2,6},{4,170,24,7.3},{6,200,27.3,9.7}};
        int current = round5(interpolate(table, thickness, 0, 1));
        int min = Math.max((int)table[0][1], current - 10);
        int max = Math.min((int)table[table.length - 1][1], current + 10);
        double volts = interpolate(table, thickness, 0, 2);
        List<String> notes = new ArrayList<>();
        if (thickness > 4) notes.add("Для этой толщины подберите разделку кромок и число проходов. Табличный режим не гарантирует сквозное проплавление.");
        if (thickness < 1.5) notes.add("Тонкая сталь: варите короткими участками, проверяя отсутствие прожога на образце.");
        return new Result(current, min, max, volts, interpolate(table, thickness, 0, 3),
                Math.min(volts, interpolate(table, min, 1, 2)),
                Math.max(volts, interpolate(table, max, 1, 2)), notes);
    }

    private static double interpolate(double[][] rows, double value, int key, int column) {
        if (value < rows[0][key] || value > rows[rows.length - 1][key]) {
            throw new IllegalArgumentException("Параметр за пределами справочной таблицы.");
        }
        for (int i = 1; i < rows.length; i++) {
            if (value <= rows[i][key]) {
                double fraction = (value - rows[i - 1][key]) / (rows[i][key] - rows[i - 1][key]);
                return rows[i - 1][column] + fraction * (rows[i][column] - rows[i - 1][column]);
            }
        }
        return rows[rows.length - 1][column];
    }

    private static int round5(double value) { return (int) (Math.round(value / 5) * 5); }
    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
