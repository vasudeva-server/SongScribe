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

package songscribe.dom;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.google.errorprone.annotations.MustBeClosed;
import org.jspecify.annotations.Nullable;

import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StaffPosition;
import songscribe.engraving.StemMetrics;

/**
 * A beam group connecting a contiguous run of notes.
 *
 * <p>Nothing a beam answers needs geometry, so a note can ask its beam for a direction before
 * any column exists.
 *
 * <p>Invariant: every element inside a beam's span is a note, both endpoints are beamable, and
 * every non-grace element strictly inside it is beamable. A beam whose end note is deleted, or
 * replaced by an element that cannot be beamed, is shortened to the members that are left. It is
 * removed when fewer than {@value #MIN_MEMBERS} are left, or when an element that cannot be beamed
 * stands between two of them, because one beam cannot pass over it.
 *
 * <p>Invariant: a beam never holds both notes of a tie ({@link Tie}).
 *
 * <p>A grace note inside the span is not a member: neither its pitch nor its stem decides where
 * the beam goes. It is always strictly inside the span, so its nearest members on either side
 * are both members of this beam.
 */
public final class Beam extends Span<NoteElement> {

    /**
     * Absorbs the error in {@link BeamMetrics#upwardStackBottomYSs}. Erring high buries the grace
     * note; erring low only flips a near miss.
     */
    private static final double GRACE_STEM_BEAM_CLEARANCE_SS = 0.5;

    public static final int MIN_MEMBERS = 2;

    private static final ChangeHeading REPORT_HEADING = ChangeHeading.BEAMS_REMOVED;

    /** This beam's direction while a {@link DirectionHold} is open on it; null otherwise. */
    private @Nullable Direction heldDirection = null;

    private Beam(NoteElement anchorElement, NoteElement endElement) {
        super(NoteElement.class, anchorElement, endElement);
    }

    /**
     * With {@link #createCopy}, this is the one way to make a beam.
     * <p>
     * A grace note at either end of {@code range} is left outside the beam: the beam is judged
     * over the range from the first non-grace element to the last
     * ({@link StaffElementRun#nonGraceRange}), since a grace note never joins a beam. Every
     * element of that range must be beamable or a grace note.
     * <p>
     * Adding a beam absorbs every beam it overlaps ({@link Displacement#ABSORB_OVERLAPPING}),
     * so the beam is built over the range it will hold once added: the judged range widened
     * over every beam on {@code line} that overlaps it, again and again until nothing more
     * overlaps. A beam already on the line meets the class invariant, so the widened range does
     * too, and is not judged again. A beam back to back with the range is not absorbed.
     * <p>
     * The beam is built, not added: {@code line}'s span registry is unchanged. Added before any
     * other beam joins the line, {@link Span#addTo} removes the absorbed beams and moves neither
     * endpoint.
     *
     * @param line  the line the beam would be on
     * @param range the range the beam would cover; both of its indices are indices of
     *              {@code line}
     * @return {@link Spanning.Spanned} with a new beam over the widened range, anchored on its
     *     first element and ending on its last, and with every beam the widened range absorbs,
     *     empty when it absorbs none; or {@link Spanning.Refused} with
     *     {@link Spanning.Cause#RANGE}, under {@link ChangeHeading#BEAMS_REMOVED}, and
     *     <ul>
     *       <li>{@link ChangeReason.General#BEAM_TOO_FEW_NOTES} when {@code range} holds
     *           fewer than {@value #MIN_MEMBERS} elements that are not grace notes;</li>
     *       <li>{@link ChangeReason.General#BEAM_UNBEAMABLE_ELEMENT} when an element
     *           from its first non-grace element to its last is neither beamable nor a grace
     *           note;</li>
     *       <li>{@link ChangeReason.General#BEAM_TIED_NOTES} when the widened range holds
     *           both notes of a tie ({@link Tie#bothNotesIn(ElementRange)}).</li>
     *     </ul>
     *     The reasons are judged in that order.
     */
    public static Spanning<Beam> spanning(Line line, ElementRange range) {
        var joined = line.nonGraceRange(range);

        if (joined == null || joined.size() < MIN_MEMBERS) {
            return refused(ChangeReason.General.BEAM_TOO_FEW_NOTES);
        }

        for (var index = joined.begin(); index <= joined.end(); index++) {
            if (!mayStandInside(line.getElement(index).getType())) {
                return refused(ChangeReason.General.BEAM_UNBEAMABLE_ELEMENT);
            }
        }

        // The reach and the same-kind test are the ones the displacement applies, so the range
        // answered here is the one adding the beam produces.
        var absorption = line.spanRegistry().absorption(joined, Beam.class::isInstance, 0);
        var widened = absorption.range();

        if (holdsTiedPair(line, widened)) {
            return refused(ChangeReason.General.BEAM_TIED_NOTES);
        }

        var absorbed = absorption.absorbedAs(Beam.class);
        var beam = new Beam(line.noteAt(widened.begin()), line.noteAt(widened.end()));

        return new Spanning.Spanned<>(beam, absorbed);
    }

