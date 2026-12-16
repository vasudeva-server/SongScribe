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
package songscribe.dom;

import java.text.ListFormat;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

import songscribe.Strings;
import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * Who a song is credited to, where it was composed and when.
 *
 * @param place                 normalized on construction, as {@link #normalizePlace} states
 * @param unofficialTranslation whether the translation of the words is by someone other than Sri
 *                              Chinmoy, so that the song does not credit it
 */
public record Attribution(String place, MusicCredit music, WordsCredit words, boolean unofficialTranslation) {

    /** What a person is credited with, in the order that the score names them. */
    private enum Role {
        WORDS(Strings.ATTRIBUTION_ROLE_WORDS),
        MUSIC(Strings.ATTRIBUTION_ROLE_MUSIC),
        ARRANGEMENT(Strings.ATTRIBUTION_ROLE_ARRANGEMENT),
        TRANSLATION(Strings.ATTRIBUTION_ROLE_TRANSLATION);

        private final String labelKey;

        Role(String labelKey) {
            this.labelKey = labelKey;
        }
    }

    /** Roles with an equal source are credited together. */
    private record CreditSource(Person person, LyricsSource source) {

        private static CreditSource by(Person person) {
            return new CreditSource(person, LyricsSource.LYRICIST);
        }
    }

    /**
     * A date of the words equal to the date of the music collapses to absent here: the model must
     * never hold that state, because a credit block built from it would name the same date twice.
     */
    public Attribution {
        place = normalizePlace(place);

        if (words.date().equals(music.date())) {
            words = words.withoutDate();
        }
    }

    /**
     * Public because the song settings dialog shows a field's normalized text when the field is
     * committed, before any record exists, and must show what this record will hold.
     *
     * @param text the raw place, as typed or read from storage
     * @return {@code text} with no whitespace around it, each run of spaces after other text as one
     *     space, and its quotes, dashes and dots typographic; a short A stays
     * @invariant idempotent: {@code normalizePlace(normalizePlace(text))} equals
     *     {@code normalizePlace(text)}, so the dialog shows what the record stores
     */
    public static String normalizePlace(String text) {
        return StringUtils.processText(text, ShortA.KEEP);
    }

    /**
     * The attribution as the score shows it.
     *
     * @param hasTranslation whether the song has a translation of its words
     */
    public AttributionLines lines(boolean hasTranslation) {
        return new AttributionLines(creditLines(hasTranslation), detailLines());
    }

    private List<String> creditLines(boolean hasTranslation) {
        var rolesBySource = new LinkedHashMap<CreditSource, Set<Role>>();
        addRole(rolesBySource, new CreditSource(words.lyricist(), words.creditedSource()), Role.WORDS);
        addRole(rolesBySource, CreditSource.by(music.composer()), Role.MUSIC);

        if (music.arrangement()) {
            addRole(rolesBySource, CreditSource.by(Person.SRI_CHINMOY), Role.ARRANGEMENT);
        }

        if (hasTranslation && !unofficialTranslation) {
            addRole(rolesBySource, CreditSource.by(Person.SRI_CHINMOY), Role.TRANSLATION);
        }

        var lines = new ArrayList<String>();

        rolesBySource.forEach((source, roles) -> {
            var heading = source.source().heading(joined(roles));
            var name = source.person().name();

            if (roles.contains(Role.WORDS) && roles.contains(Role.MUSIC)) {
                lines.add(heading);
                addLinesOf(name, lines);
            } else {
                addLinesOf(Strings.get(Strings.ATTRIBUTION_CREDIT_LINE, heading, name), lines);
            }
        });

        return lines;
    }

    private static void addRole(LinkedHashMap<CreditSource, Set<Role>> rolesBySource, CreditSource source, Role role) {
        rolesBySource.computeIfAbsent(source, _ -> EnumSet.noneOf(Role.class)).add(role);
    }

    private static String joined(Set<Role> roles) {
        var next = Strings.get(Strings.ATTRIBUTION_ROLES_NEXT);
        var last = Strings.get(Strings.ATTRIBUTION_ROLES_LAST);

        // The start, the middle and the end of a list, then a list of two. The empty pattern gives a
        // list of three no pattern of its own.
        var format = ListFormat.getInstance(new String[] {next, next, last, last, ""});

        return format.format(roles.stream().map(role -> Strings.get(role.labelKey)).toList());
    }

    private List<String> detailLines() {
        var lines = new ArrayList<String>();

        if (words.date() instanceof PartialDate.Stated wordsDate) {
            lines.add(music.date() instanceof PartialDate.Stated musicDate
                ? Strings.get(Strings.ATTRIBUTION_DATE_BOTH, wordsDate.displayText(), musicDate.displayText())
                : Strings.get(Strings.ATTRIBUTION_DATE_WORDS, wordsDate.displayText()));
        } else if (music.date() instanceof PartialDate.Stated musicDate) {
            lines.add(musicDate.displayText());
        }

        addLinesOf(place, lines);

        return lines;
    }

    private static void addLinesOf(String text, List<String> lines) {
        text.lines().filter(line -> !line.isBlank()).forEach(lines::add);
    }
}
