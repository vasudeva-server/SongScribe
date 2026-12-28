/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component.score;

import java.awt.Cursor;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.layout.LayoutElementMemo;
import songscribe.layout.PreviewPlacement;
import songscribe.ui.component.ScoreView;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.renderer.ArticulationRenderer;
import songscribe.ui.renderer.DisplayList;
import songscribe.ui.renderer.ElementFrame;
import songscribe.ui.renderer.ScoreColors;
import songscribe.ui.renderer.StaffElementRenderer;

/**
 * The hover preview element — the ghost note, rest, barline or breath mark that shows what a
 * click would place, drawn in {@link ScoreColors#getPreviewElementColor()}.
 */
public final class PreviewElementOverlay extends RecordedInkOverlay {

    /** {@code null} when headless, where the toolkit makes no cursor. */
    private static final @Nullable Cursor HIDDEN_CURSOR = GraphicsEnvironment.isHeadless()
        ? null
        : Toolkit.getDefaultToolkit().createCustomCursor(
            new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB),
            new Point(),
            "hidden-cursor");

    private final LayoutElementMemo<PreviewPlacement> placement = new LayoutElementMemo<>();

    private boolean hidesCursor;

    PreviewElementOverlay(ScoreView host) {
        super(host);
    }

    /**
     * The constructor of the superclass calls this before the fields of this class are initialized,
     * so it can read only a field whose start value is the default.
     */
    @Override
    public void setVisible(boolean visible) {
        super.setVisible(visible);
        updateHostCursor();
    }

    /** The pointer is hidden over the score view only while this overlay also shows. */
    void setHidesCursor(boolean hides) {
        if (hides == hidesCursor) {
            return;
        }

        hidesCursor = hides;

        // Both cursors are necessary: the host covers the line, but over this overlay's ink the
        // overlay is the deepest component under the pointer, and Swing takes the cursor from it
        // even though it has no mouse listener.
        setCursor(hides ? HIDDEN_CURSOR : null);
        updateHostCursor();
    }

    private void updateHostCursor() {
        // The host is the shared ancestor of the line and this overlay. Clears to null, not the
        // default cursor, which would break inheritance for everything underneath.
        getHost().setCursor(isVisible() && hidesCursor ? HIDDEN_CURSOR : null);
    }

    @Override
    protected void markInkStale() {
        super.markInkStale();
        // The held placement measures the element as the recorded ink draws it.
        placement.invalidate();
    }

    /**
     * Use when only the insertion index moved.
     */
    void previewDidMove(@Nullable LineComponent line) {
        // A different line means different invariants (middle-line Y, layout, grace state), so
        // the ink has to be re-recorded even though the caller only saw a move.
        if (line != getTargetLine()) {
            markInkStale();
        }

        showOn(line);
    }

    @Override
    protected @Nullable InkSource inkSource(LineComponent line) {
        var preview = PreviewElementManager.shownPreviewOn(line);

        if (preview == null) {
            return null;
        }

        var elementXSs = calculateElementXSs(line, preview);

        if (elementXSs == null) {
            return null;
        }

        return new InkSource(elementXSs, () -> recordPreviewElement(line, preview));
    }

    /**
     * Null when a grace note entry is in progress and {@code line} shows no host preview.
     */
    private @Nullable Double calculateElementXSs(
        LineComponent line, PreviewElementManager.ShownPreview preview
    ) {
        var graceEntry = EditModeManager.getGraceEntry();

        if (graceEntry.isInProgress()) {
            var hostPreview = graceEntry.hostPreviewOn(line);

            return hostPreview == null ? null : hostPreview.hostXSs();
        }

        return placement.on(preview.layoutResult(), preview.element(), PreviewPlacement::new)
            .previewXSs(preview.hover().slot());
    }

    private static DisplayList recordPreviewElement(
        LineComponent line, PreviewElementManager.ShownPreview preview
    ) {
        var element = preview.element();
        var invariants = line.buildInvariants();
        var frame = new ElementFrame.Preview();

        return DisplayList.record(g2 -> {
            StaffElementRenderer.render(invariants, frame, element, g2);

            if (element instanceof NoteElement note && !note.getArticulations().isEmpty()) {
                ArticulationRenderer.render(invariants, frame, note, g2);
            }
        });
    }
}
