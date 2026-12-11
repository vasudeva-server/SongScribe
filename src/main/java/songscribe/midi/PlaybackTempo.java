/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.midi;

import songscribe.prefs.SliderStep;

/**
 * The share of the written speed that playback runs at, as one of the five steps the user can
 * choose.
 */
public enum PlaybackTempo implements SliderStep {

    PERCENT_50(50),
    PERCENT_75(75),
    PERCENT_100(100),
    PERCENT_125(125),
    PERCENT_150(150);

    private final int percent;

    PlaybackTempo(int percent) {
        this.percent = percent;
    }

    public int percent() {
        return percent;
    }

    @Override
    public String label() {
        return percent + "%";
    }

    @Override
    public String storedValue() {
        return Integer.toString(percent);
    }
}
