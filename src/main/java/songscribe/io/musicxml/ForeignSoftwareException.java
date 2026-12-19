package songscribe.io.musicxml;

import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

/**
 * Thrown when the document's {@code <software>} provenance tag is missing,
 * blank, or does not identify SongScribe.
 */
public final class ForeignSoftwareException extends SAXException {

    @Nullable
    private final String software;

    ForeignSoftwareException(@Nullable String software) {
        super("File was not created by SongScribe (software: " + software + ')');
        this.software = software;
    }

    /** {@code null} when the document has no {@code <software>} element. */
    @Nullable
    public String software() {
        return software;
    }
}