    /**
     * This beam is on its line, and a modification bracket is open.
     *
     * @param pair indices of this beam's line, both inside this beam
     * @effects this beam is off its line
     * @effects each side of {@code pair} has a beam only where {@link #spanning} accepts one
     * @effects the elements between the two are in neither part
     */
    public void breakBetween(ElementRange pair) {
        var line = line();
        var left = new ElementRange(requireAnchorElementIndex(), pair.begin());
        var right = new ElementRange(pair.end(), requireEndElementIndex());

        // The parts are judged once this beam is gone, or the factory would widen each of them
        // back over it.
        removeFrom();
        addWhereAllowed(line, left);
        addWhereAllowed(line, right);
    }

    private static void addWhereAllowed(Line line, ElementRange range) {
        if (spanning(line, range) instanceof Spanning.Spanned<Beam>(var beam, var _)) {
            beam.addTo();
        }
    }

    private static boolean holdsTiedPair(Line line, ElementRange range) {
        for (var index = range.begin(); index <= range.end(); index++) {
            if (line.getElement(index) instanceof NoteElement note
                && note.tie() instanceof Tie tie
                && tie.bothNotesIn(range)) {
                return true;
            }
        }

        return false;
    }

    private static Spanning<Beam> refused(ChangeReason reason) {
        return new Spanning.Refused<>(reason, Spanning.Cause.RANGE, REPORT_HEADING);
    }

    @Override
    protected Beam createCopy(NoteElement newAnchor, NoteElement newEnd) {
        return new Beam(newAnchor, newEnd);
    }

    /**
     * The beam must be on a line. The list reflects the line as it is at the call. The first and
     * last members are the end notes of the beam, and no member is a grace note.
     */
    public List<Member> members() {
        var notes = notesInSpan().filter(Beam::joinsWithinSpan).toList();

        return IntStream.range(0, notes.size())
            .mapToObj(position -> new Member(notes, position))
            .toList();
    }

    /**
     * Returns every run of this group, the outermost level first and from left to right within a
     * level. The {@code <beam>} elements in a written file take their order from this order.
     *
     * <p>A member whose neighbor carries the same level is in a {@link MemberRun.Shared} run with it.
     * Any other member that carries the level is a {@link MemberRun.Stub}. A grace note is not a
     * member, so it does not separate two neighbors.
     *
     * <p>The side of a stub is:
     * <ul>
     *   <li>the first member of the group → right;</li>
     *   <li>the last member → left;</li>
     *   <li>any other member → toward the neighbor with more beams, and right when both have the
     *       same number.</li>
     * </ul>
     *
     * @return a new unmodifiable list, which reflects the line as it is at the call
     * @throws IllegalStateException if this beam's anchor or its end is in no line
     * @invariant at each level, every member that carries the level is in exactly one run, and no
     *     other member is in any
     * @invariant the first run is a {@link MemberRun.Shared} run of every member, at
     *     {@link BeamLevel#EIGHTH}
     * @invariant every stub of one member points the same way, at any level
     */
    public List<MemberRun> runs() {
        var members = members();
        var runs = new ArrayList<MemberRun>();

        for (var level : BeamLevel.values()) {
            var first = 0;

            while (first < members.size()) {
                var end = runEnd(members, first, level);

                if (end == first) {
                    first++;
                } else {
                    runs.add(runOf(level, members.subList(first, end)));
                    first = end;
                }
            }
        }

        return List.copyOf(runs);
    }

