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

package songscribe.ui.component.score;

import java.awt.Point;

import org.jspecify.annotations.Nullable;

import songscribe.dom.AttachmentKind;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.layout.LayoutResult;
import songscribe.lint.LintMark;
import songscribe.lint.LintReport;
import songscribe.message.MessageCenter;
import songscribe.message.notification.LintMarkWasHoveredNotification;
import songscribe.ui.ViewScale;

/** What is under the pointer on one line. */
final class LinePointer {

    /**
     * The stored target and mark answer for a point only while the point equals {@code pointViewPx}
     * and the lint report, line layout and zoom are the very instances stored. Each is replaced, never
     * mutated, so any edit, script change or zoom forces a new lookup.
     *
     * @param pointViewPx a copy, so later changes to the event's point do not reach it
     * @param target    {@code null} when the point is on nothing
     * @param hit       {@code null} when the point is on no mark
     */
    private record PointerMark(
        Point pointViewPx,
        LintReport report,
        LayoutResult layoutResult,
        ViewScale viewScale,
        @Nullable HitTarget target,
        @Nullable LintMarkHit hit
    ) { }

    private final LineComponent lineComponent;

    /**
     * {@code null} before the first lookup and after {@link #forget}.
     */
    private @Nullable PointerMark pointerMark = null;

    private final MessageCenter messageCenter;

    LinePointer(LineComponent lineComponent, MessageCenter messageCenter) {
        this.lineComponent = lineComponent;
        this.messageCenter = messageCenter;
    }

    /**
     * @effects Posts {@link LintMarkWasHoveredNotification} once when the point is on a lint mark and
     *     the last lookup was on no mark or on another one, and posts nothing while lookups stay on one
     *     mark. The first lookup, and the first after {@link #forget}, follow a lookup on no mark.
     */
    PointerMark lookUp(Point pointViewPx) {
        var report = lineComponent.getScoreView().getLintReport();
        var layout = lineComponent.requireLayoutResult();
        var target = lineComponent.hitTest(pointViewPx);
        var mark = target == null ? null : lintMarkOf(target, report);
        var hit = mark == null ? null : LintMarkHit.of(mark, layout);
        var previous = pointerMark;
        var previousHit = previous == null ? null : previous.hit();

        var looked = new PointerMark(
            new Point(pointViewPx), report, layout, lineComponent.getViewScale(), target, hit);
        pointerMark = looked;

        if (hit != null && (previousHit == null || !previousHit.mark().equals(hit.mark()))) {
            messageCenter.post(new LintMarkWasHoveredNotification());
        }

        return looked;
    }

    /**
     * Never posts, unlike {@link #lookUp}: a preview can be placed with no move of the pointer.
     *
     * @return {@code null} when the point is on nothing
     */
    @Nullable HitTarget targetAt(Point pointViewPx) {
        var stored = storedFor(pointViewPx);

        return stored == null ? lineComponent.hitTest(pointViewPx) : stored.target();
    }

    /**
     * Can post {@link LintMarkWasHoveredNotification}, as {@link #lookUp} does.
     *
     * @return {@code null} when the point is on no mark
     */
    @Nullable LintMarkHit lintMarkAt(Point pointViewPx) {
        var stored = storedFor(pointViewPx);

        return stored == null ? lookUp(pointViewPx).hit() : stored.hit();
    }

    void forget() {
        pointerMark = null;
    }

    /**
     * @return {@code null} when the stored lookup does not answer for the point
     */
    private @Nullable PointerMark storedFor(Point pointViewPx) {
        var stored = pointerMark;
        var layout = lineComponent.requireLayoutResult();

        return stored != null
            && stored.pointViewPx().equals(pointViewPx)
            && stored.report() == lineComponent.getScoreView().getLintReport()
            && stored.layoutResult() == layout
            && stored.viewScale() == lineComponent.getViewScale()
            ? stored
            : null;
    }

    /**
     * @return {@code null} when {@code report} puts no mark on the target that the pointer can hover
     */
    private static @Nullable LintMark lintMarkOf(HitTarget target, LintReport report) {
        var element = markableElementOf(target);

        if (element == null) {
            return null;
        }

        for (var mark : report.marksOn(element)) {
            if (isHoveredAt(mark, target)) {
                return mark;
            }
        }

        return null;
    }

    /**
     * @return {@code null} when no lint mark can sit on the target
     */
    private static @Nullable StaffElement markableElementOf(HitTarget target) {
        return switch (target) {
            case HitTarget.Element(var element) -> element;
            case HitTarget.MissingLyric(var element) -> element;
            case HitTarget.Attachment(var element, var kind) when kind == AttachmentKind.ANNOTATION -> element;
            default -> null;
        };
    }

    private static boolean isHoveredAt(LintMark mark, HitTarget target) {
        return switch (mark) {
            case LintMark.Flagged _ -> target instanceof HitTarget.Element;
            case LintMark.FlaggedAnnotation _ -> target instanceof HitTarget.Attachment attachmentTarget
                && attachmentTarget.kind() == AttachmentKind.ANNOTATION;
            case LintMark.MissingLyric _ -> target instanceof HitTarget.MissingLyric;
        };
    }
}
