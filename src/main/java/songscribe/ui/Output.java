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
import songscribe.layout.ContentFit;
import songscribe.lint.LintReport;

/**
 * A way the song leaves the editor. While the song has a lint finding, a save needs the user's
 * consent, and every other output is refused. While the pages of the song cut some of it, a print is
 * refused and a save is not.
 */
public enum Output {

    SAVE(new AlertKeys(Strings.ALERT_TITLE_SAVE, Strings.ALERT_OUTPUT_PRINT_OR_EXPORT, null)) {
        @Override
        boolean confirmWithFindings(Component parent) {
            var choice = OptionDialogs.Choice.actionOrCancel(new OptionDialogs.ActionOrCancel(
                super.alertKeys.title(),
                LocalizedMessage.of(Strings.ALERT_OUTPUT_SAVE_ANYWAY, super.warning()),
                OptionDialogs.MessageType.WARNING,
                Strings.BUTTON_SAVE
            ));

            return OptionDialogs.showChoiceDialog(parent, choice);
        }
    },

    PRINT(new AlertKeys(
        Strings.ALERT_TITLE_PRINT, Strings.ALERT_OUTPUT_PRINT, Strings.ALERT_PRINT_CONTENT_DOES_NOT_FIT));

    /**
     * The texts of the alerts that stand between the song and this output.
     *
     * @param blockedOutput what the user cannot do until the errors are fixed, as a verb that
     *                      completes the sentence of the alert
     * @param cutContent    why the output is refused while the pages cut some of the song;
     *                      {@code null} when cut content does not block it
     */
    private record AlertKeys(
        Strings.PlainKey title, Strings.PlainKey blockedOutput, Strings.@Nullable PlainKey cutContent) {
    }

    private final AlertKeys alertKeys;

    Output(AlertKeys alertKeys) {
        this.alertKeys = alertKeys;
    }

    /**
     * No lyric editor is open, because its text is not in the song that {@code lintReport} and
     * {@code contentFit} judge.
     * <p>
     * A song with lint findings shows only the alert about them, also when its content is cut.
     * <p>
     * When this returns {@code false}, the user was already told why, so the caller shows
     * nothing more.
     */
    public boolean confirm(Component parent, LintReport lintReport, ContentFit contentFit) {
        if (!lintReport.isEmpty()) {
            return confirmWithFindings(parent);
        }

        var cutContent = alertKeys.cutContent();

        if (contentFit == ContentFit.CUT && cutContent != null) {
            OptionDialogs.showWarningMessage(parent, alertKeys.title(), LocalizedMessage.of(cutContent));
            return false;
        }

        return true;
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
