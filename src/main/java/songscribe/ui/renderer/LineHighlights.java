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

package songscribe.ui.renderer;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Beam;
import songscribe.dom.ElementChange;
import songscribe.dom.ElementLocation;
import songscribe.dom.Line;
import songscribe.dom.LyricPosition;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.layout.LyricConnectorLayout;
import songscribe.lint.LintMark;
import songscribe.lint.LintReport;

/**
 * Which color each item of one staff line is highlighted in during one paint.
 * <p>
 * An instance is valid only for the paint it was built for and must not be stored.
 * <p>
 * An element index is the index of an element of the line, unless a member says otherwise.
 */
public final class LineHighlights {

    /**
     * The note currently sounding during playback.
     *
     * @param noteIndex may be past the end of the line, because a value is kept while the line can change
     */
    public record Playing(Line line, int noteIndex) {

        /**
         * The places whose syllable is highlighted for as long as this note plays, whether or not a
         * lyric span of that syllable reaches this note: this note, the first note of its tie chain,
         * and the paired grace note of that first note, each of which can be on an earlier line.
         *
         * @return this note's place first; empty when {@code noteIndex} is past the end of the line
         */
        public List<LyricPosition<Line>> syllableHolders() {
            if (!line.hasIndex(noteIndex)) {
                return List.of();
            }

            var playingNote = LyricPosition.at(line, noteIndex);
            var holders = new ArrayList<LyricPosition<Line>>();
            holders.add(playingNote);
            var chainStart = playingNote;

            if (playingNote.element() instanceof NoteElement note) {
                var firstNote = note.tieChain().getFirst();

                if (firstNote != note) {
                    chainStart = new LyricPosition<>(firstNote.requireParentLine(), firstNote);
                    holders.add(chainStart);
                }
            }

            var startLine = chainStart.run();
            var graceIndex = chainStart.index() - 1;

            if (startLine.hasIndex(graceIndex) && startLine.isPairedGraceNote(graceIndex)) {
                holders.add(LyricPosition.at(startLine, graceIndex));
            }

            return holders;
        }

        /**
         * The lines whose highlights can depend on this note playing: the playing line, the lines of
         * the {@link #syllableHolders}, every line that a lyric span holding one of those places
         * reaches, in any script, the line of the next syllable of the word, where the hyphen that
         * leads to it is drawn, and the lines between them.
         *
         * @return only the playing line when {@code noteIndex} is past the end of the line
         */
        public ReachedLines linesReached() {
            var playingLineIndex = line.index();
            var first = playingLineIndex;
            var last = playingLineIndex;

            for (var holder : syllableHolders()) {
                first = Math.min(first, holder.run().index());
                last = Math.max(last, holder.run().index());

                for (var script : Script.values()) {
                    var chain = holder.run().lyricChain(script);
                    var covering = chain.coveringLyricSpan(holder);
                    var opener = covering != null ? covering.opener() : holder;
                    var span = chain.lyricSpan(opener);
                    var nextSyllable = chain.nextSyllableOfWord(opener);

                    first = Math.min(first, opener.run().index());

                    if (span != null) {
                        last = Math.max(last, span.end().run().index());
                    }

                    if (nextSyllable != null) {
                        last = Math.max(last, nextSyllable.run().index());
                    }
                }
            }

            return new ReachedLines(first, last);
        }
    }

    /** A run of consecutive lines of the song, as zero-based line indices, both ends included. */
    public record ReachedLines(int first, int last) {

        public boolean contains(int lineIndex) {
            return lineIndex >= first && lineIndex <= last;
        }
    }

    /**
     * What lint found on one element.
     *
     * @param flagged           whether the element itself is drawn in the lint color, when no fact that
     *                          outranks {@link ColorPriority#LINT} holds for it
     * @param annotationFlagged whether the annotation on the element has a finding. It is drawn with a
     *                          squiggle in the lint color, whatever else highlights it
     */
    public record ElementLint(boolean flagged, boolean annotationFlagged) {

        static final ElementLint NONE = new ElementLint(false, false);
    }

    /**
     * What a click at the pointer would replace, and by what.
     *
     * @param target     on any line; may be past the end of its line, where nothing is hovered
     * @param newElement the element that the pointer holds, in no line
     */
    public record PendingReplacement(ElementLocation target, StaffElement newElement) {
    }

    /**
     * What a release of the held button that placed a grace note would do to that note. The grace note
     * is an element of the highlighted line.
     */
    public sealed interface PendingGrace {

        /** The release would remove the grace note. */
        record Cancel(NoteElement graceNote) implements PendingGrace {
        }

        /** The release would connect the grace note to the next note. Its slide does not show that yet. */
        record Connect(NoteElement graceNote) implements PendingGrace {
        }
    }

