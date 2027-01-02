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

package songscribe.undo;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.Beam;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementType;
import songscribe.dom.Ending;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricWrite;
import songscribe.dom.OpName;
import songscribe.dom.Slide;
import songscribe.dom.Span;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.FootnotesChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.MutationBatch;
import songscribe.message.mutation.PageSetupChange;
import songscribe.message.mutation.RowHeightAdjustmentChange;
import songscribe.message.mutation.SongMetadataChange;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TempoChange;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;

/**
 * Names an edit for the Edit menu, in the words the user would use for what they just
 * did.
 *
 * <p>Every method is a pure function of its arguments, so a name may be computed before the
 * edit, after it, or not used.
 *
 * <p>A step that takes something out of the song is named {@code Remove …}, whatever it takes,
 * unless a toggle that keeps one name both ways made it.
 */
public final class OpNames {

    private OpNames() {
    }

    /**
     * One element is named by its kind ({@code Remove Rest}), several of one kind in the plural
     * ({@code Remove Rests}), a mix {@code Remove Elements}. A note and a grace note count as one
     * kind.
     *
     * @param types the types of the elements the user selected, not of what the deletion takes: a
     *              key change drags the barline it sits behind out with it, and naming the step
     *              from that widened range would report {@code Remove Elements} for a gesture on
     *              one key change. Must not be empty
     */
    public static OpName removeName(List<ElementType> types) {
        var common = removeKey(types.getFirst().kind());

        for (var type : types) {
            if (!common.equals(removeKey(type.kind()))) {
                return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_ELEMENTS);
            }
        }

