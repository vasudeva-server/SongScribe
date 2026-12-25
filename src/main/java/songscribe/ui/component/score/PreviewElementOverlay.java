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

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementWrite;
import songscribe.dom.NoteElement;
import songscribe.ui.renderer.ArticulationRenderer;
import songscribe.ui.renderer.DisplayList;
import songscribe.ui.renderer.ScoreColors;
import songscribe.ui.renderer.StaffElementRenderer;

/**
 * The hover preview element — the ghost note, rest, barline or breath mark that shows what a
 * click would place, drawn in {@link ScoreColors#getPreviewElementColor()}.
 *
 * <h2>Record once, replay many</h2>
 * The list is recorded with the element's X override set to <b>zero</b>; the actual X is applied
 * as a translate at bounds and paint time. A move must not rebuild the list: only a change of
 * the drawn glyphs does. {@link PreviewElementManager} drives the two cases through
 * {@link #previewDidMove} and {@link #previewDidChange}.
 *
 * <h2>Slide placeholders</h2>
 * A slide tool's placeholder has no note head; the slide preview components draw for it, so
 * {@link PreviewElementManager#shownPreviewOn} reports this overlay as hidden.
 */
public final class PreviewElementOverlay extends RecordedInkOverlay {

    PreviewElementOverlay(OverlayHost host) {
        super(host);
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

        setTargetLine(line);
        inkDidChange();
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
     * Grace mode uses the locked X, which already accounts for grace-note spacing. Otherwise the
     * insertion calculation is fed the manager's last tracked mouse X, not
     * {@code getMousePosition()}, which Swing can return null from during a repaint and would
     * break snap-to-terminal.
     *
     * <p>Null in grace mode with no locked X.
     */
    private static @Nullable Double calculateElementXSs(
        LineComponent line, PreviewElementManager.ShownPreview preview
    ) {
        if (line.isGraceModeInProgress()) {
            return line.getGraceModeLockedXSs();
        }

        return preview.layoutResult().previewXSs(
            preview.hover().insertionIndex(),
            PreviewElementManager.getCurrentMouseXSs(),
            preview.element());
    }

    /**
     * The X override is zero but still <em>set</em>: sub-renderers detect preview rendering
     * through {@code hasOverrideElementX()} and would otherwise look the preview element up in
     * the layout, where it does not exist.
     */
    private static DisplayList recordPreviewElement(
        LineComponent line, PreviewElementManager.ShownPreview preview
    ) {
        // A renderer draws the preview and never moves it, so the preview is drawn at the hover
        // from a copy.
        var positioned = preview.element() instanceof NoteElement previewNote
            ? new ElementWrite.SetStaffPosition(preview.hover().staffPosition()).applied(previewNote)
            : preview.element();
        var invariants = line.previewInvariants();
        var frame = line.gracePreviewLineFrame().withElement(null, 0);

        return DisplayList.record(g2 -> {
            StaffElementRenderer.getInstance().render(invariants, frame, positioned, g2);

            // The override X remains set, so the articulation renderer places itself against the
            // same origin as the note head.
            if (positioned instanceof NoteElement note && !note.getArticulations().isEmpty()) {
                ArticulationRenderer.getInstance().render(invariants, frame, note, g2);
            }
        });
    }
}
