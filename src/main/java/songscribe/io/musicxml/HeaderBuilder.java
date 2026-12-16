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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;

import org.audiveris.proxymusic.Credit;
import org.audiveris.proxymusic.Encoding;
import org.audiveris.proxymusic.FontStyle;
import org.audiveris.proxymusic.FontWeight;
import org.audiveris.proxymusic.LeftCenterRight;
import org.audiveris.proxymusic.Miscellaneous;
import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.Supports;
import org.audiveris.proxymusic.TypedText;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.PartialDate;
import songscribe.dom.Person;
import songscribe.dom.Song;
import songscribe.font.FontKey;

/**
 * Builds the {@code score-header} portion of a {@link ScorePartwise} graph:
 * {@code <movement-number>}/{@code <movement-title>}, {@code <identification>}, {@code <defaults>}
 * and the {@code <credit>} list.
 */
final class HeaderBuilder {

    private static final Logger LOG = LoggerFactory.getLogger(HeaderBuilder.class);

    private HeaderBuilder() {}

    /**
     * The header texts that come from the clock. One instance serves a whole build: a second one
     * can read a later year from the clock, and the {@code <rights>} element and the rights
     * {@code <credit>} then disagree.
     */
    record HeaderText(String rights, String encodingDate) {

        static HeaderText of(Clock clock) {
            var currentDate = LocalDate.now(clock);
            var rights = String.format(Locale.ROOT, MusicXmlTags.COPYRIGHT, currentDate.getYear());
            var encodingDate = currentDate.format(DateTimeFormatter.ISO_LOCAL_DATE);

            return new HeaderText(rights, encodingDate);
        }
    }

    static void buildMovementInfo(BuildContext context, ScorePartwise scorePartwise) {
        var metadata = context.song().getMetadata();
        var number = metadata.number().text();

        if (!number.isEmpty()) {
            scorePartwise.setMovementNumber(number);
        }

        scorePartwise.setMovementTitle(metadata.title().text());
    }

    /**
     * The {@code <encoding>} block is dated from {@code headerText} so tests can pin a fixed date.
     */
    static void buildIdentification(
            BuildContext context, ScorePartwise scorePartwise, HeaderText headerText) {
        var song = context.song();
        var attribution = song.getMetadata().attribution();
        var factory = context.factory();

        var identification = factory.createIdentification();
        var creators = identification.getCreator();
        var music = attribution.music();
        creators.add(newCreator(factory, music.composer(), CreatorType.COMPOSER));
        creators.add(newCreator(factory, attribution.words().lyricist(), CreatorType.LYRICIST));

        if (music.arrangement()) {
            creators.add(newCreator(factory, Person.SRI_CHINMOY, CreatorType.ARRANGER));
        }

        var rights = factory.createTypedText();
        rights.setValue(headerText.rights());
        identification.getRights().add(rights);

        identification.setEncoding(buildEncoding(factory, headerText));
        identification.setMiscellaneous(buildMiscellaneous(factory, song));

        scorePartwise.setIdentification(identification);
    }

    private static TypedText newCreator(ObjectFactory factory, Person person, CreatorType type) {
        var creator = factory.createTypedText();
        creator.setValue(person.name());
        creator.setType(type.token());
        return creator;
    }

    private static Encoding buildEncoding(ObjectFactory factory, HeaderText headerText) {
        var encoding = factory.createEncoding();
        var items = encoding.getEncodingDateOrEncoderOrSoftware();

        items.add(factory.createEncodingSoftware(SoftwareProvenance.SOFTWARE));
        items.add(factory.createEncodingEncodingDate(toEncodingDate(headerText.encodingDate())));

        for (var feature : SupportedFeature.values()) {
            items.add(factory.createEncodingSupports(newSupports(factory, feature)));
        }

        return encoding;
    }

    private static Supports newSupports(ObjectFactory factory, SupportedFeature feature) {
        var supports = factory.createSupports();
        supports.setElement(feature.element);
        supports.setAttribute(feature.attribute);
        // #REQUIRED in the schema; JAXB omits a null silently, so this must always be set.
        supports.setType(YesNo.YES);
        return supports;
    }

    private static XMLGregorianCalendar toEncodingDate(String isoDate) {
        try {
            return DatatypeFactory.newInstance().newXMLGregorianCalendar(isoDate);
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException("No XML datatype factory available", e);
        }
    }