    private final Line line;
    private final int lineIndex;
    private final SelectionProvider selectionProvider;
    private final @Nullable PendingReplacement pendingReplacement;
    private final @Nullable Playing playing;
    private final @Nullable PendingGrace pendingGrace;
    private final LintReport lintReport;

    /** {@link Playing#syllableHolders}, empty when nothing plays. */
    private final List<LyricPosition<Line>> playingSyllables;

    /** The grace note that sounds with the playing note, or {@code null} when there is none on this line. */
    private final @Nullable Integer playingGraceNoteIndex;

    private LineHighlights(Builder builder) {
        line = builder.line;
        lineIndex = builder.lineIndex;
        selectionProvider = builder.selectionProvider;
        pendingReplacement = builder.pendingReplacement;
        playing = builder.playing;
        pendingGrace = builder.pendingGrace;
        lintReport = builder.lintReport;

        playingSyllables = playing == null ? List.of() : playing.syllableHolders();

        // The index is kept across paints, so it can be past the end of the line.
        if (playing != null && playing.line() == line && line.hasIndex(playing.noteIndex())) {
            playingGraceNoteIndex = line.precedingGraceNoteIndex(playing.noteIndex());
        } else {
            playingGraceNoteIndex = null;
        }
    }

    public static Builder builder(
        Line line, int lineIndex, LintReport lintReport, SelectionProvider selectionProvider
    ) {
        return new Builder(line, lineIndex, lintReport, selectionProvider);
    }

    /** The highlights of a line on which nothing is highlighted. */
    public static LineHighlights none(Line line) {
        return builder(line, line.index(), LintReport.EMPTY, SelectionProvider.NONE).build();
    }

    public Line line() {
        return line;
    }

    /** @return {@code null} when a release of the button would neither remove nor connect a grace note of this line */
    @Nullable PendingGrace pendingGrace() {
        return pendingGrace;
    }

    /**
     * @param element an element of this line, compared by identity
     */
    public ElementLint lintOn(StaffElement element) {
        var marks = lintReport.marksOn(element);

        if (marks.isEmpty()) {
            return ElementLint.NONE;
        }

        var flagged = false;
        var annotationFlagged = false;

        for (var mark : marks) {
            switch (mark) {
                case LintMark.Flagged _ -> flagged = true;
                case LintMark.FlaggedAnnotation _ -> annotationFlagged = true;
                case LintMark.MissingLyric _ -> {
                    // Drawn from the layout, which holds the box of the "?".
                }
            }
        }

        return new ElementLint(flagged, annotationFlagged);
    }

    /**
     * The element is playing when the {@link Playing} note is on this line and the element is that note
     * or the grace note directly before it. A note that is tied to the {@link Playing} note is not
     * playing for that reason.
     * <p>
     * {@link ColorPriority#PENDING_CANCEL} holds for the grace note alone, and for no mark that belongs
     * to it.
     *
     * @return the color of the first {@link ColorPriority} fact that holds for the element, or
     *     {@code null} when none does
     * @invariant a {@link Playing} whose note index is past the end of its line makes nothing playing
     */
    @Nullable Color elementHighlight(int elementIndex) {
        var facts = elementFacts(elementIndex);

        if (pendingGrace instanceof PendingGrace.Cancel(var graceNote) && line.getElement(elementIndex) == graceNote) {
            facts.add(ColorPriority.PENDING_CANCEL);
        }

        return highlightOf(facts);
    }

    /**
     * The syllable is playing while its element is ({@link #elementHighlight}), and for longer in
     * these cases, also when the {@link Playing} note is on a later line:
     * <ul>
     * <li>under the first note of a tie chain, or under that note's paired grace note, while any
     * note of the chain is the {@link Playing} note. A syllable under a later note of the chain
     * plays for another note of the chain only in the two cases below;</li>
     * <li>a melisma anchor ({@link songscribe.dom.SyllableEnd#MELISMA}), while any extender carrier
     * of its melisma plays;</li>
     * <li>an anchor that continues its word ({@link songscribe.dom.SyllableEnd#continuesWord}),
     * while any carrier of its word plays.</li>
     * </ul>
     * The selection test also holds when the syllable itself is selected.
     */
    public Color getLyricColor(int elementIndex, Script script) {
        var facts = positionFacts(elementIndex);

        if (isLyricSpanPlaying(elementIndex, script)) {
            facts.add(ColorPriority.PLAYING);
        }

        if (isSelected(new HitTarget.Lyric(line.getElement(elementIndex), script))
            || isElementSelected(elementIndex)) {
            facts.add(ColorPriority.SELECTED);
        }

        return colorFor(facts);
    }

