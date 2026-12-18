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

import java.util.List;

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
import songscribe.dom.Lyric;
import songscribe.dom.OpName;
import songscribe.dom.Slide;
import songscribe.dom.Span;
import songscribe.dom.SyllableText;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.message.mutation.AccidentalRestamp;
import songscribe.message.mutation.DocumentMutation;
import songscribe.message.mutation.ElementDeletion;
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
 * <p>Every method is a pure function of its arguments, so a label may be computed before the
 * edit, after it, or not used.
 *
 * <p>Elements are {@code Delete}d; slides, ties, beams, tuplets, trills, accidentals,
 * articulations and attachments are {@code Remove}d.
 */
public final class OpNames {

    private OpNames() {
    }

    /**
     * Names a deletion by the kinds of the deleted elements: a single element yields the
     * singular {@code Delete <Kind>}; several elements that all share one delete label yield
     * the plural {@code Delete <Kind>s}; a mix yields the generic {@code Delete Elements}.
     * A note and its grace note share the {@code Note} label — {@link #deleteKey} folds the
     * two kinds — so deleting them together is {@code Delete Notes} rather than the generic
     * label.
     *
     * <p>{@code types} is what the user selected, not what the deletion will take: a key
     * change drags the barline it sits behind out with it, and that barline is in a
     * category of its own. Naming the step from the widened range would report
     * {@code Delete Elements} for a gesture the user made on one key change.
     *
     * @param types the types of the elements being deleted, in any order; must not be
     *              empty — a deletion of nothing has no name, and nothing is promised for
     *              an empty list
     * @return the localized name for the deletion
     */
    public static OpName deleteLabel(List<ElementType> types) {
        var common = deleteKey(types.getFirst().kind());

        for (var type : types) {
            if (!common.equals(deleteKey(type.kind()))) {
                return OpName.of(Strings.ACTION_EDIT_OP_DELETE_ELEMENTS);
            }
        }

        return OpName.of(common, types.size());
    }

    /** A grace note deletes as a note. */
    private static String deleteKey(ElementType.Kind kind) {
        return switch (kind) {
            case NOTE, GRACE_NOTE -> Strings.ACTION_EDIT_OP_DELETE_NOTE;
            case REST -> Strings.ACTION_EDIT_OP_DELETE_REST;
            case BARLINE -> Strings.ACTION_EDIT_OP_DELETE_BARLINE;
            case REPEAT -> Strings.ACTION_EDIT_OP_DELETE_REPEAT;
            case BREATH_MARK -> Strings.ACTION_EDIT_OP_DELETE_BREATH_MARK;
            case KEY_CHANGE -> Strings.ACTION_EDIT_OP_DELETE_KEY_CHANGE;
        };
    }