    private static Miscellaneous buildMiscellaneous(ObjectFactory factory, Song song) {
        var fields = new LinkedHashMap<MiscellaneousField, String>();
        var attribution = song.getMetadata().attribution();
        var music = attribution.music();
        var words = attribution.words();

        if (music.date() instanceof PartialDate.Stated compositionDate) {
            fields.put(MiscellaneousField.COMPOSITION_DATE, compositionDate.isoDate());
        }

        if (words.date() instanceof PartialDate.Stated lyricsDate) {
            fields.put(MiscellaneousField.LYRICS_DATE, lyricsDate.isoDate());
        }

        var place = attribution.place();

        if (!place.isEmpty()) {
            fields.put(MiscellaneousField.COMPOSITION_PLACE, place);
        }

        fields.put(MiscellaneousField.LYRICS_SOURCE, words.source().name());
        fields.put(MiscellaneousField.MUSIC_SOURCE, music.source().name());

        if (attribution.unofficialTranslation()) {
            fields.put(MiscellaneousField.UNOFFICIAL_TRANSLATION, "true");
        }

        var subAttributionFont = song.getFonts().getFont(FontKey.SUB_ATTRIBUTION);
        fields.put(MiscellaneousField.SUB_ATTRIBUTION_FONT, subAttributionFont.getPSName());
        fields.put(MiscellaneousField.SUB_ATTRIBUTION_FONT_SIZE, String.valueOf(subAttributionFont.getSize()));

        var rowHeightAdjustmentSs = song.getRowHeightAdjustmentSs();

        if (rowHeightAdjustmentSs != 0) {
            fields.put(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, String.valueOf(rowHeightAdjustmentSs));
        }

        var defaultRestLengthSs = song.getDefaultRestLengthSs();

        if (defaultRestLengthSs != Song.DEFAULT_REST_LENGTH_SS) {
            fields.put(MiscellaneousField.DEFAULT_REST_LENGTH, String.valueOf(defaultRestLengthSs));
        }

        var miscellaneous = factory.createMiscellaneous();

        for (var field : fields.entrySet()) {
            var miscellaneousField = factory.createMiscellaneousField();
            miscellaneousField.setName(field.getKey().token());
            miscellaneousField.setValue(field.getValue());
            miscellaneous.getMiscellaneousField().add(miscellaneousField);
        }

        return miscellaneous;
    }

    /**
     * {@code <scaling>}, {@code <page-height>}, and {@code <music-font>} are write-forward
     * (fixed) and ignored on read; {@code <page-width>}, {@code <word-font>}, and
     * {@code <lyric-font>} round-trip.
     */
    static void buildDefaults(BuildContext context, ScorePartwise scorePartwise) {
        var song = context.song();
        var fonts = song.getFonts();
        var factory = context.factory();

        var defaults = factory.createDefaults();

        var scaling = factory.createScaling();
        scaling.setMillimeters(new BigDecimal(String.format(Locale.ROOT, "%.0f", MusicXmlTags.SCALING_MILLIMETERS)));
        scaling.setTenths(new BigDecimal(MusicXmlTags.SCALING_TENTHS));
        defaults.setScaling(scaling);

        var pageLayout = factory.createPageLayout();
        pageLayout.setPageHeight(new BigDecimal(MusicXmlTags.PAGE_HEIGHT_TENTHS));
        pageLayout.setPageWidth(MusicXmlUnits.ssAsTenths(lineWidthSs(song)));
        defaults.setPageLayout(pageLayout);

        var staffLayout = factory.createStaffLayout();
        staffLayout.setStaffDistance(new BigDecimal(MusicXmlUnits.STAFF_DISTANCE_TENTHS));
        defaults.getStaffLayout().add(staffLayout);

        var musicFont = factory.createEmptyFont();
        musicFont.setFontFamily(MusicXmlTags.MUSIC_FONT_FAMILY);
        musicFont.setFontSize(MusicXmlTags.MUSIC_FONT_SIZE);
        defaults.setMusicFont(musicFont);

        var wordFont = factory.createEmptyFont();
        var annotationFont = fonts.getFont(FontKey.ANNOTATION);
        wordFont.setFontFamily(annotationFont.getPSName());
        wordFont.setFontSize(String.valueOf(annotationFont.getSize()));
        defaults.setWordFont(wordFont);

        var lyricFont = factory.createLyricFont();
        var lyricsFont = fonts.getFont(FontKey.LYRICS);
        lyricFont.setFontFamily(lyricsFont.getPSName());
        lyricFont.setFontSize(String.valueOf(lyricsFont.getSize()));
        defaults.getLyricFont().add(lyricFont);

        var lyricLanguage = factory.createLyricLanguage();
        lyricLanguage.setLang(MusicXmlTags.LYRIC_LANGUAGE_DEFAULT);
        defaults.getLyricLanguage().add(lyricLanguage);

        scorePartwise.setDefaults(defaults);
    }

    /**
     * Never zero or negative: nothing on the read side rejects a zero-width staff, and the
     * document would reopen with every line clipped.
     */
    private static double lineWidthSs(Song song) {
        var lineWidthSs = song.getLineWidthSs().value();

        if (lineWidthSs > 0) {
            return lineWidthSs;
        }

        LOG.warn(
            "Song has a non-positive line width ({} ss); using the fallback {} ss instead",
            lineWidthSs, Song.FALLBACK_LINE_WIDTH_SS);

        return Song.FALLBACK_LINE_WIDTH_SS;
    }

