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

import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.xml.sax.SAXException;

import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;

public final class TempoIO {

    static final String XML_TEMPO = "tempo";
    static final String XML_TEMPO_CHANGE = "tempochange";
    static final String XML_POS = "position";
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

    /** How a version of the format states a tempo. */
    private enum TempoForm {
        VERSION_1_0(XML_TEMPO_CHANGE),
        LATER_VERSIONS(XML_TEMPO);

        private final String tagName;

        TempoForm(String tagName) {
            this.tagName = tagName;
        }
    }

    public static class TempoReader {

        private @Nullable OpenTempo openTempo = null;
        private int pos10 = 0;
        private boolean shownHiddenMetronome = false;

        private final LeafTagText leaf = new LeafTagText();

        public void startElement10(String qName) {
            startElement(qName, TempoForm.VERSION_1_0);
        }

        public void startElement11(String qName) {
            startElement(qName, TempoForm.LATER_VERSIONS);
        }

        private void startElement(String qName, TempoForm form) {
            if (qName.equals(form.tagName)) {
                openTempo = new OpenTempo();
                leaf.reset();
            } else {
                leaf.open(qName);
            }
        }

        // Shared by the v1.0 and v1.1 read paths so an unknown token is rejected identically on both.
        private static BeatUnit resolveTempoDuration(String str) throws SAXException {
            var upper = str.toUpperCase(Locale.ROOT);
            var duration = LEGACY_TEMPO_DURATION_NAMES.get(upper);

            if (duration == null) {
                try {
                    duration = BeatUnit.valueOf(upper);
                } catch (IllegalArgumentException e) {
                    throw DocumentValidation.corrupt("unknown tempo duration: '{}'", str);
                }
            }

            return duration;
        }

        private static BeatsPerMinute parseBeatsPerMinute(String str) throws SAXException {
            try {
                var beatsPerMinute = BeatsPerMinute.from(Integer.parseInt(str));

                if (beatsPerMinute != null) {
                    return beatsPerMinute;
                }
            } catch (NumberFormatException e) {
                // Falls through to the same refusal as an out-of-range value.
            }

            throw DocumentValidation.corrupt("invalid tempo speed: '{}'", str);
        }

        private Tempo closeTempo(OpenTempo closing) {
            openTempo = null;
            var printed = closing.print.marking(closing.description);
            shownHiddenMetronome = printed.repaired();
            return new Tempo(closing.beat, closing.beatsPerMinute, printed.marking());
        }

        @Nullable
        public Tempo endElement10(String qName) throws SAXException {
            var open = openTempo;

            if (open != null && qName.equals(TempoForm.VERSION_1_0.tagName)) {
                var position = open.position;

                if (position == null) {
                    throw DocumentValidation.corrupt("a tempo change has no {}", new TagName(XML_POS));
                }

                pos10 = position;
            }

            return endElement(qName, TempoForm.VERSION_1_0);
        }

        @Nullable
        public Tempo endElement11(String qName) throws SAXException {
            return endElement(qName, TempoForm.LATER_VERSIONS);
        }

        /**
         * @return {@code null} unless {@code qName} closes an open tempo
         */
        @Nullable
        private Tempo endElement(String qName, TempoForm form) throws SAXException {
            var open = openTempo;

            if (open == null) {
                return null;
            }

            if (qName.equals(form.tagName)) {
                return closeTempo(open);
            }

            endTempoChild(open, qName);
            return null;
        }

        private void endTempoChild(OpenTempo open, String qName) throws SAXException {
            leaf.close(qName, (tag, str) -> {
                switch (tag) {
                    case XML_POS -> open.position = DocumentValidation.parseIntOrThrow(new TagName(XML_POS), str);
                    case XML_VISIBLE_TEMPO -> open.beatsPerMinute = parseBeatsPerMinute(str);
                    case XML_TEMPO_TYPE -> open.beat = resolveTempoDuration(str);
                    case XML_TEMPO_DESCRIPTION -> open.description = str;
                    case XML_DONT_SHOW_TEMPO -> open.print = MetronomePrint.HIDDEN;
                    default -> { }
                }
            });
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

        /** Valid only after {@code endElement10} returns a non-null tempo. */
        public int getPos10() {
            return pos10;
        }

        /**
         * The values that the file has stated so far for a tempo. No tag is guaranteed to arrive, so
         * each value starts at the default that a tempo has when the file states none. The position
         * has no default: {@code null} means that the file has stated none.
         */
        private static final class OpenTempo {

            private BeatsPerMinute beatsPerMinute = Tempo.DEFAULT.beatsPerMinute();
            private BeatUnit beat = Tempo.DEFAULT.beat();
            private String description = "";
            private MetronomePrint print = MetronomePrint.SHOWN;
            private @Nullable Integer position = null;
        }
    }
}
