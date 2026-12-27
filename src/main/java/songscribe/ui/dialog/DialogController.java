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
package songscribe.ui.dialog;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.util.Copyable;

/**
 * The other end of a {@link DialogOps}: everything one dialog's operations need the document for.
 * It can be asked every one of its questions with nothing on screen.
 *
 * <p><strong>The dialog never sees an instance of this</strong>, only the function references
 * {@link #ops()} assembles.
 *
 * <p><strong>Bound to what it edits when it is constructed.</strong> A controller whose answers
 * depend on something the user pointed at is constructed for that gesture and discarded with the
 * dialog. One serving a dialog reached from a cached action holds nothing of the document and
 * resolves it in {@link #read()}.
 *
 * @param <I> what the dialog shows. Its bound permits {@code @Nullable} itself, for a family like
 *            {@code AttachmentDialogController} whose input is absent on Add
 * @param <O> what the dialog's controls say on OK
 */
public abstract class DialogController<I extends @Nullable Copyable<I>, O extends @Nullable Object> {

    /**
     * Must be cheap and change nothing: a {@link #wouldChange} override may call it again on OK.
     *
     * <p>It may return the document's own object. The dialog of {@link #ops()} is shown
     * {@link Copyable#copy()} of it, so editing what the dialog is shown cannot reach the document.
     */
    protected abstract I read();

    /**
     * Must display nothing and change nothing: the dialog presents the failure.
     *
     * @param values values that {@link #wouldChange} accepted
     * @return {@code null} when the values may be committed, otherwise why they may not
     */
    protected @Nullable ValidationFailure validate(O values) {
        return null;
    }

    /**
     * Whether {@code values} say anything that the document does not already hold. When it answers
     * {@code false}, OK closes the dialog with nothing written, no undo step and the document no
     * more modified than before, and {@link #validate} is not asked, so that a rule about a change
     * the user never made cannot keep them in the dialog.
     *
     * <p>Must change nothing.
     *
     * @implSpec Answers {@code true}: every commit is performed. Override where {@code I} and
     *           {@code O} describe the same thing, so that the two can be compared. Where they do
     *           not, a no-op guard belongs in {@link #commit}, per write.
     */
    protected boolean wouldChange(O values) {
        return true;
    }

    /**
     * Called only after {@link #wouldChange} answered that these values change something and
     * {@link #validate} accepted them, so an implementation takes both as preconditions.
     *
     * @return {@link AfterCommit#STAY_OPEN} when the song refused the edit; a commit that edits no
     *     song answers {@link AfterCommit#CLOSE}
     */
    protected abstract AfterCommit commit(O values);

    /**
     * Asked once, when {@link #ops()} assembles the bundle, so the answer decides whether a
     * Remove button is built at all. A controller whose answer depends on the document is
     * therefore constructed for the gesture it serves.
     *
     * @return the removal to run, answering as {@link #commit} does, or {@code null} when this
     *     dialog has no Remove button
     */
    protected @Nullable Supplier<AfterCommit> removal() {
        return null;
    }

    /**
     * Public because openers are not all in this package.
     */
    public final DialogOps<I, O> ops() {
        return new DialogOps<>(this);
    }
}
