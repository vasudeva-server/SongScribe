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

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.audiveris.proxymusic.FormattedText;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.TypedText;
import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.Attribution;
import songscribe.dom.Credit;
import songscribe.dom.CreditedName;
import songscribe.dom.FileDate;
import songscribe.dom.LineRest;
import songscribe.dom.LyricsSource;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PartialDate;
import songscribe.dom.RecordedChange;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongNumber;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.dom.Ss;
import songscribe.dom.StoredLayout;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * The walk that reads the {@link ScoreHeader} of an unmarshalled {@code <score-partwise>}: the
 * {@code <movement-*>} elements, {@code <identification>}, {@code <defaults>} and
 * the {@code <credit>} blocks.
 * The inverse of {@link HeaderBuilder}.
 *
 * <p><b>Credit routing.</b> The writer emits composer, dates, place and fonts in both the head
 * (canonical) and a {@code <credit>} (display-only). The head value wins, so a hand-edited file
 * cannot corrupt the model through a credit.
 */
final class HeaderMapper {

    private Ss lineWidth;
    private LineRest lineRest = LineRest.DEFAULT;
    private Ss attributionUserYOffsetSs = new Ss(0);

    private double rowHeightAdjustmentSs = 0;

    private String underLyrics = "";
    private String banglaLyrics = "";
    private String translation = "";
    private String footnotes = "";

    // A role takes its font from its FontFields. A file that has none for the role can state the
    // font in <defaults> or on a credit.
    private DocumentFonts documentFonts = DocumentFonts.defaultFonts();

    // The texts of the FontFields that the document has.
    private final Map<MiscellaneousField, String> fontFieldTexts = new EnumMap<>(MiscellaneousField.class);

    private String title = "";
    private String number = "";
    private String place = "";

    // Empty for a document with no <creator>: CreditedName turns an empty composer into Sri Chinmoy
    // and an empty lyricist into the composer.
    private String composer = "";
    private String lyricist = "";

    // The arranger <creator>'s text is always Sri Chinmoy, so its presence is the only information.
    private boolean arrangement = Attribution.DEFAULT.music().arrangement();

    private boolean unofficialTranslation = Attribution.DEFAULT.unofficialTranslation();
    private LyricsSource lyricsSource = Attribution.DEFAULT.words().source();

    // Null when the document states no source for the music.
    private @Nullable MusicSource musicSource = null;

    private FileDate musicDate = FileDate.NONE;
    private FileDate wordsDate = FileDate.NONE;

    // The subtitle recovered from the subtitle credit; empty when the document
    // carries no subtitle credit (a blank subtitle is never written, so absent and
    // empty are indistinguishable).
    private String subtitle = "";

    private HeaderMapper(Ss lineWidth) {
        this.lineWidth = lineWidth;
    }

    /**
     * A role the document names no font for keeps its {@link DocumentFonts#defaultFonts()} value.
     *
     * @param lineWidth the line width when the document states none
     */
    static ScoreHeader read(ScorePartwise score, Ss lineWidth) throws SAXException {
        var mapper = new HeaderMapper(lineWidth);
        mapper.mapScore(score);

        return mapper.header();
    }

    private ScoreHeader header() {
        var changes = new ArrayList<RecordedChange>();
        var metadata = metadata(changes::add);

        return new ScoreHeader(
            new StoredLayout(lineWidth, lineRest, attributionUserYOffsetSs),
            metadata,
            changes,
            new Ss(rowHeightAdjustmentSs),
            underLyrics,
            banglaLyrics,
            translation,
            footnotes,
            documentFonts);
    }

    private void mapScore(ScorePartwise score) throws SAXException {
        mapMovement(score);
        mapIdentification(score);
        mapDefaults(score);

        for (var credit : score.getCredit()) {
            mapCredit(credit);
        }

        // After <defaults> and the credits, because the FontFields win over both.
        applyFontFields();
    }

    private void mapMovement(ScorePartwise score) {
        title = orEmpty(score.getMovementTitle());
        number = orEmpty(score.getMovementNumber());
    }

    private void mapIdentification(ScorePartwise score) throws SAXException {
        var identification = score.getIdentification();

        if (identification == null) {
            return;
        }

        for (var creator : identification.getCreator()) {
            applyCreator(creator);
        }

        var miscellaneous = identification.getMiscellaneous();

        if (miscellaneous != null) {
            for (var field : miscellaneous.getMiscellaneousField()) {
                applyMiscField(field);
            }
        }
    }