        return OpName.of(common, types.size());
    }

    private static Strings.UnaryKey<Number> removeKey(ElementType.Kind kind) {
        return switch (kind) {
            case NOTE, GRACE_NOTE -> Strings.ACTION_EDIT_OP_REMOVE_NOTE;
            case REST -> Strings.ACTION_EDIT_OP_REMOVE_REST;
            case BARLINE -> Strings.ACTION_EDIT_OP_REMOVE_BARLINE;
            case REPEAT -> Strings.ACTION_EDIT_OP_REMOVE_REPEAT;
            case BREATH_MARK -> Strings.ACTION_EDIT_OP_REMOVE_BREATH_MARK;
            case KEY_CHANGE -> Strings.ACTION_EDIT_OP_REMOVE_KEY_CHANGE;
        };
    }

    /**
     * @param replaced the type of the bar that the step replaces
     */
    public static OpName changeBarName(ElementType replaced) {
        return OpName.of(replaced.isRepeat()
            ? Strings.ACTION_EDIT_OP_CHANGE_REPEAT
            : Strings.ACTION_EDIT_OP_CHANGE_BARLINE);
    }

    /** A grace note is {@code Add Grace Note}, not {@code Add Note}. */
    public static OpName addName(ElementType type) {
        return OpName.of(
            switch (type.kind()) {
                case NOTE -> Strings.ACTION_EDIT_OP_ADD_NOTE;
                case GRACE_NOTE -> Strings.ACTION_EDIT_OP_ADD_GRACE_NOTE;
                case REST -> Strings.ACTION_EDIT_OP_ADD_REST;
                case BARLINE -> Strings.ACTION_EDIT_OP_ADD_BARLINE;
                case REPEAT -> Strings.ACTION_EDIT_OP_ADD_REPEAT;
                case BREATH_MARK -> Strings.ACTION_EDIT_OP_ADD_BREATH_MARK;
                case KEY_CHANGE -> Strings.ACTION_EDIT_OP_ADD_KEY;
            });
    }

    public static OpName addSlideName(Slide slide) {
        return OpName.of(switch (slide) {
            case GLISSANDO -> Strings.ACTION_EDIT_OP_ADD_GLISSANDO;
            case FALL -> Strings.ACTION_EDIT_OP_ADD_FALL;
        });
    }

    public static OpName removeSlideName(Slide slide) {
        return OpName.of(switch (slide) {
            case GLISSANDO -> Strings.ACTION_EDIT_OP_REMOVE_GLISSANDO;
            case FALL -> Strings.ACTION_EDIT_OP_REMOVE_FALL;
        });
    }

    public static OpName removeHairpinName(Hairpin hairpin) {
        return OpName.of(switch (hairpin.getKind()) {
            case CRESCENDO -> Strings.ACTION_EDIT_OP_REMOVE_CRESCENDO;
            case DIMINUENDO -> Strings.ACTION_EDIT_OP_REMOVE_DIMINUENDO;
        });
    }

    public static OpName removeEndingName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_ENDING);
    }

    public static OpName removeLineName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_LINE);
    }

    public static OpName removeTieName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TIE);
    }

    public static OpName removeBeamName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_BEAM);
    }

    public static OpName removeTupletName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TUPLET);
    }

    public static OpName addTupletName(TupletGrade grade) {
        return OpName.of(switch (grade) {
            case DUPLET -> Strings.ACTION_EDIT_OP_ADD_DUPLET;
            case TRIPLET -> Strings.ACTION_EDIT_OP_ADD_TRIPLET;
            case QUADRUPLET -> Strings.ACTION_EDIT_OP_ADD_QUADRUPLET;
            case QUINTUPLET -> Strings.ACTION_EDIT_OP_ADD_QUINTUPLET;
            case SEXTUPLET -> Strings.ACTION_EDIT_OP_ADD_SEXTUPLET;
            case SEPTUPLET -> Strings.ACTION_EDIT_OP_ADD_SEPTUPLET;
        });
    }

    public static OpName changeTupletGradeName() {
        return OpName.of(Strings.ACTION_EDIT_OP_CHANGE_TUPLET_GRADE);
    }

    public static OpName toggleBeamName() {
        return OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_BEAM);
    }

    public static OpName toggleTieName() {
        return OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_TIE);
    }

    public static OpName toggleTrillName() {
        return OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_TRILL);
    }

    public static OpName flipStemName() {
        return OpName.of(Strings.ACTION_EDIT_OP_FLIP_STEM);
    }

    public static OpName autoStemName() {
        return OpName.of(Strings.ACTION_EDIT_OP_AUTO_STEM);
    }

    public static OpName makeEndingName() {
        return OpName.of(Strings.ACTION_EDIT_OP_MAKE_ENDING);
    }

    public static OpName removeTrillName() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TRILL);
    }

    public static OpName removeArticulationName(ArticulationType type) {
        return OpName.of(switch (type) {
            case STACCATO -> Strings.ACTION_EDIT_OP_REMOVE_STACCATO;
            case ACCENT -> Strings.ACTION_EDIT_OP_REMOVE_ACCENT;
        });
    }

    /** The kinds that also have a dialog share its Remove-button's key: both reach the same edit. */
    public static OpName removeAttachmentName(Attachment attachment) {
        return OpName.of(switch (attachment) {
            case FermataAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_FERMATA;
            case DynamicAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_DYNAMIC;
            case AnnotationAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_ANNOTATION;
            case TempoChangeAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_TEMPO_CHANGE;
            case BeatChangeAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_BEAT_CHANGE;
        });
    }

    /**
     * Names an edit by what the note holds before and after it. When a syllable or a carrier gives
     * way to nothing, the edit is {@link Strings#ACTION_EDIT_OP_REMOVE_LYRIC}; when a syllable takes
     * the place of nothing or of a carrier, it is {@link Strings#ACTION_EDIT_OP_ADD_LYRIC}; every
     * other edit, nothing to nothing included, is {@link Strings#ACTION_EDIT_OP_EDIT_LYRIC}.
     *
     * @param existing the lyric before the edit, or {@code null} when there was none
     * @param edit     the edit of that lyric's note, as {@link songscribe.dom.LyricChain#commit} makes it
     */
    public static OpName lyricName(@Nullable Lyric existing, LyricEdit edit) {
        var before = LyricHolding.of(existing);
        var after = LyricHolding.leftBy(edit);

        if (before != LyricHolding.NOTHING && after == LyricHolding.NOTHING) {
            return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_LYRIC);
        }

        if (before != LyricHolding.SYLLABLE && after == LyricHolding.SYLLABLE) {
            return OpName.of(Strings.ACTION_EDIT_OP_ADD_LYRIC);
        }

        return OpName.of(Strings.ACTION_EDIT_OP_EDIT_LYRIC);
    }

    /**
     * What one script's lyric on a note is, as far as the name of an edit to it depends.
     */
    private enum LyricHolding {
        NOTHING,
        CARRIER,
        SYLLABLE;

        static LyricHolding of(@Nullable Lyric lyric) {
            return switch (lyric) {
                case null -> NOTHING;
                case Lyric.Carrier _ -> CARRIER;
                case Lyric.Syllable _ -> SYLLABLE;
            };
        }

        /**
         * Follows the effects that {@link songscribe.dom.LyricChain#commit} promises for each edit
         * on the edited note: a melisma run on starts with a syllable there, and a melisma extended
         * back or a word continued leaves a carrier there.
         */
        static LyricHolding leftBy(LyricEdit edit) {
            return switch (edit) {
                case LyricEdit.Write(LyricWrite.Erase _) -> NOTHING;
                case LyricEdit.Write(LyricWrite.Store(var lyric)) -> of(lyric);
                case LyricEdit.RunMelismaOn _ -> SYLLABLE;
                case LyricEdit.ExtendMelismaBack _, LyricEdit.ContinueWord _ -> CARRIER;
            };
        }
    }

    /**
     * Names an edit that has no name of its own by the change in it that outranks the others: a
     * line change outranks an element change, which outranks a property change, which outranks a
     * span or tie change. An accidental restamp and a change of where a line of the lyrics begins never
     * name the edit that holds a change of another kind, because each follows the change that caused
     * it.
     *
     * <p>Of the changes of the highest rank, changes of one kind name the edit together: several
     * notes taken out are {@code Remove Notes}, and several notes modified are {@code Edit Notes},
     * but several changes to one note are {@code Edit Note}. Element changes of mixed kinds are
     * {@code Edit Notes}, and line changes of mixed kinds {@code Edit Lines}. Of any other mix, the
     * earlier change names the edit, because those changes are to different things.
     */
    public static OpName changesName(MutationBatch batch) {
        var mutations = batch.mutations();
        var rank = mutations.stream().map(OpNames::precedenceOf).max(Comparator.naturalOrder()).orElseThrow();
        var leaders = mutations.stream().filter(mutation -> precedenceOf(mutation) == rank).toList();
        var first = leaders.getFirst();

        if (leaders.stream().allMatch(mutation -> mutation.getClass() == first.getClass())) {
            return changeName(leaders);
        }

        return switch (rank) {
            case ELEMENT -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE, leaders.size());
            case LINE -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_LINES);
            case LINE_PLACE, ACCIDENTAL_RESTAMP, SPAN_OR_TIE, PROPERTY -> changeName(List.of(first));
        };
    }

    /** Declared weakest first: a later constant outranks an earlier one. */
    private enum LabelPrecedence {
        LINE_PLACE,
        ACCIDENTAL_RESTAMP,
        SPAN_OR_TIE,
        PROPERTY,
        ELEMENT,
        LINE
    }

    private static LabelPrecedence precedenceOf(Mutation mutation) {
        return switch (mutation) {
            case LineInsertion _, LineDeletion _ -> LabelPrecedence.LINE;

            case ElementModification modification when modification.fields().equals(Set.of(ElementField.LINE_PLACE)) ->
                LabelPrecedence.LINE_PLACE;

            case ElementInsertion _, ElementDeletion _, ElementReplacement _, ElementModification _ ->
                LabelPrecedence.ELEMENT;

            case LineKeyChange _, DocumentMutation _ -> LabelPrecedence.PROPERTY;
            case AccidentalRestamp _ -> LabelPrecedence.ACCIDENTAL_RESTAMP;

            case SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _ -> LabelPrecedence.SPAN_OR_TIE;
        };
    }

    /** @param sameKind changes of one record type, first the one that names them */
    private static OpName changeName(List<Mutation> sameKind) {
        return switch (sameKind.getFirst()) {
            case ElementInsertion _ -> OpName.of(Strings.ACTION_EDIT_OP_ADD_NOTE);
            case ElementDeletion _ -> OpName.of(Strings.ACTION_EDIT_OP_REMOVE_NOTE, removedCount(sameKind));
            case ElementReplacement _ -> OpName.of(Strings.ACTION_EDIT_OP_REPLACE_NOTE);
            case ElementModification _ -> editName(sameKind, ElementModification.class,
                modification -> new ElementPlace(modification.line(), modification.index()));
            case AccidentalRestamp _ -> editName(sameKind, AccidentalRestamp.class, AccidentalRestamp::note);
            case LineInsertion _ -> OpName.of(Strings.ACTION_EDIT_OP_ADD_LINE);
            case LineDeletion _ -> OpName.of(Strings.ACTION_EDIT_OP_REMOVE_LINE);
            case LineKeyChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_KEY);
            case RowHeightAdjustmentChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_LAYOUT);
            case TieAddition _, TieRemoval _ -> OpName.of(Strings.ACTION_EDIT_OP_TIE);
            case SpanAddition addition -> spanName(addition.span());
            case SpanRemoval removal -> spanName(removal.span());
            case SongMetadataChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_ATTRIBUTION);
            case TempoChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_TEMPO);
            case FootnotesChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_FOOTNOTES);
            case FontChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_FONTS);
            case PageSetupChange _ -> OpName.of(Strings.ACTION_EDIT_OP_PAGE_SETUP);
            case LyricsChange _ -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_LYRICS);
        };
    }

    private record ElementPlace(Line line, int index) {
    }

    /** @param changedElement gives equal results for two changes to one element */
    private static <M extends Mutation> OpName editName(
        List<Mutation> changes, Class<M> kind, Function<M, Object> changedElement) {

        var count = changes.stream().map(kind::cast).map(changedElement).distinct().count();
        return OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE, count);
    }

    private static int removedCount(List<Mutation> deletions) {
        return deletions.stream()
            .map(ElementDeletion.class::cast)
            .mapToInt(deletion -> deletion.range().size())
            .sum();
    }

    private static OpName spanName(Span<?> span) {
        return OpName.of(switch (span) {
            case Beam _ -> Strings.ACTION_EDIT_OP_BEAMING;
            case Tuplet _ -> Strings.ACTION_EDIT_OP_TUPLET;
            case Hairpin hairpin -> switch (hairpin.getKind()) {
                case CRESCENDO -> Strings.ACTION_EDIT_OP_CRESCENDO;
                case DIMINUENDO -> Strings.ACTION_EDIT_OP_DIMINUENDO;
            };
            case Trill _ -> Strings.ACTION_EDIT_OP_TRILL;
            case Ending _ -> Strings.ACTION_EDIT_OP_ENDING;
        });
    }
}
