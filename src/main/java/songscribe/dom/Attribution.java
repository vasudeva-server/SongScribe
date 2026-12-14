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

import java.util.function.Consumer;
import java.util.regex.Pattern;

import songscribe.util.StringUtils;
import songscribe.util.StringUtils.ShortA;

/**
 * Who a song is credited to, where it was composed and when — exactly the input
 * {@link AttributionFormatter} reads.
 *
 * <p>The record normalizes on construction, so a producer may pass raw text straight from a text
 * field.
 */
public record Attribution(
    String place,
    PartialDate musicDate,
    String composer,
    String lyricist,
    LyricsSource lyricsSource,
    boolean arrangement,
    PartialDate wordsDate
) {

    public static final String SRI_CHINMOY = "Sri Chinmoy";

    private static final Pattern BLANK_LINE_RUN = Pattern.compile("(\\s*\\n){2,}");

    /**
     * A words-date equal to the composition date collapses to absent here: the model must never
     * hold that state, because a credit block built from it would name the same date twice.
     *
     * <p>A blank lyricist takes the composer credit, as {@link #resolveLyricist} states.
     *
     * @throws IllegalArgumentException when the year of {@code musicDate} is out of the
     *     {@link PersonYears} of the composer, or the year of {@code wordsDate} is out of those of
     *     the resolved lyricist, also when the two dates are equal
     */
    public Attribution {
        requireInRange(musicDate, PersonYears.of(composer));
        lyricist = resolveLyricist(lyricist, composer);
        requireInRange(wordsDate, PersonYears.of(lyricist));

        place = normalizePlace(place);
        composer = normalizePerson(composer);

        if (wordsDate.equals(musicDate)) {
            wordsDate = PartialDate.EmptyDate.INSTANCE;
        }
    }

    /**
     * The attribution of a song that a file states.
     *
     * <p>A date whose year is out of the {@link PersonYears} of its person is absent in the result.
     * The person of the date of the music is the composer, and the person of the date of the words is
     * the resolved lyricist. Each date is judged by its own person, also when the two dates are
     * equal, so the date of the words can stay when the date of the music goes.
     *
     * @param place the raw place
     * @param musicDate the date of the music
     * @param composer the raw name; blank credits {@link #SRI_CHINMOY}
     * @param lyricist the raw name; blank credits the composer
     * @param wordsDate the date of the words
     * @effects {@code report} gets at most one entry for each date, the music first: the entry that
     *     the year is out of range when it is, and otherwise the entry for what the file states and
     *     the date does not hold, if there is one
     */
    public static Attribution ofFile(
        String place,
        FileDate musicDate,
        String composer,
        String lyricist,
        LyricsSource lyricsSource,
        boolean arrangement,
        FileDate wordsDate,
        Consumer<RecordedChange> report
    ) {
        var musicYears = PersonYears.of(composer);
        var wordsYears = PersonYears.of(resolveLyricist(lyricist, composer));

        return new Attribution(
            place,
            dateInRange(ChangeReason.DatedPart.MUSIC, musicDate, musicYears, report),
            composer,
            lyricist,
            lyricsSource,
            arrangement,
            dateInRange(ChangeReason.DatedPart.WORDS, wordsDate, wordsYears, report)
        );
    }

    private static PartialDate dateInRange(
        ChangeReason.DatedPart part,
        FileDate fileDate,
        PersonYears years,
        Consumer<RecordedChange> report
    ) {
        var date = fileDate.date();

        if (date instanceof PartialDate.Stated stated && !years.contains(stated)) {
            report.accept(RecordedChange.dateChanged(new ChangeReason.DateOutOfRange(part, stated, years)));

            return PartialDate.EmptyDate.INSTANCE;
        }

        var change = fileDate.changeFor(part);

        if (change != null) {
            report.accept(change);
        }

        return date;
    }

    private static void requireInRange(PartialDate date, PersonYears years) {
        if (!years.contains(date)) {
            throw new IllegalArgumentException("Date out of the years " + years + ": " + date);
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
     * Public for the same reason as {@link #normalizePlace}.
     *
     * @param text the raw name, as typed or read from storage
     * @return {@code text} as {@link #normalizePlace} gives it, with every run of blank lines
     *     collapsed to a single line break;
     *     {@link #SRI_CHINMOY} when {@code text} carries no other content
     * @invariant idempotent: {@code normalizePerson(normalizePerson(text))} equals
     *     {@code normalizePerson(text)}, so the dialog shows what the record stores
     */
    public static String normalizePerson(String text) {
        var cleaned = StringUtils.processText(text, ShortA.KEEP);
        var collapsed = BLANK_LINE_RUN.matcher(cleaned).replaceAll("\n");
        return collapsed.isEmpty() ? SRI_CHINMOY : collapsed;
    }

    /**
     * Whoever wrote the music is credited with the words too, unless the entry names someone
     * else. Public for the same reason as {@link #normalizePlace}.
     *
     * @param lyricist the raw lyricist, as typed or read from storage
     * @param composer the raw composer, as typed or read from storage
     * @return {@code normalizePerson(composer)} when {@code lyricist} is empty or only
     *     whitespace; {@code normalizePerson(lyricist)} otherwise
     * @invariant idempotent in {@code lyricist}: {@code resolveLyricist(resolveLyricist(lyricist,
     *     composer), composer)} equals {@code resolveLyricist(lyricist, composer)}
     */
    public static String resolveLyricist(String lyricist, String composer) {
        return normalizePerson(lyricist.trim().isEmpty() ? composer : lyricist);
    }

    /**
     * Sri Chinmoy is always connected as a lyricist, whatever {@link #lyricsSource} says.
     */
    public String connectorFor(String person) {
        if (person.equals(SRI_CHINMOY)) {
            return LyricsSource.LYRICIST.getConnector();
        }

        return lyricsSource.getConnector();
    }
}
