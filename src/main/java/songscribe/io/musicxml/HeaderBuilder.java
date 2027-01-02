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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeConstants;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;

import org.audiveris.proxymusic.Credit;
import org.audiveris.proxymusic.Encoding;
import org.audiveris.proxymusic.FontStyle;
import org.audiveris.proxymusic.FontWeight;
import org.audiveris.proxymusic.MarginType;
import org.audiveris.proxymusic.Miscellaneous;
import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.PageLayout;
import org.audiveris.proxymusic.PageMargins;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.Supports;
import org.audiveris.proxymusic.TypedText;
import org.audiveris.proxymusic.YesNo;

import songscribe.dom.CreditedName;
import songscribe.dom.DocumentScale;
import songscribe.dom.LineRest;
import songscribe.dom.MarginMirroring;
import songscribe.dom.PageSetup;
import songscribe.dom.PartialDate;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.engraving.Staff;
import songscribe.font.DocumentFont;
import songscribe.font.FontKey;

/**
 * Builds the {@code score-header} portion of a {@link ScorePartwise} graph.
 */
final class HeaderBuilder {

    // Ignored on read. %d is substituted with the current year.
    private static final String COPYRIGHT =
        "Copyright © %d Sri Chinmoy Centre, Creative Commons BY-NC-ND 4.0";

    // Fixed, never read.
    private static final String MUSIC_FONT_FAMILY = "Bravura";

    // SMuFL makes the em of a music font four staff spaces, the height of a staff.
    private static final double MUSIC_FONT_EM_SS = Staff.STAFF_HEIGHT_SS;
    private static final String MUSIC_FONT_SIZE =
        String.valueOf(DocumentScale.docPxToPoints(DocumentScale.ssToDocPx(MUSIC_FONT_EM_SS)));

    // Fixed, never read.
    private static final BigDecimal SCALING_TENTHS = new BigDecimal("40");
    private static final BigDecimal SCALING_MILLIMETERS = BigDecimal.valueOf(DocumentScale.STAFF_SPACE_MILLIMETERS)
        .multiply(SCALING_TENTHS)
        .divide(MusicXmlUnits.EXACT_TENTHS_PER_STAFF_SPACE)
        .stripTrailingZeros();

    private static final String LYRIC_LANGUAGE_DEFAULT = "en";

    private static final Ss NO_SHIFT = new Ss(0);

    // SongScribe's single-staff model has no inter-staff spacing, so a zero distance is written
    // and ignored on read.
    private static final BigDecimal STAFF_DISTANCE_TENTHS = BigDecimal.ZERO;

    private HeaderBuilder() {}

    /**
     * The header texts that come from the clock. One instance serves a whole build: a second one
     * can read a later year from the clock, and the {@code <rights>} element and the rights
     * {@code <credit>} then disagree.
     */
    record HeaderText(String rights, LocalDate encodingDate) {

