/**
 * Draws a staff line, its elements and its marks. A renderer of one staff element, and a member that
 * says so, paints in the color that the caller set. Every other renderer chooses the color of what it
 * draws, and leaves the color of the graphics as it found it.
 * <p>
 * A graphics that a member takes is scaled to staff spaces, and a member that needs more of it says so.
 */
@NullMarked
package songscribe.ui.renderer;

import org.jspecify.annotations.NullMarked;
