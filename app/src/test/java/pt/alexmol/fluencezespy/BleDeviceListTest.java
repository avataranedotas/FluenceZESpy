package pt.alexmol.fluencezespy;

import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BleDeviceListTest {

    private static final List<UUID> NONE = Collections.emptyList();

    private final BleDeviceList list = new BleDeviceList();

    private static List<UUID> service(String id) {
        return Collections.singletonList(BleProfile.uuid(id));
    }

    @Test
    public void putsAdaptersFirst() {
        list.add("a", "Headphones", -50, false, NONE);
        list.add("b", "IOS-Vlink", -90, false, NONE);
        list.add("c", "Unknown brand", -90, false, service("18f0"));
        assertEquals(2, list.likely().size());
        assertEquals("b", list.likely().get(0).address);
        assertEquals("c", list.likely().get(1).address);
        assertEquals(1, list.others().size());
        assertEquals(0, list.withoutName());
    }

    @Test
    public void aGeneralServiceIsNoProof() {
        list.add("a", "Band", -50, false, service("fee0"));
        list.add("b", "Battery monitor", -50, false, service("ffe0"));
        assertTrue(list.likely().isEmpty());
        assertEquals(2, list.others().size());
    }

    @Test
    public void onlyCountsDevicesWithoutName() {
        list.add("a", null, -50, false, NONE);
        list.add("b", " ", -50, false, NONE);
        assertTrue(list.others().isEmpty());
        assertEquals(2, list.withoutName());
        //but this one could be an adapter
        list.add("c", null, -50, false, service("ffe0"));
        assertEquals("c", list.others().get(0).address);
        assertTrue(list.needsAddress(list.others().get(0)));
        assertEquals(2, list.withoutName());
    }

    //the name and the services may come in different packets
    @Test
    public void keepsWhatIsKnown() {
        list.add("a", "Tool", -80, false, service("18f0"));
        list.add("a", null, -55, true, NONE);
        BleDeviceList.Device device = list.likely().get(0);
        assertEquals("Tool", device.name);
        assertEquals(4, device.bars());
        assertTrue(device.paired);
    }

    @Test
    public void showsTheAddressOfEqualNames() {
        list.add("a", "OBDII", -50, false, NONE);
        assertFalse(list.needsAddress(list.likely().get(0)));
        list.add("b", "OBDII", -50, false, NONE);
        assertTrue(list.needsAddress(list.likely().get(0)));
    }

    @Test
    public void bars() {
        int[] rssi = {-40, -65, -75, -95};
        for (int i = 0; i < rssi.length; i++) {
            list.add("a", "OBDII", rssi[i], false, NONE);
            assertEquals(4 - i, list.likely().get(0).bars());
        }
    }
}
