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

import java.util.Arrays;
import java.util.List;

/**
 * The version of a MusicXML file: integers separated by periods, compared part by part as
 * numbers, so 3.10 is after 3.9. Missing trailing parts count as 0, so "4" and "4.0" compare
 * equal.
 */
final class MusicXmlVersion implements Comparable<MusicXmlVersion> {

    private final List<Integer> parts;

    private MusicXmlVersion(List<Integer> parts) {
        this.parts = parts;
    }

    /**
     * Space around a part is ignored.
     *
     * @throws NumberFormatException when {@code text} is not integers separated by periods, an
     *     empty part included
     */
    static MusicXmlVersion parse(String text) {
        // A negative limit keeps the empty parts of "4." and ".", which must not parse.
        return new MusicXmlVersion(Arrays.stream(text.split("\\.", -1))
            .map(part -> Integer.valueOf(part.trim()))
            .toList());
    }

    @Override
    public int compareTo(MusicXmlVersion other) {
        var count = Math.max(parts.size(), other.parts.size());

        for (var i = 0; i < count; i++) {
            var comparison = Integer.compare(part(i), other.part(i));

            if (comparison != 0) {
                return comparison;
            }
        }

        return 0;
    }

    private int part(int index) {
        return index < parts.size() ? parts.get(index) : 0;
    }
}
