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
package songscribe.io.musicxml;

import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Attribution;
import songscribe.dom.Credit;
import songscribe.dom.CreditedName;
import songscribe.dom.DocumentScale;
import songscribe.dom.EditRelay;
import songscribe.dom.LineRest;
import songscribe.dom.LyricsSource;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.PartialDate;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.Ss;
import songscribe.dom.StoredLayout;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.FontSize;
import songscribe.font.InstalledFonts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.TEST_LINE_WIDTH;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongMetadataFactory.fullMetadata;
import static songscribe.dom.SongMetadataFactory.withAttribution;
import static songscribe.dom.SongMetadataFactory.withSubtitle;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.miscellaneousField;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parse;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithIdentification;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * What the head of a song keeps through a write and a read: the number, the title, the subtitle,
 * the credits, the place, the dates, the font of every role, the text blocks below the score,
 * and the layout values: the page setup, the line rest, the offset of the attribution and the row
 * height adjustment. The source of the music survives beside each source of the words, and a file that states none gives a default.
 */
class HeaderRoundTripTest extends UnitTest {

    private static final CreditedName TRADITIONAL = new CreditedName("Traditional");

    private static final String UNINSTALLED_FONT_NAME = "SongScribeTestFontThatNoSystemHas-Regular";

    private static final double LINE_REST_EXTRA_SS = 2.5;

    private static final double ATTRIBUTION_OFFSET_SS = 3.5;

    private static final double ROW_HEIGHT_ADJUSTMENT_SS = 4.5;

    private static final double TOLERANCE_SS = 1e-6;

    /** Margins that are not whole hundredths of an inch, and differ on each side. */
    private static final double UNEVEN_TOP_INCHES = 0.5123;

    private static final double UNEVEN_BOTTOM_INCHES = 0.8765;

    private static final double UNEVEN_LEFT_INCHES = 1.2345;

    private static final double UNEVEN_RIGHT_INCHES = 0.6789;

    private static final Set<FontKey> ALL_ROLES = EnumSet.allOf(FontKey.class);

    /**
     * For each role, a size of its range that is not its built-in size. No other role has it here, because
     * a role that reads the size field of another is found only by its size.
     */
    private static final Map<FontKey, FontSize> OWN_SIZES = ownSizes();

    /**
     * A role whose font a credit states, one whose font {@code <word-font>} states, and one whose
     * font {@code <lyric-font>} and credits state.
     */
    private static final Set<FontKey> ROLES_STATED_ELSEWHERE = EnumSet.of(FontKey.TITLE, FontKey.ANNOTATION, FontKey.LYRICS);

    private static final String FIELD_FONT_NAME_PREFIX = "SongScribeTestFieldFont-";

    @Test
    void testAFullHeaderSurvivesASaveAndAReopen() throws Exception {
        var song = fullSong(ALL_ROLES);

        var reopened = roundTrip(song);

        assertThat(reopened.getMetadata()).isEqualTo(song.getMetadata());
        assertThat(reopened.getFonts()).isEqualTo(song.getFonts());
    }

    @Test
    void testTheTextBlocksBelowTheScoreSurviveASaveAndAReopen() throws Exception {
        var song = fullSong(EnumSet.noneOf(FontKey.class));
        song.setTranslatedLyrics("translation");

        var reopened = roundTrip(song);

        assertThat(reopened.getUnderLyrics()).isEqualTo(song.getUnderLyrics());
        assertThat(reopened.getBanglaLyrics()).isEqualTo(song.getBanglaLyrics());
        assertThat(reopened.getTranslatedLyrics()).isEqualTo("translation");
        assertThat(reopened.getFootnotes()).isEqualTo(song.getFootnotes());
    }

