package pt.alexmol.fluencezespy;

/**
 * A positive response to a diagnostic read request (UDS services 21 and 22), reassembled from the
 * ISO-TP frames of one ELM327 answer.
 *
 * The bytes are counted from 1 as in docs/signals-kangoo.md: byte 1 is the response service, the
 * data starts at byte 3 (service 21) or byte 4 (service 22).
 */
final class UdsResponse {

    private static final int FRAME_DIGITS = 16;

    private final byte[] data;

    private UdsResponse(byte[] data) {
        this.data = data;
    }

    /**
     * Only reading is allowed: service 21 with a one byte identifier or service 22 with a two byte
     * identifier, in upper case hex digits.
     */
    static boolean isReadRequest(String request) {
        return request != null && request.matches("21[0-9A-F]{2}|22[0-9A-F]{4}");
    }

    /**
     * @param frames    the lines of the answer one after the other, without separators. The CAN
     *                  formatting of the ELM327 is off, so they include the ISO-TP length and sequence.
     * @param request   the request without ISO-TP length, e.g. "2101" or "222050"
     * @param minLength the least number of bytes in the response
     * @return null if there is no valid positive response to this request, never throws
     */
    static UdsResponse parse(String frames, String request, int minLength) {

        if (frames == null || !isReadRequest(request)) return null;
        byte[] raw = parseHex(frames);
        if (raw == null) return null;

        byte[] data = reassemble(raw);
        if (data == null || data.length < minLength) return null;

        byte[] expected = parseHex(request);
        expected[0] += 0x40;
        if (data.length < expected.length) return null;
        for (int i = 0; i < expected.length; i++) {
            if (data[i] != expected[i]) return null;
        }
        return new UdsResponse(data);
    }

    //number of lines of a complete positive response, 0 if it is not one
    static int completeLines(String frames, String request) {
        UdsResponse response = parse(frames, request, 1);
        if (response == null) return 0;
        //7 bytes fit into a single frame, 6 into a first one and 7 into each of the following
        return response.length() <= 7 ? 1 : 1 + response.length() / 7;
    }

    //null if the text is not made of complete bytes
    private static byte[] parseHex(String text) {
        if (text.isEmpty() || text.length() % 2 != 0) return null;
        byte[] bytes = new byte[text.length() / 2];
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            //Character.digit() alone also accepts digits of other scripts
            int digit = c < 128 ? Character.digit(c, 16) : -1;
            if (digit < 0) return null;
            bytes[i / 2] = (byte) (bytes[i / 2] << 4 | digit);
        }
        return bytes;
    }

    //Removes the ISO-TP bytes and everything after the announced length. Null if a frame is missing.
    private static byte[] reassemble(byte[] raw) {

        final int frameBytes = FRAME_DIGITS / 2;
        int type = (raw[0] & 0xF0) >> 4;

        //single frame
        if (type == 0) {
            int length = raw[0] & 0x0F;
            if (length == 0 || length >= frameBytes || raw.length < 1 + length) return null;
            byte[] data = new byte[length];
            System.arraycopy(raw, 1, data, 0, length);
            return data;
        }

        //first frame, then consecutive frames
        if (type != 1 || raw.length < frameBytes) return null;
        int length = (raw[0] & 0x0F) << 8 | (raw[1] & 0xFF);
        if (length < frameBytes) return null;

        byte[] data = new byte[length];
        int filled = frameBytes - 2;
        System.arraycopy(raw, 2, data, 0, filled);

        int position = frameBytes;
        for (int sequence = 1; filled < length; sequence++) {
            int count = Math.min(frameBytes - 1, length - filled);
            if (raw.length < position + 1 + count) return null;
            if ((raw[position] & 0xFF) != (0x20 | sequence & 0x0F)) return null;
            System.arraycopy(raw, position + 1, data, filled, count);
            filled += count;
            position += frameBytes;
        }
        return data;
    }

    //number of bytes including service and identifier
    int length() {
        return data.length;
    }

    boolean contains(int firstByte, int bitOffset, int bitCount) {
        return firstByte >= 1 && bitOffset >= 0 && bitCount >= 1 && bitCount <= 32
                && (firstByte - 1) * 8 + bitOffset + bitCount <= data.length * 8;
    }

    /**
     * @param firstByte counted from 1
     * @param bitOffset counted from the most significant bit of the first byte (0 to 7 is usual)
     * @param bitCount  1 to 32
     * @throws IllegalArgumentException if the field is not inside of the response, see contains()
     */
    long unsigned(int firstByte, int bitOffset, int bitCount) {
        if (!contains(firstByte, bitOffset, bitCount)) throw new IllegalArgumentException("No such field");
        int start = (firstByte - 1) * 8 + bitOffset;
        long value = 0;
        for (int bit = start; bit < start + bitCount; bit++) {
            value = value << 1 | (data[bit / 8] >> (7 - bit % 8) & 1);
        }
        return value;
    }

    //the same as unsigned(), but in two's complement
    long signed(int firstByte, int bitOffset, int bitCount) {
        int unused = 64 - bitCount;
        return unsigned(firstByte, bitOffset, bitCount) << unused >> unused;
    }
}