    static void buildCredits(BuildContext context, ScorePartwise scorePartwise, HeaderText headerText) {
        var song = context.song();
        var metadata = song.getMetadata();
        var attribution = metadata.attribution();
        var music = attribution.music();
        var words = attribution.words();
        var credits = scorePartwise.getCredit();

        addCredit(context, credits, CreditType.TITLE, metadata.numberedTitle(), CreditStyle.centered());
        addCredit(context, credits, CreditType.SUBTITLE, metadata.subtitle().text(), CreditStyle.plain());

        var attributionRelativeYSs = song.getAttributionUserYOffsetSs();

        addAttributionCredit(context, credits, CreditType.COMPOSER,
            music.composer().name(), attributionRelativeYSs);
        addAttributionCredit(context, credits, CreditType.LYRICIST,
            words.lyricist().name(), attributionRelativeYSs);

        if (music.arrangement()) {
            addAttributionCredit(context, credits, CreditType.ARRANGER,
                Person.SRI_CHINMOY.name(), attributionRelativeYSs);
        }

        if (music.date() instanceof PartialDate.Stated compositionDate) {
            addAttributionCredit(context, credits, CreditType.COMPOSITION_DATE,
                compositionDate.isoDate(), attributionRelativeYSs);
        }

        if (words.date() instanceof PartialDate.Stated lyricsDate) {
            addAttributionCredit(context, credits, CreditType.LYRICS_DATE,
                lyricsDate.isoDate(), attributionRelativeYSs);
        }

        addAttributionCredit(context, credits, CreditType.RIGHTS,
            headerText.rights(), attributionRelativeYSs);
        addAttributionCredit(context, credits, CreditType.PLACE,
            attribution.place(), attributionRelativeYSs);

        addCredit(context, credits, CreditType.UNDERLYRICS, song.getUnderLyrics(), CreditStyle.plain());
        addCredit(context, credits, CreditType.BANGLA_LYRICS,
            song.getBanglaLyrics(), CreditStyle.inLanguage(MusicXmlTags.CREDIT_LANGUAGE_BANGLA));
        addCredit(context, credits, CreditType.TRANSLATION, song.getTranslatedLyrics(), CreditStyle.plain());
        addCredit(context, credits, CreditType.FOOTNOTES, song.getFootnotes(), CreditStyle.plain());
    }

    private record CreditStyle(
        @Nullable LeftCenterRight justify,
        @Nullable Double relativeYSs,
        @Nullable String xmlLang) {

        private static final CreditStyle PLAIN = new CreditStyle(null, null, null);

        static CreditStyle plain() {
            return PLAIN;
        }

        static CreditStyle centered() {
            return new CreditStyle(LeftCenterRight.CENTER, null, null);
        }

        /**
         * Written even when the offset is {@code 0}: the reader cannot tell an omitted attribute
         * from a deliberate zero.
         */
        static CreditStyle atOffset(double offsetSs) {
            return new CreditStyle(null, offsetSs, null);
        }

        static CreditStyle inLanguage(String language) {
            return new CreditStyle(null, null, language);
        }
    }

    private static void addAttributionCredit(
            BuildContext context, List<Credit> credits, CreditType creditType, String text, double relativeYSs) {
        addCredit(context, credits, creditType, text, CreditStyle.atOffset(relativeYSs));
    }

    /**
     * {@code default-x}/{@code default-y} are never set here.
     */
    private static void addCredit(
            BuildContext context,
            List<Credit> credits,
            CreditType creditType,
            String text,
            CreditStyle style) {
        if (text.isBlank()) {
            return;
        }

        var factory = context.factory();
        var credit = factory.createCredit();
        var items = credit.getCreditTypeOrLinkOrBookmark();
        items.add(factory.createCreditCreditType(creditType.token()));

        var font = context.song().getFonts().getFont(creditType.fontKey);
        var creditWords = factory.createFormattedText();
        creditWords.setValue(text);
        creditWords.setFontFamily(font.getPSName());
        creditWords.setFontSize(String.valueOf(font.getSize()));
        creditWords.setFontWeight(font.isBold() ? FontWeight.BOLD : FontWeight.NORMAL);
        creditWords.setFontStyle(font.isItalic() ? FontStyle.ITALIC : FontStyle.NORMAL);
        creditWords.setJustify(style.justify());
        creditWords.setLang(style.xmlLang());

        var relativeYSs = style.relativeYSs();

        if (relativeYSs != null) {
            creditWords.setRelativeY(MusicXmlUnits.ssAsTenths(relativeYSs));
        }

        items.add(factory.createCreditCreditWords(creditWords));
        credits.add(credit);
    }
}
