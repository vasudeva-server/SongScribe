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

import songscribe.dom.NoteElement;
import songscribe.layout.Beaming;
import songscribe.layout.SlideLayout;
import songscribe.ui.component.ScoreView;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.renderer.DisplayList;
import songscribe.ui.renderer.SlideRenderer;

/**
 * The preview of the glissando from a grace note that waits for its host to the host note that the
 * user is placing.
 */
public final class GraceGlissandoPreviewOverlay extends RecordedInkOverlay {

    GraceGlissandoPreviewOverlay(ScoreView scoreView, PreviewElementManager previewManager) {
        super(scoreView, previewManager);
    }

    @Override
    protected @Nullable InkSource inkSource(LineComponent line) {
        var shownPreview = previewManager.shownPreviewOn(line);

        // The preview a grace note awaits is its host note, so a preview element of any other
        // class means there is nothing to connect to.
        if (shownPreview == null || !(shownPreview.element() instanceof NoteElement hostNote)) {
            return null;
        }

        var hostPreview = EditModeManager.getGraceEntry().hostPreviewOn(line);

        if (hostPreview == null) {
            return null;
        }

        // The glissando is drawn at the X of its notes, so the recording is already in place.
        return new InkSource(0, () -> {
            // A preview element is not on the line, so no beam can span it.
            var hostAnchors = SlideLayout.NoteAnchors.of(hostNote, hostPreview.hostXSs(), Beaming.UNBEAMED);

            return DisplayList.record(g2 -> SlideRenderer.renderPreviewGlissandoTo(
                line.buildInvariants(), hostPreview.graceIndex(), hostAnchors, g2));
        });
    }
}
