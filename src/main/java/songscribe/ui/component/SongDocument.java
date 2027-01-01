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
import java.io.IOException;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ChangeReport;
import songscribe.dom.PageSetup;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongLoad;
import songscribe.error.RuntimeError;
import songscribe.io.SongFileWriter;
import songscribe.io.SongFormat;
import songscribe.lint.LintReport;
import songscribe.lint.Linter;
import songscribe.message.MessageCenter;
import songscribe.message.notification.DocumentWasSavedNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.undo.UndoHistory;

/**
 * One open song, with everything that is true of it only while it is open.
 *
 * <p>EDT only, by contract; no synchronization.
 */
public final class SongDocument {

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
     * @param loaded a song that is not yet open for editing
     * @param file   the file that a save writes, or {@code null} when the user must choose one
     */
    public SongDocument(SongLoad.LoadedSong loaded, @Nullable File file, MessageCenter messageCenter) {
        loadReport = loaded.report();
        this.file = file;
        undoHistory = new UndoHistory(loadReport, messageCenter);
        song = loaded.openForEditing(undoHistory);
        linter = new Linter(song);
    }

    private SongDocument(PageSetup pageSetup, MessageCenter messageCenter) {
        loadReport = ChangeReport.EMPTY;
        file = null;
        undoHistory = new UndoHistory(loadReport, messageCenter);
        song = new Song(pageSetup, undoHistory);
        linter = new Linter(song);
    }

    public static SongDocument blank(MessageCenter messageCenter) {
        return new SongDocument(PageSetup.ofNewSong(Prefs.get(PrefsKey.PAGE_SIZE)), messageCenter);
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

    public boolean canRevertToSaved() {
        return file != null && undoHistory.isModified();
    }

    public File requireFile() {
        if (file == null) {
            throw RuntimeError.exit("the document has no file");
        }

        return file;
    }

    /** The name of the file without its extension, or the name of an untitled song. */
    public String displayName() {
        if (file == null) {
            return Strings.DOCUMENT_UNTITLED.get();
        }

        return SongFormat.nameWithoutExtension(file);
    }

    /** Has no extension. */
    public String suggestedFileName() {
        return file == null ? song.getMetadata().suggestedFileName() : displayName();
    }

    /**
     * @throws IOException when {@code savedFile} cannot be written; {@link #getFile()} and the modified
     *     state of the song are then unchanged
     * @effects {@link #getFile()} is {@code savedFile}, and the song is unmodified
     * @effects posts one {@link DocumentWasSavedNotification}, whose subscribers already read
     *     {@code savedFile} from {@link #getFile()}
     */
    public void saveTo(File savedFile) throws IOException {
        SongFileWriter.write(song, savedFile);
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

    public LintReport getLintReport() {
        return linter.getReport(activeScript);
    }

    /**
     * @return {@code true} on the first call for this document only, so that the user is told one
     *     time that a line of the song is too long for the page
     */
    public boolean claimOverflowWarning() {
        if (overflowWarningShown) {
            return false;
        }

        overflowWarningShown = true;

        return true;
    }
}
