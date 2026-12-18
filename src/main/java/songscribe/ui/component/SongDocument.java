/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui.component;

import java.io.File;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ChangeReport;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.error.RuntimeError;
import songscribe.layout.PageModel;
import songscribe.lifecycle.Disposable;
import songscribe.lint.LintReport;
import songscribe.lint.Linter;
import songscribe.undo.UndoHistory;

/**
 * One open song, with everything that is true of it only while it is open: its file, its undo
 * history, its lint report and the script it is shown in.
 *
 * <p>EDT only, by contract; no synchronization.
 *
 * <p>The undo history takes a step from every edit that any song delivers until the document is
 * disposed, so whoever replaces a document disposes it before the next edit.
 */
public final class SongDocument implements Disposable {

    private final Song song;

    private final ChangeReport loadReport;

    private @Nullable File file;

    private final UndoHistory undoHistory;

    // Deliberately not persisted: which script a reader last looked at is a property of the
    // session, not of the song.
    private Script activeScript = Script.LATIN;

    private final Linter linter;

    private boolean overflowWarningShown = false;

    /**
     * @param loadReport what the load of the song changed, or {@link ChangeReport#EMPTY} for a song
     *                   that no file holds
     * @param file       the file that a save writes, or {@code null} when the user must choose one
     */
    public SongDocument(Song song, ChangeReport loadReport, @Nullable File file) {
        this.song = song;
        this.loadReport = loadReport;
        this.file = file;
        undoHistory = new UndoHistory(loadReport);
        linter = new Linter(song);
    }

    public static SongDocument blank() {
        return new SongDocument(new Song(PageModel.getDefaultLineWidthSs()), ChangeReport.EMPTY, null);
    }

    @Override
    public void dispose() {
        undoHistory.dispose();
    }

    public Song getSong() {
        return song;
    }

    public ChangeReport getLoadReport() {
        return loadReport;
    }

    /** {@code null} when no file holds the song in the format that a save writes. */
    public @Nullable File getFile() {
        return file;
    }

    /**
     * For a caller already inside a precondition that guarantees a file holds the song.
     */
    public File requireFile() {
        if (file == null) {
            throw RuntimeError.exit("the document has no file");
        }

        return file;
    }

    /** Call after the song is written to {@code savedFile}, which is then the file of the document. */
    public void markSavedTo(File savedFile) {
        // Before the history posts the save, because the title and Revert to Saved read the file then.
        file = savedFile;
        undoHistory.markSaved();
    }

    public UndoHistory getUndoHistory() {
        return undoHistory;
    }

    public Script getActiveScript() {
        return activeScript;
    }

    void setActiveScript(Script activeScript) {
        this.activeScript = activeScript;
    }

    /** The same instance until the song or the shown script changes. */
    public LintReport getLintReport() {
        return linter.getReport(activeScript);
    }

    /** Whether the user was told that a line of this song is too long for the page. */
    public boolean isOverflowWarningShown() {
        return overflowWarningShown;
    }

    public void setOverflowWarningShown(boolean overflowWarningShown) {
        this.overflowWarningShown = overflowWarningShown;
    }
}
