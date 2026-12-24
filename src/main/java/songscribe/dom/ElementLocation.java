package songscribe.dom;

import java.util.Comparator;

/**
 * Absence is expressed by a null reference to an {@code ElementLocation}, never by a sentinel
 * value here.
 */
public record ElementLocation(int lineIndex, int elementIndex) implements ReportedPlace {

    public static final ElementLocation SONG_START = new ElementLocation(0, 0);

    /** By line, then by element within the line. */
    public static final Comparator<ElementLocation> SONG_ORDER =
        Comparator.comparingInt(ElementLocation::lineIndex).thenComparingInt(ElementLocation::elementIndex);

    @Override
    public int firstLineIndex() {
        return lineIndex;
    }

    /** The line as a person counts it, from 1. */
    public int lineNumber() {
        return lineIndex + 1;
    }

    /** The element within its line as a person counts it, from 1. */
    public int elementNumber() {
        return elementIndex + 1;
    }
}
