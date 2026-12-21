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

import org.audiveris.proxymusic.Metronome;
import org.audiveris.proxymusic.MetronomeNote;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    /**
     * @param shownHidden whether the metronome was hidden with no description, and was shown
     */
    private record BuiltTempo(Tempo tempo, boolean shownHidden) {}

    /**
     * The metronome mark that waits for the next note: a note holds one, so a later mark before
     * that note drops this one.
     */
    private sealed interface WaitingMetronome {

        Attachment attachment();

        ChangeHeading removedHeading();
    }

    /**
     * @param shownHidden as for {@link BuiltTempo}
     */
    private record TempoChange(TempoChangeAttachment attachment, boolean shownHidden) implements WaitingMetronome {

        @Override
        public ChangeHeading removedHeading() {
            return ChangeHeading.TEMPO_CHANGES_REMOVED;
        }
    }

    /**
     * A metric modulation waiting for its note.
     */
    private record WaitingBeatChange(BeatChangeAttachment attachment) implements WaitingMetronome {

        @Override
        public ChangeHeading removedHeading() {
            return ChangeHeading.BEAT_CHANGES_REMOVED;
        }
    }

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
    void bindAnnotations(List<WalkedChild> children) throws DamagedDocumentException {
        Unbound<AnnotationAttachment> pending = null;

        for (var child : children) {
            if (child instanceof WalkedChild.DirectionChild directionChild) {
                var annotation = annotationOf(directionChild.content());

                if (annotation != null) {
                    pending = dropped.replacePending(
                            pending, droppedAnnotation -> ChangeHeading.ANNOTATIONS_REMOVED, annotation,
                            directionChild.line());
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
    private static @Nullable AnnotationAttachment annotationOf(DirectionContent content) throws DamagedDocumentException {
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

    private void setSongTempo(BuiltTempo built) {
        song.setTempo(built.tempo());

        if (built.shownHidden()) {
            changes.songTempoShown();
        }
    }

    /**
     * With no tempo before the first line, the first tempo of the first measure, which comes before
     * that measure's first note, is the song's own tempo and binds to no note: SongScribe 2.0.0
     * wrote the song's tempo there before it wrote it ahead of the first line. Inside a line, of two
     * metronome marks before one note the later is kept and the earlier is dropped and reported.
     */
    void bindMetronomes(List<WalkedChild> children) throws DamagedDocumentException {
        var songTempoTaken = false;
        Unbound<WaitingMetronome> waiting = null;

        for (var child : children) {
            switch (child) {
                case WalkedChild.LeadingDirection leading -> {
                    if (songTempoTaken) {
                        throw DocumentValidation.corrupt("a second <direction> before the first line");
                    }

                    var content = leading.content();

                    if (!content.wedges().isEmpty()) {
                        throw DocumentValidation.corrupt("the <direction> before the first line holds a <wedge>");
                    }

                    if (content.placement() != null && content.words() != null) {
                        throw DocumentValidation.corrupt(
                            "the <direction> before the first line holds the words of an annotation");
                    }

                    var metronome = ProxyMusicAccess.require(
                        content.metronome(), "the <direction> before the first line states no <metronome>");
                    setSongTempo(buildTempo(metronome, content.tempoDescription()));
                    songTempoTaken = true;
                }
                case WalkedChild.DirectionChild directionChild -> {
                    var content = directionChild.content();
                    var metronome = content.metronome();

                    if (metronome == null) {
                        continue;
                    }

                    var metronomeNotes = metronome.getMetronomeNote();
                    WaitingMetronome mark;

                    if (!metronomeNotes.isEmpty()) {
                        var beatChange = new BeatChangeAttachment(buildBeatChange(metronomeNotes));
                        beatChange.setUserOffset(offsetOf(metronome));
                        mark = new WaitingBeatChange(beatChange);
                    } else {
                        var built = buildTempo(metronome, content.tempoDescription());

                        if (!songTempoTaken && directionChild.inFirstMeasure()) {
                            setSongTempo(built);
                            songTempoTaken = true;
                            continue;
                        }

                        var attachment = new TempoChangeAttachment(built.tempo());
                        attachment.setUserOffset(offsetOf(metronome));
                        mark = new TempoChange(attachment, built.shownHidden());
                    }

                    waiting = dropped.replacePending(
                            waiting, WaitingMetronome::removedHeading, mark, directionChild.line());
                }
                case WalkedChild.NoteChild noteChild -> {
                    if (waiting != null) {
                        var placed = noteChild.note().placed();
                        var mark = waiting.mark();
                        put(placed, mark.attachment());

                        if (mark instanceof TempoChange tempoChange && tempoChange.shownHidden()) {
                            changes.hiddenTempoShown(placed.line());
                        }

                        waiting = null;
                    }
                }
                default -> {
                }
            }
        }

        dropWaiting(MarkDamage.UNBOUND, waiting);
    }

    /**
     * @param waiting {@code null} when no metronome mark awaits its note
     */
    private void dropWaiting(MarkDamage damage, @Nullable Unbound<WaitingMetronome> waiting) {
        if (waiting != null) {
            dropped.dropPending(waiting.mark().removedHeading(), damage, waiting);
        }
    }

    /**
     * Every element that a direction binds to is new, and a note's one waiting metronome mark is
     * put once, so no attachment of the same kind can be there to replace.
     */
    private static void put(ElementInLine host, Attachment attachment) {
        host.line().write(host.element(), new ElementWrite.PutAttachment(attachment));
    }

    private static UserOffset offsetOf(Metronome metronome) throws DamagedDocumentException {
        return MusicXmlUnits.readOffset(new RelativeTenths(metronome.getRelativeX(), metronome.getRelativeY()));
    }

    /**
     * @param description {@code null} when the direction carries no words, or carries words that
     *                    belong to an annotation rather than to this tempo
     */
    private static BuiltTempo buildTempo(Metronome metronome, @Nullable String description) throws DamagedDocumentException {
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
