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
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.audiveris.proxymusic.Defaults;
import org.audiveris.proxymusic.FormattedText;
import org.audiveris.proxymusic.PageLayout;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.TypedText;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Attribution;
import songscribe.dom.ChangeReason;
import songscribe.dom.Credit;
import songscribe.dom.CreditedName;
import songscribe.dom.DocPx;
import songscribe.dom.FileDate;
import songscribe.dom.LineRest;
import songscribe.dom.LyricsSource;
import songscribe.dom.MarginLimits;
import songscribe.dom.MusicCredit;
import songscribe.dom.MusicSource;
import songscribe.dom.PageSetup;
import songscribe.dom.PaperSize;
import songscribe.dom.PartialDate;
import songscribe.dom.RecordedChange;
import songscribe.dom.SongMetadata;
import songscribe.dom.SongNumber;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.dom.Ss;
import songscribe.dom.StoredLayout;
import songscribe.font.DocumentFont;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.StatedFontSize;
import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.TagName;

/**
 * Reads the {@link ScoreHeader} of an unmarshalled {@code <score-partwise>}: the inverse of
 * {@link HeaderBuilder}.
 *
 * <p>The head states composer, dates and place, and a credit repeats them for display only, so the
 * text of such a credit is never read. A font that the head states in its font fields wins over the
 * font of {@code <defaults>} and of a credit.
 *
 * <p>Besides the font fields, {@code <word-font>} states the font of {@link FontKey#ANNOTATION},
 * {@code <lyric-font>} that of {@link FontKey#LYRICS}, and each credit that of the role its
 * {@link CreditType} names. No credit and no element of {@code <defaults>} states the font of
 * {@link FontKey#SUB_ATTRIBUTION} or of {@link FontKey#PAGE_NUMBER}, so only their font fields do.
 */
final class HeaderMapper {

    /** {@code null} when the file has no such field. */
    private @Nullable String versoFirst = null;

    private LineRest lineRest = LineRest.DEFAULT;
    private Ss attributionUserYOffsetSs = new Ss(0);

    private double rowHeightAdjustmentSs = 0;

    private String underLyrics = "";
    private String banglaLyrics = "";
    private String translation = "";
    private String footnotes = "";

    private record StatedFont(String psName, StatedFontSize size) {}

    private final Map<FontKey, StatedFont> statedFonts = new EnumMap<>(FontKey.class);
    private final Map<MiscellaneousField, String> fontFieldTexts = new EnumMap<>(MiscellaneousField.class);

    private String title = "";
    private String number = "";
    private String place = "";

    private String composer = "";
    private String lyricist = "";
    private boolean arrangement = Attribution.DEFAULT.music().arrangement();

    private boolean unofficialTranslation = Attribution.DEFAULT.unofficialTranslation();
    private LyricsSource lyricsSource = Attribution.DEFAULT.words().source();

    private @Nullable MusicSource musicSource = null;

    private FileDate musicDate = FileDate.NONE;
    private FileDate wordsDate = FileDate.NONE;

    // The writer writes no credit for a blank subtitle, so a file with no subtitle credit has a blank one.
    private String subtitle = "";

    private final Set<SupportedFeature> features;

    private HeaderMapper(Set<SupportedFeature> features) {
        this.features = features;
    }

