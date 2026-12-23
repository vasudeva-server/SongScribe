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
package songscribe.io;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

import songscribe.dom.Accidental;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.Direction;
import songscribe.dom.Dots;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.Slide;
import songscribe.dom.StaffElement;
import songscribe.dom.Stem;
import songscribe.dom.Syllabic;
import songscribe.dom.TempoChangeAttachment;
import songscribe.engraving.PitchOutOfRangeException;
import songscribe.engraving.StaffPosition;
import songscribe.util.StringUtils;

public final class StaffElementIO {

    private static final Logger LOG = LoggerFactory.getLogger(StaffElementIO.class);

    // version 1.0
    private static final String XML_NOTE = "note";
    private static final String XML_TYPE = "type";
    private static final String XML_YPOS = "ypos"; // legacy, read for compat
    private static final String XML_STAFF_POSITION = "staffposition";
    private static final String XML_DOTTED = "dotted";
    private static final String XML_PREFIX = "prefix";
    private static final String XML_VOLUME = "volume";
    private static final String XML_GLISSANDO = "glissando";
    private static final String XML_FALL = "fall";

    // version 1.1
    private static final String XML_XPOS = "xpos";
    private static final String XML_PREFIX_IN_PARENTHESIS =
        "prefixinparenthesis";
    private static final String XML_UPPER = "upper";
    private static final String XML_FORCE_ARTICULATION = "forcearticulation";
    private static final String XML_DURATION_ARTICULATION =
        "durationarticulation";
    private static final String XML_SYLLABLE_MOVEMENT = "syllablemovement";
    private static final String XML_SYLLABLE_RELATION_MOVEMENT =
        "syllablerelationmovement";
    private static final String XML_TRILL = "trill";
    private static final String XML_FERMATA = "fermata";
    private static final String XML_FORCE_SYLLABLE = "forcesyllable";
    private static final String XML_BEAT_CHANGE = "beatchange";
    private static final String XML_BEAT_CHANGE_DURATION = "duration";
    private static final String XML_BEAT_CHANGE_BEAT = "beat";
    // Both translate tags are retained for legacy-read compatibility only —
    // recognized on read, never written.
    private static final String XML_GLISSANDO_X1_TRANSLATE =
        "glissandox1translate";
    private static final String XML_GLISSANDO_X2_TRANSLATE =
        "glissandox2translate";
    private static final String XML_STEM_DIRECTION_AUTO = "stemDirectionAuto";
    private static final String XML_INVERT_FRACTION_BEAM_ORIENTATION =
        "invertfractionbeamorientation";

    // version 2.3
    private static final String XML_DYNAMIC = "dynamic";

    // version 2.6
    private static final String XML_LYRIC = "lyric";
    private static final String XML_LYRIC_NUMBER = "number";
    private static final String XML_SYLLABIC = "syllabic";
    private static final String XML_LYRIC_TEXT = "text";
    private static final String XML_EXTEND_TAG = "extend";