    /**
     * {@code <scaling>}, {@code <page-height>}, {@code <staff-layout>},
     * {@code <music-font>} and {@code <lyric-language>} are write-forward. The line width comes only
     * from {@code <page-width>}.
     */
    private void mapDefaults(ScorePartwise score) throws SAXException {
        var defaults = score.getDefaults();

        if (defaults == null) {
            return;
        }

        var pageLayout = defaults.getPageLayout();

        if (pageLayout != null) {
            var lineWidthSs = MusicXmlUnits.statedSs(new TagName(MusicXmlTags.PAGE_WIDTH),pageLayout.getPageWidth());

            if (lineWidthSs != null) {
                applyLineWidth(lineWidthSs);
            }
        }

        var wordFont = defaults.getWordFont();

        if (wordFont != null) {
            applyFont(FontKey.ANNOTATION, new FontAttributes(wordFont.getFontFamily(), wordFont.getFontSize()));
        }

        var lyricFonts = defaults.getLyricFont();

        if (!lyricFonts.isEmpty()) {
            var lyricFont = lyricFonts.getFirst();
            applyFont(FontKey.LYRICS, new FontAttributes(lyricFont.getFontFamily(), lyricFont.getFontSize()));
        }
    }

    private void applyLineWidth(Ss lineWidthSs) throws SAXException {
        if (lineWidthSs.value() <= 0) {
            throw DocumentValidation.corrupt(
                "<{}> is not positive: {} staff spaces", MusicXmlTags.PAGE_WIDTH,
                lineWidthSs.value());
        }

        lineWidth = lineWidthSs;
    }

    private void applyLineRest(MiscellaneousField field, String text) throws SAXException {
        var lineRestSs = MusicXmlUnits.parseDoubleOrThrow(new TagName(field.token()), text);

        try {
            lineRest = new LineRest(lineRestSs);
        } catch (IllegalArgumentException e) {
            throw DocumentValidation.corrupt("<{}> out of range: {}", field.token(), lineRestSs);
        }
    }

    private void mapCredit(org.audiveris.proxymusic.Credit credit) throws SAXException {
        var parts = credit.getCreditTypeOrLinkOrBookmark();
        var creditTypes = ProxyMusicAccess.jaxbValues(parts, MusicXmlTags.CREDIT_TYPE, String.class);
        var creditWordsList = ProxyMusicAccess.jaxbValues(parts, MusicXmlTags.CREDIT_WORDS, FormattedText.class);

        if (creditTypes.isEmpty()) {
            // No <credit-type> to route on, so nothing to read.
            return;
        }

        // The writer emits exactly one of each.
        var creditType = XmlToken.forToken(CreditType.class, creditTypes.getLast());

        if (creditType == null) {
            return;
        }

        var creditWords = lastCreditWords(creditWordsList);
        var text = creditWords == null ? "" : orEmpty(creditWords.getValue());

        if (creditWords != null) {
            applyFont(creditType.fontKey, new FontAttributes(creditWords.getFontFamily(), creditWords.getFontSize()));
        }

        if (creditType.style.takesAttributionOffset()) {
            readAttributionOffset(creditWords);
        }

        switch (creditType) {
            // Canonical — the subtitle has no <movement-*> equivalent, so the credit
            // is its source of truth.
            case SUBTITLE -> subtitle = text;

            // Canonical — no element of the head states the four score-below text blocks.
            case UNDERLYRICS -> underLyrics = text;
            case BANGLA_LYRICS -> banglaLyrics = text;
            case TRANSLATION -> translation = text;
            case FOOTNOTES -> footnotes = text;

            // Display-only — the text is re-derived from <movement-*> and the head
            // <creator>/<rights>/misc-fields, so it is ignored.
            case TITLE,
                 COMPOSER,
                 LYRICIST,
                 ARRANGER,
                 COMPOSITION_DATE,
                 LYRICS_DATE,
                 RIGHTS,
                 PLACE -> {}
        }
    }

    @Nullable
    private static FormattedText lastCreditWords(List<FormattedText> creditWordsList) {
        return creditWordsList.isEmpty() ? null : creditWordsList.getLast();
    }

    /**
     * The writer emits the same {@code relative-y} on every attribution credit.
     */
    private void readAttributionOffset(@Nullable FormattedText creditWords) throws SAXException {
        if (creditWords != null) {
            attributionUserYOffsetSs = MusicXmlUnits.verticalOffset(creditWords.getRelativeY());
        }
    }

    /**
     * The arranger's text is always {@link CreditedName#SRI_CHINMOY}, so only its presence matters.
     */
    private void applyCreator(TypedText creator) {
        var creatorType = XmlToken.forToken(CreatorType.class, creator.getType());
        var text = orEmpty(creator.getValue());

        if (creatorType == null) {
            return;
        }

        switch (creatorType) {
            case COMPOSER -> composer = text;
            case LYRICIST -> lyricist = text;
            case ARRANGER -> arrangement = true;
        }
    }

