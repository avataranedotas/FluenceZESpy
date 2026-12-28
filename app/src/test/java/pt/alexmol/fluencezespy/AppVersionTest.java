package pt.alexmol.fluencezespy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AppVersionTest {

    private static String releases(String... tags) {
        StringBuilder json = new StringBuilder("[");
        for (String tag : tags) {
            if (json.length() > 1) json.append(',');
            json.append("{\"url\":\"https://example.org\",\"tag_name\": \"").append(tag).append("\",\"draft\":false}");
        }
        return json.append(']').toString();
    }

    @Test
    public void ordersTheVersions() {
        String[] ascending = {"0.1.0-alpha.1", "0.2.0-alpha.1", "0.2.0-alpha.2", "0.2.0-alpha.10", "0.2.0-beta.1",
                "0.2.0-rc.1", "0.2.0", "0.2.1-alpha.1", "0.10.0", "1.0.0"};
        for (int i = 0; i < ascending.length; i++) {
            for (int j = 0; j < ascending.length; j++) {
                int expected = Integer.compare(i, j);
                assertEquals(ascending[i] + " " + ascending[j], expected,
                        AppVersion.parse(ascending[i]).compareTo(AppVersion.parse(ascending[j])));
            }
        }
    }

    @Test
    public void readsTagsAndDebugVersions() {
        assertEquals("0.2.0-alpha.1", AppVersion.parse("v0.2.0-alpha.1").name);
        assertEquals(AppVersion.parse("0.2.0-alpha.1"), AppVersion.parse("0.2.0-alpha.1-debug"));
        assertTrue(AppVersion.parse("0.2.0-beta.3").isPreRelease());
        assertFalse(AppVersion.parse("0.2.0-debug").isPreRelease());
    }

    @Test
    public void refusesWhatIsNotAVersion() {
        for (String text : new String[]{null, "", "0.2", "0.2.0.1", "latest", "0.2.0-alpha", "0.2.0/../x",
                "baseline-fluence-1.0.8", "99999999999.0.0"}) {
            assertNull(text, AppVersion.parse(text));
        }
    }

    @Test
    public void ownVersionIsValid() {
        assertNotNull(AppVersion.parse(BuildConfig.VERSION_NAME));
    }

    //the order of the list does not matter
    @Test
    public void findsTheNewestRelease() {
        String list = releases("v0.2.0", "v0.3.0-alpha.2", "v0.1.0", "other", "v0.3.0-alpha.1");
        assertEquals("0.2.0", AppVersion.newest(list, false).name);
        assertEquals("0.3.0-alpha.2", AppVersion.newest(list, true).name);
    }

    @Test
    public void findsNothingWithoutAMatchingRelease() {
        assertNull(AppVersion.newest("[]", true));
        assertNull(AppVersion.newest("<html>", true));
        assertNull(AppVersion.newest(releases("v0.3.0-alpha.1"), false));
        assertEquals("0.3.0-alpha.1", AppVersion.newest(releases("v0.3.0-alpha.1"), true).name);
    }

    //the description of a release can contain anything
    @Test
    public void ignoresTheDescription() {
        String list = "[{\"tag_name\":\"v0.2.0\",\"body\":\"see \\\"tag_name\\\": \\\"v9.0.0\\\"\"}]";
        assertEquals("0.2.0", AppVersion.newest(list, true).name);
    }
}
