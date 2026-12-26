package ai.wanaku.core.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * A utility class that provides a way to retrieve Wanaku current version
 */
public final class VersionHelper {

    /**
     * The current version of this library, loaded from the filtered "version.txt" resource.
     */
    public static final String VERSION;

    /**
     * The abbreviated commit hash this build was made from, or {@code null} when it is not available.
     */
    public static final String COMMIT;

    /**
     * The version to show to users: the plain version for releases, the version followed by the
     * commit hash for snapshot builds.
     */
    public static final String VERSION_STRING;

    private static final String VERSION_RESOURCE = "/ai/wanaku/core/util/version.txt";
    private static final String GIT_PROPERTIES_RESOURCE = "/git.properties";
    private static final String COMMIT_PROPERTY = "git.commit.id.abbrev";

    static {
        VERSION = initVersion();
        COMMIT = initCommit();
        VERSION_STRING = initVersionString();
    }

    /**
     * Private constructor to prevent instantiation and ensure this class is used as a utility.
     */
    private VersionHelper() {}

    /**
     * Initializes and returns the version string by reading the filtered "version.txt" resource.
     *
     * @return The current version of this library.
     */
    private static String initVersion() {
        try (InputStream stream = VersionHelper.class.getResourceAsStream(VERSION_RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException(VERSION_RESOURCE + " not found on classpath");
            }
            byte[] bytes = stream.readAllBytes();
            return new String(bytes, StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Reads the commit hash from the "git.properties" generated at build time.
     *
     * @return The abbreviated commit hash, or {@code null} when the build did not generate it.
     */
    private static String initCommit() {
        try (InputStream stream = VersionHelper.class.getResourceAsStream(GIT_PROPERTIES_RESOURCE)) {
            if (stream == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(stream);
            String commit = properties.getProperty(COMMIT_PROPERTY);
            return commit == null || commit.isBlank() ? null : commit;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static String initVersionString() {
        if (COMMIT != null && VERSION.endsWith("-SNAPSHOT")) {
            return VERSION + " (" + COMMIT + ")";
        }
        return VERSION;
    }
}
