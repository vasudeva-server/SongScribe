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
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.DisplayList;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Base class for the preview overlays whose ink is what the real renderers draw, recorded as a
 * {@link DisplayList}.
 *
 * <h2>Staleness</h2>
 * The ink is recorded one time and replayed until {@link #markInkStale()}. Call that when something
 * the renderers read has changed. A new origin X alone needs no new recording.
 */
public abstract class RecordedInkOverlay extends LineOverlayComponent {

    /** Null while the ink is stale. */
    private @Nullable DisplayList recording = null;

    /**
     * What an overlay shows, and where.
     *
     * @param originXSs where the origin of the recording goes, from the origin of the line
     * @param recorder  runs only while the ink is stale
     */
    protected record InkSource(double originXSs, Supplier<DisplayList> recorder) {
    }

    protected RecordedInkOverlay(ScoreView host) {
        super(host);
    }

    /**
     * Hides the overlay when {@code line} is null. Call whenever anything the renderers read has
     * changed.
     */
    void previewDidChange(@Nullable LineComponent line) {
        markInkStale();
        showOn(line);
    }

    /**
     * Called after the line components are recreated, so an overlay recovers without waiting for
     * a mouse-motion event.
     */
    public void retarget() {
        // The line components were recreated, so both the target and the recorded ink refer to a
        // layout that no longer exists.
        markInkStale();
        showOn(PreviewElementManager.getCurrentInsertionLine());
    }

    protected void markInkStale() {
        recording = null;
    }

    /** Null when there is nothing to show on {@code line}, which hides the overlay. */
    protected abstract @Nullable InkSource inkSource(LineComponent line);

    @Override
    protected final @Nullable PlacedInk placedInk(LineComponent line) {
        var source = inkSource(line);

        if (source == null) {
            return null;
        }

        var current = recording;

        if (current == null) {
            current = source.recorder().get();
            recording = current;
        }

        var inkSs = current.inkBoundsSs();

        if (inkSs == null) {
            return null;
        }

        var originXSs = source.originXSs();

        return new ReplayedInk(current, originXSs, inkSs.translateXSs(originXSs));
    }

    private record ReplayedInk(DisplayList recording, double originXSs, BBox boundsSs) implements PlacedInk {

        @Override
        public void paint(Graphics2D g2) {
            try (var _ = GraphicsState.save(g2)) {
                g2.translate(originXSs, 0);
                recording.replay(g2, ScoreColors.getPreviewElementColor());
            }
        }
    }
}