    /**
     * A connector is playing while its anchor syllable is, as {@link #getLyricColor} states. One whose
     * anchor is on an earlier line enters this line, and nothing on this line selects or hovers it.
     */
    public Color getLyricConnectorColor(LyricConnectorLayout.AnchorSyllable anchor, Script script) {
        return switch (anchor) {
            case LyricConnectorLayout.OnThisLine(var anchorIndex) -> openedConnectorColor(anchorIndex, script);
            case LyricConnectorLayout.OnEarlierLine() -> leadingContinuationColor(script);
        };
    }

    private Color openedConnectorColor(int anchorIndex, Script script) {
        var facts = positionFacts(anchorIndex);

        if (isLyricSpanPlaying(anchorIndex, script)) {
            facts.add(ColorPriority.PLAYING);
        }

        if (isElementSelected(anchorIndex)) {
            facts.add(ColorPriority.SELECTED);
        }

        return colorFor(facts);
    }

    private Color leadingContinuationColor(Script script) {
        var facts = EnumSet.noneOf(ColorPriority.class);

        if (line.elementCount() > 0) {
            var anchor = line.lyricChain(script).syllableRunningInto(LyricPosition.at(line, 0));

            if (anchor != null && isSpanOfOpenerPlaying(anchor, script)) {
                facts.add(ColorPriority.PLAYING);
            }
        }

        return colorFor(facts);
    }

    /**
     * @param target not a {@link HitTarget.Element}, because this answers for the selection only, and an
     *               element also plays and is hovered
     * @return a new, mutable set
     */
    EnumSet<ColorPriority> decorationFacts(HitTarget target) {
        var facts = EnumSet.noneOf(ColorPriority.class);

        if (isSelected(target)) {
            facts.add(ColorPriority.SELECTED);
        }

        return facts;
    }

    /**
     * @param ownerIndex the index of the note that the decoration belongs to
     * @return a new, mutable set
     */
    EnumSet<ColorPriority> decorationFacts(HitTarget target, int ownerIndex) {
        var facts = decorationFacts(target);
        facts.addAll(elementFacts(ownerIndex));

        return facts;
    }

    /**
     * The facts that hold for each of its notes on this line hold for the tie also, so that a selected
     * range of notes colors the ties inside it.
     */
    Color tieColor(Line.TiePlacement placement) {
        var range = placement.range();
        var facts = decorationFacts(new HitTarget.Tie(placement.tie()));

        if (placement.holdsAnchor()) {
            facts.addAll(elementFacts(range.begin()));
        }

        if (placement.holdsEnd()) {
            facts.addAll(elementFacts(range.end()));
        }

        return colorFor(facts);
    }

    /**
     * The beam has the selection color when it is selected, or when a deletion of the selected notes
     * would remove it. It has the color of a hovered element when a click would remove it. A beam that
     * the edit only shortens takes neither.
     *
     * @param beam a beam of this line
     */
    Color beamColor(Beam beam) {
        var facts = decorationFacts(new HitTarget.Beam(beam));
        var selectedRange = selectionProvider.selectedRange(line);

        if (selectedRange != null && removes(new ElementChange.Deletion(line, selectedRange), beam)) {
            facts.add(ColorPriority.SELECTED);
        }

        var replacement = replacementOnThisLine();

        if (replacement != null && removes(replacement, beam)) {
            facts.add(ColorPriority.HOVERED);
        }

        return colorFor(facts);
    }

    private boolean removes(ElementChange change, Beam beam) {
        return line.spanRegistry().isRemovedBy(beam, change);
    }

    /**
     * @return {@code null} when a click would replace no element of this line
     */
    private ElementChange.@Nullable Replacement replacementOnThisLine() {
        if (pendingReplacement == null) {
            return null;
        }

        var target = pendingReplacement.target();
        var elementIndex = target.elementIndex();

        if (target.lineIndex() != lineIndex || !line.hasIndex(elementIndex)) {
            return null;
        }

        return ElementChange.Replacement.single(line, elementIndex, pendingReplacement.newElement());
    }

    /**
     * The color of a decoration that belongs to no single note. One that belongs to a note takes
     * {@link #decorationColor(HitTarget, int)}.
     */
    Color decorationColor(HitTarget target) {
        return colorFor(decorationFacts(target));
    }

    /**
     * The color of a decoration that belongs to one note. The facts that hold for the note hold for the
     * decoration also, and {@link ColorPriority} decides between them and the decoration's own selection.
     *
     * @param ownerIndex the index of the note that the decoration belongs to
     */
    Color decorationColor(HitTarget target, int ownerIndex) {
        return colorFor(decorationFacts(target, ownerIndex));
    }

