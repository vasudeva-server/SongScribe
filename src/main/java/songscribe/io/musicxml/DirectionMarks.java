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

import java.util.List;

import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.FormattedTextId;
import org.audiveris.proxymusic.Metronome;
import org.audiveris.proxymusic.MetronomeNote;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Attachment;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ElementInLine;
import songscribe.dom.ElementWrite;
import songscribe.dom.MarkDamage;
import songscribe.dom.Song;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.UserOffset;
import songscribe.io.DamagedDocumentException;
import songscribe.io.DocumentValidation;
import songscribe.io.MetronomePrint;
import songscribe.io.ReaderChanges;
import songscribe.io.TagName;

/**
 * Binds the marks that a {@code <direction>} states for the element after it: annotations, tempo
 * changes and beat changes. Each is written to the song as it binds.
 */
final class DirectionMarks {

    private static final Logger LOG = LoggerFactory.getLogger(DirectionMarks.class);

    // A SongScribe metric modulation always relates exactly two note values
    // (duration equals beat), so the writer emits exactly two <metronome-note>s.
    private static final int METRIC_MODULATION_NOTE_COUNT = 2;

    private record DirectionContent(
        @Nullable AboveBelow placement,
        @Nullable FormattedTextId words,
        @Nullable Metronome metronome
    ) {}

    /**
     * @param shownHidden whether the metronome was hidden with no description, and was shown
     */
    private record BuiltTempo(Tempo tempo, boolean shownHidden) {}

    /**
     * @param shownHidden as for {@link BuiltTempo}
     */
    private record TempoChange(TempoChangeAttachment attachment, boolean shownHidden) {}

    private final Song song;
    private final ReaderChanges changes;
    private final DroppedMarks dropped;

    DirectionMarks(Song song, ReaderChanges changes, DroppedMarks dropped) {
        this.song = song;
        this.changes = changes;
        this.dropped = dropped;
    }

    /**
     * A second annotation arriving before the element it binds to replaces the first.
     */
    void bindAnnotations(List<WalkedChild> children) throws SAXException {
        Unbound<AnnotationAttachment> pending = null;

        for (var child : children) {
            if (child instanceof WalkedChild.DirectionChild directionChild) {
                var annotation = annotationOf(directionChild.direction());

                if (annotation != null) {
                    dropped.dropPending(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.DUPLICATE, pending);
                    pending = new Unbound<>(annotation, directionChild.line());
                }

                continue;
            }

            var host = child.annotationHost();

            if (host != null && pending != null) {
                put(host, pending.mark());
                pending = null;
            }
        }

        dropped.dropPending(ChangeHeading.ANNOTATIONS_REMOVED, MarkDamage.UNBOUND, pending);
    }

    /**
     * A direction is an annotation iff it has a {@code placement} attribute; a words-only
     * direction without one is a tempo description.
     *
     * @return {@code null} when it carries none or no text
     */
    private static @Nullable AnnotationAttachment annotationOf(Direction direction) throws SAXException {
        var content = readDirection(direction);
        var placement = content.placement();
        var words = content.words();

        if (placement == null || words == null) {
            return null;
        }

        var alignment = AnnotationXml.fromXml(
            ProxyMusicAccess.require(words.getHalign(), "<words> is missing its halign attribute"));
        var offset = MusicXmlUnits.readOffset(new RelativeTenths(words.getRelativeX(), words.getRelativeY()));
        var annotation = Annotation.from(words.getValue(), alignment, AnnotationXml.fromXml(placement));

        if (annotation == null) {
            LOG.warn("Corrupt document: annotation with no text, dropping it");
            return null;
        }

        var attachment = new AnnotationAttachment(annotation);
        attachment.setUserOffset(offset);

        return attachment;
    }

    private static DirectionContent readDirection(Direction direction) {
        FormattedTextId words = null;
        Metronome metronome = null;

        for (var directionType : direction.getDirectionType()) {
            var directionMetronome = directionType.getMetronome();

            if (directionMetronome != null) {
                metronome = directionMetronome;
            }

            for (var wordsOrSymbol : directionType.getWordsOrSymbol()) {
                if (words == null && wordsOrSymbol instanceof FormattedTextId formatted) {
                    words = formatted;
                }
            }
        }

        return new DirectionContent(direction.getPlacement(), words, metronome);
    }

    /**
     * A direction with no {@code placement} is no annotation, so its {@code <words>} describe its
     * tempo.
     *
     * @return {@code null} when the direction has no such words
     */
    private static @Nullable String descriptionOf(DirectionContent content) {
        var words = content.words();

        return content.placement() == null && words != null ? words.getValue() : null;
    }

    private void setSongTempo(BuiltTempo built) {
        song.setTempo(built.tempo());

        if (built.shownHidden()) {
            changes.songTempoShown();
        }
    }

