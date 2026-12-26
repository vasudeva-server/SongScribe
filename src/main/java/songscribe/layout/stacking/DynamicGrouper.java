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

package songscribe.layout.stacking;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.layout.DynamicGeometry;

/**
 * Partitions a line's hairpins and text dynamics into the groups that must share one vertical
 * reference line, a port of LilyPond's {@code DynamicLineSpanner}
 * ({@code lily/dynamic-align-engraver.cc}).
 */
final class DynamicGrouper {

    private DynamicGrouper() {
    }

    /** One mark of a group. */
    sealed interface Member {

        int leftIndex();

        /** A hairpin of a group. */
        final class OfHairpin implements Member {

            private final Hairpin hairpin;
            private final ElementRange range;

            OfHairpin(Hairpin hairpin) {
                this.hairpin = hairpin;
                range = hairpin.range();
            }

            Hairpin hairpin() {
                return hairpin;
            }

            ElementRange range() {
                return range;
            }

            @Override
            public int leftIndex() {
                return range.begin();
            }
        }

        /** A text dynamic of a group. */
        final class OfDynamic implements Member {

            private final DynamicGeometry geometry;
            private final int elementIndex;

            private OfDynamic(DynamicGeometry geometry, int elementIndex) {
                this.geometry = geometry;
                this.elementIndex = elementIndex;
            }

            /**
             * @return null when the element at {@code elementIndex} has no text dynamic
             */
            static @Nullable OfDynamic on(Line line, int elementIndex) {
                var geometry = DynamicGeometry.on(line.getElement(elementIndex));

                return geometry == null ? null : new OfDynamic(geometry, elementIndex);
            }

            DynamicGeometry geometry() {
                return geometry;
            }

            @Override
            public int leftIndex() {
                return elementIndex;
            }
        }
    }

    /**
     * A set of marks sharing one vertical reference line, its {@code members} in ascending
     * {@link Member#leftIndex()} order.
     */
    record Group(List<Member> members) {

        int leftIndex() {
            return members.getFirst().leftIndex();
        }
    }

    /**
     * Two hairpins belong together when their inclusive element ranges share an element. A text
     * dynamic belongs with a hairpin when it is on one of the bounds of the hairpin or on the element
     * just outside it.
     *
     * @invariant every hairpin and text dynamic of {@code line} is in exactly one group
     * @invariant two marks are in one group exactly when a chain of marks, each belonging with the
     *     next, joins them, so a text dynamic that belongs with two hairpins joins their groups
     * @invariant the groups are in ascending X order of their leftmost members
     */
    static List<Group> group(Line line) {
        var clusters = clusterHairpins(line);
        addDynamics(line, clusters);

        var groups = new ArrayList<Group>(clusters.size());

        for (var cluster : clusters) {
            cluster.sort(Comparator.comparingInt(Member::leftIndex));
            groups.add(new Group(List.copyOf(cluster)));
        }

        groups.sort(Comparator.comparingInt(Group::leftIndex));
        return groups;
    }

    private static List<List<Member>> clusterHairpins(Line line) {
        var hairpins = new ArrayList<Member.OfHairpin>();

        var spans = line.spanRegistry();

        for (var hairpin : spans.findSpans(Hairpin.class)) {
            hairpins.add(new Member.OfHairpin(hairpin));
        }

        hairpins.sort(Comparator.comparingInt(hairpin -> hairpin.range().begin()));

        var clusters = new ArrayList<List<Member>>();
        var endIndex = 0;

        for (var hairpin : hairpins) {
            var range = hairpin.range();

            if (clusters.isEmpty() || range.begin() > endIndex) {
                clusters.add(new ArrayList<>());
            }

            clusters.getLast().add(hairpin);
            endIndex = Math.max(endIndex, range.end());
        }

        return clusters;
    }

    private static void addDynamics(Line line, List<List<Member>> clusters) {
        for (var i = 0; i < line.elementCount(); i++) {
            var member = Member.OfDynamic.on(line, i);

            if (member == null) {
                continue;
            }

            List<Member> target = null;

            for (var iterator = clusters.iterator(); iterator.hasNext(); ) {
                var cluster = iterator.next();

                if (!abuts(cluster, i)) {
                    continue;
                }

                if (target == null) {
                    target = cluster;
                } else {
                    target.addAll(cluster);
                    iterator.remove();
                }
            }

            if (target == null) {
                target = new ArrayList<>();
                clusters.add(target);
            }

            target.add(member);
        }
    }

    private static boolean abuts(List<Member> cluster, int index) {
        for (var member : cluster) {
            if (member instanceof Member.OfHairpin hairpin
                && (index == hairpin.range().begin() - 1
                    || index == hairpin.range().begin()
                    || index == hairpin.range().end()
                    || index == hairpin.range().end() + 1)) {
                return true;
            }
        }

        return false;
    }
}