    // Maps the historical misspellings that were actually written into old .mssw files to the
    // beat change they stand for. "CROTCHETQUALSDOTTEDCROCHET" and "DOTTEDCROCHETQUALSCROCHET" are
    // not the underscore-less forms (missing E): they are typos preserved in old files and must
    // keep being accepted as-is.
    private static final Map<String, BeatChange> LEGACY_BEAT_CHANGE_NAMES = Map.ofEntries(
        Map.entry("QUAVER_EQUALS_QUAVER", new BeatChange(BeatUnit.QUAVER, BeatUnit.QUAVER)),
        Map.entry("QUAVEREQUALSQUAVER", new BeatChange(BeatUnit.QUAVER, BeatUnit.QUAVER)),
        Map.entry("DOTTED_CROCHET_EQUALS_MINIM", new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.MINIM)),
        Map.entry("DOTTEDCROCHETEQUALSMINIM", new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.MINIM)),
        Map.entry("MINIM_EQUALS_DOTTED_CROCHET", new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET_DOTTED)),
        Map.entry("MINIMEQUALSDOTTEDCROCHET", new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET_DOTTED)),
        Map.entry("CROTCHET_EQUALS_DOTTED_CROCHET", new BeatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET_DOTTED)),
        Map.entry("CROTCHETQUALSDOTTEDCROCHET", new BeatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET_DOTTED)),
        Map.entry("DOTTED_CROCHET_EQUALS_CROCHET", new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)),
        Map.entry("DOTTEDCROCHETQUALSCROCHET", new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET))
    );

    // Maps every legacy element-type spelling — the underscore-less aliases and the retired
    // names the v1.0/v1.1 formats used — to the canonical ElementType constant.
    private static final Map<String, ElementType> LEGACY_ELEMENT_TYPE_NAMES = Map.ofEntries(
        Map.entry("SEMIBREVEREST", ElementType.SEMIBREVE_REST),
        Map.entry("MINIMREST", ElementType.MINIM_REST),
        Map.entry("CROTCHETREST", ElementType.CROTCHET_REST),
        Map.entry("QUAVERREST", ElementType.QUAVER_REST),
        Map.entry("SEMIQUAVERREST", ElementType.SEMIQUAVER_REST),
        Map.entry("DEMISEMIQUAVERREST", ElementType.DEMI_SEMIQUAVER_REST),
        Map.entry("GRACEQUAVER", ElementType.GRACE_QUAVER),
        Map.entry("REPEATLEFT", ElementType.REPEAT_LEFT),
        Map.entry("REPEATRIGHT", ElementType.REPEAT_RIGHT),
        Map.entry("REPEATLEFTRIGHT", ElementType.REPEAT_LEFT_RIGHT),
        Map.entry("BREATHMARK", ElementType.BREATH_MARK),
        Map.entry("SINGLEBARLINE", ElementType.SINGLE_BARLINE),
        Map.entry("DOUBLEBARLINE", ElementType.DOUBLE_BARLINE),
        Map.entry("FINALDOUBLEBARLINE", ElementType.FINAL_DOUBLE_BARLINE),
        Map.entry("LINE", ElementType.SINGLE_BARLINE),
        Map.entry("VERTICALLINE", ElementType.SINGLE_BARLINE),
        Map.entry("GRACE_SEMIQUAVER", ElementType.GRACE_QUAVER),
        Map.entry("GRACE_SEMIQUAVER_EDIT_STEP1", ElementType.GRACE_QUAVER),
        Map.entry("GRACESEMIQUAVER", ElementType.GRACE_QUAVER)
    );

    private static final Map<String, Accidental> ACCIDENTAL_MAP =
        new HashMap<>();

    // Every name in ACCIDENTAL_MAP that belongs to a retired accidental, so a reader
    // can tell a name it converted from one it read as-is. Holds both the canonical
    // legacy names and the underscore-less aliases synthesized from them.
    private static final Set<String> LEGACY_ACCIDENTAL_NAMES = new HashSet<>();

    static {
        for (var accidental : Accidental.values()) {
            putAccidentalNameWithAlias(accidental.name(), accidental, false);
        }

        // Retired accidentals (NATURAL_FLAT, NATURAL_SHARP, DOUBLE_NATURAL)
        // do not exist as enum constants, but old files still serialize
        // them by name. Route their canonical legacy names through the same
        // alias-synthesis loop so the underscore-less variants they were
        // ever written as (e.g. NATURALFLAT) still resolve.
        for (var entry : LegacyAccidentals.legacyNames().entrySet()) {
            putAccidentalNameWithAlias(entry.getKey(), entry.getValue(), true);
        }
    }

    private static void putAccidentalNameWithAlias(
        String accidentalName,
        Accidental accidental,
        boolean isLegacy
    ) {
        putAccidentalName(accidentalName, accidental, isLegacy);

        if (accidentalName.contains("_")) {
            putAccidentalName(accidentalName.replace("_", ""), accidental, isLegacy);
        }
    }

    private static void putAccidentalName(
        String accidentalName,
        Accidental accidental,
        boolean isLegacy
    ) {
        ACCIDENTAL_MAP.put(accidentalName, accidental);

        if (isLegacy) {
            LEGACY_ACCIDENTAL_NAMES.add(accidentalName);
        }
    }

    private StaffElementIO() {
    }

    // Shared by startElement10 and startElement11 so an unknown token is rejected identically on
    // both.
    private static ElementType resolveElementType(@Nullable String name) throws SAXException {
        if (name == null) {
            throw DocumentValidation.corrupt("element type missing");
        }

        var elementType = LEGACY_ELEMENT_TYPE_NAMES.get(name);

        if (elementType == null) {
            try {
                elementType = ElementType.valueOf(name);
            } catch (IllegalArgumentException e) {
                throw DocumentValidation.corrupt("unknown element type: '{}'", name);
            }
        }

        return elementType;
    }

    /**
     * A null or unrecognized value (including the legacy self-closed {@code <extend/>}
     * written by pre-enum versions) defaults to {@link StoredLyric.Extend#START}.
     */
    static StoredLyric.Extend parseExtendType(@Nullable String typeAttr) {
        if (typeAttr == null) {
            return StoredLyric.Extend.START;
        }

        return switch (typeAttr) {
            case "stop" -> StoredLyric.Extend.STOP;
            case "continue" -> StoredLyric.Extend.CONTINUE;
            default -> StoredLyric.Extend.START;
        };
    }

    public static class StaffElementReader {

        @Nullable
        private StaffElement element = null;

        private final LeafTagText leaf = new LeafTagText();

        @org.jetbrains.annotations.Nullable
        private TempoIO.TempoReader tempoReader = null;

        @org.jetbrains.annotations.Nullable
        private AnnotationIO.AnnotationReader annotationReader = null;

        @Nullable
        private Where where;

        // True when the current element had a legacy <trill> tag.
        // LineIO.LineReader reads this after each note and coalesces runs into Trill spans.
        private boolean trillFlagged = false;

        // The legacy stem tags of the current element, combined when the element closes: the
        // <stemdirectionauto> tag marks a stem the notator forced, and <upper> says which way.
        // An <upper> on a stem the notator did not force is a stale cached direction and is
        // ignored, as the layout of the day would have overwritten it.
        private boolean stemForced = false;
        private boolean stemUp = false;

        private final ReaderChanges changes;

        // True when the current element lost a <lyric> whose number names no script.
        // LineIO.LineReader reads this after each note and records the element's line, so each
        // line that lost one is reported once.
        private boolean droppedLyric = false;

        // True when the current element lost a <dynamic> whose type this reader does not know.
        // LineIO.LineReader reads this after each note and reports it on the element's line.
        private boolean droppedDynamic = false;

        // True when the current element holds a tempo change that was hidden with no description
        // and was shown. LineIO.LineReader reads this after each note and records the element's line.
        private boolean shownHiddenTempo = false;

        // State for the lyric currently being parsed (valid while where == LYRIC)
        private int lyricNumber;
        private String lyricSyllabic = "";
        private String lyricText = "";
        private StoredLyric.Extend lyricExtend = StoredLyric.Extend.NONE;

        /**
         * @param changes the changes of the read this reader is part of
         */
        public StaffElementReader(ReaderChanges changes) {
            this.changes = changes;
        }

        /**
         * Valid only after {@code endElement11} returns a non-null element.
         */
        public boolean isTrillFlagged() {
            return trillFlagged;
        }

        /**
         * A lyric whose number names no script is dropped, not refused. Valid only after
         * {@code endElement11} returns a non-null element.
         */
        public boolean droppedLyric() {
            return droppedLyric;
        }

        /**
         * A dynamic of an unknown type is dropped, not refused. Valid only after
         * {@code endElement11} returns a non-null element.
         */
        public boolean droppedDynamic() {
            return droppedDynamic;
        }

        /**
         * A hidden tempo change with no description is shown, not refused. Valid only after
         * {@code endElement11} returns a non-null element.
         */
        public boolean shownHiddenTempo() {
            return shownHiddenTempo;
        }

        public boolean startElement10(String qName, Attributes attributes) throws SAXException {
            if (qName.equals(XML_NOTE)) {
                leaf.reset();
                where = Where.ELEMENT;
                trillFlagged = false;
                droppedLyric = false;
                droppedDynamic = false;
                shownHiddenTempo = false;
                stemForced = false;
                stemUp = false;
                var type = attributes.getValue(XML_TYPE);

                if ("NEWLINE".equals(type)) {
                    where = null;
                    return true;
                }

                element = resolveElementType(type).newInstance();
            } else {
                leaf.open(qName);
            }

            return false;
        }

        public void startElement11(String qName, Attributes attributes) throws SAXException {
            leaf.reset();

            if (where == Where.TEMPO_CHANGE) {
                if (tempoReader == null) {
                    return;
                }

                tempoReader.startElement11(qName);
            } else if (where == Where.ANNOTATION) {
                if (annotationReader == null) {
                    return;
                }

                annotationReader.startElement11(qName);
            } else if (qName.equals(XML_NOTE)) {
                where = Where.ELEMENT;
                trillFlagged = false;
                droppedLyric = false;
                droppedDynamic = false;
                shownHiddenTempo = false;
                stemForced = false;
                stemUp = false;

                element = resolveElementType(attributes.getValue(XML_TYPE)).newInstance();
            } else if (qName.equals(TempoIO.XML_TEMPO)) {
                where = Where.TEMPO_CHANGE;
                tempoReader = new TempoIO.TempoReader();
                tempoReader.startElement11(qName);
            } else if (qName.equals(AnnotationIO.XML_ANNOTATION)) {
                where = Where.ANNOTATION;
                annotationReader = new AnnotationIO.AnnotationReader();
                annotationReader.startElement11(qName);
            } else if (where == Where.ELEMENT) {
                switch (qName) {
                    case XML_LYRIC -> {
                        where = Where.LYRIC;
                        var numberStr = attributes.getValue(XML_LYRIC_NUMBER);
                        lyricNumber = numberStr != null
                            ? DocumentValidation.parseIntOrThrow(new TagName(XML_LYRIC_NUMBER), numberStr)
                            : 1;
                        lyricSyllabic = "";
                        lyricText = "";
                        lyricExtend = StoredLyric.Extend.NONE;
                    }
                    case XML_DYNAMIC -> {
                        if (element != null) {
                            var typeStr = attributes.getValue(XML_TYPE);

                            if (typeStr != null) {
                                try {
                                    var dynamicType = DynamicAttachment.DynamicType.valueOf(typeStr);
                                    attach(element, new DynamicAttachment(dynamicType));
                                } catch (IllegalArgumentException e) {
                                    LOG.warn("Unknown dynamic type: {}, skipping", typeStr);
                                    droppedDynamic = true;
                                }
                            }
                        }
                    }
                    case XML_BEAT_CHANGE -> {
                        var duration = attributes.getValue(XML_BEAT_CHANGE_DURATION);
                        var beat = attributes.getValue(XML_BEAT_CHANGE_BEAT);

                        if (duration != null && beat != null && element != null) {
                            // New two-attribute format (v2.5+)
                            try {
                                attach(element, new BeatChangeAttachment(
                                    new BeatChange(BeatUnit.valueOf(duration), BeatUnit.valueOf(beat))
                                ));
                            } catch (IllegalArgumentException e) {
                                throw DocumentValidation.corrupt(
                                    "unknown beat change: '{}' to '{}'", duration, beat);
                            }
                        } else {
                            // Legacy text-content format — defer to endElement11
                            leaf.open(qName);
                        }
                    }
                    default -> leaf.open(qName);
                }
            } else if (where == Where.LYRIC) {
                if (qName.equals(XML_EXTEND_TAG)) {
                    lyricExtend = parseExtendType(attributes.getValue(XML_TYPE));
                } else {
                    leaf.open(qName);
                }
            }
        }

        @Nullable
        public StaffElement endElement10(String qName) throws SAXException {
            return endElement11(qName);
        }

        @Nullable
        public StaffElement endElement11(String qName) throws SAXException {
            if (where == Where.TEMPO_CHANGE) {
                if (tempoReader == null || element == null) {
                    return null;
                }

                var t = tempoReader.endElement11(qName);

                if (t != null) {
                    attach(element, new TempoChangeAttachment(t));
                    shownHiddenTempo |= tempoReader.shownHiddenMetronome();
                    where = Where.ELEMENT;
                }
            } else if (where == Where.ANNOTATION) {
                if (annotationReader == null || element == null) {
                    return null;
                }

                if (qName.equals(AnnotationIO.XML_ANNOTATION)) {
                    where = Where.ELEMENT;
                    var annotation = annotationReader.finish();

                    if (annotation != null) {
                        attach(element, new AnnotationAttachment(annotation));
                    }
                } else {
                    annotationReader.endElement11(qName);
                }
            } else if (where == Where.LYRIC) {
                if (element == null) {
                    return null;
                }

                if (qName.equals(XML_LYRIC)) {
                    var script = LyricNumbers.toScript(lyricNumber);

                    if (script == null) {
                        droppedLyric = true;
                    } else {
                        var lyric = StoredLyric.toLyric(lyricExtend, lyricText, this::storedSyllabic);

                        if (lyric instanceof Lyric.Carrier && StringUtils.hasVisibleText(lyricText)) {
                            LOG.warn("Dropping text of a lyric carrier for lyric number {}", lyricNumber);
                        }

                        if (lyric == null) {
                            LOG.warn("Dropping blank lyric syllable for lyric number {}", lyricNumber);
                        } else {
                            ElementWrite.writeDetached(element, new ElementWrite.PutLyric(script, lyric));
                        }
                    }

                    where = Where.ELEMENT;
                } else {
                    leaf.close(qName, (tag, str) -> {
                        if (tag.equals(XML_SYLLABIC)) {
                            lyricSyllabic = str;
                        } else if (tag.equals(XML_LYRIC_TEXT)) {
                            lyricText = str;
                        }
                    });
                }
            } else if (where == Where.ELEMENT) {
                var openElement = element;

                if (openElement == null) {
                    return null;
                }

                if (qName.equals(XML_NOTE)) {
                    if (stemForced && openElement instanceof NoteElement note) {
                        var direction = stemUp ? Direction.UP : Direction.DOWN;
                        ElementWrite.writeDetached(note, new ElementWrite.SetStem(new Stem.Forced(direction)));
                    }

                    return openElement;
                }

                leaf.close(qName, (tag, str) -> applyElementTag(openElement, new TagName(tag), str));
            }

            leaf.reset();
            return null;
        }

        @SuppressWarnings("StatementWithEmptyBody")
        private void applyElementTag(StaffElement element, TagName tag, String str) throws SAXException {
            if (tag.is(XML_XPOS)) {
                // The stored layout position of a v1.1/v1.2 file. An element carries no
                // position; layout re-spaces every line after load.
            } else if (tag.is(XML_DOTTED)) {
                var dots = Dots.of(DocumentValidation.parseIntOrThrow(tag, str));

                // A legacy file may write dots on an element that takes none; they
                // have nowhere to go.
                switch (element) {
                    case NoteElement note -> ElementWrite.writeDetached(note, new ElementWrite.SetDots<>(dots));
                    case RestElement rest -> ElementWrite.writeDetached(rest, new ElementWrite.SetDots<>(dots));
                    default -> {
                    }
                }
            } else if (element instanceof NoteElement note && applyNoteTag(note, tag, str)) {
                // A tag only a note carries, written onto the note. A legacy file may
                // write one on an element that is not a note; it has nowhere to go.
            } else if (tag.is(XML_GLISSANDO_X1_TRANSLATE)
                || tag.is(XML_GLISSANDO_X2_TRANSLATE)) {
                // Legacy manual-adjustment offsets — not supported; ignored.
            } else if (tag.is(XML_UPPER)) {
                stemUp = true;
            } else if (tag.is(XML_SYLLABLE_MOVEMENT)
                || tag.is(XML_SYLLABLE_RELATION_MOVEMENT)
                || tag.is(XML_FORCE_SYLLABLE)) {
                // Obsolete per-element nudge fields — silently discarded.
            } else if (tag.is(XML_TRILL)) {
                // Legacy per-element trill tag — record the flag; LineIO coalesces into Trill spans.
                trillFlagged = true;
            } else if (tag.is(XML_FERMATA)) {
                attach(element, new FermataAttachment());
            } else if (tag.is(XML_STEM_DIRECTION_AUTO)) {
                stemForced = true;
            } else if (tag.is(XML_INVERT_FRACTION_BEAM_ORIENTATION)) {
                // Ignored: the partial beam stub direction is automatic.
            } else if (tag.is(XML_BEAT_CHANGE)) {
                var beatChange = LEGACY_BEAT_CHANGE_NAMES.get(str);

                if (beatChange == null) {
                    throw DocumentValidation.corrupt("unknown beat change: '{}'", str);
                }

                attach(element, new BeatChangeAttachment(beatChange));
            }
        }

        private static void attach(StaffElement element, Attachment attachment) throws DamagedDocumentException {
            DocumentValidation.refuseSecondAttachment(element, attachment);
            ElementWrite.writeDetached(element, new ElementWrite.PutAttachment(attachment));
        }

        /**
         * @return false when the tag is not one that only a note carries; {@code note} is then
         *     untouched
         */
        private boolean applyNoteTag(NoteElement note, TagName tag, String str) throws SAXException {
            ElementWrite<NoteElement> write;

            if (tag.is(XML_STAFF_POSITION) || tag.is(XML_YPOS)) {
                var staffPositionSp = DocumentValidation.parseIntOrThrow(tag, str);

                try {
                    write = new ElementWrite.SetStaffPosition(new StaffPosition(staffPositionSp));
                } catch (PitchOutOfRangeException e) {
                    throw DocumentValidation.corrupt("{}", e.detail());
                }
            } else if (tag.is(XML_PREFIX)) {
                var accidental = ACCIDENTAL_MAP.get(str);

                if (accidental == null) {
                    throw new IllegalArgumentException(
                        "Unknown accidental: " + str);
                }

                if (LEGACY_ACCIDENTAL_NAMES.contains(str)) {
                    changes.accidentalConverted();
                }

                write = new ElementWrite.Choose(accidental);
            } else if (tag.is(XML_PREFIX_IN_PARENTHESIS)) {
                // Read and ignored: parentheses are not tracked.
                return true;
            } else if (tag.is(XML_VOLUME) && str.equals("LOUDER")) {
                write = new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT));
            } else if (tag.is(XML_FORCE_ARTICULATION)) {
                write = new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT));
            } else if (tag.is(XML_DURATION_ARTICULATION)) {
                write = new ElementWrite.PutArticulation(new Articulation(ArticulationType.STACCATO));
            } else if (tag.is(XML_GLISSANDO)) {
                // Legacy fall glissandos (saved as "SLIDE_OUT") load as falls. Everything else —
                // "CONNECTED", an empty new-style <glissando/> tag, or a legacy
                // integer pitch — loads as a connecting glissando.
                write = new ElementWrite.SetSlide("SLIDE_OUT".equals(str) ? Slide.FALL : Slide.GLISSANDO);
            } else if (tag.is(XML_FALL)) {
                write = new ElementWrite.SetSlide(Slide.FALL);
            } else {
                return false;
            }

            ElementWrite.writeDetached(note, write);
            return true;
        }

        private Syllabic storedSyllabic() {
            return switch (lyricSyllabic) {
                case "begin" -> Syllabic.BEGIN;
                case "middle" -> Syllabic.MIDDLE;
                case "end" -> Syllabic.END;
                // An absent <syllabic> reads as "single": a legacy file can omit it.
                default -> Syllabic.SINGLE;
            };
        }

        public void characters(char[] ch, int start, int length) {
            if (where == Where.TEMPO_CHANGE) {
                if (tempoReader != null) {
                    tempoReader.characters(ch, start, length);
                }
            } else if (where == Where.ANNOTATION) {
                if (annotationReader != null) {
                    annotationReader.characters(ch, start, length);
                }
            } else if (where == Where.ELEMENT || where == Where.LYRIC) {
                leaf.append(ch, start, length);
            }
        }

        private enum Where {
            ELEMENT,
            TEMPO_CHANGE,
            ANNOTATION,
            LYRIC,
        }
    }
}