    /**
     * The first tempo mark of the first measure is the score's own tempo, wherever in the measure
     * it sits: it binds to no note. A second tempo or metric modulation arriving before the note
     * replaces the first.
     */
    void bindMetronomes(List<WalkedChild> children) throws SAXException {
        if (children.isEmpty()) {
            return;
        }

        // "The first" measure is taken from document order, not from the number attribute.
        var firstMeasureIndex = children.getFirst().measureIndex();
        var songTempoTaken = false;
        Unbound<TempoChange> pendingTempo = null;
        Unbound<BeatChangeAttachment> pendingBeatChange = null;

        for (var child : children) {
            switch (child) {
                case WalkedChild.LeadingDirection leading -> {
                    if (songTempoTaken) {
                        throw DocumentValidation.corrupt("a second <direction> before the first line");
                    }

                    var content = readDirection(leading.direction());
                    var metronome = ProxyMusicAccess.require(
                        content.metronome(), "the <direction> before the first line states no <metronome>");
                    setSongTempo(buildTempo(metronome, descriptionOf(content)));
                    songTempoTaken = true;
                }
                case WalkedChild.DirectionChild directionChild -> {
                    var content = readDirection(directionChild.direction());
                    var metronome = content.metronome();

                    if (metronome == null) {
                        continue;
                    }

                    var metronomeNotes = metronome.getMetronomeNote();

                    if (!metronomeNotes.isEmpty()) {
                        var beatChange = new BeatChangeAttachment(buildBeatChange(metronomeNotes));
                        beatChange.setUserOffset(offsetOf(metronome));
                        dropped.dropPending(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.DUPLICATE, pendingBeatChange);
                        pendingBeatChange = new Unbound<>(beatChange, directionChild.line());
                        continue;
                    }

                    var built = buildTempo(metronome, descriptionOf(content));

                    if (!songTempoTaken && child.measureIndex() == firstMeasureIndex) {
                        setSongTempo(built);
                        songTempoTaken = true;
                    } else {
                        var attachment = new TempoChangeAttachment(built.tempo());
                        attachment.setUserOffset(offsetOf(metronome));
                        dropped.dropPending(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.DUPLICATE, pendingTempo);
                        pendingTempo = new Unbound<>(
                            new TempoChange(attachment, built.shownHidden()), directionChild.line());
                    }
                }
                case WalkedChild.NoteChild noteChild -> {
                    var placed = noteChild.note().placed();

                    if (pendingTempo != null) {
                        var tempoChange = pendingTempo.mark();
                        put(placed, tempoChange.attachment());

                        if (tempoChange.shownHidden()) {
                            changes.hiddenTempoShown(placed.line());
                        }

                        pendingTempo = null;
                    }

                    if (pendingBeatChange != null) {
                        put(placed, pendingBeatChange.mark());
                        pendingBeatChange = null;
                    }
                }
                default -> {
                }
            }
        }

        dropped.dropPending(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNBOUND, pendingTempo);
        dropped.dropPending(ChangeHeading.BEAT_CHANGES_REMOVED, MarkDamage.UNBOUND, pendingBeatChange);
    }

    /**
     * Every element that a direction binds to is new, and each kind of mark has one pending slot,
     * so no attachment of the same kind can be there to replace.
     */
    private static void put(ElementInLine host, Attachment attachment) {
        host.line().write(host.element(), new ElementWrite.PutAttachment(attachment));
    }

    private static UserOffset offsetOf(Metronome metronome) throws DamagedDocumentException {
        return MusicXmlUnits.readOffset(new RelativeTenths(metronome.getRelativeX(), metronome.getRelativeY()));
    }

    /**
     * A {@code print-object="no"} metronome with no description states a tempo that draws
     * nothing; it is shown rather than dropped, keeps its beat and its speed, and the result
     * says so. See
     * {@link MetronomePrint#marking}.
     *
     * @param description {@code null} when the direction carries no words, or carries words that
     *                    belong to an annotation rather than to this tempo
     */
    private static BuiltTempo buildTempo(Metronome metronome, @Nullable String description) throws SAXException {
        var beatUnit = ProxyMusicAccess.require(
            metronome.getBeatUnit(), "<metronome> is missing its <beat-unit> element");
        var perMinute = ProxyMusicAccess.require(
            metronome.getPerMinute(), "<metronome> is missing its <per-minute> element");
        var perMinuteValue = ProxyMusicAccess.require(perMinute.getValue(), "<per-minute> states no speed");

        var beatUnitDotCount = metronome.getBeatUnitDot().size();
        var duration = BeatUnitMapping.fromMusicXml(
            beatUnit, beatUnitDotCount, new TagName(MusicXmlTags.BEAT_UNIT));
        var perMinuteTag = new TagName(MusicXmlTags.PER_MINUTE);
        var visibleTempo = DocumentValidation.parseIntOrThrow(perMinuteTag, perMinuteValue);

        var beatsPerMinute = DocumentValidation.convert(perMinuteTag, visibleTempo, BeatsPerMinute::new);

        // print-object="no" hides the mark; the default is shown.
        var print = metronome.getPrintObject() == YesNo.NO ? MetronomePrint.HIDDEN : MetronomePrint.SHOWN;
        var printed = print.marking(description == null ? "" : description);

        return new BuiltTempo(new Tempo(duration, beatsPerMinute, printed.marking()), printed.repaired());
    }

    private static BeatChange buildBeatChange(List<MetronomeNote> metronomeNotes) throws DamagedDocumentException {
        if (metronomeNotes.size() != METRIC_MODULATION_NOTE_COUNT) {
            throw DocumentValidation.corrupt(
                "<metronome> metric modulation has {} <metronome-note> element(s); expected {}",
                metronomeNotes.size(), METRIC_MODULATION_NOTE_COUNT);
        }

        return new BeatChange(beatUnitOf(metronomeNotes.get(0)), beatUnitOf(metronomeNotes.get(1)));
    }

    private static BeatUnit beatUnitOf(MetronomeNote metronomeNote) throws DamagedDocumentException {
        var token = ProxyMusicAccess.require(
            metronomeNote.getMetronomeType(), "<metronome-note> is missing its <metronome-type> element");

        return BeatUnitMapping.fromMusicXml(
            token, metronomeNote.getMetronomeDot().size(), new TagName(MusicXmlTags.METRONOME_TYPE));
    }
}
