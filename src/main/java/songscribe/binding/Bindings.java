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
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.binding.Binding.InitialWrite;
import songscribe.binding.Binding.Source;
import songscribe.lifecycle.Disposable;

/**
 * The bindings, derivations and effects that one owner declares, released together.
 *
 * <p>A binding writes its target at registration. An {@link #onNotify} action does not run at
 * registration, and a {@link #computed} value is not evaluated until it is read.
 *
 * <p>Bindings and effects registered on one value run in the order of their registration.
 *
 * <p>The owner disposes this when the owner is disposed, because the observations keep its
 * controls and actions reachable.
 *
 * <p>After {@link #dispose}, register nothing here and read no value that {@link #computed}
 * returned: either takes observations that nothing releases.
 */
public final class Bindings implements Disposable {

    private final List<Subscription> registered = new ArrayList<>();

    /**
     * @param body the derivation. It must read its inputs through {@link ObservableValue#get},
     *     because a change to anything read another way, such as by {@code field.getText()},
     *     does not reach the result. It must write no value and have no side effect.
     * @return a value that notifies when a dependency of the last run of {@code body} notifies,
     *     whether or not its own value changes. Before its first read it has no dependencies and
     *     notifies nothing.
     * @throws IllegalStateException from a read of the result, when {@code body} reads that result
     * @invariant a read returns what {@code body} answers for the values that its dependencies
     *     last notified. The dependencies are the values that the last run read, so a value that
     *     only one branch reads is a dependency only while that branch is taken.
     */
    public <T extends @Nullable Object> ObservableValue<T> computed(Supplier<T> body) {
        var derived = new Computed<T>(body);
        register(derived);

        return derived;
    }

    /**
     * @effects writes the value of {@code source} to {@code target} before returning, and again
     *     at each later notification of {@code source}, until {@link #dispose}
     * @invariant a notification writes nothing when the value equals, by
     *     {@link java.util.Objects#equals}, the value that this binding last wrote. A change that
     *     anything else makes to {@code target} therefore stays until the value of {@code source}
     *     changes.
     */
    public <T extends @Nullable Object> void bind(WritableValue<T> target, ObservableValue<? extends T> source) {
        bind(target, source, Function.identity());
    }

    /**
     * @param transform it must write no value and have no side effect. A change to a value that
     *     it reads besides its argument does not make the binding write.
     * @effects as {@link #bind(WritableValue, ObservableValue)}, with {@code transform} of the
     *     value of {@code source} in place of that value
     * @invariant a notification writes nothing when the transformed value equals the value that
     *     this binding last wrote
     */
    public <S extends @Nullable Object, T extends @Nullable Object> void bind(
        WritableValue<T> target,
        ObservableValue<? extends S> source,
        Function<? super S, ? extends T> transform
    ) {
        var from = new Source<T>(source, () -> transform.apply(source.get()));
        register(new Binding<>(target, from, InitialWrite.WRITE, new WriteGuard()));
    }

    /**
     * @effects writes the value of {@code stored} to {@code shown} before returning, and leaves
     *     {@code stored} as it was. Afterwards, at each notification of one side, writes its value
     *     to the other when it differs from the value that this binding last passed between the
     *     two sides, in either direction, until {@link #dispose}.
     * @invariant a write that this binding makes to one side is never written back to the side
     *     that the value came from
     */
    public <T extends @Nullable Object> void bindBidirectional(StoredProperty<T> stored, Property<T> shown) {
        bindBidirectional(stored, shown, new Transform<>(Function.identity(), Function.identity()));
    }

    /**
     * @effects as {@link #bindBidirectional(StoredProperty, Property)}, where {@code shown}
     *     receives {@code transform.forward()} of the value of {@code stored}, and {@code stored}
     *     receives {@code transform.backward()} of the value of {@code shown}
     */
    public <A extends @Nullable Object, B extends @Nullable Object> void bindBidirectional(
        StoredProperty<A> stored,
        Property<B> shown,
        Transform<A, B> transform
    ) {
        var guard = new WriteGuard();
        var fromStored = new Source<>(stored, () -> transform.forward().apply(stored.get()));
        var fromShown = new Source<>(shown, () -> transform.backward().apply(shown.get()));
        register(new Binding<>(shown, fromStored, InitialWrite.WRITE, guard));
        register(new Binding<>(stored, fromShown, InitialWrite.SKIP, guard));
    }

    public void onNotify(ObservableValue<?> source, Runnable action) {
        register(TrackedValue.of(source).observe(action));
    }

    /**
     * @effects releases every observation of every binding, derivation and effect registered
     *     here, and writes no value
     */
    @Override
    public void dispose() {
        for (var subscription : registered) {
            subscription.cancel();
        }

        registered.clear();
    }

    private void register(Subscription subscription) {
        registered.add(subscription);
    }
}
