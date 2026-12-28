package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class BleProfileTest {

    private final List<BleProfile.Characteristic> offered = new ArrayList<>();

    //properties: n = notify, i = indicate, w = write, o = write without response, r = none of them
    private void add(String service, String id, String properties) {
        offered.add(new BleProfile.Characteristic(BleProfile.uuid(service), BleProfile.uuid(id),
                properties.contains("n"), properties.contains("i"), properties.contains("w"), properties.contains("o")));
    }

    private void assertChosen(String from, String to) {
        BleProfile profile = BleProfile.choose(offered);
        assertEquals(BleProfile.uuid(from), profile.fromAdapter.id);
        assertEquals(BleProfile.uuid(to), profile.toAdapter.id);
    }

    @Test
    public void ignoresTheOtherChannelsOfAWican() {
        add("180a", "2a29", "r");
        add("fff0", "0200dec0-01ef-bc9a-5678-1234deadf0be", "ni");
        add("fff0", "0300dec0-01ef-bc9a-5678-1234deadf0be", "wo");
        add("fff0", "fff3", "ni");
        add("fff0", "fff4", "wo");
        add("fff0", "fff1", "ni");
        add("fff0", "fff2", "wo");
        assertChosen("fff1", "fff2");
    }

    @Test
    public void oneCharacteristicForBothDirections() {
        add("ffe0", "ffe1", "no");
        assertChosen("ffe1", "ffe1");
    }

    @Test
    public void findsTheServiceOfVgate() {
        add("e7810a71-73ae-499d-8c15-faa9aef0c3f2", "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f", "nwo");
        add("18f0", "2af0", "n");
        add("18f0", "2af1", "wo");
        assertChosen("2af0", "2af1");
    }

    @Test
    public void takesSwappedRoles() {
        add("fff0", "fff1", "wo");
        add("fff0", "fff2", "n");
        assertChosen("fff2", "fff1");
    }

    @Test
    public void takesOtherNumbersInAKnownService() {
        add("18f0", "18f1", "n");
        add("18f0", "18f2", "w");
        assertChosen("18f1", "18f2");
    }

    @Test
    public void takesAnUnknownService() {
        add("1801", "2a05", "iw");
        add("180f", "2a19", "nw");
        add("abc0", "abc1", "nw");
        add("abc0", "abc2", "w");
        assertChosen("abc1", "abc2");
    }

    @Test
    public void doesNotMixServices() {
        add("abc0", "abc1", "n");
        add("def0", "def1", "w");
        assertNull(BleProfile.choose(offered));
    }

    @Test
    public void nothingInTheStandardServices() {
        add("1801", "2a05", "iw");
        assertNull(BleProfile.choose(offered));
    }

    @Test
    public void knowsTheServices() {
        assertTrue(BleProfile.isKnownService(BleProfile.uuid("fff0")));
        assertFalse(BleProfile.isKnownService(BleProfile.uuid("180a")));
    }
}
