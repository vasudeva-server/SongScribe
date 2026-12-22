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

import java.awt.geom.Rectangle2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.layout.Beaming;
import songscribe.layout.SlideLayout;
import songscribe.ui.renderer.SlideRenderer;
import songscribe.util.GraphicUtils;

/**
 * The preview of the glissando from a grace note that waits for its host to the host note that the
 * user is placing.
 */
public final class GraceGlissandoPreviewOverlay extends RecordedInkOverlay {

    GraceGlissandoPreviewOverlay(OverlayHost host) {
        super(host);
    }

    @Override
    protected @Nullable Rectangle2D getInkBoundsSs() {
        var line = getTargetLine();

        if (line == null) {
            return null;
        }

        var graceIndex = PreviewElementManager.graceHostPreviewSourceIndexOn(line);

        if (graceIndex == null) {
            return null;
        }

        var lockedXSs = line.getGraceModeLockedXSs();

        // The preview a grace note awaits is its host note, so a preview element of any other
        // class means there is nothing to connect to.
        if (!(line.getPreviewElement() instanceof NoteElement previewElement) || lockedXSs == null) {
            return null;
        }

        // previewInvariants() builds a full LineInvariants, which is wasted while the recorded ink
        // is still current.
        if (inkIsStale()) {
            var invariants = line.previewInvariants();

            if (invariants == null) {
                return null;
            }

            recorder.reset();
            GraphicUtils.setRenderingHints(recorder);

            // A preview element is not on the line, so no beam can span it.
            var hostAnchors = SlideLayout.NoteAnchors.of(previewElement, lockedXSs, Beaming.UNBEAMED);
            SlideRenderer.getInstance().renderPreviewGlissandoToPreviewElement(
                recorder, graceIndex, hostAnchors, invariants);
            setDisplayList(recorder.displayList());
        }

        return getDisplayListInkSs();
    }
}