    /**
     * @return the position after the last of the adjacent members from {@code first} that carry
     *     {@code level}; {@code first} itself when the member there does not carry it
     */
    private static int runEnd(List<Member> members, int first, BeamLevel level) {
        var end = first;

        while (end < members.size() && level.isCarriedBy(members.get(end).note().getType())) {
            end++;
        }

        return end;
    }

    private static MemberRun runOf(BeamLevel level, List<Member> runMembers) {
        return runMembers.size() == 1
            ? new MemberRun.Stub(level, runMembers.getFirst())
            : new MemberRun.Shared(level, runMembers);
    }

    private List<NoteElement> graceNotes() {
        return notesInSpan().filter(note -> !joinsWithinSpan(note)).toList();
    }

    /**
     * The one membership rule, shared by {@link #members()} and
     * {@link LineSpans#findBeamJoining} so they cannot disagree.
     *
     * @param element an element inside some beam's span
     */
    static boolean joinsWithinSpan(StaffElement element) {
        return !element.getType().isGraceNote();
    }

    private Stream<NoteElement> notesInSpan() {
        return line().getElements(range()).stream().map(NoteElement.class::cast);
    }

    /**
     * An insertion lands inside the beam when its index is after the anchor's and no later than
     * the end's: the inserted element then sits between two notes the beam joins. It breaks the
     * invariant unless it is beamable or a grace note, which the beam passes over without
     * joining. An insertion at the anchor's own index or just past the end lands outside the
     * beam and keeps it.
     *
     * @param change the pending change, not yet applied to {@code change.line()}
     * @return {@link SpanOutcome.Keep#INSTANCE} when the beam keeps both ends; a
     *     {@link SpanOutcome.Reshape} to the first and the last member that are left when an end
     *     goes and the rest can stay one beam; otherwise a {@link SpanOutcome.Remove} whose reason
     *     is {@link ChangeReason.General#ENDPOINT_DELETED} for a deletion,
     *     {@link ChangeReason.General#BEAM_NOT_BEAMABLE} for a replacement, or
     *     {@link ChangeReason.General#BEAM_INSERTION_NOT_BEAMABLE} for an insertion. A replaced end
     *     that can be beamed is an end that the beam keeps.
     */
    @Override
    public SpanOutcome outcomeFor(ElementChange change) {
        return switch (change) {
            case ElementChange.Deletion _ -> outcomeFor(change, ChangeReason.General.ENDPOINT_DELETED);
            case ElementChange.Replacement _ -> outcomeFor(change, ChangeReason.General.BEAM_NOT_BEAMABLE);
            case ElementChange.Insertion _ ->
                outcomeFor(change, ChangeReason.General.BEAM_INSERTION_NOT_BEAMABLE);
            case ElementChange.Modification _ -> SpanOutcome.Keep.INSTANCE;
        };
    }

    private SpanOutcome outcomeFor(ElementChange change, ChangeReason removalReason) {
        var stood = change.projectedRangeOf(range());
        var left = stood == null ? null : rangeLeft(change.projectedElements(), stood);

        if (left == null) {
            return new SpanOutcome.Remove(removalReason);
        }

        var anchorIndex = change.projectedEndpointIndexOf(getAnchorElement());
        var endIndex = change.projectedEndpointIndexOf(getEndElement());
        var keepsBothEnds = anchorIndex != null && anchorIndex == left.begin()
            && endIndex != null && endIndex == left.end();

        return keepsBothEnds ? SpanOutcome.Keep.INSTANCE : new SpanOutcome.Reshape(this, left);
    }

