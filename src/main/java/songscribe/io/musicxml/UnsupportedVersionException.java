package songscribe.io.musicxml;

import org.xml.sax.SAXException;

/**
 * Thrown when a document's {@code <software>} names this program but carries a
 * version that is not semver, or one older than {@link SoftwareProvenance#MIN_VERSION}.
 */
public final class UnsupportedVersionException extends SAXException {

    private final String version;

    UnsupportedVersionException(String version) {
        super("Unsupported SongScribe version: " + version);
        this.version = version;
    }

    public String version() {
        return version;
    }
}
