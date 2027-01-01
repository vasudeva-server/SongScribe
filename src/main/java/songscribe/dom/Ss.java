package songscribe.dom;

/**
 * A distance in staff spaces, the zoom- and device-independent layout unit. Convert to pixels
 * only at a view boundary, through a {@link songscribe.ui.ViewScale}, which yields a
 * {@link ViewPx}.
 */
public record Ss(double value) {

    public static final double LIMIT_TOLERANCE_SS = 1e-6;

    /**
     * The tolerance absorbs the rounding of a sum or a conversion, so that a distance that meets the
     * limit exactly is never refused.
     *
     * @return true also when this distance is less than {@code other} by no more than
     *     {@value #LIMIT_TOLERANCE_SS} staff spaces
     */
    public boolean isAtLeast(Ss other) {
        return value >= other.value - LIMIT_TOLERANCE_SS;
    }
}
