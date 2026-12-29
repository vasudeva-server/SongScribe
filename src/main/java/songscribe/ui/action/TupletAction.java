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

package songscribe.ui.action;

import java.util.Locale;

import songscribe.Strings;
import songscribe.dom.TupletGrade;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The command that gives the selection a tuplet of one {@link TupletGrade}. */
public final class TupletAction extends SelectionMirroredUIAction {

    private final TupletGrade grade;

    public static TupletAction createAction(MainFrame mainFrame, MessageCenter messageCenter, TupletGrade grade) {
        return new TupletAction(mainFrame, messageCenter, grade);
    }

    private TupletAction(MainFrame mainFrame, MessageCenter messageCenter, TupletGrade grade) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(getName(grade))
                .withGlyphIcon("\uF376", 18)
                .withCommand(grade.name().toLowerCase(Locale.ROOT))
                .withTooltip(Strings.ACTION_TUPLET_TOOLTIP.get()),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.MULTIPLE)
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_EDITING_TEXT
                )
        );
        this.grade = grade;
    }

    public TupletGrade getGrade() {
        return grade;
    }

    private static String getName(TupletGrade grade) {
        var key = switch (grade) {
            case DUPLET -> Strings.ACTION_TUPLET_DUPLET;
            case TRIPLET -> Strings.ACTION_TUPLET_TRIPLET;
            case QUADRUPLET -> Strings.ACTION_TUPLET_QUADRUPLET;
            case QUINTUPLET -> Strings.ACTION_TUPLET_QUINTUPLET;
            case SEXTUPLET -> Strings.ACTION_TUPLET_SEXTUPLET;
            case SEPTUPLET -> Strings.ACTION_TUPLET_SEPTUPLET;
        };

        return key.get();
    }

    @Override
    protected boolean mirroredState() {
        return getMusicEditOperations().tupletMenuState().checkedGrade() == grade;
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().tupletMenuState().validGrades().contains(grade);
    }

    @Override
    protected void performEdit() {
        getScoreViewController().makeTuplet(grade);
    }
}
