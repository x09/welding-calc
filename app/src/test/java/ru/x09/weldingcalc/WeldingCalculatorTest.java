package ru.x09.weldingcalc;

import org.junit.Test;
import static org.junit.Assert.*;
import static ru.x09.weldingcalc.WeldingCalculator.Process.*;

public class WeldingCalculatorTest {
    @Test public void parsesRussianAndDotDecimals() {
        assertEquals(2.5, WeldingCalculator.parseThickness(" 2,5 "), 0.0001);
        assertEquals(2.5, WeldingCalculator.parseThickness("2.5"), 0.0001);
        assertEquals(12, WeldingCalculator.parseThickness("12"), 0.0001);
    }

    @Test public void rejectsInvalidOrAmbiguousInput() {
        for (String input : new String[]{"", " ", "0", "-2", "NaN", "Infinity", "2,5.0", "2,", ".5", "1e3", "2 мм", null}) {
            assertThrows("input=" + input, IllegalArgumentException.class,
                    () -> WeldingCalculator.parseThickness(input));
        }
    }

    @Test public void rejectsUnsupportedParameters() {
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 3.5, 3));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, 1.2, 3));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 2.5, 0));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 2.5, 13));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, .8, .5));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, .8, 7));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 5, 2));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 2, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, Double.POSITIVE_INFINITY, 3));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(null, 2, 3));
    }

    @Test public void mmaUsesThicknessAndStaysInsideElectrodePassport() {
        assertEquals(80, WeldingCalculator.calculate(MMA, 2.5, 3).current);
        assertEquals(100, WeldingCalculator.calculate(MMA, 2.5, 5).current);
        double[][] bounds = {{1.6,30,60},{2,50,70},{2.5,60,100},{3,70,140},{3.2,80,150},{4,100,200},{5,150,290}};
        for (double[] row : bounds) {
            int previous = 0;
            for (int n = 15; n <= 120; n++) {
                double thickness = n / 10.0;
                if (row[0] > thickness * 1.5) continue;
                WeldingCalculator.Result r = WeldingCalculator.calculate(MMA, row[0], thickness);
                assertTrue(r.current >= previous);
                assertTrue(r.currentMin >= row[1]);
                assertTrue(r.currentMax <= row[2]);
                assertTrue(r.currentMin <= r.current && r.current <= r.currentMax);
                previous = r.current;
            }
        }
    }

    @Test public void threeMillimeterElectrodeHasItsOwnPassportRange() {
        WeldingCalculator.Result r = WeldingCalculator.calculate(MMA, 3, 3);
        assertEquals(95, r.current);
        assertEquals(85, r.currentMin);
        assertEquals(105, r.currentMax);
        assertNotEquals(WeldingCalculator.calculate(MMA, 3.2, 3).current, r.current);
        assertEquals(140, WeldingCalculator.calculate(MMA, 3, 12).currentMax);
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MMA, 3, 1.5));
    }

    @Test public void magMatchesEveryPublishedKemppiAnchor() {
        // Independently transcribed from Kemppi 1920840 R03, printed p.20, CO2 rows only.
        double[][] small = {{1,45,14.5,2.8},{1.5,60,17,4},{2,80,18,5},
                {3,110,21,8},{4,140,24,11.5},{6,160,26.5,14}};
        double[][] large = {{1.2,60,16.5,2.2},{1.5,85,18,3},{2,120,19.5,4.3},
                {3,150,22.2,6},{4,170,24,7.3},{6,200,27.3,9.7}};
        checkAnchors(.8, small);
        checkAnchors(1, large);
    }

    private void checkAnchors(double diameter, double[][] anchors) {
        for (double[] row : anchors) {
            WeldingCalculator.Result r = WeldingCalculator.calculate(MAG, diameter, row[0]);
            assertEquals((int)row[1], r.current);
            assertEquals(row[2], r.voltage, .0001);
            assertEquals(row[3], r.wireFeed, .0001);
        }
    }

    @Test public void magInterpolatesThicknessWithoutExtrapolation() {
        WeldingCalculator.Result r = WeldingCalculator.calculate(MAG, .8, 2.5);
        assertEquals(95, r.current);
        assertEquals(19.5, r.voltage, .0001);
        assertEquals(6.5, r.wireFeed, .0001);
        WeldingCalculator.Result large = WeldingCalculator.calculate(MAG, 1, 2.5);
        assertEquals(135, large.current);
        assertEquals(20.85, large.voltage, .0001);
        assertEquals(5.15, large.wireFeed, .0001);
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, 1, 1.19));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, .8, 6.01));
        assertThrows(IllegalArgumentException.class, () -> WeldingCalculator.calculate(MAG, 1, 6.01));
    }

    @Test public void thickMetalUsesLastSupportedRowAndExplainsJointPreparation() {
        WeldingCalculator.Result small = WeldingCalculator.calculate(MAG, .8, 6);
        assertEquals(160, small.current);
        assertEquals(26.5, small.voltage, .0001);
        assertEquals(14, small.wireFeed, .0001);
        assertTrue(small.notes.get(0).contains("проходов"));
        WeldingCalculator.Result large = WeldingCalculator.calculate(MAG, 1, 6);
        assertEquals(200, large.current);
        assertEquals(27.3, large.voltage, .0001);
        assertEquals(9.7, large.wireFeed, .0001);
        assertTrue(WeldingCalculator.calculate(MMA, 2.5, 12).notes.get(0).contains("проход"));
    }

    @Test public void oneMillimeterUsesPublishedTableInsteadOfExperimentalEstimate() {
        WeldingCalculator.Result a = WeldingCalculator.calculate(MAG, .8, 3);
        WeldingCalculator.Result b = WeldingCalculator.calculate(MAG, 1, 3);
        assertEquals(110, a.current);
        assertEquals(150, b.current);
        assertEquals(22.2, b.voltage, .0001);
        assertEquals(6, b.wireFeed, .0001);
        assertTrue(b.notes.isEmpty());
    }

    @Test public void magRangesAreOrderedFiniteAndMonotone() {
        for (double diameter : new double[]{.8, 1}) {
            int previousCurrent = 0;
            double previousVolts = 0;
            for (int n = diameter == .8 ? 10 : 12; n <= 60; n++) {
                WeldingCalculator.Result r = WeldingCalculator.calculate(MAG, diameter, n / 10.0);
                assertTrue(r.current >= previousCurrent);
                assertTrue(r.voltage >= previousVolts);
                assertTrue(r.currentMin <= r.current && r.current <= r.currentMax);
                assertTrue(r.voltageMin <= r.voltage && r.voltage <= r.voltageMax);
                assertTrue(Double.isFinite(r.wireFeed) && r.wireFeed > 0);
                previousCurrent = r.current;
                previousVolts = r.voltage;
            }
        }
    }
}
