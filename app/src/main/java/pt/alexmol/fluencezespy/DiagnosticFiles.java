package pt.alexmol.fluencezespy;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The files of ElmTrafficLog that the user can save or share as one ZIP file. Those of the simulation are left out.
 *
 * Uses no Android classes, so that it can be tested on the JVM.
 */
final class DiagnosticFiles {

    //elm-yyyyMMdd-HHmmss.txt
    private static final Pattern NAME = Pattern.compile("elm-\\d{8}-\\d{6}\\.txt");
    private static final int DAY_START = 4;
    private static final int DAY_END = 12;
    private static final int TIME_END = 19;

    interface Progress {
        //percent: 0 to 99, called from the thread that writes, only if it has changed
        void changed(int percent);
    }

    //oldest first
    private final List<File> files;

    private DiagnosticFiles(List<File> files) {
        this.files = files;
    }

    //directory: null if the storage is not available
    static DiagnosticFiles in(File directory) {
        List<File> files = new ArrayList<>();
        File[] all = directory == null ? null : directory.listFiles();
        if (all != null) {
            for (File file : all) if (NAME.matcher(file.getName()).matches()) files.add(file);
        }
        //the date in the name sorts them
        Collections.sort(files);
        return new DiagnosticFiles(files);
    }

    //the files of the day of the newest one
    DiagnosticFiles latestDay() {
        List<File> result = new ArrayList<>();
        for (File file : files) if (day(file).equals(day(newest()))) result.add(file);
        return new DiagnosticFiles(result);
    }

    List<File> newestFirst() {
        List<File> result = new ArrayList<>(files);
        Collections.reverse(result);
        return result;
    }

    boolean isEmpty() {
        return files.isEmpty();
    }

    //like "3 files, 1.2 MB"
    String summary() {
        long bytes = size();
        String size = bytes < 100000 ? String.format(Locale.US, "%d kB", (bytes + 999) / 1000)
                : String.format(Locale.US, "%.1f MB", bytes / 1e6);
        return files.size() + (files.size() == 1 ? " file, " : " files, ") + size;
    }

    //like "23 Dec 17:31", not if it is empty
    String latestTime() {
        return name(newest());
    }

    //like "23 Dec 17:31", or the name of the file if it is not one of ElmTrafficLog
    static String name(File file) {
        String name = file.getName();
        if (!NAME.matcher(name).matches()) return name;
        return format(name.substring(DAY_START, TIME_END), "yyyyMMdd-HHmmss", "d MMM HH:mm");
    }

    //when the file was started, or last changed if it is not one of ElmTrafficLog
    static long startMillis(File file) {
        String name = file.getName();
        try {
            if (NAME.matcher(name).matches()) {
                return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                        .parse(name.substring(DAY_START, TIME_END)).getTime();
            }
        }
        catch (ParseException e) {
            //the time of the file is good enough
        }
        return file.lastModified();
    }

    //like "23 Dec 2026", not if it is empty
    String latestDate() {
        return format(day(newest()), "yyyyMMdd", "d MMM yyyy");
    }

    //with the first and the last day, not if it is empty
    String zipName() {
        String first = day(files.get(0));
        String last = day(newest());
        return "KangooZESpy-" + (first.equals(last) ? "" : first + "-") + last + ".zip";
    }

    //info: text for the additional file info.txt
    void writeZip(OutputStream output, String info, Progress progress) throws IOException {
        long total = size();
        long done = 0;
        int percent = 0;
        progress.changed(percent);
        //ZipOutputStream writes pieces of 512 bytes, too many calls for a slow storage
        ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(output, 65536));
        zip.putNextEntry(new ZipEntry("info.txt"));
        zip.write(info.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        byte[] buffer = new byte[16384];
        for (File file : files) {
            ZipEntry entry = new ZipEntry(file.getName());
            entry.setTime(file.lastModified());
            zip.putNextEntry(entry);
            try (InputStream input = new FileInputStream(file)) {
                for (int count = input.read(buffer); count >= 0; count = input.read(buffer)) {
                    zip.write(buffer, 0, count);
                    done += count;
                    int now = (int) Math.min(99, done * 100 / Math.max(1, total));
                    if (now != percent) progress.changed(now);
                    percent = now;
                }
            }
            zip.closeEntry();
        }
        zip.finish();
        zip.flush();
    }

    private long size() {
        long bytes = 0;
        for (File file : files) bytes += file.length();
        return bytes;
    }

    private File newest() {
        return files.get(files.size() - 1);
    }

    private static String day(File file) {
        return file.getName().substring(DAY_START, DAY_END);
    }

    private static String format(String date, String from, String to) {
        try {
            return new SimpleDateFormat(to, Locale.US).format(new SimpleDateFormat(from, Locale.US).parse(date));
        }
        catch (ParseException e) {
            return date;
        }
    }
}