    boolean isStaffLineSelected() {
        return isSelected(new HitTarget.StaffLine());
    }

    /**
     * @return {@link ScoreColors#ELEMENT_COLOR} when no fact holds
     */
    static Color colorFor(EnumSet<ColorPriority> facts) {
        var highlight = highlightOf(facts);

        return highlight == null ? ScoreColors.ELEMENT_COLOR : highlight;
    }

    private boolean isSelected(HitTarget target) {
        return selectionProvider.isSelected(target, line);
    }

    /**
     * Returns a new, mutable set.
     */
    private EnumSet<ColorPriority> elementFacts(int elementIndex) {
        var facts = positionFacts(elementIndex);

        if (isElementPlaying(elementIndex)) {
            facts.add(ColorPriority.PLAYING);
        }

        if (isElementSelected(elementIndex)) {
            facts.add(ColorPriority.SELECTED);
        }

        return facts;
    }

    /**
     * Returns a new, mutable set.
     */
    private EnumSet<ColorPriority> positionFacts(int elementIndex) {
        var facts = EnumSet.noneOf(ColorPriority.class);

        if (isElementHovered(elementIndex)) {
            facts.add(ColorPriority.HOVERED);
        }

        if (isElementFlagged(elementIndex)) {
            facts.add(ColorPriority.LINT);
        }

        return facts;
    }

    private static @Nullable Color highlightOf(EnumSet<ColorPriority> facts) {
        var winner = ColorPriority.decide(facts);

        return winner == null ? null : colorOf(winner);
    }

    private static Color colorOf(ColorPriority fact) {
        return switch (fact) {
            case PLAYING -> ScoreColors.getPlayingNoteColor();
            case SELECTED -> ScoreColors.getSelectionColor();
            case HOVERED -> ScoreColors.REPLACED_ELEMENT_COLOR;
            case LINT -> ScoreColors.getLintColor();
            case PENDING_CANCEL -> ScoreColors.PENDING_CANCEL_COLOR;
        };
    }

    private boolean isElementFlagged(int elementIndex) {
        return lintOn(line.getElement(elementIndex)).flagged();
    }

    /**
     * @param elementIndex may be past the end of the line, where nothing is selected
     */
    boolean isElementSelected(int elementIndex) {
        return selectionProvider.isElementSelected(elementIndex, line);
    }

    private boolean isElementHovered(int elementIndex) {
        return pendingReplacement != null
            && new ElementLocation(lineIndex, elementIndex).equals(pendingReplacement.target());
    }

    private boolean isElementPlaying(int elementIndex) {
        if (playing == null || playing.line() != line) {
            return false;
        }

        return elementIndex == playing.noteIndex()
                || (playingGraceNoteIndex != null && elementIndex == playingGraceNoteIndex);
    }

    private boolean isLyricSpanPlaying(int anchorIndex, Script script) {
        if (isElementPlaying(anchorIndex)) {
            return true;
        }

        return isSpanOfOpenerPlaying(LyricPosition.at(line, anchorIndex), script);
    }

    /**
     * @param opener on any line
     */
    private boolean isSpanOfOpenerPlaying(LyricPosition<Line> opener, Script script) {
        if (playingSyllables.isEmpty()) {
            return false;
        }

        if (playingSyllables.contains(opener)) {
            return true;
        }

        var span = opener.run().lyricChain(script).lyricSpan(opener);

        return span != null && span.covers(playingSyllables.getFirst());
    }

    public static final class Builder {

        private final Line line;
        private final int lineIndex;
        private final LintReport lintReport;
        private final SelectionProvider selectionProvider;
        private @Nullable PendingReplacement pendingReplacement;
        private @Nullable Playing playing;
        private @Nullable PendingGrace pendingGrace;

        private Builder(Line line, int lineIndex, LintReport lintReport, SelectionProvider selectionProvider) {
            this.line = line;
            this.lineIndex = lineIndex;
            this.lintReport = lintReport;
            this.selectionProvider = selectionProvider;
        }

        /** @param pendingReplacement {@code null} when a click would replace no element */
        public Builder setPendingReplacement(@Nullable PendingReplacement pendingReplacement) {
            this.pendingReplacement = pendingReplacement;
            return this;
        }

        /** @param playing {@code null} means that nothing plays */
        public Builder setPlaying(@Nullable Playing playing) {
            this.playing = playing;
            return this;
        }

        /**
         * @param pendingGrace {@code null} when a release of the button would neither remove nor connect a
         *                     grace note of the line
         */
        public Builder setPendingGrace(@Nullable PendingGrace pendingGrace) {
            this.pendingGrace = pendingGrace;
            return this;
        }

        public LineHighlights build() {
            return new LineHighlights(this);
        }
    }
}
