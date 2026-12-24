package pt.alexmol.fluencezespy;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * The traffic with the ELM327 as text, one line per command or line of an answer:
 *
 * <pre>
 * 10:45:46.784 > 0322200E      sent
 * 10:45:46.801 < 0462200E40    received
 * 10:45:46.802 < >             received prompt
 * 10:45:46.900 # message       note of the app
 * </pre>
 *
 * The digits of the vehicle identification number are replaced by x. It is written if "Diagnostic
 * data" is on in the settings, see BTELMAsyncTask.createTransport(). A failure to write ends the log,
 * never the connection.
 *
 * Except for isEnabled() it uses no Android classes, so that it also runs in the unit tests. May be
 * used from any thread.
 */
class ElmTrafficLog {

    //for users it is an option, for tests at the car it should not be forgotten
    static final boolean ON_BY_DEFAULT = BuildConfig.DEBUG;
    static final String SETTING = "trafficlogon";
    static final String DIRECTORY = "elm-logs";

    //for the files of one prefix, the oldest ones are deleted
    private static final long MAX_TOTAL_BYTES = 100L * 1024 * 1024;

    private static final String VIN_REQUEST = "022181";

    private final SimpleDateFormat time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    //all below guarded by this
    private Writer writer;                  //null after the end
    private final StringBuilder line = new StringBuilder(); //received, without line end so far
    private boolean continued = false;      //the start of the line is already written
    private boolean vin = false;            //from the request for the VIN to the next prompt

    static boolean isEnabled(Context context) {
        return context.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0)
                .getBoolean(SETTING, ON_BY_DEFAULT);
    }

    ElmTrafficLog(Writer writer) {
        this.writer = writer;
    }

    /**
     * Starts a new file.
     *
     * @param prefix start of the file name, the size limit applies to all files with it
     */
    static ElmTrafficLog create(File directory, String prefix) throws IOException {
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("No directory " + directory);
        deleteOldest(directory, prefix, MAX_TOTAL_BYTES);
        String date = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File file = new File(directory, prefix + date + ".txt");
        return new ElmTrafficLog(new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8));
    }

    static void deleteOldest(File directory, String prefix, long maxBytes) {
        String[] names = directory.list();
        if (names == null) return;
        //the date in the name sorts them, newest last
        Arrays.sort(names);
        long total = 0;
        for (int i = names.length - 1; i >= 0; i--) {
            if (!names[i].startsWith(prefix)) continue;
            File file = new File(directory, names[i]);
            total += file.length();
            if (total > maxBytes) file.delete();
        }
    }


    synchronized void sent(String data) {
        endLine(true);
        String command = data.endsWith("\r") ? data.substring(0, data.length() - 1) : data;
        //the number of expected lines may follow
        if (command.startsWith(VIN_REQUEST)) vin = true;
        write('>', printable(command));
    }

    synchronized void received(int data) {
        if (data == '\r' || data == '\n') endLine(false);
        else if (data == '>') {
            endLine(false);
            write('<', ">");
            vin = false;
        }
        else line.append((char) data);
    }

    synchronized void note(String text) {
        write('#', printable(text));
    }

    synchronized void close() {
        endLine(true);
        if (writer == null) return;
        try {
            writer.close();
        }
        catch (IOException e) {
            e.printStackTrace();
        }
        writer = null;
    }


    private void endLine(boolean incomplete) {
        if (line.length() > 0) {
            String text = line.toString();
            line.setLength(0);
            if (vin) text = maskVin(text, continued);
            write('<', printable(text) + (incomplete ? " (incomplete)" : ""));
            continued = incomplete;
        }
        else if (!incomplete) continued = false;
    }

    //Leaves the service and the frame numbers, negative responses and messages like NO DATA
    private static String maskVin(String text, boolean continued) {
        if (!continued && (text.startsWith("037F21") || !text.matches(".*[0-9].*"))) return text;
        int keep = 0;
        if (!continued && text.matches("10..6181.*")) keep = 8;
        else if (!continued && text.matches("2[0-9A-F].*")) keep = 2;
        return text.substring(0, keep) + text.substring(keep).replaceAll("[0-9A-Fa-f]", "x");
    }

    private static String printable(String text) {
        StringBuilder result = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c < ' ' || c == 0x7F) result.append(String.format(Locale.US, "\\x%02X", (int) c));
            else result.append(c);
        }
        return result.toString();
    }

    private void write(char kind, String text) {
        if (writer == null) return;
        try {
            writer.write(time.format(new Date()) + " " + kind + " " + text + "\n");
            //nothing may be missing after a crash
            writer.flush();
        }
        catch (IOException e) {
            e.printStackTrace();
            writer = null;
        }
    }
}
