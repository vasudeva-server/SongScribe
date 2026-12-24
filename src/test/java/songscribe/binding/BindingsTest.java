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
package songscribe.binding;

import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The invariants {@link Bindings} promises across several calls: what notifies a
 * {@link Bindings#computed} derivation and what it then reads, which values a binding writes,
 * the order in which bindings and effects run, and what {@link Bindings#dispose} releases.
 *
 * <p>Everything is arranged through {@link ValueProperty}, {@link ViewProperty},
 * {@link ViewProperty#stored} and {@code computed}, which are real implementations, so
 * nothing here mocks anything.
 */
class BindingsTest extends UnitTest {

    private static final String SERIF = "Serif";
    private static final String SANS = "Sans";
    private static final String MONO = "Mono";

    /** What the transforming binding of the disposal case appends, so a write is visible. */
    private static final String BOLD_SUFFIX = " Bold";

    /** Makes a spelling that the number side cannot hold, so writing it back would show. */
    private static final String ZERO_PADDING = "00";

    private static final int REGISTERED_NUMBER = 7;
    private static final int OUTSIDE_NUMBER = 11;
    private static final int TYPED_NUMBER = 5;
    private static final int STORED_NUMBER = 3;

    @Test
    void testComputedIsNotifiedOnlyByWhatItsLastRunReadAndReadsTheNewValue() {
        var readFirst = new ValueProperty<>(true);
        var first = new ValueProperty<>("first");
        var second = new ValueProperty<>("second");
        var seen = new ArrayList<String>();
        var bindings = new Bindings();
        var derived = bindings.computed(() -> readFirst.get() ? first.get() : second.get());

        bindings.onNotify(derived, () -> seen.add(derived.get()));

        // Dependencies are discovered by running the body, so the derivation has to be
        // read before it has any.
        assertThat(derived.get()).isEqualTo("first");

        second.set("unread");
        assertThat(seen).isEmpty();

        readFirst.set(false);
        first.set("no longer read");
        second.set("now read");

        assertThat(seen).containsExactly("unread", "now read");
    }

    @Test
    void testComputedReadingAComputedKeepsItsOwnDependencies() {
        var innerSource = new ValueProperty<>("inner");
        var outerSource = new ValueProperty<>("outer");
        var seen = new ArrayList<String>();
        var bindings = new Bindings();
        var inner = bindings.computed(innerSource::get);

        // The inner derivation is first run from inside the outer body, and the outer body
        // reads another value after it.
        var outer = bindings.computed(() -> inner.get() + " " + outerSource.get());

        bindings.onNotify(outer, () -> seen.add(outer.get()));
        assertThat(outer.get()).isEqualTo("inner outer");

        outerSource.set("second");
        innerSource.set("first");

        assertThat(seen).containsExactly("inner second", "first second");
    }

    private record UnchangedValueCase(
        String description,
        Function<String, String> expectedWrite,
        Registration registration,
        String unchangedForTheBinding
    ) {
        @Override
        public String toString() {
            return description;
        }
    }

    private interface Registration {
        void register(Bindings bindings, WritableValue<String> target, ObservableValue<String> source);
    }

    static Stream<UnchangedValueCase> unchangedValueCases() {
        return Stream.of(
            new UnchangedValueCase(
                "the source notifies with the value it had",
                Function.identity(),
                Bindings::bind,
                SERIF
            ),
            new UnchangedValueCase(
                "the source changes and the transformed value does not",
                String::toUpperCase,
                (bindings, target, source) -> bindings.bind(target, source, String::toUpperCase),
                "serif"
            )
        );
    }

    @ParameterizedTest
    @MethodSource("unchangedValueCases")
    void testBindingWritesOnlyAValueThatDiffersFromItsLastWrite(UnchangedValueCase testCase) {
        var storage = new AtomicReference<>(SERIF);
        var source = new ViewProperty<String>(storage::get, storage::set, ViewProperty.WriteNotification.FROM_WRITE);
        var target = new ValueProperty<>("");
        var bindings = new Bindings();

        testCase.registration().register(bindings, target, source);
        assertThat(target.get()).isEqualTo(testCase.expectedWrite().apply(SERIF));

        target.set("edited");
        source.set(testCase.unchangedForTheBinding());
        assertThat(target.get()).isEqualTo("edited");

        source.set(SANS);
        assertThat(target.get()).isEqualTo(testCase.expectedWrite().apply(SANS));
    }

    @Test
    void testBindingWritesAChangeThatItsOwnWriteMakesToTheSource() {
        var source = new ValueProperty<>(SERIF);
        var target = new ValueProperty<>("");
        var bindings = new Bindings();

        bindings.bind(target, source);
        bindings.onNotify(target, () -> source.set(target.get().toUpperCase()));

        source.set(SANS);

        assertThat(source.get()).isEqualTo(SANS.toUpperCase());
        assertThat(target.get()).isEqualTo(source.get());
    }

    @Test
    void testBidirectionalNeverWritesBackToTheSideAChangeCameFrom() {
        var spelling = new AtomicReference<>(ZERO_PADDING + REGISTERED_NUMBER);
        var spellingWrites = new AtomicInteger();
        var spelled = new ViewProperty<String>(
            spelling::get,
            value -> {
                spellingWrites.incrementAndGet();
                spelling.set(value);
            },
            ViewProperty.WriteNotification.FROM_WRITE
        );
        var shownNumber = new AtomicInteger();
        var numberWrites = new AtomicInteger();
        var number = new ViewProperty<Integer>(
            shownNumber::get,
            value -> {
                numberWrites.incrementAndGet();
                shownNumber.set(value);
            },
            ViewProperty.WriteNotification.FROM_WRITE
        );
        var stored = spelled.stored();
        var bindings = new Bindings();

        bindings.bindBidirectional(stored, number, new Transform<>(Integer::parseInt, String::valueOf));

        assertThat(number.get()).isEqualTo(REGISTERED_NUMBER);
        assertThat(spelling).hasValue(ZERO_PADDING + REGISTERED_NUMBER);
        assertThat(spellingWrites).hasValue(0);

        // A change that neither side of the pair made.
        spelling.set(ZERO_PADDING + OUTSIDE_NUMBER);
        spelled.notifyObservers();

        assertThat(number.get()).isEqualTo(OUTSIDE_NUMBER);
        assertThat(spellingWrites).hasValue(0);

        numberWrites.set(0);
        number.set(TYPED_NUMBER);

        assertThat(spelling).hasValue(String.valueOf(TYPED_NUMBER));
        assertThat(spellingWrites).hasValue(1);
        assertThat(numberWrites).hasValue(1);

        stored.set(ZERO_PADDING + STORED_NUMBER);

        assertThat(number.get()).isEqualTo(STORED_NUMBER);
        assertThat(spelling).hasValue(ZERO_PADDING + STORED_NUMBER);
    }

    private enum ReturningSide {
        STORED,
        SHOWN
    }

    @ParameterizedTest
    @EnumSource(ReturningSide.class)
    void testBidirectionalSideFollowsTheOtherWhenItReturnsToAnEarlierValue(ReturningSide returningSide) {
        var storage = new AtomicReference<>(SERIF);
        var stored = storedViewOf(storage);
        var shown = new ValueProperty<>("");
        var bindings = new Bindings();
        bindings.bindBidirectional(stored, shown);

        Property<String> returning = stored;
        Property<String> other = shown;

        if (returningSide == ReturningSide.SHOWN) {
            returning = shown;
            other = stored;
        }

        returning.set(SANS);
        other.set(MONO);
        assertThat(returning.get()).isEqualTo(MONO);

        returning.set(SANS);

        assertThat(other.get()).isEqualTo(SANS);
    }

    @Test
    void testBindingsAndEffectsOnOneValueRunInRegistrationOrder() {
        var source = new ValueProperty<>(SERIF);
        var runs = new ArrayList<String>();
        var bindings = new Bindings();

        bindings.bind(value -> runs.add("first binding " + value), source);
        bindings.onNotify(source, () -> runs.add("effect"));
        bindings.<String, String>bind(value -> runs.add("second binding " + value), source, Function.identity());

        // A binding writes at registration and an effect does not run then.
        assertThat(runs).containsExactly("first binding Serif", "second binding Serif");
        runs.clear();

        source.set(SANS);

        assertThat(runs).containsExactly("first binding Sans", "effect", "second binding Sans");
    }

    @Test
    void testDisposeStopsPropagationOnEveryEdge() {
        var source = new ValueProperty<>(SERIF);
        var plain = new ValueProperty<>("");
        var transformed = new ValueProperty<>("");
        var stored = storedViewOf(new AtomicReference<>(SERIF));
        var shown = new ValueProperty<>("");
        var effectRuns = new AtomicInteger();
        var derivedNotifications = new AtomicInteger();
        var bindings = new Bindings();
        var observerOfDerived = new Bindings();
        var derived = bindings.computed(source::get);

        bindings.bind(plain, source);
        bindings.bind(transformed, source, family -> family + BOLD_SUFFIX);
        bindings.bindBidirectional(stored, shown);
        bindings.onNotify(source, effectRuns::incrementAndGet);
        observerOfDerived.onNotify(derived, derivedNotifications::incrementAndGet);
        assertThat(derived.get()).isEqualTo(SERIF);

        bindings.dispose();
        source.set(SANS);

        // Nothing is written by disposal either: each target keeps what its binding last
        // gave it.
        assertThat(plain.get()).isEqualTo(SERIF);
        assertThat(transformed.get()).isEqualTo(SERIF + BOLD_SUFFIX);
        assertThat(effectRuns).hasValue(0);
        assertThat(derivedNotifications).hasValue(0);

        stored.set(SANS);
        assertThat(shown.get()).isEqualTo(SERIF);

        shown.set(MONO);
        assertThat(stored.get()).isEqualTo(SANS);
    }

    @Test
    void testDisposeDuringANotificationStopsTheBindingsThatHaveNotRunYet() {
        var source = new ValueProperty<>(SERIF);
        var target = new ValueProperty<>("");
        var bindings = new Bindings();

        bindings.onNotify(source, bindings::dispose);
        bindings.bind(target, source);

        source.set(SANS);

        assertThat(target.get()).isEqualTo(SERIF);
    }

    private static StoredProperty<String> storedViewOf(AtomicReference<String> storage) {
        return new ViewProperty<String>(
            storage::get,
            storage::set,
            ViewProperty.WriteNotification.FROM_WRITE
        ).stored();
    }

}