    /**
     * What the {@link ScoreHeader#pageSetup()} of the result is:
     *
     * <ul>
     *   <li>A file with {@code <page-margins>} states its paper and its margins. Margins that are not
     *       legal are made legal and reported, as {@link PageSetup#ofFile} states. Margins that are
     *       incomplete or contradictory become those of {@link PageSetup#ofNewSong} on the paper of the
     *       file, with one {@link ChangeReason.General#PAGE_MARGINS_UNUSABLE} in the changes. Such are:
     *       elements other than one of {@code type="both"}, or one of {@code type="odd"} with one of
     *       {@code type="even"}; an {@code even} element that is not the {@code odd} one with its left
     *       and its right margin exchanged; an absent margin; and a {@code verso-first} field that is
     *       not {@code true}, or that stands beside {@code type="both"}.
     *   <li>In a file without {@code <page-margins>}, {@code <page-width>} is the width of the lines,
     *       which are centered on {@code unstatedPaper}. A line too wide for the paper becomes the
     *       widest that fits, with one {@link ChangeReason.General#LINE_TOO_WIDE_FOR_PAGE} in the
     *       changes. A line shorter than {@link MarginLimits#LEAST_LINE_WIDTH} gets that
     *       width, with one {@link ChangeReason.General#LINE_TOO_SHORT}.
     * </ul>
     *
     * <p>A role that the file names no font for has the font that
     * {@link DocumentFonts#stating} gives it. The result keeps every font name the file states,
     * installed or not. A font size is in points in a file that declares
     * {@link SupportedFeature#FONT_SIZE}, and in document pixels in any other file. The result has the
     * nearest whole point, where a half rounds up, and the changes do not report the rounding. A size
     * outside the {@link FontKey#sizes()} of its role becomes the nearest limit, with one change for the
     * role; a size that a font field replaces is not reported. A file
     * that states no source of the music gives the music
     * {@link MusicSource#OTHER} when the source of the words is {@link LyricsSource#OTHER}, and the
     * source of {@link Attribution#DEFAULT} otherwise, because a SongScribe older than the field
     * credited the music that way. A {@code <creator>}, a {@code <miscellaneous-field>}
     * or a {@code <credit-type>} of a kind that this SongScribe does not define is dropped, because a
     * newer minor version can write one. A song number that is not a number is dropped and reported
     * as a change. A title that is missing or has no visible text becomes {@link SongTitle#untitled()}
     * and is reported as a change.
     *
     * @param score a score that {@link MusicXmlParser#parse} returned, so who wrote it has been
     *     judged and it has an {@code <identification>}
     * @param unstatedPaper the paper of a file without {@code <page-margins>}
     * @param features the features that {@code score} declares
     * @throws DamagedDocumentException if the file lacks an element or attribute that SongScribe always
     *     writes: {@code <defaults>}, {@code <page-layout>}, {@code <page-width>},
     *     {@code <page-height>} in a file with {@code <page-margins>}, {@code <miscellaneous>}, {@code <word-font>}, {@code <lyric-font>}, the
     *     {@code <credit-type>} or {@code <credit-words>} of a credit, or the {@code font-family} or
     *     {@code font-size} of a font; or if a role states one of its two font fields without the
     *     other; or if it states a value that SongScribe never writes: a size of the page that is not
     *     that of a {@link PaperSize}, in a file with {@code <page-margins>}, a line width that is not
     *     positive, a line rest below {@link LineRest#MIN_SS}, a size of the page, a margin, a line
     *     width or a line rest that is not finite, a font size that is not a finite number greater than 0,
     *     a row height adjustment or a line
     *     rest whose text is not a number, a lyrics or music source that the writer has no name for, or a translation flag that is
     *     not {@code true}
     */
    static ScoreHeader read(ScorePartwise score, PaperSize unstatedPaper, Set<SupportedFeature> features)
        throws DamagedDocumentException {
        var defaults = ProxyMusicAccess.require(score.getDefaults(), missingElement(MusicXmlTags.SCORE_PARTWISE, MusicXmlTags.DEFAULTS));
        var pageLayout = ProxyMusicAccess.require(defaults.getPageLayout(), missingElement(MusicXmlTags.DEFAULTS, MusicXmlTags.PAGE_LAYOUT));
        var mapper = new HeaderMapper(features);
        mapper.mapScore(score, defaults);

        return mapper.header(pageLayout, new PageSetupMapper(unstatedPaper));
    }

    static String missingElement(String parent, String child) {
        return "<" + parent + "> is missing its <" + child + "> element";
    }

    private ScoreHeader header(PageLayout pageLayout, PageSetupMapper pageSetupMapper)
        throws DamagedDocumentException {
        var changes = new ArrayList<RecordedChange>();
        var metadata = metadata(changes::add);
        var pageSetup = pageSetupMapper.read(pageLayout, versoFirst, changes::add);
        var fonts = fonts(changes::add);

        return new ScoreHeader(
            pageSetup,
            new StoredLayout(lineRest, attributionUserYOffsetSs),
            metadata,
            changes,
            new Ss(rowHeightAdjustmentSs),
            underLyrics,
            banglaLyrics,
            translation,
            footnotes,
            fonts);
    }

    private DocumentFonts fonts(Consumer<? super RecordedChange> report) {
        return DocumentFonts.stating(statedFonts.entrySet().stream()
            .map(entry -> {
                var role = entry.getKey();
                var statedFont = entry.getValue();
                return new DocumentFont(role, statedFont.psName(), statedFont.size().nearestIn(role, report));
            })
            .toList());
    }

