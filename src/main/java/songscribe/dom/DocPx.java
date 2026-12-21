package songscribe.dom;

/**
 * A distance in <b>document pixels</b>: pixels at the fixed document scale
 * ({@link DocumentScale#PIXELS_PER_STAFF_SPACE}), independent of the view zoom and of the display.
 */
public record DocPx(double value) implements PixelDistance {}