    @Test
    void testTheLayoutValuesOfAFileSurviveASaveAndAReopen() throws Exception {
        var layout = new StoredLayout(
            new LineRest(LineRest.DEFAULT.valueSs() + LINE_REST_EXTRA_SS),
            new Ss(ATTRIBUTION_OFFSET_SS));
        var song = atLayout(layout, () -> fullSong(EnumSet.noneOf(FontKey.class)));
        song.setRowHeightAdjustmentSs(new Ss(ROW_HEIGHT_ADJUSTMENT_SS));

        var reopened = roundTrip(song);

        assertThat(reopened.getLineRest()).isEqualTo(layout.lineRest());
        assertThat(reopened.getAttributionUserYOffsetSs()).isEqualTo(layout.attributionUserYOffsetSs());
        assertThat(reopened.getRowHeightAdjustmentSs().value()).isEqualTo(ROW_HEIGHT_ADJUSTMENT_SS);
    }

    private record PageSetupCase(PaperSize paper, MarginMirroring mirroring, String margins, PageMargins values) {

        @Override
        public String toString() {
            return margins + " margins on " + paper + ", " + mirroring;
        }
    }

    private static Stream<PageSetupCase> pageSetupCases() {
        var minimum = PageMargins.of(MarginLimits::least);
        var uneven = new PageMargins(
            DocumentScale.inchesToSs(UNEVEN_TOP_INCHES), DocumentScale.inchesToSs(UNEVEN_BOTTOM_INCHES),
            DocumentScale.inchesToSs(UNEVEN_LEFT_INCHES), DocumentScale.inchesToSs(UNEVEN_RIGHT_INCHES));

        return Arrays.stream(PaperSize.values()).flatMap(paper -> Arrays.stream(MarginMirroring.values())
            .flatMap(mirroring -> Stream.of(
                new PageSetupCase(paper, mirroring, "minimum", minimum),
                new PageSetupCase(paper, mirroring, "uneven", uneven))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pageSetupCases")
    void testAPageSetupSurvivesASaveAndAReopen(PageSetupCase testCase) throws Exception {
        var song = SongFactory.buildSong(line -> line.append(crotchet()));
        var pageSetup = new PageSetup(testCase.paper(), testCase.values(), testCase.mirroring());
        song.setPageSetup(pageSetup);

        assertThat(roundTrip(song).getPageSetup()).isEqualTo(pageSetup);
    }

    @ParameterizedTest
    @EnumSource(PaperSize.class)
    void testAFileWithNoMarginsCentersItsLineOnThePaperAndReportsNothing(PaperSize paper) throws Exception {
        var lineWidthSs = TEST_LINE_WIDTH.width().value();
        var xml = scoreWithMeasureBody(middleCEighth());

        var loaded = parseResult(xml, paper);
        assertThat(loaded.report().changes()).isEmpty();
        var song = EditRelay.open(loaded);
        var pageSetup = song.getPageSetup();

        var side = (paper.width().value() - lineWidthSs) / 2;
        assertThat(pageSetup.paper()).isEqualTo(paper);
        assertThat(pageSetup.mirroring()).isEqualTo(MarginMirroring.NONE);
        assertThat(pageSetup.lineWidth().value()).isCloseTo(lineWidthSs, within(TOLERANCE_SS));
        assertThat(pageSetup.margins().left().value()).isCloseTo(side, within(TOLERANCE_SS));
        assertThat(pageSetup.margins().right().value()).isCloseTo(side, within(TOLERANCE_SS));

        var reopened = parseResult(writeToString(song), paper);

        assertThat(reopened.report().changes()).isEmpty();
        assertThat(EditRelay.open(reopened).getPageSetup()).isEqualTo(pageSetup);
    }

    @Test
    void testTheFontsOfTheRolesWithNoTextSurviveASaveAndAReopen() throws Exception {
        var song = fullSong(EnumSet.of(FontKey.SUBTITLE, FontKey.BANGLA, FontKey.FOOTNOTE));
        song.setBanglaLyrics("");
        song.setFootnotes("");
        song.setMetadata(withSubtitle(song.getMetadata(), ""));

        var reopened = roundTrip(song);

        assertThat(reopened.getFonts()).isEqualTo(song.getFonts());
        assertThat(reopened.getFonts().getFont(FontKey.SUBTITLE)).isNotEqualTo(DocumentFonts.defaultFonts().getFont(FontKey.SUBTITLE));
    }

    @Test
    void testAFileWithNoFontFieldsTakesTheFontsThatItsCreditsState() throws Exception {
        var roles = EnumSet.complementOf(EnumSet.of(FontKey.SUB_ATTRIBUTION, FontKey.PAGE_NUMBER));
        var song = fullSong(roles);

        var reopened = parse(withoutFontFields(writeToString(song)));

        assertThat(reopened.getFonts()).isEqualTo(song.getFonts());
    }

    @Test
    void testAFileThatStatesNoBlockTextFontTakesTheLyricsFont() throws Exception {
        var song = fullSong(EnumSet.of(FontKey.LYRICS));
        song.setUnderLyrics("");
        song.setTranslatedLyrics("");

        var reopened = parse(withoutFontFields(writeToString(song)));

        assertThat(reopened.getFonts().get(FontKey.BLOCK_TEXT))
            .isEqualTo(song.getFonts().get(FontKey.LYRICS).forRole(FontKey.BLOCK_TEXT));
    }

    @Test
    void testTheFontFieldsWinOverTheFontsThatTheCreditsAndTheDefaultsState() throws Exception {
        var song = fullSong(EnumSet.noneOf(FontKey.class));
        var xml = writeToString(song);
        var fieldFonts = new EnumMap<FontKey, DocumentFont>(FontKey.class);

        for (var role : ROLES_STATED_ELSEWHERE) {
            var fieldFont = new DocumentFont(role, FIELD_FONT_NAME_PREFIX + role.name(), ownSizeOf(role));
            var fontFields = FontFields.from(role);
            xml = withFieldText(xml, fontFields.name(), fieldFont.psName());
            xml = withFieldText(xml, fontFields.size(), Integer.toString(fieldFont.size().points()));
            fieldFonts.put(role, fieldFont);
        }

        var reopened = parse(xml);

        for (var role : ROLES_STATED_ELSEWHERE) {
            assertThat(reopened.getFonts().get(role)).isEqualTo(fieldFonts.get(role));
        }
    }

    @Test
    void testAFontThatIsNotInstalledKeepsItsStatedNameThroughASaveAndAReopen() throws Exception {
        var song = fullSong(EnumSet.noneOf(FontKey.class));
        var statedFont = new DocumentFont(FontKey.TITLE, UNINSTALLED_FONT_NAME, ownSizeOf(FontKey.TITLE));
        song.setFonts(song.getFonts().withFonts(List.of(statedFont)));

        var reopened = roundTrip(song);

        assertThat(reopened.getFonts().get(FontKey.TITLE)).isEqualTo(statedFont);
    }

    static Stream<Arguments> sourcePairs() {
        return Arrays.stream(MusicSource.values())
            .flatMap(music -> Arrays.stream(LyricsSource.values()).map(words -> Arguments.of(music, words)));
    }

    @ParameterizedTest(name = "music from {0}, words from {1}")
    @MethodSource("sourcePairs")
    void testTheSourceOfTheMusicSurvivesARoundTripWhateverTheSourceOfTheWords(
        MusicSource source,
        LyricsSource wordsSource
    ) throws Exception {
        var noDate = PartialDate.EmptyDate.INSTANCE;
        var song = SongFactory.buildSong(line -> line.append(crotchet()));
        var attribution = new Attribution(
            "",
            new MusicCredit(new Credit<>(TRADITIONAL, source, noDate), false),
            new Credit<>(TRADITIONAL, wordsSource, noDate),
            false);
        song.setMetadata(withAttribution(song.getMetadata(), attribution));

        assertThat(roundTrip(song).getMetadata().attribution()).isEqualTo(attribution);
    }

    @ParameterizedTest(name = "words from {0}")
    @EnumSource(LyricsSource.class)
    void testAFileWithNoSourceOfTheMusicGivesTheMusicTheColonOnlyWhenTheWordsHaveIt(
        LyricsSource wordsSource
    ) throws Exception {
        var expected = wordsSource == LyricsSource.OTHER ? MusicSource.OTHER : MusicSource.PERSON;
        var xml = scoreWithIdentification(
            "", miscellaneousField(MiscellaneousField.LYRICS_SOURCE, LyricsSourceMapping.toMusicXml(wordsSource)));

        assertThat(parse(xml).getMetadata().attribution().music().credit().source()).isEqualTo(expected);
    }

    private static String withoutFontFields(String xml) {
        var result = xml;

        for (var fontKey : FontKey.values()) {
            var fontFields = FontFields.from(fontKey);

            for (var field : new MiscellaneousField[] {fontFields.name(), fontFields.size()}) {
                var element = Pattern.compile(
                    "<miscellaneous-field name=\"" + Pattern.quote(field.token()) + "\">[^<]*</miscellaneous-field>");
                var stripped = element.matcher(result).replaceAll("");
                assertThat(stripped).isNotEqualTo(result);
                result = stripped;
            }
        }

        return result;
    }

    private static String withFieldText(String xml, MiscellaneousField field, String text) {
        var element = Pattern.compile(
            "(<miscellaneous-field name=\"" + Pattern.quote(field.token()) + "\">)[^<]*(</miscellaneous-field>)");
        var matcher = element.matcher(xml);
        assertThat(matcher.find()).isTrue();

        return matcher.replaceFirst("$1" + Matcher.quoteReplacement(text) + "$2");
    }

    private static Song fullSong(Set<FontKey> rolesWithOwnFont) {
        var song = SongFactory.buildSong(line -> line.append(crotchet()));

        song.setMetadata(fullMetadata());
        song.setBanglaLyrics("bangla");
        song.setFootnotes("footnote");
        song.setUnderLyrics("under");
        song.setFonts(fontsOwnedBy(rolesWithOwnFont));

        return song;
    }

    /**
     * Each role in {@code roles} gets a face and a size of its own, found among the faces of this
     * machine so that {@link InstalledFonts#createFont} resolves the name to that face. Every other
     * role keeps its default.
     */
    private static DocumentFonts fontsOwnedBy(Set<FontKey> roles) {
        var defaults = DocumentFonts.defaultFonts();
        var faces = InstalledFonts.getAllFonts();
        var fonts = defaults.withFonts(roles.stream()
            .map(role -> new DocumentFont(
                role, faces.get(role.ordinal() % faces.size()).getPSName(), ownSizeOf(role)))
            .toList());

        assertThat(roles)
            .allSatisfy(role -> assertThat(fonts.getFont(role)).isNotEqualTo(defaults.getFont(role)));

        return fonts;
    }

    private static FontSize ownSizeOf(FontKey role) {
        return Objects.requireNonNull(OWN_SIZES.get(role));
    }

    private static Map<FontKey, FontSize> ownSizes() {
        var sizes = new EnumMap<FontKey, FontSize>(FontKey.class);

        // A role with a smaller range chooses first, so that a role with a greater one leaves it a size.
        ALL_ROLES.stream()
            .sorted(Comparator.comparingInt(role -> role.sizes().greatest().points()))
            .forEach(role -> sizes.put(role, leastFreeSizeOf(role, sizes.values())));

        return sizes;
    }

    private static FontSize leastFreeSizeOf(FontKey role, Collection<FontSize> taken) {
        return IntStream.rangeClosed(role.sizes().least().points(), role.sizes().greatest().points())
            .mapToObj(FontSize::new)
            .filter(size -> !size.equals(role.builtInFont().size()) && !taken.contains(size))
            .findFirst()
            .orElseThrow();
    }
}