    /**
     * The one rule for what an edit leaves of a beam, shared by {@link #outcomeFor(ElementChange)}
     * and {@link ProjectedLine#beamJoining} so they cannot disagree.
     *
     * @param elements the elements of a line after an edit
     * @param stood    the range of {@code elements} that holds what is left of the elements the
     *                 beam covered, and what the edit put between them
     * @return the range of {@code elements} that the beam then covers, or null when no beam is left
     */
    static @Nullable ElementRange rangeLeft(List<? extends StaffElement> elements, ElementRange stood) {
        var begin = stood.begin();
        var end = stood.end();

        while (begin < end && !elements.get(begin).getType().isBeamable()) {
            begin++;
        }

        while (begin < end && !elements.get(end).getType().isBeamable()) {
            end--;
        }

        var memberCount = 0;

        for (var element : elements.subList(begin, end + 1)) {
            if (!mayStandInside(element.getType())) {
                return null;
            }

            if (joinsWithinSpan(element)) {
                memberCount++;
            }
        }

        return memberCount < MIN_MEMBERS ? null : new ElementRange(begin, end);
    }

    private static boolean mayStandInside(ElementType type) {
        return type.isBeamable() || type.isGraceNote();
    }

    @Override
    protected ChangeHeading reportHeading() {
        return REPORT_HEADING;
    }

    /**
     * The first member with a forced stem decides, and the group follows it. Otherwise the stems
     * point down when the highest and the lowest member are, on average, on the middle line or
     * above it, and up when they are below it. An upward direction that would bury a grace stem
     * under the beam yields down instead: a grace stem always points up, so an upward beam is the
     * only one it can be buried under.
     *
     * <p>Grace notes are not members: neither their pitch nor a direction forced on them decides
     * the group.
     *
     * @return the group direction, never null
     * @throws IllegalStateException if this beam's anchor or its end is in no line and no
     *     {@link DirectionHold} is open on it
     * @invariant while a {@link DirectionHold} is open on this beam, every call answers the
     *     direction computed when the hold opened
     */
    public Direction direction() {
        var held = heldDirection;

        return held != null ? held : computeDirection();
    }

    /**
     * The caller must not change a held beam's line while the hold is open: no element
     * inserted, removed or replaced inside it, and no member's stem, type or staff position
     * written. Holds do not nest: closing one releases every beam it holds.
     */
    @MustBeClosed
    public static DirectionHold holdDirections(List<Beam> beams) {
        for (var beam : beams) {
            beam.heldDirection = beam.computeDirection();
        }

        return new DirectionHold(beams);
    }

    private Direction computeDirection() {
        var minStaffPos = Integer.MAX_VALUE;
        var maxStaffPos = Integer.MIN_VALUE;

        for (var member : members()) {
            var note = member.note();

            if (note.stem() instanceof Stem.Forced forced) {
                return forced.direction();
            }

            var pos = note.getStaffPosition().value();
            minStaffPos = Math.min(minStaffPos, pos);
            maxStaffPos = Math.max(maxStaffPos, pos);
        }

        if ((minStaffPos + maxStaffPos) <= 0) {
            return Direction.DOWN;
        }

        return graceStemTouchesBeamAbove(new StaffPosition(minStaffPos)) ? Direction.DOWN : Direction.UP;
    }

    private boolean graceStemTouchesBeamAbove(StaffPosition topStaffPosition) {
        var beamBottomYSs = BeamMetrics.upwardStackBottomYSs(topStaffPosition, innermostLevel().number());

        for (var graceNote : graceNotes()) {
            var stemTopYSs = StemMetrics.graceStemTopYSs(graceNote.getStaffPosition());

            if (stemTopYSs < beamBottomYSs + GRACE_STEM_BEAM_CLEARANCE_SS) {
                return true;
            }
        }

        return false;
    }

