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

import java.awt.Graphics2D;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.smufl.BBox;
import songscribe.ui.renderer.DisplayList;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Shared base for the preview overlays that obtain their ink by <b>recording the real renderers</b>
 * rather than composing it by hand: the hover preview element and the two slide previews.
 * <p>
 * Bounds are the union of the recorded {@link DisplayList} and painting is a replay of it, so
 * the two can never disagree.
 *
 * <h2>Staleness</h2>
 * The ink is recorded one time and replayed until {@link #markInkStale()}. Call that when something
 * the renderers read has changed. A new origin X alone needs no new recording.
 */
public abstract class RecordedInkOverlay extends LineOverlayComponent {

    /** Null while the ink is stale. */
    private @Nullable DisplayList recording = null;

    /** Where the current bounds are placed. */
    private double originXSs = 0;

    /**
     * @param originXSs where the origin of the recording goes, from the origin of the line
     * @param recorder  runs only while the ink is stale
     */
    protected record InkSource(double originXSs, Supplier<DisplayList> recorder) {
    }

    protected RecordedInkOverlay(OverlayHost host) {
        super(host);
    }

    /**
     * Hides the overlay when {@code line} is null. Call whenever anything the renderers read has
     * changed.
     */
    void previewDidChange(@Nullable LineComponent line) {
        markInkStale();
        setTargetLine(line);
        inkDidChange();
    }

    @Override
    public void retarget() {
        // The line components were recreated, so both the target and the recorded ink refer to a
        // layout that no longer exists.
        markInkStale();
        setTargetLine(PreviewElementManager.getCurrentInsertionLine());

        // Not merely setTargetLine: when the manager still points at the same component the
        // setter returns early, and the unchanged-position early-out in updateBounds would then
        // keep the ink recorded against the discarded layout.
        inkDidChange();
    }

    protected final void markInkStale() {
        recording = null;
    }

    /** Null when there is nothing to show on {@code line}, which hides the overlay. */
    protected abstract @Nullable InkSource inkSource(LineComponent line);

    @Override
    protected final @Nullable BBox getInkBoundsSs(LineComponent line) {
        var source = inkSource(line);

        if (source == null) {
            return null;
        }

        var current = recording;

        if (current == null) {
            current = source.recorder().get();
            recording = current;
        }

        originXSs = source.originXSs();
        var inkSs = current.inkBoundsSs();

        return inkSs == null ? null : inkSs.translateXSs(originXSs);
    }

    @Override
    protected final void renderOverlay(Graphics2D g2) {
        if (recording == null) {
            throw new IllegalStateException("The overlay is painted with no recorded ink");
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.translate(originXSs, 0);
            recording.replay(g2, ScoreColors.getPreviewElementColor());
        }
    }
}
