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
package songscribe.ui.component;

import org.mockito.MockedStatic;

import songscribe.ui.UIUtils;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

/**
 * Records the beeps of the code under test, and keeps them from sounding on the computer that runs
 * the tests. It acts only on the thread that opened it, so open, use and close it on the thread that
 * runs that code.
 */
public final class RecordedBeep implements AutoCloseable {

    private static final String BEEP_METHOD = "beep";

    // The answer finds the method by name, because stubbing it with when() would call the real one.
    private final MockedStatic<UIUtils> utils = mockStatic(
        UIUtils.class,
        invocation -> invocation.getMethod().getName().equals(BEEP_METHOD)
            ? RETURNS_DEFAULTS.answer(invocation)
            : invocation.callRealMethod()
    );

    void forget() {
        utils.clearInvocations();
    }

    /** Counts the beeps since the start or the last {@link #forget}. */
    void assertSignal(EditFilter.Signal expected) {
        assertCount(expected == EditFilter.Signal.BEEP ? 1 : 0);
    }

    /** Counts the beeps since the start or the last {@link #forget}. */
    public void assertCount(int expected) {
        utils.verify(UIUtils::beep, times(expected));
    }

    @Override
    public void close() {
        utils.close();
    }
}
