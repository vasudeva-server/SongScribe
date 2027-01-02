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

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeLines;
import songscribe.dom.ElementWrite;
import songscribe.dom.LineDraft;
import songscribe.dom.MarkDamage;
import songscribe.dom.PendingMarks;
import songscribe.dom.RecordedChange;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.font.DocumentFonts;

/**
 * The body of a version 1.0 document: one run of notes for the whole song, and after it the tempo
 * changes, each placed by its position in that run.
 */
final class OriginalBodyReader extends LegacyBodyReader {

    private static final String XML_NOTES = "notes";
    private static final String XML_TEMPO_CHANGES = "tempochanges";

    private final StaffElementIO.StaffElementReader noteReader;

    private @Nullable Block openBlock = null;

    OriginalBodyReader(LegacyVersion version, Song song, ReaderChanges changes) {
        super(version, song, changes);
        noteReader = new StaffElementIO.StaffElementReader(changes);
    }

    @Override
    boolean startElement(String qName, Attributes attributes) throws SAXException {
        switch (openBlock) {
            case NOTES -> {
                if (noteReader.startElement10(qName, attributes)) {
                    addLine(new LineDraft(song));
                }
            }
            case TEMPO_CHANGES -> tempoReader.startElement10(qName);
            case null -> {
                switch (qName) {
                    case XML_NOTES -> openBlock = Block.NOTES;
                    case XML_TEMPO_CHANGES -> openBlock = Block.TEMPO_CHANGES;
                    default -> {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    @Override
    boolean endElement(String qName) throws SAXException {
        if (qName.equals(XML_NOTES) || qName.equals(XML_TEMPO_CHANGES)) {
            openBlock = null;
            return true;
        }

        switch (openBlock) {
            case NOTES -> {
                var element = noteReader.endElement10(qName);

                if (element != null) {
                    append(element);
                }
            }
            case TEMPO_CHANGES -> {
                var tempo = tempoReader.endElement10(qName);

                if (tempo != null) {
                    placeTempo(tempo, tempoReader.getPos10());
                }
            }
            case null -> {
                return false;
            }
        }

        return true;
    }

    @Override
    boolean characters(char[] ch, int start, int length) {
        switch (openBlock) {
            case NOTES -> noteReader.characters(ch, start, length);
            case TEMPO_CHANGES -> tempoReader.characters(ch, start, length);
            case null -> {
                return false;
            }
        }

        return true;
    }

    /**
     * The defaults: a version 1.0 document states no font.
     */
    @Override
    DocumentFonts fonts(Consumer<? super RecordedChange> report) {
        return DocumentFonts.defaultFonts();
    }

    /**
     * {@link PendingMarks#NONE}: a version 1.0 document states no mark.
     */
    @Override
    PendingMarks pendingMarks() {
        return PendingMarks.NONE;
    }

    private void append(StaffElement element) {
        if (lines().isEmpty()) {
            addLine(new LineDraft(song));
        }

        lines().getLast().append(element);
    }

    private void placeTempo(Tempo tempo, int position) throws SAXException {
        if (position == 0) {
            acceptSongTempo(tempo);
            return;
        }

        var firstPositionInLine = 0;

        for (var draft : lines()) {
            var line = draft.line();
            var elementCount = line.elementCount();

            if (position < firstPositionInLine + elementCount) {
                var index = position - firstPositionInLine;

                if (!line.hasIndex(index)) {
                    throw DocumentValidation.corrupt(
                        "legacy tempo position index out of range: {}, element count: {}",
                        index, elementCount);
                }

                var element = line.getElement(index);
                var attachment = new TempoChangeAttachment(tempo);
                DocumentValidation.refuseSecondAttachment(element, attachment);
                line.write(element, new ElementWrite.PutAttachment(attachment));

                if (tempoReader.shownHiddenMetronome()) {
                    changes.hiddenTempoShown(line);
                }

                return;
            }

            // The line break takes a position of its own in the run of notes.
            firstPositionInLine += elementCount + 1;
        }

        var drafts = lines();
        var where = drafts.isEmpty() ? null : ChangeLines.on(drafts.getLast().line());
        song.report(RecordedChange.damagedMark(ChangeHeading.TEMPO_CHANGES_REMOVED, MarkDamage.UNBOUND, where));
    }

    private enum Block {
        NOTES,
        TEMPO_CHANGES,
    }
}