    /**
     * Names an insertion by the type of the element being inserted. Insertion is always of
     * a single element, so the label is always singular. A grace note is named
     * {@code Add Grace Note} rather than folding into {@code Add Note}.
     *
     * @param type the type being inserted; must belong to one of the categories the pen
     *             can insert — a note, a rest, a barline, a repeat, a breath mark or a key
     *             change
     * @return the localized name for the insertion
     */
    public static OpName addLabel(ElementType type) {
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

    public static OpName addSlideLabel(Slide slide) {
        return OpName.of(switch (slide) {
            case GLISSANDO -> Strings.ACTION_EDIT_OP_ADD_GLISSANDO;
            case FALL -> Strings.ACTION_EDIT_OP_ADD_FALL;
        });
    }

    /** Worded as a removal, not a {@code Delete}, because a slide is not an element of its own. */
    public static OpName deleteSlideLabel(Slide slide) {
        return OpName.of(switch (slide) {
            case GLISSANDO -> Strings.ACTION_EDIT_OP_DELETE_GLISSANDO;
            case FALL -> Strings.ACTION_EDIT_OP_DELETE_FALL;
        });
    }

    public static OpName deleteHairpinLabel(Hairpin hairpin) {
        return OpName.of(switch (hairpin.getKind()) {
            case CRESCENDO -> Strings.ACTION_EDIT_OP_DELETE_CRESCENDO;
            case DIMINUENDO -> Strings.ACTION_EDIT_OP_DELETE_DIMINUENDO;
        });
    }

    public static OpName deleteEndingLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_DELETE_ENDING);
    }

    public static OpName deleteLineLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_DELETE_LINE);
    }

    public static OpName removeTieLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TIE);
    }

    public static OpName removeBeamLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_BEAM);
    }

    public static OpName removeTupletLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TUPLET);
    }

    public static OpName removeTrillLabel() {
        return OpName.of(Strings.ACTION_EDIT_OP_REMOVE_TRILL);
    }

    public static OpName removeArticulationLabel(ArticulationType type) {
        return OpName.of(switch (type) {
            case STACCATO -> Strings.ACTION_EDIT_OP_REMOVE_STACCATO;
            case ACCENT -> Strings.ACTION_EDIT_OP_REMOVE_ACCENT;
        });
    }

    /** The kinds that also have a dialog share its Remove-button key: both reach the same edit. */
    public static OpName removeAttachmentLabel(Attachment attachment) {
        return OpName.of(switch (attachment) {
            case FermataAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_FERMATA;
            case DynamicAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_DYNAMIC;
            case AnnotationAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_ANNOTATION;
            case TempoChangeAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_TEMPO_CHANGE;
            case BeatChangeAttachment _ -> Strings.ACTION_EDIT_OP_REMOVE_BEAT_CHANGE;
        });
    }

    /**
     * @param existing the lyric before the edit, or {@code null} when there was none
     * @param after    the syllable the edit leaves, or {@code null} when it leaves none
     */
    public static OpName lyricLabel(@Nullable Lyric existing, @Nullable SyllableText after) {
        var hadSyllable = existing instanceof Lyric.Syllable;

        if (!hadSyllable && after != null) {
            return OpName.of(Strings.ACTION_EDIT_OP_ADD_LYRIC);
        }

        if (hadSyllable && after == null) {
            return OpName.of(Strings.ACTION_EDIT_OP_DELETE_LYRIC);
        }

        return OpName.of(Strings.ACTION_EDIT_OP_EDIT_LYRIC);
    }

    /** Names an edit that has no name of its own by the change in it that outranks the others. */
    public static OpName changesLabel(MutationBatch batch) {
        return changeLabel(dominantMutation(batch));
    }

    /** Declared weakest first: a later constant outranks an earlier one. */
    private enum LabelPrecedence {
        ACCIDENTAL_RESTAMP,
        SPAN_OR_TIE,
        PROPERTY,
        ELEMENT,
        LINE
    }

    private static LabelPrecedence precedenceOf(Mutation mutation) {
        return switch (mutation) {
            case LineInsertion _, LineDeletion _ -> LabelPrecedence.LINE;
            case ElementInsertion _, ElementDeletion _, ElementReplacement _, ElementModification _ ->
                LabelPrecedence.ELEMENT;

            case LineKeyChange _, DocumentMutation _ -> LabelPrecedence.PROPERTY;
            case AccidentalRestamp _ -> LabelPrecedence.ACCIDENTAL_RESTAMP;

            case SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _ -> LabelPrecedence.SPAN_OR_TIE;
        };
    }

    private static Mutation dominantMutation(MutationBatch batch) {
        var dominant = batch.first();

        for (var mutation : batch.mutations()) {
            if (precedenceOf(mutation).compareTo(precedenceOf(dominant)) > 0) {
                dominant = mutation;
            }
        }

        return dominant;
    }

    private static OpName changeLabel(Mutation dominant) {
        return switch (dominant) {
            case ElementInsertion _ -> OpName.of(Strings.ACTION_EDIT_OP_ADD_NOTE);
            case ElementDeletion deletion -> OpName.of(Strings.ACTION_EDIT_OP_DELETE_NOTE, deletion.range().size());
            case ElementReplacement _ -> OpName.of(Strings.ACTION_EDIT_OP_REPLACE_NOTE);
            case ElementModification _, AccidentalRestamp _ -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_NOTE);
            case LineInsertion _ -> OpName.of(Strings.ACTION_EDIT_OP_ADD_LINE);
            case LineDeletion _ -> OpName.of(Strings.ACTION_EDIT_OP_DELETE_LINE);
            case LineKeyChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_KEY);
            case RowHeightAdjustmentChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_LAYOUT);
            case TieAddition _, TieRemoval _ -> OpName.of(Strings.ACTION_EDIT_OP_TIE);
            case SpanAddition addition -> spanLabel(addition.span());
            case SpanRemoval removal -> spanLabel(removal.span());
            case SongMetadataChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_ATTRIBUTION);
            case TempoChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_TEMPO);
            case FootnotesChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_FOOTNOTES);
            case FontChange _ -> OpName.of(Strings.ACTION_EDIT_OP_CHANGE_FONTS);
            case LyricsChange _ -> OpName.of(Strings.ACTION_EDIT_OP_EDIT_LYRICS);
        };
    }

    private static OpName spanLabel(Span<?> span) {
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
