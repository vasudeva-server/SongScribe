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

import java.util.EnumSet;

import org.audiveris.proxymusic.StartStopContinue;
import org.jspecify.annotations.Nullable;

import songscribe.dom.Lyric;
import songscribe.dom.Syllabic;
import songscribe.io.DamagedDocumentException;
import songscribe.io.StoredLyric;
import songscribe.io.TagName;

/**
 * Lookup table between SongScribe lyric values and their MusicXML {@code <syllabic>} and
 * {@code <extend type>} values.
 *
 * <p>{@link StoredLyric.Extend#NONE} has <b>no</b> MusicXML value: it is the absence of an
 * {@code <extend>} child, and {@link #forExtendType} never produces it.
 */
final class SyllabicMapping {

    private static final MusicXmlLookup<Syllabic, org.audiveris.proxymusic.Syllabic> LOOKUP =
        new MusicXmlLookup<>(EnumSet.allOf(Syllabic.class), SyllabicMapping::toMusicXml);

    private SyllabicMapping() {}

    static org.audiveris.proxymusic.Syllabic toMusicXml(Syllabic syllabic) {
        return switch (syllabic) {
            case SINGLE -> org.audiveris.proxymusic.Syllabic.SINGLE;
            case BEGIN -> org.audiveris.proxymusic.Syllabic.BEGIN;
            case MIDDLE -> org.audiveris.proxymusic.Syllabic.MIDDLE;
            case END -> org.audiveris.proxymusic.Syllabic.END;
        };
    }

    static Syllabic fromMusicXml(org.audiveris.proxymusic.Syllabic value) throws DamagedDocumentException {
        return LOOKUP.read(value, new TagName(MusicXmlTags.SYLLABIC));
    }

    /**
     * @return {@code null} for a word carrier, which a file does not store: the load gives one back
     *     to each note between two syllables of a word
     */
    static @Nullable StartStopContinue forCarrierKind(Lyric.Carrier.Kind kind) {
        return switch (kind) {
            case MELISMA -> StartStopContinue.CONTINUE;
            case MELISMA_END -> StartStopContinue.STOP;
            case HYPHEN, COMPOUND -> null;
        };
    }

    static StoredLyric.Extend forExtendType(StartStopContinue type) {
        return switch (type) {
            case START -> StoredLyric.Extend.START;
            case STOP -> StoredLyric.Extend.STOP;
            case CONTINUE -> StoredLyric.Extend.CONTINUE;
        };
    }
}
