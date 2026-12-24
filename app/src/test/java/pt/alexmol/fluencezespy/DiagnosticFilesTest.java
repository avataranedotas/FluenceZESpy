package pt.alexmol.fluencezespy;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DiagnosticFilesTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private void create(String name, int size) throws IOException {
        try (FileOutputStream output = new FileOutputStream(new File(folder.getRoot(), name))) {
            for (int i = 0; i < size; i++) output.write('0' + i % 10);
        }
    }

    private DiagnosticFiles files() {
        return DiagnosticFiles.in(folder.getRoot());
    }

    //names and sizes in the ZIP file
    private static String zipped(DiagnosticFiles files) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        files.writeZip(output, "info", percent -> { });
        StringBuilder result = new StringBuilder();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(output.toByteArray()))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                int size = 0;
                for (int data = zip.read(); data >= 0; data = zip.read()) size++;
                result.append(entry.getName()).append(' ').append(size).append('\n');
            }
        }
        return result.toString();
    }

    @Test
    public void nothingToSave() throws IOException {
        assertTrue(DiagnosticFiles.in(null).isEmpty());
        assertTrue(DiagnosticFiles.in(new File(folder.getRoot(), "missing")).isEmpty());
        create("simulation-20261223-161804.txt", 10);
        create("other.txt", 10);
        assertTrue(files().isEmpty());
    }

    @Test
    public void allFiles() throws IOException {
        create("elm-20261223-173103.txt", 150000);
        create("elm-20261222-080000.txt", 40000);
        create("elm-20261223-090000.txt", 20);
        create("simulation-20261224-161804.txt", 10);
        assertFalse(files().isEmpty());
        assertEquals("3 files, 0.2 MB", files().summary());
        assertEquals("23 Dec 17:31", files().latestTime());
        assertEquals("KangooZESpy-20261222-20261223.zip", files().zipName());
        assertEquals("info.txt 4\nelm-20261222-080000.txt 40000\nelm-20261223-090000.txt 20\n"
                + "elm-20261223-173103.txt 150000\n", zipped(files()));
    }

    //each write to the storage can be slow
    @Test
    public void writesLargeBlocksAndReportsTheProgress() throws IOException {
        byte[] data = new byte[300000];
        new Random(1).nextBytes(data);
        try (FileOutputStream output = new FileOutputStream(new File(folder.getRoot(), "elm-20261223-090000.txt"))) {
            output.write(data);
        }
        final int[] writes = new int[2];
        List<Integer> percents = new ArrayList<>();
        files().writeZip(new OutputStream() {
            @Override
            public void write(int value) {
                writes[0]++;
                writes[1]++;
            }

            @Override
            public void write(byte[] bytes, int offset, int length) {
                writes[0]++;
                writes[1] += length;
            }
        }, "info", percents::add);
        assertEquals(0, (int) percents.get(0));
        assertEquals(99, (int) percents.get(percents.size() - 1));
        assertTrue("" + percents, percents.size() > 5);
        for (int i = 1; i < percents.size(); i++) assertTrue(percents.get(i) > percents.get(i - 1));
        assertTrue("" + writes[1], writes[1] > 300000);
        assertTrue("" + writes[0], writes[0] <= 6);
    }

    @Test
    public void latestDay() throws IOException {
        create("elm-20261222-080000.txt", 40000);
        create("elm-20261223-090000.txt", 1001);
        assertEquals("1 file, 2 kB", files().latestDay().summary());
        assertEquals("23 Dec 2026", files().latestDay().latestDate());
        assertEquals("KangooZESpy-20261223.zip", files().latestDay().zipName());
        assertEquals("info.txt 4\nelm-20261223-090000.txt 1001\n", zipped(files().latestDay()));
    }
}
