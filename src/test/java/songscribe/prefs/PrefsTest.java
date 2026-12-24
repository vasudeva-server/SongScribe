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

package songscribe.prefs;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.Stream;

import net.engio.mbassy.listener.Handler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.binding.Bindings;
import songscribe.binding.Property;
import songscribe.layout.PageModel;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.PrefsDidChangeNotification;
import songscribe.ui.Appearance;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests of {@link Prefs} and its observable views of a key.
 *
 * <p>These share one process-wide store, so every test writes the value it expects
 * before asserting on a change rather than relying on what the store happens to hold.
 * The store itself is a scratch directory: {@code build.gradle.kts} points
 * {@code songscribe.prefsDir} away from the real per-user file.
 */
class PrefsTest extends UnitTest {

    private static final String LETTER = PageModel.Size.LETTER.storedValue();
    private static final String A4 = PageModel.Size.A4.storedValue();

    private static final int FIRST_INSTRUMENT = 60;
    private static final int SECOND_INSTRUMENT = 90;

    private static final String MESSAGE_POSTED = "message posted";
    private static final String VIEW_NOTIFIED = "view notified";

    /** A stored value naming no constant, as a hand-edited or older file may hold. */
    private static final String UNREADABLE = "quarto";

    /**
     * The values written through one kind of view: the number view, the yes/no view or
     * the choice view.
     */
    private record RoundTripCase(
        String description,
        Supplier<Property<Object>> view,
        Object firstValue,
        Object secondValue,
        Supplier<Object> stored
    ) {}

    private static final class MessageRecorder {

        private final List<? super String> events;
        private final MessageSubscription subscription = new MessageSubscription(this);

        MessageRecorder(List<? super String> events) {
            this.events = events;
        }

        @Handler
        void prefsDidChange(PrefsDidChangeNotification notification) {
            events.add(MESSAGE_POSTED);
        }
    }

    @AfterEach
    void restoreWrittenPreferences() {
        Prefs.reset(PrefsKey.APPEARANCE);
        Prefs.reset(PrefsKey.INSTRUMENT);
        Prefs.reset(PrefsKey.PAGE_SIZE);
        Prefs.reset(PrefsKey.PLAY_SELECTED_NOTE);
    }

    @Test
    void testViewIsNotNotifiedWhenAnotherKeyChanges() {
        var pageSize = Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        Prefs.put(PrefsKey.INSTRUMENT, FIRST_INSTRUMENT);

        var notifications = new AtomicInteger();
        var bindings = new Bindings();
        bindings.onNotify(pageSize, notifications::incrementAndGet);

        try {
            Prefs.put(PrefsKey.INSTRUMENT, SECOND_INSTRUMENT);

            assertThat(notifications).hasValue(0);
        } finally {
            bindings.dispose();
        }
    }

    @Test
    void testResetAllNotifiesEveryView() {
        var pageSize = Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        var instrument = Prefs.intProperty(PrefsKey.INSTRUMENT);

        var pageSizeNotifications = new AtomicInteger();
        var instrumentNotifications = new AtomicInteger();
        var bindings = new Bindings();
        bindings.onNotify(pageSize, pageSizeNotifications::incrementAndGet);
        bindings.onNotify(instrument, instrumentNotifications::incrementAndGet);

        try {
            // ALL names no individual key, so a view that only matched its own would
            // hear nothing and its control would sit on a value the store no longer holds.
            Prefs.resetAll();

            assertThat(pageSizeNotifications).hasValue(1);
            assertThat(instrumentNotifications).hasValue(1);
        } finally {
            bindings.dispose();
        }
    }

    @ParameterizedTest
    @EnumSource(PageModel.Size.class)
    void testStoredKeyReadsBackAsItsConstantWhateverItsCase(PageModel.Size size) {
        // A prefs.json file can hold the name() form of a constant, so a stored value in
        // the wrong case is an expected input.
        Prefs.put(PrefsKey.PAGE_SIZE, size.storedValue().toUpperCase(Locale.ROOT));

        assertThat(Prefs.getChoice(PrefsKey.PAGE_SIZE, PageModel.Size.class))
            .isEqualTo(size);
    }

