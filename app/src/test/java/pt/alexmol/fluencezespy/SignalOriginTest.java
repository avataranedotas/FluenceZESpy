package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pt.alexmol.fluencezespy.KangooSignals.Index;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SignalOriginTest {

    private static List<Integer> indicesFromTheCar() {
        List<Integer> indices = new ArrayList<Integer>();
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            for (KangooSignals.Signal signal : request.signals) {
                //without the cells
                if (signal.event < KangooSignals.EVENT_CELL_VOLTAGE) indices.add(signal.event - KangooSignals.EVENT_OFFSET);
            }
        }
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            for (KangooSignals.FrameSignal signal : frame.signals) indices.add(signal.index);
        }
        return indices;
    }

    private static List<String> labels(int view) {
        List<String> labels = new ArrayList<String>();
        for (SignalOrigin origin : SignalOrigin.ofView(view)) labels.add(origin.label);
        return labels;
    }

    @Test
    public void everySignalHasAShortNameOfItsOwn() {
        Set<String> names = new HashSet<String>();
        for (int index : indicesFromTheCar()) {
            String label = SignalOrigin.label(index);
            assertTrue(label, label.matches("[0-9a-f]{3}:([0-9]{1,2}-[0-9]{1,2}|21[0-9a-f]{2}|22[0-9a-f]{4}):[A-Z0-9_]{2,10}"));
            assertTrue(label, names.add(label.substring(label.lastIndexOf(':'))));
        }
    }

    @Test
    public void labelsNameEcuRequestAndSignal() {
        assertEquals("7bb:2101:HV_A", SignalOrigin.label(Index.BATTERY_CURRENT));
        assertEquals("763:2118:ODO", SignalOrigin.label(Index.ODOMETER));
        assertEquals("763:211a:SERV_MON", SignalOrigin.label(Index.SERVICE_MONTHS));
        assertEquals("77e:22302c:STATOR_T", SignalOrigin.label(Index.STATOR_TEMPERATURE));
        assertEquals("654:42-51:RANGE", SignalOrigin.label(Index.RANGE));
        assertEquals("1fd:0-7:DCDC_LOAD", SignalOrigin.label(Index.DCDC_LOAD));
    }

    @Test(expected = IllegalArgumentException.class)
    public void aValueOfTheAppHasNoLabel() {
        SignalOrigin.label(Index.AVERAGE_SPEED);
    }

    @Test
    public void calculatedValuesNameTheirSources() {
        SignalOrigin power = SignalOrigin.ofView(R.id.kwbat_0).get(0);
        assertEquals("calc:HV_KW", power.label);
        assertEquals("calc:HV_KW\n  7bb:2101:HV_A\n  7bb:2101:CELLS_V", power.details());
        assertEquals("7bb:2101:SOC", SignalOrigin.ofView(R.id.soc_0).get(0).details());
    }

    //the origins have to match the lines of Page0.showList()
    @Test
    public void linesOfTheListHaveTheirOrigin() {
        assertEquals(Arrays.asList("7bb:2101:HV_R", "7bb:2161:DEG_AH", "7bb:2161:DEG_R", "7bb:2166:CHG_SLOW",
                "7bb:2166:CHG_QUICK", "7bb:2166:CHG_FULL", "7bb:2166:CHG_PART", "7ec:2233ee:ISO_R"), labels(R.id.bat_data_0));
        assertEquals(Arrays.asList("7bb:2161:BAT_KWH", "calc:LIFE_AVG"), labels(R.id.totcharged_0));
    }

    private static List<String> tapped(int view, int line, int lines, boolean rangeAsEnergy) {
        List<String> labels = new ArrayList<String>();
        for (SignalOrigin origin : SignalOrigin.ofLine(view, line, lines, rangeAsEnergy)) labels.add(origin.label);
        return labels;
    }

    @Test
    public void aTapOnALineOnlyShowsThisLine() {
        assertEquals(Arrays.asList("7bb:2166:CHG_SLOW"), tapped(R.id.bat_data_0, 3, 8, false));
        //only one of the two alarms is there, the text does not say which one
        assertEquals(Arrays.asList("7ec:22330c:ISO_FAIL", "42e:18-19:HV_FAIL"), tapped(R.id.hvbatfail_0, 0, 1, false));
        assertEquals(9, tapped(R.id.lbc_0, 1, 2, false).size());
    }

    @Test
    public void rangeOrEnergyIsWhatThePageShows() {
        assertEquals(Arrays.asList("654:42-51:RANGE"), tapped(R.id.range_2, 0, 1, false));
        assertEquals(Arrays.asList("427:48-57:AVAIL_KWH"), tapped(R.id.range_2, 0, 1, true));
    }

    @Test
    public void everyCellHasItsRequests() {
        assertEquals("7bb:2141:CELL_1", SignalOrigin.ofCell(0).get(0).label);
        assertEquals("7bb:2141:CELL_62", SignalOrigin.ofCell(61).get(0).label);
        assertEquals("7bb:2142:CELL_63", SignalOrigin.ofCell(62).get(0).label);
        assertEquals("7bb:2107:SHUNT_96", SignalOrigin.ofCell(KangooSignals.CELLS - 1).get(1).label);
    }

    @Test
    public void journalNamesItsLists() {
        assertEquals(Arrays.asList("7ec:2233d7:J_SOC"), labels(R.id.journal_soc));
        assertEquals(Arrays.asList("7ec:223375:J_NO_START"), labels(R.id.journal_refusal));
        assertEquals("calc:J_CONS\n  7ec:223412:J_BAT_KWH\n  7ec:2233d4:J_KM",
                SignalOrigin.ofView(R.id.journal_consumption).get(0).details());
    }

    @Test
    public void everySignalIsOnAPage() {
        Set<Integer> missing = new TreeSet<Integer>(indicesFromTheCar());
        for (int list = Journal.ODOMETER; list <= Journal.DCDC_ENERGY; list++) missing.add(SignalOrigin.ofJournal(list));
        for (int view : SignalOrigin.views()) {
            for (SignalOrigin origin : SignalOrigin.ofView(view)) missing.removeAll(origin.indices);
        }
        //read, but not shown or only in the dialog with the whole VIN
        assertEquals(new TreeSet<Integer>(Arrays.asList(Index.KCAP_INITIAL_VALUE_SET, Index.VIN_3, Index.VIN_4_TO_7,
                Index.VIN_8_TO_11, Index.VIN_12_TO_15)), missing);
    }

    //A new value on a page must not be forgotten here
    @Test
    public void everyTextWithAValueHasAnOrigin() throws Exception {
        Set<String> without = new TreeSet<String>();
        for (String page : new String[]{"Page0", "Page1", "Page2", "BatteryVoltages"}) {
            File file = new File("src/main/java/pt/alexmol/fluencezespy/" + page + ".java");
            String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            Matcher matcher = Pattern.compile("(?:setText|showTemperature|showDriveTemperature|\\(TextView\\) findViewById)\\(R\\.id\\.(\\w+)").matcher(source);
            while (matcher.find()) {
                int id = R.id.class.getField(matcher.group(1)).getInt(null);
                if (SignalOrigin.ofView(id).isEmpty()) without.add(matcher.group(1));
            }
        }
        //every column of the journal
        for (java.lang.reflect.Field id : R.id.class.getFields()) {
            if (id.getName().startsWith("journal_") && !id.getName().equals("journal_page")) {
                assertFalse(id.getName(), SignalOrigin.ofView(id.getInt(null)).isEmpty());
            }
        }
        //only for debugging, and the list of the low cells, which are tapped in the chart
        assertEquals(new TreeSet<String>(Arrays.asList("cell_report", "passo", "swdp")), without);
        assertFalse(SignalOrigin.views().isEmpty());
    }
}
