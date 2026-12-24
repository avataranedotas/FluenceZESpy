package pt.alexmol.fluencezespy;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Describes what BTELMAsyncTask.processalinha() does today, including its odd corners.
 * The bits are counted from the left, stopbit is included.
 */
public class ProcessaLinhaTest {

    private static final long ERROR = Long.MAX_VALUE;

    private final BTELMAsyncTask task = new BTELMAsyncTask(null, null);

    private long parse(String line, int startbit, int stopbit, boolean signed) {
        return task.processalinha(line, startbit, stopbit, signed);
    }

    @Test
    public void readsWholeFields() {
        assertEquals(0x12, parse("123456789ABCDEF0", 0, 7, false));
        assertEquals(0x5678, parse("123456789ABCDEF0", 16, 31, false));
        assertEquals(0xF0, parse("123456789ABCDEF0", 56, 63, false));
        assertEquals(0x12345678L, parse("12345678", 0, 31, false));
    }

    @Test
    public void readsFieldsThatAreNotAlignedToBytes() {
        //0001 0010 0011 0100
        assertEquals(18, parse("1234", 3, 7, false));
        assertEquals(1, parse("1234", 6, 6, false));
        assertEquals(0x123 >> 1, parse("1234", 0, 10, false));
        //SOC x47.5 of frame 42e, 13 bits
        assertEquals(3420, parse("6AE0000000000000", 0, 12, false));
    }

    @Test
    public void acceptsLowerCase() {
        assertEquals(0xABCD, parse("abcd", 0, 15, false));
    }

    //a line of 16 digits with the top bit set does not fit into a signed long
    @Test
    public void readsFullLinesWithTheTopBitSet() {
        assertEquals(0xFF, parse("FFFFFFFFFFFFFFFF", 0, 7, false));
        assertEquals(2, parse("8000000000000001", 0, 1, false));
        assertEquals(1, parse("8000000000000001", 63, 63, false));
        assertEquals(0x9ABC, parse("9ABC000000000000", 0, 15, false));
    }

    @Test
    public void extendsTheSign() {
        assertEquals(-1, parse("FFFF", 0, 15, true));
        assertEquals(-32768, parse("8000", 0, 15, true));
        assertEquals(32767, parse("7FFF", 0, 15, true));
        assertEquals(-6, parse("00FA00", 8, 15, true));
        assertEquals(-1000, parse("240000FFFFFC1800", 24, 55, true));
        assertEquals(250, parse("00FA00", 8, 15, false));
    }

    @Test
    public void reportsErrorsAsMaxValue() {
        assertEquals(ERROR, parse("00000000000000000", 0, 7, false)); //17 digits
        assertEquals(ERROR, parse("NO DATA", 0, 7, false));
        assertEquals(ERROR, parse("12 4", 0, 7, false));
        assertEquals(ERROR, parse("", 0, 7, false));
        assertEquals(ERROR, parse("1ZZZZZZZZZZZZZZZ", 0, 7, false));
    }

    @Test
    public void reportsFullLinesWithoutHexDigits() {
        assertEquals(ERROR, parse("Z000000000000000", 0, 7, false));
        assertEquals(ERROR, parse("UNABLE TO CONNEC", 0, 7, false));
        assertEquals(ERROR, parse("-000000000000001", 0, 7, false));
    }

    //the bits after the end of a short line are not reported as an error
    @Test
    public void readsZeroAfterTheEndOfAShortLine() {
        assertEquals(0, parse("12", 8, 15, false));
    }

    //not used by the app: a field of 64 bits gives an empty mask
    @Test
    public void canNotReadAll64BitsAtOnce() {
        assertEquals(0, parse("123456789ABCDEF0", 0, 63, false));
    }
}
