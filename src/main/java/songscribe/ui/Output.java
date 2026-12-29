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

import songscribe.Strings;
import songscribe.lint.LintReport;

/**
 * A way the song leaves the editor. While the song has a lint finding, a save needs the user's
 * consent, and every other output is refused.
 */
public enum Output {

    SAVE(new AlertKeys(Strings.ALERT_TITLE_SAVE, Strings.ALERT_OUTPUT_PRINT_OR_EXPORT)) {
        @Override
        boolean confirmWithFindings(Component parent) {
            var choice = OptionDialogs.Choice.actionOrCancel(new OptionDialogs.ActionOrCancel(
                super.alertKeys.title(),
                LocalizedMessage.of(Strings.ALERT_OUTPUT_SAVE_ANYWAY, super.warning()),
                OptionDialogs.MessageType.WARNING,
                Strings.BUTTON_SAVE,
                true
            ));

            return OptionDialogs.showChoiceDialog(parent, choice);
        }
    },

    PRINT(new AlertKeys(Strings.ALERT_TITLE_PRINT, Strings.ALERT_OUTPUT_PRINT));

    /**
     * The texts of the alert about a song with errors.
     *
     * @param blockedOutput what the user cannot do until the errors are fixed, as a verb that
     *                      completes the sentence of the alert
     */
    private record AlertKeys(Strings.PlainKey title, Strings.PlainKey blockedOutput) {
    }

    private final AlertKeys alertKeys;

    Output(AlertKeys alertKeys) {
        this.alertKeys = alertKeys;
    }

    /**
     * No lyric editor is open, because its text is not in the song that {@code lintReport} judges.
     * <p>
     * When this returns {@code false}, the user was already told why, so the caller shows
     * nothing more. Where dialogs are suppressed, a lint finding still allows a save and refuses
     * every other output.
     */
    public boolean confirm(Component parent, LintReport lintReport) {
        return lintReport.isEmpty() || confirmWithFindings(parent);
    }

    boolean confirmWithFindings(Component parent) {
        OptionDialogs.showWarningMessage(parent, alertKeys.title(), warning());
        return false;
    }

    private LocalizedMessage warning() {
        return LocalizedMessage.of(
            Strings.ALERT_OUTPUT_WITH_ERRORS, LocalizedMessage.of(alertKeys.blockedOutput()));
    }
}