    @Test
    void testStoredValueNamingNoConstantReadsAsTheDefault() {
        Prefs.reset(PrefsKey.PAGE_SIZE);
        var defaultSize = Prefs.getChoice(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        Prefs.put(PrefsKey.PAGE_SIZE, UNREADABLE);

        // A preference is a file a user can edit, so this is an expected input rather
        // than a fault, handled by one rule in one place.
        assertThat(Prefs.getChoice(PrefsKey.PAGE_SIZE, PageModel.Size.class))
            .isEqualTo(defaultSize);
    }

    @Test
    void testEveryViewOfAKeyIsNotifiedWhenItChanges() {
        // Views are handed out per call rather than cached, so a key can be viewed by two
        // callers at once — two dialogs, or a dialog and something else. Both read through
        // the one thing the store notifies, and forwarding that to only the first would
        // leave the second showing a value the store no longer holds, with nothing
        // reporting it.
        var first = Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        var second = Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        Prefs.put(PrefsKey.PAGE_SIZE, LETTER);

        var firstNotifications = new AtomicInteger();
        var secondNotifications = new AtomicInteger();
        var bindings = new Bindings();
        bindings.onNotify(first, firstNotifications::incrementAndGet);
        bindings.onNotify(second, secondNotifications::incrementAndGet);

        try {
            Prefs.put(PrefsKey.PAGE_SIZE, A4);

            assertThat(firstNotifications).hasValue(1);
            assertThat(secondNotifications).hasValue(1);
            assertThat(first.get()).isEqualTo(PageModel.Size.A4);
            assertThat(second.get()).isEqualTo(PageModel.Size.A4);
        } finally {
            bindings.dispose();
        }
    }

    @Test
    void testTheApplicationIsToldOfAChangeBeforeTheViewsOfItsKey() {
        var pageSize = Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class);
        Prefs.put(PrefsKey.PAGE_SIZE, LETTER);

        var events = new ArrayList<String>();
        var bindings = new Bindings();
        bindings.onNotify(pageSize, () -> events.add(VIEW_NOTIFIED));
        var recorder = new MessageRecorder(events);

        try {
            Prefs.put(PrefsKey.PAGE_SIZE, A4);

            assertThat(events).containsExactly(MESSAGE_POSTED, VIEW_NOTIFIED);
        } finally {
            recorder.subscription.dispose();
            bindings.dispose();
        }
    }

    @Test
    void testWritingAConstantStoresItsStoredValueRatherThanItsName() {
        // From the other constant, so the assertion cannot pass on what the shared store
        // happened to hold when the test began.
        Prefs.put(PrefsKey.APPEARANCE, Appearance.LIGHT.storedValue());

        Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class).set(Appearance.DARK);

        // storedValue(), not name() — the two differ here, and storing the name would
        // write a file the running version reads back only because the match is
        // case-insensitive, so reading it back would not catch the mistake.
        assertThat(Prefs.getString(PrefsKey.APPEARANCE)).isEqualTo(Appearance.DARK.storedValue());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roundTripCases")
    void testWriteThroughTheViewReachesTheStoreAndTheView(RoundTripCase testCase) {
        var view = testCase.view().get();

        view.set(testCase.firstValue());

        assertThat(testCase.stored().get()).isEqualTo(testCase.firstValue());
        assertThat(view.get()).isEqualTo(testCase.firstValue());

        // Twice, from two different starting values, so the assertions cannot pass on
        // whatever the shared store happened to hold when the test began.
        view.set(testCase.secondValue());

        assertThat(testCase.stored().get()).isEqualTo(testCase.secondValue());
        assertThat(view.get()).isEqualTo(testCase.secondValue());
    }

    static Stream<RoundTripCase> roundTripCases() {
        return Stream.of(
            new RoundTripCase(
                "int view writes through to the store",
                view(() -> Prefs.intProperty(PrefsKey.INSTRUMENT)),
                FIRST_INSTRUMENT,
                SECOND_INSTRUMENT,
                () -> Prefs.getInt(PrefsKey.INSTRUMENT)
            ),
            new RoundTripCase(
                "boolean view writes through to the store",
                view(() -> Prefs.booleanProperty(PrefsKey.PLAY_SELECTED_NOTE)),
                true,
                false,
                () -> Prefs.getBoolean(PrefsKey.PLAY_SELECTED_NOTE)
            ),
            new RoundTripCase(
                "choice view writes through to the store",
                view(() -> Prefs.choiceProperty(PrefsKey.PAGE_SIZE, PageModel.Size.class)),
                PageModel.Size.LETTER,
                PageModel.Size.A4,
                () -> Prefs.getChoice(PrefsKey.PAGE_SIZE, PageModel.Size.class)
            )
        );
    }

    /**
     * Erases a view's value type, so one case table covers factories that differ only in
     * the type they view.
     *
     * @param factory the factory under test
     * @return the same factory, typed for the case table
     */
    @SuppressWarnings("unchecked")
    private static Supplier<Property<Object>> view(Supplier<? extends Property<?>> factory) {
        return () -> (Property<Object>) factory.get();
    }
}