        static HeaderText from(Clock clock) {
            var currentDate = LocalDate.now(clock);
            var rights = String.format(Locale.ROOT, COPYRIGHT, currentDate.getYear());

            return new HeaderText(rights, currentDate);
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

    static void buildIdentification(
            BuildContext context, ScorePartwise scorePartwise, HeaderText headerText) {
        var song = context.song();
        var attribution = song.getMetadata().attribution();
        var factory = context.factory();

        var identification = factory.createIdentification();
        var creators = identification.getCreator();
        var music = attribution.music();
        creators.add(newCreator(factory, music.credit().name(), CreatorType.COMPOSER));
        creators.add(newCreator(factory, attribution.words().name(), CreatorType.LYRICIST));

        if (music.arrangement()) {
            creators.add(newCreator(factory, CreditedName.SRI_CHINMOY, CreatorType.ARRANGER));
        }

        var rights = factory.createTypedText();
        rights.setValue(headerText.rights());
        identification.getRights().add(rights);

        identification.setEncoding(buildEncoding(factory, headerText));
        identification.setMiscellaneous(buildMiscellaneous(factory, song));

        scorePartwise.setIdentification(identification);
    }

    private static TypedText newCreator(ObjectFactory factory, CreditedName name, CreatorType type) {
        var creator = factory.createTypedText();
        creator.setValue(name.text());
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

    private static XMLGregorianCalendar toEncodingDate(LocalDate date) {
        try {
            return DatatypeFactory.newInstance().newXMLGregorianCalendarDate(
                date.getYear(), date.getMonthValue(), date.getDayOfMonth(), DatatypeConstants.FIELD_UNDEFINED);
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException("No XML datatype factory available", e);
        }
    }

    private static Miscellaneous buildMiscellaneous(ObjectFactory factory, Song song) {
        var fields = new LinkedHashMap<MiscellaneousField, String>();
        var attribution = song.getMetadata().attribution();
        var music = attribution.music().credit();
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

        fields.put(MiscellaneousField.LYRICS_SOURCE, LyricsSourceMapping.toMusicXml(words.source()));
        fields.put(MiscellaneousField.MUSIC_SOURCE, MusicSourceMapping.toMusicXml(music.source()));

        if (attribution.unofficialTranslation()) {
            fields.put(MiscellaneousField.UNOFFICIAL_TRANSLATION, MiscellaneousField.TRUE);
        }

        var fonts = song.getFonts();

        for (var fontKey : FontKey.values()) {
            var font = fonts.get(fontKey);
            var fontFields = FontFields.from(fontKey);
            fields.put(fontFields.name(), font.psName());
            fields.put(fontFields.size(), sizeText(font));
        }

        var rowHeightAdjustmentSs = song.getRowHeightAdjustmentSs().value();

        if (rowHeightAdjustmentSs != 0) {
            fields.put(MiscellaneousField.ROW_HEIGHT_ADJUSTMENT, String.valueOf(rowHeightAdjustmentSs));
        }

        var lineRest = song.getLineRest();

        if (!lineRest.equals(LineRest.DEFAULT)) {
            fields.put(MiscellaneousField.DEFAULT_REST_LENGTH, String.valueOf(lineRest.valueSs()));
        }

        if (song.getPageSetup().mirroring() == MarginMirroring.FIRST_PAGE_LEFT) {
            fields.put(MiscellaneousField.VERSO_FIRST, MiscellaneousField.TRUE);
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

    static void buildDefaults(BuildContext context, ScorePartwise scorePartwise) {
        var song = context.song();
        var fonts = song.getFonts();
        var factory = context.factory();

        var defaults = factory.createDefaults();

        var scaling = factory.createScaling();
        scaling.setMillimeters(SCALING_MILLIMETERS);
        scaling.setTenths(SCALING_TENTHS);
        defaults.setScaling(scaling);

        defaults.setPageLayout(buildPageLayout(factory, song.getPageSetup()));

        var staffLayout = factory.createStaffLayout();
        staffLayout.setStaffDistance(STAFF_DISTANCE_TENTHS);
        defaults.getStaffLayout().add(staffLayout);

        var musicFont = factory.createEmptyFont();
        musicFont.setFontFamily(MUSIC_FONT_FAMILY);
        musicFont.setFontSize(MUSIC_FONT_SIZE);
        defaults.setMusicFont(musicFont);

        var wordFont = factory.createEmptyFont();
        var annotationFont = fonts.get(FontKey.ANNOTATION);
        wordFont.setFontFamily(annotationFont.psName());
        wordFont.setFontSize(sizeText(annotationFont));
        defaults.setWordFont(wordFont);

        var lyricFont = factory.createLyricFont();
        var lyricsFont = fonts.get(FontKey.LYRICS);
        lyricFont.setFontFamily(lyricsFont.psName());
        lyricFont.setFontSize(sizeText(lyricsFont));
        defaults.getLyricFont().add(lyricFont);

        var lyricLanguage = factory.createLyricLanguage();
        lyricLanguage.setLang(LYRIC_LANGUAGE_DEFAULT);
        defaults.getLyricLanguage().add(lyricLanguage);

        scorePartwise.setDefaults(defaults);
    }

    private static PageLayout buildPageLayout(ObjectFactory factory, PageSetup pageSetup) {
        var paper = pageSetup.paper();
        var pageLayout = factory.createPageLayout();
        pageLayout.setPageHeight(MusicXmlUnits.ssAsExactTenths(paper.height()));
        pageLayout.setPageWidth(MusicXmlUnits.ssAsExactTenths(paper.width()));

        var margins = pageLayout.getPageMargins();

        switch (pageSetup.mirroring()) {
            case NONE -> margins.add(newPageMargins(factory, pageSetup, MarginType.BOTH, 0));
            case FIRST_PAGE_RIGHT, FIRST_PAGE_LEFT -> {
                // The type names the page number, which is one more than the page index.
                margins.add(newPageMargins(factory, pageSetup, MarginType.ODD, 0));
                margins.add(newPageMargins(factory, pageSetup, MarginType.EVEN, 1));
            }
        }

        return pageLayout;
    }

    /**
     * @param pageIndex one of the pages that {@code type} names, counted from 0
     */
    private static PageMargins newPageMargins(
        ObjectFactory factory, PageSetup pageSetup, MarginType type, int pageIndex) {
        var margins = pageSetup.marginsOn(pageIndex);
        var pageMargins = factory.createPageMargins();
        pageMargins.setType(type);
        pageMargins.setLeftMargin(MusicXmlUnits.ssAsExactTenths(margins.left()));
        pageMargins.setRightMargin(MusicXmlUnits.ssAsExactTenths(margins.right()));
        pageMargins.setTopMargin(MusicXmlUnits.ssAsExactTenths(margins.top()));
        pageMargins.setBottomMargin(MusicXmlUnits.ssAsExactTenths(margins.bottom()));

        return pageMargins;
    }

    static void buildCredits(BuildContext context, ScorePartwise scorePartwise, HeaderText headerText) {
        var song = context.song();
        var metadata = song.getMetadata();
        var attribution = metadata.attribution();
        var music = attribution.music();
        var musicCredit = music.credit();
        var wordsCredit = attribution.words();
        var entries = new ArrayList<CreditEntry>();

        entries.add(new CreditEntry(CreditType.TITLE, metadata.numberedTitle()));
        entries.add(new CreditEntry(CreditType.SUBTITLE, metadata.subtitle().text()));
        entries.add(new CreditEntry(CreditType.COMPOSER, musicCredit.name().text()));
        entries.add(new CreditEntry(CreditType.LYRICIST, wordsCredit.name().text()));

        if (music.arrangement()) {
            entries.add(new CreditEntry(CreditType.ARRANGER, CreditedName.SRI_CHINMOY.text()));
        }

        if (musicCredit.date() instanceof PartialDate.Stated compositionDate) {
            entries.add(new CreditEntry(CreditType.COMPOSITION_DATE, compositionDate.isoDate()));
        }

        if (wordsCredit.date() instanceof PartialDate.Stated lyricsDate) {
            entries.add(new CreditEntry(CreditType.LYRICS_DATE, lyricsDate.isoDate()));
        }

        entries.add(new CreditEntry(CreditType.RIGHTS, headerText.rights()));
        entries.add(new CreditEntry(CreditType.PLACE, attribution.place()));
        entries.add(new CreditEntry(CreditType.UNDERLYRICS, song.getUnderLyrics()));
        entries.add(new CreditEntry(CreditType.BANGLA_LYRICS, song.getBanglaLyrics()));
        entries.add(new CreditEntry(CreditType.TRANSLATION, song.getTranslatedLyrics()));
        entries.add(new CreditEntry(CreditType.FOOTNOTES, song.getFootnotes()));

        var credits = scorePartwise.getCredit();

        for (var entry : entries) {
            addCredit(context, credits, entry);
        }
    }

    /**
     * One {@code <credit>} to write.
     */
    private record CreditEntry(CreditType creditType, String text) {}

    /**
     * A blank text writes no {@code <credit>}. {@code default-x}/{@code default-y} are never set.
     */
    private static void addCredit(BuildContext context, List<Credit> credits, CreditEntry entry) {
        var creditType = entry.creditType();
        var text = entry.text();
        var style = creditType.style;

        if (text.isBlank()) {
            return;
        }

        var factory = context.factory();
        var credit = factory.createCredit();
        var items = credit.getCreditTypeOrLinkOrBookmark();
        items.add(factory.createCreditCreditType(creditType.token()));

        var fonts = context.song().getFonts();
        var statedFont = fonts.get(creditType.fontKey);
        var font = fonts.getFont(creditType.fontKey);
        var creditWords = factory.createFormattedText();
        creditWords.setValue(text);
        creditWords.setFontFamily(statedFont.psName());
        creditWords.setFontSize(sizeText(statedFont));
        creditWords.setFontWeight(font.isBold() ? FontWeight.BOLD : FontWeight.NORMAL);
        creditWords.setFontStyle(font.isItalic() ? FontStyle.ITALIC : FontStyle.NORMAL);
        creditWords.setJustify(style.justify());
        creditWords.setLang(style.xmlLang());
        creditWords.setRelativeY(MusicXmlUnits.verticalShiftTenths(
            style.takesAttributionOffset() ? context.song().getAttributionUserYOffsetSs() : NO_SHIFT));

        items.add(factory.createCreditCreditWords(creditWords));
        credits.add(credit);
    }

    private static String sizeText(DocumentFont font) {
        return String.valueOf(font.size().points());
    }
}
