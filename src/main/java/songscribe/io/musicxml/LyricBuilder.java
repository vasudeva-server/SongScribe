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

import java.util.EnumMap;
import java.util.Map;

import org.audiveris.proxymusic.Empty;
import org.audiveris.proxymusic.Extend;
import org.audiveris.proxymusic.Note;
import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.StartStopContinue;

import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllabicSequence;
import songscribe.io.LyricNumbers;
import songscribe.io.StoredLyric;

/**
 * Builds the {@code <lyric>} children of the {@link Note}s of one song from each
 * {@link StaffElement}'s per-script {@link Lyric}s. One instance serves one song, and must be
 * given every element that writes a {@code <note>}, in song order.
 *
 * <p>The last lyric that each script wrote before the musical start of a line of the lyrics holds
 * {@code <end-line/>}, also when it is the end of a melisma.
 */
final class LyricBuilder {

    private final SyllabicSequence syllabics = new SyllabicSequence();

    private final Map<Script, org.audiveris.proxymusic.Lyric> lastLyrics = new EnumMap<>(Script.class);

    void addLyrics(BuildContext context, StaffElement element, Note pmNote) {
        var factory = context.factory();

        if (LinePlace.of(element) == LinePlace.LINE_START) {
            endLines(factory.createEmpty());
        }

        for (var entry : element.getLyrics().entrySet()) {
            var script = entry.getKey();
            var lyric = entry.getValue();
            var pmLyric = factory.createLyric();
            pmLyric.setNumber(Integer.toString(LyricNumbers.number(script)));

            switch (lyric) {
            case Lyric.Carrier carrier -> {
                var extend = SyllabicMapping.forCarrierKind(carrier.kind());

                if (extend == null) {
                    continue;
                }

                // A carrier has no text of its own: the <extend> is the whole element.
                pmLyric.setExtend(buildExtend(factory, extend));
            }
            case Lyric.Syllable syllable -> {
                // ORDER IS LOAD-BEARING, AND NOTHING BUT THE SCHEMA CHECK ENFORCES IT.
                // getElisionAndSyllabicAndText() is a heterogeneous List<Object> whose
                // @XmlElements annotation admits Elision, Syllabic and TextElementData, and
                // JAXB marshals it in list order. Adding the text first produces
                // <text/><syllabic/>, which JAXB writes without complaint and our own
                // unmarshal reads straight back into the same object graph — so no
                // round-trip test can see it. Only validation against the MusicXML schema
                // does: "Element 'syllabic': This element is not expected."
                var syllabic = syllabics.advance(script, syllable);
                var choiceList = pmLyric.getElisionAndSyllabicAndText();
                choiceList.add(SyllabicMapping.toMusicXml(syllabic));

                var pmText = factory.createTextElementData();
                pmText.setValue(StoredLyric.storedText(syllable));
                choiceList.add(pmText);

                if (syllable.end().startsMelisma()) {
                    // A melisma START rides on the text-bearing syllable it starts from.
                    // <extend> is not a member of the choice list above: XJC collapsed the
                    // schema's two positionally equivalent extend occurrences into one typed
                    // property, so start, stop and continue all go through setExtend, and
                    // JAXB places the element after <text> on its own.
                    pmLyric.setExtend(buildExtend(factory, StartStopContinue.START));
                }
            }
            }

            pmNote.getLyric().add(pmLyric);
            lastLyrics.put(script, pmLyric);
        }
    }

    private void endLines(Empty endLine) {
        lastLyrics.values().forEach(pmLyric -> pmLyric.setEndLine(endLine));
    }

    private static Extend buildExtend(ObjectFactory factory, StartStopContinue type) {
        var pmExtend = factory.createExtend();
        pmExtend.setType(type);

        return pmExtend;
    }
}
