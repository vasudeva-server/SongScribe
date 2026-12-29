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

package songscribe.ui.component;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.UnitTest;
import songscribe.dom.Ss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SongDocumentTest extends UnitTest {

    @Test
    void testSaveToThatWritesTheSongMakesThatFileTheFileOfTheDocument(@TempDir Path directory) throws IOException {
        var document = SongDocument.blank();
        var file = directory.resolve("saved.musicxml").toFile();
        modify(document);

        document.saveTo(file);

        assertThat(file).isFile();
        assertThat(document.getFile()).isEqualTo(file);
        assertThat(document.getUndoHistory().isModified()).isFalse();
    }

    @Test
    void testSaveToThatFailsKeepsTheFileOfTheDocument(@TempDir Path directory) throws IOException {
        var document = SongDocument.blank();
        var file = directory.resolve("saved.musicxml").toFile();
        document.saveTo(file);
        var unwritable = directory.resolve("missing").resolve("other.musicxml").toFile();
        modify(document);

        assertThatThrownBy(() -> document.saveTo(unwritable)).isInstanceOf(IOException.class);
        assertThat(document.getFile()).isEqualTo(file);
        assertThat(document.getUndoHistory().isModified()).isTrue();
    }

    private static void modify(SongDocument document) {
        var song = document.getSong();
        song.withModification(() -> song.setRowHeightAdjustmentSs(new Ss(1)));
    }
}