    /** @return the innermost level that any member carries */
    private BeamLevel innermostLevel() {
        var members = members();
        var innermostLevel = BeamLevel.EIGHTH;

        for (var level : BeamLevel.values()) {
            if (members.stream().anyMatch(member -> level.isCarriedBy(member.note().getType()))) {
                innermostLevel = level;
            }
        }

        return innermostLevel;
    }

    /**
     * A beam merges with any beam it overlaps, but not with an <em>adjacent</em> one: two beam
     * groups written back to back are two deliberate groupings.
     */
    @Override
    protected Displacement displacement() {
        return Displacement.ABSORB_OVERLAPPING;
    }

    /**
     * A note a beam joins.
     *
     * <p>Neighbors are members, so a grace note is never a neighbor. A neighbor past either
     * end of the group counts as carrying no beams.
     */
    public static final class Member {

        private final List<NoteElement> notes;

        private final int position;

        private final NoteElement note;

        private Member(List<NoteElement> notes, int position) {
            this.notes = notes;
            this.position = position;
            note = notes.get(position);
        }

        public NoteElement note() {
            return note;
        }

        private StubSide stubSide() {
            if (position == 0) {
                return StubSide.RIGHT;
            }

            if (position == notes.size() - 1) {
                return StubSide.LEFT;
            }

            return beamCountAt(position + 1) >= beamCountAt(position - 1) ? StubSide.RIGHT : StubSide.LEFT;
        }

        /**
         * Only the drawing of the stem changes: its logical tip stays at the outer beam.
         *
         * @return the number of beam levels shared with both neighbors, less one for the level
         *     the stem must still reach; 0 for the first and last stem of the group
         */
        public int frenchShortening() {
            // LilyPond's Beam::set_stem_lengths intersects the stem's left and right beaming
            // slices. A note's beams always run from the primary level inward, so that
            // intersection is the smallest of the three counts.
            var leftBeams = beamCountAt(position - 1);
            var ownBeams = note.getType().beamCount();
            var rightBeams = beamCountAt(position + 1);
            var beamsThrough = Math.min(ownBeams, Math.min(leftBeams, rightBeams));

            return Math.max(0, beamsThrough - 1);
        }

        private int beamCountAt(int memberPosition) {
            return isMemberPosition(memberPosition) ? notes.get(memberPosition).getType().beamCount() : 0;
        }

        private boolean isMemberPosition(int memberPosition) {
            return memberPosition >= 0 && memberPosition < notes.size();
        }
    }

    /** One beam of the group at one level. */
    public sealed interface MemberRun {

        BeamLevel level();

        /** A beam that joins two or more adjacent members. */
        final class Shared implements MemberRun {

            private final BeamLevel level;

            private final List<Member> members;

            private Shared(BeamLevel level, List<Member> members) {
                this.level = level;
                this.members = List.copyOf(members);
            }

            @Override
            public BeamLevel level() {
                return level;
            }

            /** @return at least two adjacent members, in line order; unmodifiable */
            public List<Member> members() {
                return members;
            }
        }

        /** The partial beam of a member that is alone at its level. */
        final class Stub implements MemberRun {

            private final BeamLevel level;

            private final Member member;

            private Stub(BeamLevel level, Member member) {
                this.level = level;
                this.member = member;
            }

            @Override
            public BeamLevel level() {
                return level;
            }

            public Member member() {
                return member;
            }

            /** @return the side of the member's stem that the partial beam is on */
            public StubSide side() {
                return member.stubSide();
            }
        }
    }

    public enum StubSide {
        LEFT,

        RIGHT
    }

    /**
     * An open hold on the directions of a set of beams ({@link #holdDirections}); closing it
     * releases them.
     */
    public static final class DirectionHold implements AutoCloseable {

        private final List<Beam> beams;

        private DirectionHold(List<Beam> beams) {
            this.beams = List.copyOf(beams);
        }

        @Override
        public void close() {
            for (var beam : beams) {
                beam.heldDirection = null;
            }
        }
    }
}
