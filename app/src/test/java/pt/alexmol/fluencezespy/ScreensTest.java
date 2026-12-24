package pt.alexmol.fluencezespy;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Checks the source files of the screens: they may only read values that are published, and all
 * variants of a layout must have the ids that the code uses.
 */
public class ScreensTest {

    private static final String[] SCREENS = {
            "KangooValues", "PageFragment", "Page0", "Page1", "Page2", "BatteryVoltages", "MainActivity"};

    //without comments. Gradle runs the tests in the directory of the module.
    private static String source(String name) throws Exception {
        File file = new File("src/main/java/pt/alexmol/fluencezespy/" + name + ".java");
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    private static Set<String> matches(String text, String regex) {
        Set<String> found = new TreeSet<String>();
        Matcher matcher = Pattern.compile(regex).matcher(text);
        while (matcher.find()) found.add(matcher.group(1));
        return found;
    }

    private static Set<Integer> publishedIndices() {
        Set<Integer> published = new HashSet<Integer>();
        for (KangooSignals.Request request : KangooSignals.REQUESTS) {
            for (KangooSignals.Signal signal : request.signals) {
                published.add(signal.event - KangooSignals.EVENT_OFFSET);
            }
        }
        for (KangooSignals.Frame frame : KangooSignals.FRAMES) {
            for (KangooSignals.FrameSignal signal : frame.signals) published.add(signal.index);
        }
        return published;
    }

    @Test
    public void screensOnlyReadPublishedIndices() throws Exception {
        Set<Integer> available = publishedIndices();
        available.add(KangooSignals.Index.RANGE_DISPLAY);    //set by MainActivity
        for (String name : matches(source("DriveStatistics"), "values\\[Index\\.([A-Z_]+)\\] = ")) {
            available.add(KangooSignals.Index.class.getDeclaredField(name).getInt(null));
        }
        available.add(KangooSignals.Index.MAX_TRACTION_POWER);
        available.add(KangooSignals.Index.MAX_REGENERATION);

        Set<String> used = new TreeSet<String>();
        for (String screen : SCREENS) used.addAll(matches(source(screen), "\\bIndex\\.([A-Z0-9_]+)"));

        assertTrue("" + used.size(), used.size() > 50);
        for (String name : used) {
            int index = KangooSignals.Index.class.getDeclaredField(name).getInt(null);
            assertTrue(name + " is not published", available.contains(index));
        }
    }

    @Test
    public void screensUseNoNumbersAsIndex() throws Exception {
        for (String screen : SCREENS) {
            Set<String> numbers = matches(source(screen), "((?:raw|values|valoresmemorizados)\\s*\\[\\s*\\d+)");
            assertEquals(screen, new TreeSet<String>(), numbers);
        }
    }

    private static void assertIds(String screen, String... layouts) throws Exception {
        Set<String> used = matches(source(screen), "(?<!android\\.)\\bR\\.id\\.(\\w+)");
        used.remove("action_settings");     //in the menu
        assertFalse(used.isEmpty());

        for (String layout : layouts) {
            NodeList views = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new File("src/main/res/" + layout + ".xml")).getElementsByTagName("*");
            Set<String> missing = new TreeSet<String>(used);
            Set<String> present = new HashSet<String>();
            for (int i = 0; i < views.getLength(); i++) {
                String id = ((Element) views.item(i)).getAttribute("android:id").replaceAll(".*/", "");
                assertTrue(layout + " has two views " + id, id.isEmpty() || present.add(id));
                missing.remove(id);
            }
            assertEquals(layout, new TreeSet<String>(), missing);
        }
    }

    @Test
    public void allLayoutsHaveTheIdsOfTheCode() throws Exception {
        for (int page = 0; page < 3; page++) {
            String layout = "layout/section" + page;
            assertIds("Page" + page, layout, layout + "_land", layout + "_noite", layout + "_land_noite");
        }
        assertIds("BatteryVoltages", "layout/activity_battery_voltages", "layout/activity_battery_voltages_noite",
                "layout-land/activity_battery_voltages", "layout-land/activity_battery_voltages_noite");
    }
}
