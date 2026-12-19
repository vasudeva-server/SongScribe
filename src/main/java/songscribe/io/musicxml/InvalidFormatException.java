package songscribe.io.musicxml;

import org.xml.sax.SAXException;

/**
 * Thrown when a document cannot be read as this program's format: it breaks the MusicXML
 * schema SongScribe implements, or states, in valid MusicXML, something SongScribe cannot
 * represent.
 *
 * <p>{@link #detail()} reaches the user, so each throw site states a distinct one.
 */
public final class InvalidFormatException extends SAXException {

    private final String detail;

    InvalidFormatException(String detail) {
        super("Invalid MusicXML format: " + detail);
        this.detail = detail;
    }

    public String detail() {
        return detail;
    }
}
