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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.Strings;
import songscribe.hit.HitTarget;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.SongSettingsDialog;

/**
 * A double-click on the attribution block above the first line opens Song Settings on the
 * Attribution tab, in select mode and in edit mode.
 */
class AttributionBlockTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    @ParameterizedTest(name = "{0}")
    @EnumSource(EditorMode.class)
    void testADoubleClickOnTheBlockOpensTheAttributionTab(EditorMode mode) {
        score.loadFixture(SongFixture.THREE_NOTES);

        switch (mode) {
            case SELECT -> score.enterSelectMode();
            case EDIT -> score.enterEditMode();
        }

        assertADoubleClickOnTheBlockOpensTheAttributionTab();
    }

    private void assertADoubleClickOnTheBlockOpensTheAttributionTab() {
        app.doubleClickAt(hitRegions.screenPointOf(ScoreDriver.FIRST_LINE, new HitTarget.Attribution()));

        var dialog = dialogs.awaitDialog(SongSettingsDialog.class);
        dialog.list(BaseDialog.TAB_LIST)
            .requireSelection(Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_ATTRIBUTION));
        dialogs.pressButton(dialog, Strings.get(Strings.DIALOG_BUTTON_CANCEL));
    }

    private enum EditorMode {
        SELECT,
        EDIT
    }
}
