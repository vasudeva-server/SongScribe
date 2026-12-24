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
package songscribe.ui;

import java.awt.Component;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.SongTitle;
import songscribe.lint.LintReport;

/**
 * A way the song leaves the editor. While the song has a lint finding, a save needs the user's
 * consent, and every other output is refused. A song with no title is never saved: the user
 * cannot empty a title, but a file that was changed outside SongScribe can hold none.
 */
public enum Output {

    SAVE {
        @Override
        String titleKey() {
            return Strings.ALERT_TITLE_SAVE;
        }

        @Override
        String blockedOutputKey() {
            return Strings.ALERT_OUTPUT_PRINT_OR_EXPORT;
        }

        @Override
        @Nullable String questionKey() {
            return Strings.ALERT_OUTPUT_SAVE_ANYWAY;
        }

        @Override
        @Nullable String refusalKey(SongTitle title) {
            return title.text().isEmpty() ? Strings.ALERT_OUTPUT_SAVE_WITHOUT_TITLE : null;
        }
    },

    PRINT {
        @Override
        String titleKey() {
            return Strings.ALERT_TITLE_PRINT;
        }

        @Override
        String blockedOutputKey() {
            return Strings.ALERT_OUTPUT_PRINT;
        }
    };

    abstract String titleKey();

    abstract String blockedOutputKey();

    /** @return the question that lets the user make this output anyway, or {@code null} if it is refused */
    @Nullable String questionKey() {
        return null;
    }

    /**
     * @return the key of the message that says why a song with this title cannot leave the editor
     *     this way, whatever the user answers, or {@code null} if the title does not refuse it
     */
    @Nullable String refusalKey(SongTitle title) {
        return null;
    }

    /**
     * No lyric editor is open, because its text is not in the song that {@code lintReport} judges.
     * {@link songscribe.ui.component.ScoreView#confirmOutput} meets this for the song in the score.
     * <p>
     * When this returns {@code false}, the user was already told why, so the caller shows
     * nothing more. A refusal for the title comes before anything about the lint findings, so the
     * user is never asked to consent to a save that cannot be made. Where dialogs are suppressed,
     * a lint finding still allows a save and refuses every other output, and a refusal for the
     * title stands.
     *
     * @param title the title of the song that {@code lintReport} judges
     */
    public boolean confirm(Component parent, SongTitle title, LintReport lintReport) {
        var titleKey = titleKey();
        var refusalKey = refusalKey(title);

        if (refusalKey != null) {
            OptionDialogs.showWarningMessage(parent, titleKey, new LocalizedMessage(refusalKey));
            return false;
        }

        if (lintReport.isEmpty()) {
            return true;
        }

        var blockedOutput = Strings.get(blockedOutputKey());
        var questionKey = questionKey();

        if (questionKey == null) {
            OptionDialogs.showWarningMessage(
                parent, titleKey, LocalizedMessage.of(Strings.ALERT_OUTPUT_WITH_ERRORS, blockedOutput, "")
            );
            return false;
        }

        var confirm = new OptionDialogs.Confirm(
            titleKey,
            LocalizedMessage.of(Strings.ALERT_OUTPUT_WITH_ERRORS, blockedOutput, Strings.get(questionKey)),
            OptionDialogs.ConfirmButtons.YES_NO,
            OptionDialogs.MessageType.WARNING,
            OptionDialogs.Answer.YES
        );

        return OptionDialogs.showConfirmDialog(parent, confirm) == OptionDialogs.Answer.YES;
    }
}
