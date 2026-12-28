package pt.alexmol.fluencezespy;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A version of the app like "0.2.0-alpha.1", to find out whether a release on GitHub is newer.
 *
 * Uses no Android classes, so that it can be tested on the JVM.
 */
final class AppVersion implements Comparable<AppVersion> {

    private static final Pattern VERSION =
            Pattern.compile("v?(\\d{1,6})\\.(\\d{1,6})\\.(\\d{1,6})(?:-(alpha|beta|rc)\\.(\\d{1,6}))?");
    private static final String DEBUG_SUFFIX = "-debug";
    //in the list of the releases. The quotes inside of a text are escaped there, so this only finds the field itself.
    private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"\\\\]*)\"");

    //without the "v" of the tag
    final String name;
    private final int[] parts;

    private AppVersion(String name, int[] parts) {
        this.name = name;
        this.parts = parts;
    }

    //null if the text is not a version. The debug version counts like the normal one.
    static AppVersion parse(String text) {
        if (text == null) return null;
        if (text.endsWith(DEBUG_SUFFIX)) text = text.substring(0, text.length() - DEBUG_SUFFIX.length());
        Matcher matcher = VERSION.matcher(text);
        if (!matcher.matches()) return null;
        String stage = matcher.group(4);
        return new AppVersion(text.startsWith("v") ? text.substring(1) : text, new int[]{
                Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)),
                Integer.parseInt(matcher.group(3)), stageOrder(stage),
                stage == null ? 0 : Integer.parseInt(matcher.group(5))});
    }

    private static int stageOrder(String stage) {
        if (stage == null) return 3;
        return stage.equals("alpha") ? 0 : stage.equals("beta") ? 1 : 2;
    }

    //alpha, beta or release candidate
    boolean isPreRelease() {
        return parts[3] < 3;
    }

    @Override
    public int compareTo(AppVersion other) {
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] != other.parts[i]) return parts[i] < other.parts[i] ? -1 : 1;
        }
        return 0;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AppVersion && compareTo((AppVersion) other) == 0;
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(parts);
    }

    /**
     * The newest version in the answer of GitHub to ".../releases", null if there is none. Whether it is a
     * pre-release is taken from its name.
     */
    static AppVersion newest(String releases, boolean withPreReleases) {
        AppVersion newest = null;
        Matcher matcher = TAG.matcher(releases);
        while (matcher.find()) {
            AppVersion version = parse(matcher.group(1));
            if (version == null || version.isPreRelease() && !withPreReleases) continue;
            if (newest == null || version.compareTo(newest) > 0) newest = version;
        }
        return newest;
    }
}
