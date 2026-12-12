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

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;

public final class TempoIO {

    // version 1.1
    static final String XML_TEMPO = "tempo";
    // version 1.0
    private static final String XML_TEMPO_CHANGE = "tempochange";
    private static final String XML_POS = "position";
    static final String XML_VISIBLE_TEMPO = "visibletempo";
    static final String XML_TEMPO_TYPE = "tempotype";
    static final String XML_TEMPO_DESCRIPTION = "tempodescription";
    static final String XML_DONT_SHOW_TEMPO = "dontshowtempo";

    // Maps v1.0 XML names (no underscores) to the canonical Duration constants.
    private static final Map<String, BeatUnit> LEGACY_TEMPO_DURATION_NAMES = Map.of(
        "SEMIBREVE", BeatUnit.SEMI_BREVE,
        "MINIMDOTTED", BeatUnit.MINIM_DOTTED,
        "CROTCHETDOTTED", BeatUnit.CROTCHET_DOTTED,
        "QUAVERDOTTED", BeatUnit.QUAVER_DOTTED
    );

    private TempoIO() {}

    public static class TempoReader {

        private static final Logger LOG = LoggerFactory.getLogger(TempoReader.class);

        // Whether a tempo element is open. A Tempo is a value built once, at the closing tag,
        // so there is no half-built instance to stand in for this.
        private boolean inTempo = false;
        private int pos10 = 0;

        // Every value the file states separately, held until the closing tag. A tempo is built
        // from all of them at once, and no tag is guaranteed to arrive, so each starts at the
        // default a tempo has when nothing states one.
        private BeatsPerMinute beatsPerMinute = Tempo.DEFAULT.beatsPerMinute();
        private BeatUnit beat = Tempo.DEFAULT.beat();
        private String description = "";
        private MetronomePrint print = MetronomePrint.SHOWN;
        private boolean shownHiddenMetronome = false;

        private final LeafTagText leaf = new LeafTagText();

        public void startElement10(String qName) {
            startElement(qName, XML_TEMPO_CHANGE);
        }

        public void startElement11(String qName) {
            startElement(qName, XML_TEMPO);
        }

        private void startElement(String qName, String tempoTag) {
            if (qName.equals(tempoTag)) {
                inTempo = true;
                beatsPerMinute = Tempo.DEFAULT.beatsPerMinute();
                beat = Tempo.DEFAULT.beat();
                description = "";
                print = MetronomePrint.SHOWN;
                shownHiddenMetronome = false;
                leaf.reset();
            } else {
                leaf.open(qName);
            }
        }

        // Shared by the v1.0 and v1.1 read paths so an unknown token is rejected identically on both.
        private static BeatUnit resolveTempoDuration(String str) throws SAXException {
            var upper = str.toUpperCase();
            var duration = LEGACY_TEMPO_DURATION_NAMES.get(upper);

            if (duration == null) {
                try {
                    duration = BeatUnit.valueOf(upper);
                } catch (IllegalArgumentException e) {
                    throw DocumentValidation.corrupt(LOG, "Corrupt document: unknown tempo duration: '{}'", str);
                }
            }

            return duration;
        }

        private static BeatsPerMinute parseBeatsPerMinute(String str) throws SAXException {
            try {
                var beatsPerMinute = BeatsPerMinute.of(Integer.parseInt(str));

                if (beatsPerMinute != null) {
                    return beatsPerMinute;
                }
            } catch (NumberFormatException e) {
                // Falls through to the same refusal as an out-of-range value.
            }

            throw DocumentValidation.corrupt(LOG, "Corrupt document: invalid tempo speed: '{}'", str);
        }

        /**
         * @return {@code null} when no tempo element was opened
         */
        @Nullable
        private Tempo finishTempo() {
            if (!inTempo) {
                return null;
            }

            inTempo = false;
            var printed = print.marking(description);
            shownHiddenMetronome = printed.repaired();
            return new Tempo(beat, beatsPerMinute, printed.marking());
        }

        @Nullable
        public Tempo endElement10(String qName) throws SAXException {
            if (qName.equals(XML_TEMPO_CHANGE)) {
                return finishTempo();
            }

            return endTempoChild(qName);
        }

        @Nullable
        public Tempo endElement11(String qName) throws SAXException {
            if (qName.equals(XML_TEMPO)) {
                return finishTempo();
            }

            return endTempoChild(qName);
        }

        /**
         * @return {@code null} always: a tempo is answered only by the closing tempo tag
         */
        @Nullable
        private Tempo endTempoChild(String qName) throws SAXException {
            if (!inTempo) {
                return null;
            }

            leaf.close(qName, (tag, str) -> {
                switch (tag) {
                    case XML_POS -> pos10 = Integer.parseInt(str);
                    case XML_VISIBLE_TEMPO -> beatsPerMinute = parseBeatsPerMinute(str);
                    case XML_TEMPO_TYPE -> beat = resolveTempoDuration(str);
                    case XML_TEMPO_DESCRIPTION -> description = str;
                    case XML_DONT_SHOW_TEMPO -> print = MetronomePrint.HIDDEN;
                    default -> { }
                }
            });

            return null;
        }

        public void characters(char[] ch, int start, int length) {
            leaf.append(ch, start, length);
        }

        /**
         * Valid only after an {@code endElement} returns a non-null tempo.
         *
         * @return whether that tempo was hidden with no description, and was shown
         *         ({@link MetronomePrint#marking})
         */
        public boolean shownHiddenMetronome() {
            return shownHiddenMetronome;
        }

        public int getPos10() {
            return pos10;
        }
    }
}
