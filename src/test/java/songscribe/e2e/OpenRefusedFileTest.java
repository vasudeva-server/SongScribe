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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import songscribe.Strings;
import songscribe.ui.action.SaveAction;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Opening a file that SongScribe refuses: the alert the user sees, and the song that stays open
 * afterward.
 */
class OpenRefusedFileTest extends E2ETest {

    private static final String OLDER_VERSION = "3.1";

    private static final String ROOT_VERSION_ATTRIBUTE = "(<score-partwise[^>]*?version=\")[^\"]*\"";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);

    @AfterEach
    void forgetTheOpenFile() {
        app.forgetCurrentFile();
    }

    @Test
    void testAFileOfAnOlderMusicXmlVersionIsRefusedAndTheOpenSongStays(@TempDir Path directory)
        throws IOException {
        var openFile = directory.resolve("open.musicxml").toFile();
        score.newSong(openFile);
        app.clickMenuItem("File > Save", item -> item.getAction() instanceof SaveAction);
        var olderFile = directory.resolve("older.musicxml").toFile();
        writeWithOlderVersion(openFile, olderFile);

        var openSong = score.song();
        var cleanTitle = undo.cleanTitle();

        var alert = dialogs.awaitAlert(() -> MainFrame.getInstance().openFile(olderFile));

        alert.requireTitle(Strings.get(Strings.ALERT_TITLE_FILE_ERROR));
        assertThat(dialogs.messageOf(alert)).as("the alert names the file").contains(olderFile.getName());

        alert.okButton().click();
        app.robot().waitForIdle();

        assertThat(dialogs.showingAlerts()).as("the alert is dismissed").isEmpty();
        assertThat(score.song()).as("the song that was open stays the current song").isSameAs(openSong);
        undo.assertUnmodified(cleanTitle, "the refused file");
    }

    private static void writeWithOlderVersion(File source, File target) throws IOException {
        var text = Files.readString(source.toPath(), StandardCharsets.UTF_8);
        var older = text.replaceFirst(ROOT_VERSION_ATTRIBUTE, "$1" + OLDER_VERSION + '"');

        assertThat(older).as("the saved song names a version that is changed").isNotEqualTo(text);

        Files.writeString(target.toPath(), older, StandardCharsets.UTF_8);
    }
}
