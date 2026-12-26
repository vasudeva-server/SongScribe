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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.ui.edit.EditModeManager;

/**
 * Owns the hover-preview overlays. Static like the rest of the preview subsystem's state: only
 * one line across all hosts can carry the preview at a time.
 */
final class PreviewOverlayRegistry {

    /** Null before a host has installed one (headless converters never do). */
    @Nullable
    private static PreviewElementOverlay overlay = null;

    /** Null before a host has installed one. */
    @Nullable
    private static GraceGlissandoPreviewOverlay graceGlissandoOverlay = null;

    private PreviewOverlayRegistry() {
    }

    /**
     * Exactly one of each exists for the host's lifetime; none is recreated, only retargeted.
     */
    static void install(OverlayHost host) {
        overlay = new PreviewElementOverlay(host);
        graceGlissandoOverlay = new GraceGlissandoPreviewOverlay(host);

        for (var installed : installed()) {
            host.addOverlay(installed);
        }
    }

    /**
     * Call whenever anything the renderers read has changed. Each overlay's own gate decides
     * whether it is visible, so the caller need not know which one applies.
     */
    static void previewDidChange() {
        EditModeManager.getGraceModeManager().previewDidChange();

        var previewLine = PreviewElementManager.getCurrentInsertionLine();

        for (var installed : installed()) {
            installed.previewDidChange(previewLine);
        }
    }

    /**
     * Empty before {@link #install}. They are created and cleared together.
     */
    private static List<RecordedInkOverlay> installed() {
        if (overlay == null || graceGlissandoOverlay == null) {
            return List.of();
        }

        return List.of(overlay, graceGlissandoOverlay);
    }

    /**
     * For a preview element that was replaced or redecorated. The preview is placed again under
     * the pointer before the overlays record it, because the insertion index and staff position
     * last tracked can be stale, and only a placed preview is reported to the status bar.
     */
    static void previewTypeDidChange() {
        // First, so that nothing the restore runs can read the place that the old element gave the
        // host of a grace note.
        EditModeManager.getGraceModeManager().previewDidChange();
        PreviewElementManager.restorePreviewElement(PreviewElementManager.getCurrentMouseLine());
        previewDidChange();
    }

    /**
     * Only legal when the glyphs the renderers would emit are unchanged and just the insertion X
     * moved. Never while a grace note awaits its host, whose slot is fixed.
     */
    static void previewDidMove() {
        var previewLine = PreviewElementManager.getCurrentInsertionLine();

        if (overlay != null) {
            overlay.previewDidMove(previewLine);
        }
    }

    /** Null before {@link #install}. */
    static @Nullable PreviewElementOverlay getOverlay() {
        return overlay;
    }
}
