/**
 * The undo/redo engine: it stores the edits the model records, replays them in either
 * direction, and names them for the Edit menu. What it guarantees the rest of the
 * application is the round trip, element identity, a live selection and a truthful answer to
 * whether the document is modified.
 *
 * <p>Three package invariants hold across everything here.
 *
 * <p><b>It never decides what a mutation is.</b> Mutations are produced by the model as it
 * changes; this package only stores, orders, replays and names them. A change the model did
 * not record is a change undo cannot restore, and the fix belongs there rather than here.
 *
 * <p><b>It changes the document only through {@link songscribe.dom.DeliveredEdit}</b>, which replays
 * the edit inside a modification bracket and with the song in replay mode. Undo is therefore an
 * edit like any other as far as subscribers are concerned — they repaint from its
 * notification — and the engine gains no privileged write path into the document.
 *
 * <p><b>EDT only</b>, in every class here; no synchronization is performed anywhere in the
 * package.
 */
@NullMarked
package songscribe.undo;

import org.jspecify.annotations.NullMarked;
