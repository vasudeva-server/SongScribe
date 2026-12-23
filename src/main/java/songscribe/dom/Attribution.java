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
 * @param words                 its date is empty when it equals the date of {@code music}, so that
 *                              an empty date means the words have none of their own
 * @param unofficialTranslation whether the translation of the words is by someone other than Sri
 *                              Chinmoy, so that the song does not credit it
 */
public record Attribution(String place, MusicCredit music, Credit<LyricsSource> words, boolean unofficialTranslation) {

    /** The order of the constants is the order in which the score names the roles of one credit. */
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

    /**
     * What a song that states no credit carries: words by a lyricist and music by a person, both
     * Sri Chinmoy, with no date, no arrangement, no place and an official translation.
     */
    public static final Attribution DEFAULT = new Attribution(
        "",
        new MusicCredit(
            new Credit<>(CreditedName.SRI_CHINMOY, MusicSource.PERSON, PartialDate.EmptyDate.INSTANCE), false),
        new Credit<>(CreditedName.SRI_CHINMOY, LyricsSource.LYRICIST, PartialDate.EmptyDate.INSTANCE),
        false);

    /**
     * The text of an attribution block, top to bottom. {@link #credits()} is never empty, and no line
     * of either list is blank or holds a line break. Two values with the same lines are equal.
     */
    public sealed interface Lines {

        List<String> credits();

        /**
         * @return empty when the song states neither a date nor a place
         */
        List<String> details();
    }

    /** Private, so that only {@link #lines} makes a {@link Lines} and nobody can break what it promises. */
    private record WordedLines(List<String> credits, List<String> details) implements Lines {

        private WordedLines {
            credits = List.copyOf(credits);
            details = List.copyOf(details);
        }
    }

    private record CreditKey(CreditedName name, CreditForm form) {

        private static final CreditKey BY_SRI_CHINMOY = new CreditKey(CreditedName.SRI_CHINMOY, CreditForm.BY);

        private static CreditKey from(Credit<?> credit) {
            return new CreditKey(credit.name(), credit.creditForm());
        }
    }

    /**
     * The date of the words is dropped when it equals the date of the music, because a credit block
     * built from both would name the same date twice.
     */
    public Attribution {
        place = normalizePlace(place);

        if (words.date().equals(music.credit().date())) {
            words = words.withoutDate();
        }
    }

    /**
     * Public because the song settings dialog shows a field's normalized text when the field is
     * committed, before any record exists, and must show what this record will hold.
     *
     * @param text the raw place, as typed or read from storage
     * @return {@code text} with no whitespace around it, each run of spaces after other text as one
     *     space, and its quotes, dashes and dots typographic; a short A stays. {@code ""} when
     *     {@code text} has no {@linkplain StringUtils#hasVisibleText visible text}.
     * @invariant idempotent: {@code normalizePlace(normalizePlace(text))} equals
     *     {@code normalizePlace(text)}, so the dialog shows what the record stores
     */
    public static String normalizePlace(String text) {
        return StringUtils.hasVisibleText(text) ? StringUtils.processText(text, ShortA.KEEP) : "";
    }

    /**
     * Roles that are credited to one name in one form share a credit. The form follows the source:
     * "by" for words by a lyricist and for music by a person, "from" for words from a text, and a
     * colon for any other source. Sri Chinmoy is always credited "by", whatever the source. The credits follow the order of their
     * first role, and the roles of a credit follow the order Words, Music, Arrangement, Translation,
     * joined by commas and a last "and", with no comma before it. A credit puts the name after its
     * heading on one line, except a credit of both Words and Music, which puts the name on the lines
     * below its heading. Sri Chinmoy is credited with the Arrangement when the music states it, and
     * with the Translation when {@code hasTranslation} is true and the translation is not unofficial.
     *
     * <p>The details are the date line, then the lines of the place. The date line labels each date
     * "words" or "music" when there are two, and shortens the names of their months to three letters.
     * It labels the date of the words when it stands alone, and shows the date of the music alone
     * without a label, both with the whole name of the month.
     *
     * @param hasTranslation whether the song has a translation of its words
     * @invariant {@code credits} is never empty, because the words are always credited
     * @invariant no line of either list is blank or holds a line break
     */
    public Lines lines(boolean hasTranslation) {
        return new WordedLines(creditLines(hasTranslation), detailLines());
    }

    private List<String> creditLines(boolean hasTranslation) {
        var rolesByCredit = new LinkedHashMap<CreditKey, Set<Role>>();
        addRole(rolesByCredit, CreditKey.from(words), Role.WORDS);
        addRole(rolesByCredit, CreditKey.from(music.credit()), Role.MUSIC);

        if (music.arrangement()) {
            addRole(rolesByCredit, CreditKey.BY_SRI_CHINMOY, Role.ARRANGEMENT);
        }

        if (hasTranslation && !unofficialTranslation) {
            addRole(rolesByCredit, CreditKey.BY_SRI_CHINMOY, Role.TRANSLATION);
        }

        var lines = new ArrayList<String>();

        rolesByCredit.forEach((credit, roles) -> {
            var heading = credit.form().heading(joined(roles));
            var name = credit.name().text();

            if (roles.contains(Role.WORDS) && roles.contains(Role.MUSIC)) {
                lines.add(heading);
                addLinesOf(name, lines);
            } else {
                addLinesOf(Strings.get(Strings.ATTRIBUTION_CREDIT_LINE, heading, name), lines);
            }
        });

        return lines;
    }

    private static void addRole(LinkedHashMap<CreditKey, Set<Role>> rolesByCredit, CreditKey credit, Role role) {
        rolesByCredit.computeIfAbsent(credit, _ -> EnumSet.noneOf(Role.class)).add(role);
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

        var wordsDate = words.date();
        var musicDate = music.credit().date();

        if (wordsDate instanceof PartialDate.Stated ofWords && musicDate instanceof PartialDate.Stated ofMusic) {
            lines.add(Strings.get(
                Strings.ATTRIBUTION_DATE_BOTH,
                ofWords.displayText(MonthStyle.SHORT),
                ofMusic.displayText(MonthStyle.SHORT)));
        } else if (wordsDate instanceof PartialDate.Stated ofWords) {
            lines.add(Strings.get(Strings.ATTRIBUTION_DATE_WORDS, ofWords.displayText(MonthStyle.FULL)));
        } else if (musicDate instanceof PartialDate.Stated ofMusic) {
            lines.add(ofMusic.displayText(MonthStyle.FULL));
        }

        addLinesOf(place, lines);

        return lines;
    }

    private static void addLinesOf(String text, List<String> lines) {
        StringUtils.visibleLines(text).forEach(lines::add);
    }
}
