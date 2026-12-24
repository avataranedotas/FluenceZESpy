package pt.alexmol.fluencezespy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class UdsResponseTest {

    //10 bytes in two frames, the last three are padding
    private static final String TWO_FRAMES = "100A6166000C0159" + "21007800E1AAAAAA";

    @Test
    public void readsASingleFrame() {
        UdsResponse response = UdsResponse.parse("056220501388AAAA", "222050", 5);
        assertEquals(5, response.length());
        assertEquals(0x62, response.unsigned(1, 0, 8));
        assertEquals(5000, response.unsigned(4, 0, 16));
    }

    @Test
    public void readsASingleFrameWithoutPadding() {
        assertEquals(1, UdsResponse.parse("0462200E01", "22200E", 4).unsigned(4, 7, 1));
    }

    @Test
    public void readsSeveralFramesAndDropsThePadding() {
        UdsResponse response = UdsResponse.parse(TWO_FRAMES, "2166", 10);
        assertEquals(10, response.length());
        assertEquals(345, response.unsigned(5, 0, 16));
        assertEquals(120, response.unsigned(7, 0, 16));
        assertEquals(225, response.unsigned(9, 0, 16));
        assertFalse(response.contains(11, 0, 8));
    }

    @Test
    public void acceptsLowerCaseAndALongerResponse() {
        UdsResponse response = UdsResponse.parse(TWO_FRAMES.toLowerCase(), "2166", 4);
        assertEquals(10, response.length());
    }

    @Test
    public void ignoresWhatFollowsTheResponse() {
        assertEquals(10, UdsResponse.parse(TWO_FRAMES + "2211111111111111", "2166", 10).length());
        assertEquals(5, UdsResponse.parse("056220501388AAAA" + "056220500000AAAA", "222050", 5).length());
    }

    //16 consecutive frames: the sequence goes from F to 0
    @Test
    public void continuesTheSequenceAfterF() {
        StringBuilder frames = new StringBuilder("10766141" + "00000000");
        String sequence = "123456789ABCDEF0";
        for (char c : sequence.toCharArray()) frames.append('2').append(c).append("000000000000").append(c).append('5');
        UdsResponse response = UdsResponse.parse(frames.toString(), "2141", 118);
        assertEquals(118, response.length());
        assertEquals(0x05, response.unsigned(118, 0, 8));
        assertEquals(0xF5, response.unsigned(111, 0, 8));
    }

    @Test
    public void rejectsNegativeResponses() {
        assertNull(UdsResponse.parse("037F2231AAAAAAAA", "22302C", 5));
        assertNull(UdsResponse.parse("037F2112AAAAAAAA", "2101", 3));
    }

    @Test
    public void rejectsTheResponseToAnotherRequest() {
        assertNull(UdsResponse.parse("0562302B0B40AAAA", "22302C", 5));
        assertNull(UdsResponse.parse("0562312C0B40AAAA", "22302C", 5));
        assertNull(UdsResponse.parse("056130 2C0B40AAAA".replace(" ", ""), "22302C", 5));
        assertNull(UdsResponse.parse(TWO_FRAMES, "2161", 10));
    }

    @Test
    public void rejectsWrongSequences() {
        assertNull(UdsResponse.parse("100A6166000C0159" + "22007800E1AAAAAA", "2166", 10));
        assertNull(UdsResponse.parse("100A6166000C0159" + "11007800E1AAAAAA", "2166", 10));
        //starts with a consecutive frame or a flow control
        assertNull(UdsResponse.parse("21007800E1AAAAAA", "2166", 1));
        assertNull(UdsResponse.parse("300000AAAAAAAAAA", "2166", 1));
    }

    @Test
    public void rejectsIncompleteResponses() {
        assertNull(UdsResponse.parse("100A6166000C0159", "2166", 1));
        assertNull(UdsResponse.parse("100A6166000C0159" + "21007800", "2166", 1));
        assertNull(UdsResponse.parse("100A6166", "2166", 1));
        assertNull(UdsResponse.parse("056220", "222050", 1));
        assertNull(UdsResponse.parse("0262", "222050", 1));
        assertNull(UdsResponse.parse("0262200000000000", "222050", 1));
        //complete, but shorter than required
        assertNull(UdsResponse.parse("0462205013AAAAAA", "222050", 5));
    }

    @Test
    public void rejectsWhatIsNotAnAnswerOfTheCar() {
        String[] texts = {null, "", "0", "05622050138", "NO DATA", "CAN ERROR", "?", "OK",
                "05622050138GAAAA", "0562 2050 1388 AA", "\u0660562205013880000",
                "0000000000000000", "0862205013880000", "1005622050138800", "+562205013880000"};
        for (String text : texts) assertNull(text, UdsResponse.parse(text, "222050", 1));
    }

    @Test
    public void readsFieldsByBit() {
        //1010 0101 1100 0011
        UdsResponse response = UdsResponse.parse("056220 50A5C3AAAA".replace(" ", ""), "222050", 5);
        assertEquals(1, response.unsigned(4, 0, 1));
        assertEquals(0, response.unsigned(4, 1, 1));
        assertEquals(1, response.unsigned(4, 7, 1));
        assertEquals(5, response.unsigned(4, 4, 4));
        assertEquals(0x5C, response.unsigned(4, 4, 8));
        assertEquals(3, response.unsigned(5, 0, 2));
    }

    @Test
    public void readsTheSign() {
        UdsResponse response = UdsResponse.parse("07622050FFFFFFFE", "222050", 7);
        assertEquals(-2, response.signed(4, 0, 32));
        assertEquals(4294967294L, response.unsigned(4, 0, 32));
        assertEquals(-1, response.signed(4, 0, 16));
        assertEquals(-2, response.signed(7, 4, 4));
        response = UdsResponse.parse("056220507FFFAAAA", "222050", 5);
        assertEquals(32767, response.signed(4, 0, 16));
    }

    @Test
    public void doesNotReadBehindTheEnd() {
        UdsResponse response = UdsResponse.parse("0462200E01AAAAAA", "22200E", 4);
        assertTrue(response.contains(4, 7, 1));
        assertFalse(response.contains(4, 7, 2));
        assertFalse(response.contains(0, 0, 8));
        try {
            response.unsigned(5, 0, 8);
            fail();
        }
        catch (IllegalArgumentException expected) {
        }
    }

    @Test
    public void onlyKnowsTheReadServices() {
        assertTrue(UdsResponse.isReadRequest("2101"));
        assertTrue(UdsResponse.isReadRequest("222050"));
        for (String request : new String[]{null, "", "21", "2101FF", "2220", "22205000", "1003", "1101",
                "14FFFFFF", "2701", "2EF190", "2E2050", "300101", "310101", "3B01", "2101\r",
                "2101\r022E", "21zz", "22205g"}) {
            assertFalse(request, UdsResponse.isReadRequest(request));
        }
        assertNotNull(UdsResponse.parse("0462200E01AAAAAA", "22200E", 4));
        assertNull(UdsResponse.parse("026E20AAAAAAAAAA", "2E20", 1));
    }
}
