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

package songscribe.e2e;

import java.net.URISyntaxException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import songscribe.Fixtures;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which file an opened song saves to, by the clause on the save format in the contract of
 * {@link songscribe.ui.component.ScoreView#openFile}.
 */
class OpenFileTest extends E2ETest {

    @AfterEach
    void forgetTheOpenFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAnOpenedLegacyFileHasNoFileOfItsOwn() throws URISyntaxException {
        score.newSong();
        var legacyFile = Fixtures.legacyFile(SongFixture.ATTACHMENTS_ON_BAR_AND_BREATH_MARK.fileName());

        app.openFile(legacyFile);

        assertThat(app.currentFile()).as("a save cannot write over the legacy file").isNull();
    }

    @Test
    void testAnOpenedMusicXmlFileIsTheFileItSavesTo() throws URISyntaxException {
        score.newSong();
        var musicXmlFile = Fixtures.file(SongFixture.THREE_NOTES.fileName());

        app.openFile(musicXmlFile);

        assertThat(app.currentFile()).as("a save writes to the opened file").isEqualTo(musicXmlFile);
    }
}