    private void applyMiscField(org.audiveris.proxymusic.MiscellaneousField element) throws SAXException {
        var field = XmlToken.forToken(MiscellaneousField.class, element.getName());
        var text = orEmpty(element.getValue());

        if (field == null) {
            return;
        }

        switch (field) {
            case COMPOSITION_DATE -> musicDate = FileDate.ofIsoText(text);
            case LYRICS_DATE -> wordsDate = FileDate.ofIsoText(text);
            case COMPOSITION_PLACE -> place = text;
            case LYRICS_SOURCE -> lyricsSource = constantOrThrow(LyricsSource.class, field, text);
            case MUSIC_SOURCE -> musicSource = constantOrThrow(MusicSource.class, field, text);
            case UNOFFICIAL_TRANSLATION -> {
                DocumentValidation.requireTrue(new TagName(field.token()), text);
                unofficialTranslation = true;
            }

            // A staff-space delta stored verbatim (the writer omits it when 0).
            case ROW_HEIGHT_ADJUSTMENT ->
                rowHeightAdjustmentSs = MusicXmlUnits.parseDoubleOrThrow(new TagName(field.token()), text);

            // The writer omits it at the default.
            case DEFAULT_REST_LENGTH -> applyLineRest(field, text);

            case TITLE_FONT,
                 TITLE_FONT_SIZE,
                 SUBTITLE_FONT,
                 SUBTITLE_FONT_SIZE,
                 LYRICS_FONT,
                 LYRICS_FONT_SIZE,
                 ATTRIBUTION_FONT,
                 ATTRIBUTION_FONT_SIZE,
                 SUB_ATTRIBUTION_FONT,
                 SUB_ATTRIBUTION_FONT_SIZE,
                 ANNOTATION_FONT,
                 ANNOTATION_FONT_SIZE,
                 BANGLA_FONT,
                 BANGLA_FONT_SIZE,
                 FOOTNOTE_FONT,
                 FOOTNOTE_FONT_SIZE -> fontFieldTexts.put(field, text);
        }
    }

    /** The {@code font-family} and {@code font-size} attributes of one element. */
    private record FontAttributes(@Nullable String family, @Nullable String size) {}

    /**
     * The weight and the style are not read, because the name of the font states them.
     */
    private void applyFont(FontKey key, FontAttributes attributes) throws SAXException {
        var family = attributes.family();
        var sizeText = attributes.size();

        if (family == null || sizeText == null) {
            return;
        }

        // font-size is a schema decimal; the writer emits an integer point size.
        var size = (int) Math.round(MusicXmlUnits.parseDoubleOrThrow(new TagName(MusicXmlTags.ATTR_FONT_SIZE), sizeText));
        documentFonts = documentFonts.withFont(key, family, size);
    }

    private void applyFontFields() throws SAXException {
        for (var fontKey : FontKey.values()) {
            var fontFields = FontFields.from(fontKey);
            var name = fontFieldTexts.get(fontFields.name());
            var sizeField = fontFields.size();
            var sizeText = fontFieldTexts.get(sizeField);

            if (name != null && sizeText != null) {
                documentFonts = documentFonts.withFont(fontKey, name, MusicXmlUnits.parseIntOrThrow(new TagName(sizeField.token()), sizeText));
            }
        }
    }

    /**
     * Builds the record once, so the subtitle credit's following the head cannot matter.
     */
    private SongMetadata metadata(Consumer<RecordedChange> report) {
        var composerName = new CreditedName(composer);
        var noDate = PartialDate.EmptyDate.INSTANCE;

        return new SongMetadata(
            SongNumber.ofFileText(number, report),
            new SongTitle(title),
            new SongSubtitle(subtitle),
            new Attribution(
                place,
                new MusicCredit(
                    new Credit<>(composerName, musicSourceOrDefault(), noDate).withFileDate(musicDate, report),
                    arrangement),
                new Credit<>(CreditedName.forWords(lyricist, composerName), lyricsSource, noDate)
                    .withFileDate(wordsDate, report),
                unofficialTranslation
            )
        );
    }

    /**
     * A file from a SongScribe that gave the music no source of its own states none. That SongScribe
     * credited the music with a colon when the source of the words was {@link LyricsSource#OTHER}, so
     * such a song keeps its colon.
     */
    private MusicSource musicSourceOrDefault() {
        if (musicSource != null) {
            return musicSource;
        }

        return lyricsSource == LyricsSource.OTHER ? MusicSource.OTHER : Attribution.DEFAULT.music().credit().source();
    }

    /**
     * Fails rather than defaulting: the writer only emits an enum constant name, so an unknown
     * token means a corrupt document.
     */
    private static <E extends Enum<E>> E constantOrThrow(Class<E> type, MiscellaneousField field, String token)
        throws SAXException {
        try {
            return Enum.valueOf(type, token);
        } catch (IllegalArgumentException e) {
            // The IllegalArgumentException is not chained, as in DocumentValidation's own
            // parseXxxOrThrow methods: it says only that the constant does not exist, which the
            // message below already reports, with the field.
            throw DocumentValidation.corrupt(
                "malformed <{}> value: '{}'", field.token(), token);
        }
    }

    private static String orEmpty(@Nullable String value) {
        return value == null ? "" : value;
    }
}
