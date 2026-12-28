package pt.alexmol.fluencezespy;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ElmTrafficLogTest {

    @Test
    public void runsTheActionOnceAtTheEnd() {
        final int[] runs = {0};
        ElmTrafficLog ended = new ElmTrafficLog(new StringWriter());
        ended.onClose(() -> runs[0]++);
        ended.close();
        ended.close();
        assertEquals(1, runs[0]);
    }

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final StringWriter text = new StringWriter();
    private final ElmTrafficLog log = new ElmTrafficLog(text);

    private void receive(String data) {
        for (char c : data.toCharArray()) log.received(c);
    }

    //checks the format of the time and removes it
    private String lines() {
        StringBuilder result = new StringBuilder();
        for (String line : text.toString().split("\n")) {
            assertTrue(line, line.matches("\\d\\d:\\d\\d:\\d\\d\\.\\d{3} [<>#] .*"));
            result.append(line.substring(13)).append('\n');
        }
        return result.toString();
    }

    @Test
    public void commandsAndAnswers() {
        log.note("connected");
        log.sent("0322200E\r");
        receive("0462200E40AAAAAA\r\r>");
        log.sent("\0");
        assertEquals("# connected\n> 0322200E\n< 0462200E40AAAAAA\n< >\n> \\x00\n", lines());
    }

    @Test
    public void vinIsMasked() {
        log.sent("022181\r");
        receive("1015618156463146\r2157305A45433132\r2233343536373811\r\r>");
        log.sent("0322200E\r");
        receive("0462200E40AAAAAA\r\r>");
        assertEquals("> 022181\n< 10156181xxxxxxxx\n< 21xxxxxxxxxxxxxx\n< 22xxxxxxxxxxxxxx\n< >\n"
                + "> 0322200E\n< 0462200E40AAAAAA\n< >\n", lines());
    }

    //the number of expected lines follows the request
    @Test
    public void vinIsMaskedWithALineCount() {
        log.sent("0221814\r");
        receive("1015618156463146\r2157305A45433132\r\r>");
        assertEquals("> 0221814\n< 10156181xxxxxxxx\n< 21xxxxxxxxxxxxxx\n< >\n", lines());
    }

    //the app does not wait any longer and sends the next command
    @Test
    public void lateVinIsMasked() {
        log.sent("022181\r");
        receive("1015618156463146\r21573");
        log.sent("atcra7bb\r");
        receive("05A45433132\r2233343536373811\r\r>");
        assertEquals("> 022181\n< 10156181xxxxxxxx\n< 21xxx (incomplete)\n> atcra7bb\n< xxxxxxxxxxx\n"
                + "< 22xxxxxxxxxxxxxx\n< >\n", lines());
    }

    @Test
    public void failedVinRequestIsReadable() {
        log.sent("022181\r");
        receive("NO DATA\r\r>");
        log.sent("022181\r");
        receive("037F2112AAAAAAAA\r\r>");
        assertEquals("> 022181\n< NO DATA\n< >\n> 022181\n< 037F2112AAAAAAAA\n< >\n", lines());
    }

    @Test
    public void closeWritesTheRestAndEndsTheLog() {
        receive("ELM327");
        log.close();
        log.close();
        log.note("too late");
        assertEquals("< ELM327 (incomplete)\n", lines());
    }

    @Test
    public void failingWriterIsIgnored() {
        ElmTrafficLog failing = new ElmTrafficLog(new Writer() {
            @Override
            public void write(char[] data, int offset, int length) throws IOException {
                throw new IOException("No space left");
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        failing.sent("ate0\r");
        failing.received('>');
        failing.close();
    }

    @Test
    public void createWritesAFile() throws IOException {
        File directory = new File(folder.getRoot(), "logs");
        ElmTrafficLog file = ElmTrafficLog.create(directory, "elm-");
        file.note("test");
        file.close();
        String[] names = directory.list();
        assertEquals(1, names.length);
        assertTrue(names[0], names[0].matches("elm-\\d{8}-\\d{6}\\.txt"));
        assertTrue(new File(directory, names[0]).length() > 0);
    }

    @Test
    public void oldestFilesAreDeleted() throws IOException {
        for (String name : new String[]{"elm-1.txt", "elm-2.txt", "elm-3.txt", "simulation-1.txt"}) {
            FileOutputStream out = new FileOutputStream(folder.newFile(name));
            out.write(new byte[10]);
            out.close();
        }
        ElmTrafficLog.deleteOldest(folder.getRoot(), "elm-", 20);
        String[] names = folder.getRoot().list();
        java.util.Arrays.sort(names);
        assertArrayEquals(new String[]{"elm-2.txt", "elm-3.txt", "simulation-1.txt"}, names);
    }
}