    private void mapScore(ScorePartwise score, Defaults defaults) throws DamagedDocumentException {
        mapMovement(score);
        mapIdentification(score);
        mapDefaults(defaults);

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

    private void mapIdentification(ScorePartwise score) throws DamagedDocumentException {
        var identification = score.getIdentification();

        for (var creator : identification.getCreator()) {
            applyCreator(creator);
        }

        var miscellaneous = ProxyMusicAccess.require(
            identification.getMiscellaneous(), missingElement(MusicXmlTags.IDENTIFICATION, MusicXmlTags.MISCELLANEOUS));

        for (var field : miscellaneous.getMiscellaneousField()) {
            applyMiscField(field);
        }
    }

    /**
     * {@code <scaling>}, {@code <staff-layout>}, {@code <music-font>} and {@code <lyric-language>} are
     * write-forward.
     */
    private void mapDefaults(Defaults defaults) throws DamagedDocumentException {
        var wordFont = ProxyMusicAccess.require(defaults.getWordFont(), missingElement(MusicXmlTags.DEFAULTS, MusicXmlTags.WORD_FONT));
        applyFont(FontKey.ANNOTATION, MusicXmlTags.WORD_FONT, new FontAttributes(wordFont.getFontFamily(), wordFont.getFontSize()));

        var lyricFonts = defaults.getLyricFont();

        if (lyricFonts.isEmpty()) {
            throw DocumentValidation.corrupt(missingElement(MusicXmlTags.DEFAULTS, MusicXmlTags.LYRIC_FONT));
        }

        var lyricFont = lyricFonts.getFirst();
        applyFont(FontKey.LYRICS, MusicXmlTags.LYRIC_FONT, new FontAttributes(lyricFont.getFontFamily(), lyricFont.getFontSize()));
    }

    private void applyLineRest(MiscellaneousField field, String text) throws DamagedDocumentException {
        var tag = field.tagName();
        lineRest = DocumentValidation.convert(tag, DocumentValidation.parseDoubleOrThrow(tag, text), LineRest::new);
    }

    private void mapCredit(org.audiveris.proxymusic.Credit credit) throws DamagedDocumentException {
        var parts = credit.getCreditTypeOrLinkOrBookmark();

        // The writer emits exactly one of each.
        var creditTypeToken = ProxyMusicAccess.require(
            ProxyMusicAccess.firstJaxbValue(parts, MusicXmlTags.CREDIT_TYPE, String.class),
            missingElement(MusicXmlTags.CREDIT, MusicXmlTags.CREDIT_TYPE));
        var creditWords = ProxyMusicAccess.require(
            ProxyMusicAccess.firstJaxbValue(parts, MusicXmlTags.CREDIT_WORDS, FormattedText.class),
            missingElement(MusicXmlTags.CREDIT, MusicXmlTags.CREDIT_WORDS));

        var creditType = XmlToken.forToken(CreditType.class, creditTypeToken);

        if (creditType == null) {
            return;
        }

        var text = orEmpty(creditWords.getValue());
        applyFont(
            creditType.fontKey, MusicXmlTags.CREDIT_WORDS,
            new FontAttributes(creditWords.getFontFamily(), creditWords.getFontSize()));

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

    /**
     * The writer emits the same {@code relative-y} on every attribution credit.
     */
    private void readAttributionOffset(FormattedText creditWords) throws DamagedDocumentException {
        attributionUserYOffsetSs = MusicXmlUnits.verticalOffset(creditWords.getRelativeY());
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

    private void applyMiscField(org.audiveris.proxymusic.MiscellaneousField element) throws DamagedDocumentException {
        var field = XmlToken.forToken(MiscellaneousField.class, element.getName());
        var text = orEmpty(element.getValue());

        if (field == null) {
            return;
        }

        switch (field) {
            case COMPOSITION_DATE -> musicDate = FileDate.ofIsoText(text);
            case LYRICS_DATE -> wordsDate = FileDate.ofIsoText(text);
            case COMPOSITION_PLACE -> place = text;
            case LYRICS_SOURCE -> lyricsSource = LyricsSourceMapping.fromMusicXml(text);
            case MUSIC_SOURCE -> musicSource = MusicSourceMapping.fromMusicXml(text);
            case UNOFFICIAL_TRANSLATION -> {
                DocumentValidation.requireTrue(field.tagName(), text);
                unofficialTranslation = true;
            }

            // A staff-space delta stored verbatim (the writer omits it when 0).
            case ROW_HEIGHT_ADJUSTMENT ->
                rowHeightAdjustmentSs = DocumentValidation.parseDoubleOrThrow(field.tagName(), text);

            // The writer omits it at the default.
            case DEFAULT_REST_LENGTH -> applyLineRest(field, text);

            // Any text is kept: one that is not "true" makes the margins unusable, and does not refuse
            // the file.
            case VERSO_FIRST -> versoFirst = text;

            case TITLE_FONT,
                 TITLE_FONT_SIZE,
                 SUBTITLE_FONT,
                 SUBTITLE_FONT_SIZE,
                 LYRICS_FONT,
                 LYRICS_FONT_SIZE,
                 BLOCK_TEXT_FONT,
                 BLOCK_TEXT_FONT_SIZE,
                 ATTRIBUTION_FONT,
                 ATTRIBUTION_FONT_SIZE,
                 SUB_ATTRIBUTION_FONT,
                 SUB_ATTRIBUTION_FONT_SIZE,
                 ANNOTATION_FONT,
                 ANNOTATION_FONT_SIZE,
                 BANGLA_FONT,
                 BANGLA_FONT_SIZE,
                 FOOTNOTE_FONT,
                 FOOTNOTE_FONT_SIZE,
                 PAGE_NUMBER_FONT,
                 PAGE_NUMBER_FONT_SIZE -> fontFieldTexts.put(field, text);
        }
    }

    /** The {@code font-family} and {@code font-size} attributes of one element. */
    private record FontAttributes(@Nullable String family, @Nullable String size) {}

    /**
     * The weight and the style are not read, because the name of the font states them.
     *
     * @param element the element whose attributes {@code attributes} are, which a refusal names
     */
    private void applyFont(FontKey key, String element, FontAttributes attributes) throws DamagedDocumentException {
        var family = ProxyMusicAccess.require(
            attributes.family(), "<" + element + "> is missing its " + MusicXmlTags.ATTR_FONT_FAMILY + " attribute");
        var sizeText = ProxyMusicAccess.require(
            attributes.size(), "<" + element + "> is missing its " + MusicXmlTags.ATTR_FONT_SIZE + " attribute");
        var sizeLabel = new TagName("<" + element + "> " + MusicXmlTags.ATTR_FONT_SIZE);
        statedFonts.put(key, new StatedFont(family, fontSize(sizeLabel, sizeText)));
    }

    /**
     * A role whose two fields the file leaves out keeps its font: a SongScribe older than the fields
     * wrote none. A role with only one of them is damaged.
     */
    private void applyFontFields() throws DamagedDocumentException {
        for (var fontKey : FontKey.values()) {
            var fontFields = FontFields.from(fontKey);
            var nameField = fontFields.name();
            var sizeField = fontFields.size();
            var name = fontFieldTexts.get(nameField);
            var sizeText = fontFieldTexts.get(sizeField);

            if (name == null && sizeText == null) {
                continue;
            }

            statedFonts.put(fontKey, new StatedFont(
                ProxyMusicAccess.require(name, "the " + sizeField.token() + " field has no " + nameField.token() + " field"),
                fontSize(
                    sizeField.tagName(),
                    ProxyMusicAccess.require(sizeText, "the " + nameField.token() + " field has no " + sizeField.token() + " field"))));
        }
    }

    private StatedFontSize fontSize(TagName tag, String text) throws DamagedDocumentException {
        var stated = DocumentValidation.parseDoubleOrThrow(tag, text);

        if (features.contains(SupportedFeature.FONT_SIZE)) {
            return DocumentValidation.convert(tag, stated, StatedFontSize::new);
        }

        return DocumentValidation.convert(tag, stated, docPx -> StatedFontSize.of(new DocPx(docPx)));
    }

    private SongMetadata metadata(Consumer<RecordedChange> report) {
        var composerName = new CreditedName(composer);
        var noDate = PartialDate.EmptyDate.INSTANCE;

        return new SongMetadata(
            SongNumber.ofFileText(number, report),
            SongTitle.ofFileText(title, report),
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

    private MusicSource musicSourceOrDefault() {
        if (musicSource != null) {
            return musicSource;
        }

        return lyricsSource == LyricsSource.OTHER ? MusicSource.OTHER : Attribution.DEFAULT.music().credit().source();
    }

    private static String orEmpty(@Nullable String value) {
        return value == null ? "" : value;
    }
}
