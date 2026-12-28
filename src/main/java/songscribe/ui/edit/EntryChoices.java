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

package songscribe.ui.edit;

import java.util.EnumSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Accidental;
import songscribe.dom.ArticulationType;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;

/**
 * What the next click in the score enters. Immutable.
 *
 * @param type       never a rest, because {@code restMode} states that
 * @param accidental {@code null} when the user chose none
 */
public record EntryChoices(
    ElementType type,
    boolean restMode,
    Dots dots,
    @Nullable Accidental accidental,
    Set<ArticulationType> articulations) {

    public static final EntryChoices DEFAULT =
        new EntryChoices(ElementType.CROTCHET, false, Dots.NONE, null, Set.of());

    public EntryChoices {
        articulations = Set.copyOf(articulations);
    }

    /** @param newType never a rest */
    public EntryChoices withType(ElementType newType) {
        return new EntryChoices(newType, restMode, dots, accidental, articulations);
    }

    public EntryChoices withRestMode(boolean newRestMode) {
        return new EntryChoices(type, newRestMode, dots, accidental, articulations);
    }

    public EntryChoices withDots(Dots newDots) {
        return new EntryChoices(type, restMode, newDots, accidental, articulations);
    }

    /** @param newAccidental {@code null} for none */
    public EntryChoices withAccidental(@Nullable Accidental newAccidental) {
        return new EntryChoices(type, restMode, dots, newAccidental, articulations);
    }

    public EntryChoices withArticulation(ArticulationType articulation) {
        var newArticulations = EnumSet.of(articulation);
        newArticulations.addAll(articulations);
        return withArticulations(newArticulations);
    }

    public EntryChoices withoutArticulation(ArticulationType articulation) {
        var newArticulations = EnumSet.noneOf(ArticulationType.class);
        newArticulations.addAll(articulations);
        newArticulations.remove(articulation);
        return withArticulations(newArticulations);
    }

    private EntryChoices withArticulations(Set<ArticulationType> newArticulations) {
        return new EntryChoices(type, restMode, dots, accidental, newArticulations);
    }
}
