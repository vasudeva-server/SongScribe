package songscribe.dom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * A list that gives the position of an item without a scan.
 *
 * <p>An item is found by identity, and an item that occurs twice has its first position, as
 * {@code List.indexOf} gives for a type that does not override {@code equals}. Do not key the
 * positions by {@code equals}: an override added later to the item type must not change what a
 * position means.
 */
final class IndexedList<T> {

    private final List<T> items = new ArrayList<>();

    private final List<T> view = Collections.unmodifiableList(items);

    private volatile @Nullable Map<T, Integer> positions = null;

    /**
     * @return a read-only view that shows every later write to this list
     */
    List<T> view() {
        return view;
    }

    void insert(int index, T item) {
        items.add(index, item);
        positions = null;
    }

    void replace(int index, T item) {
        items.set(index, item);
        positions = null;
    }

    void remove(int index) {
        items.remove(index);
        positions = null;
    }

    void remove(ElementRange range) {
        items.subList(range.begin(), range.end() + 1).clear();
        positions = null;
    }

    /**
     * @return {@code null} when {@code item} is not in this list
     */
    @Nullable Integer positionOf(T item) {
        var map = positions;

        if (map == null) {
            var rebuilt = new IdentityHashMap<T, Integer>(items.size());

            for (var i = 0; i < items.size(); i++) {
                rebuilt.putIfAbsent(items.get(i), i);
            }

            map = rebuilt;
            positions = rebuilt;
        }

        return map.get(item);
    }
}
