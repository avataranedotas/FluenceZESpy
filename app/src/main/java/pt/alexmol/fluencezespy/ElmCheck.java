package pt.alexmol.fluencezespy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Asks an ELM327 for its version and its supply voltage. Sends nothing to the car and changes no setting
 * of the ELM327.
 *
 * Uses no Android classes, so that it also runs in the unit tests.
 */
class ElmCheck {

    private static final Pattern VERSION = Pattern.compile("ELM327 v\\d{1,3}\\.\\d{1,3}[a-z]?", Pattern.CASE_INSENSITIVE);
    private static final Pattern VOLTAGE = Pattern.compile("(\\d{1,2}\\.\\d)\\d?V", Pattern.CASE_INSENSITIVE);

    //null if the device was connected but did not answer like an ELM327
    final String version;
    //in V, null if unknown
    final String voltage;

    private ElmCheck(String version, String voltage) {
        this.version = version;
        this.voltage = voltage;
    }

    //see step 20 of BTELMAsyncTask
    boolean isSupported() {
        return version != null && BTELMAsyncTask.isVersion(version, 1, 4);
    }

    //Connects and closes the transport again. Blocks, another thread can abort it with transport.close().
    static ElmCheck run(ElmTransport transport) throws IOException {
        try {
            transport.connect();
            InputStream in = transport.getInputStream();
            OutputStream out = transport.getOutputStream();

            //ends a monitor mode that is still running
            out.write(0);
            read(in, 300, false);

            String version = find(VERSION, ask(in, out, "ati"), 0);
            //the first answer may get lost after connecting
            if (version == null) version = find(VERSION, ask(in, out, "ati"), 0);
            String voltage = version == null ? null : find(VOLTAGE, ask(in, out, "atrv"), 1);
            return new ElmCheck(version, voltage);
        }
        finally {
            transport.close();
        }
    }

    private static String ask(InputStream in, OutputStream out, String command) throws IOException {
        out.write((command + "\r").getBytes(StandardCharsets.US_ASCII));
        return read(in, 2000, true);
    }

    //for the given time, or up to the prompt
    private static String read(InputStream in, int millis, boolean untilPrompt) throws IOException {
        StringBuilder text = new StringBuilder();
        long start = System.nanoTime();
        while (System.nanoTime() - start < millis * 1000000L) {
            while (in.available() > 0) {
                int data = in.read();
                if (data == '>' && untilPrompt) return text.toString();
                if (data > 0) text.append((char) data);
            }
            try {
                Thread.sleep(5);
            }
            catch (InterruptedException e) {
                throw new IOException("Interrupted");
            }
        }
        return text.toString();
    }

    private static String find(Pattern pattern, String text, int group) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(group) : null;
    }
}
