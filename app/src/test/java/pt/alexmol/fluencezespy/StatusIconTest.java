package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The adapter status icons of the simulation: they must exist, be blue, and not use theme
 * attributes that would only be resolved on the device.
 */
public class StatusIconTest {

    private static String drawable(String name) throws Exception {
        return new String(Files.readAllBytes(new File("src/main/res/drawable/" + name + ".xml").toPath()),
                StandardCharsets.UTF_8);
    }

    @Test
    public void simulationIconsAreBlue() throws Exception {
        for (String name : new String[]{"status_sim_ok", "status_sim_warning"}) {
            String xml = drawable(name);
            assertTrue(name, xml.contains("android:fillColor=\"#29B6F6\""));
            assertFalse(name, xml.contains("?attr"));
        }
    }
}
