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

package songscribe.e2e;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.Beam;
import songscribe.dom.ElementLocation;
import songscribe.dom.Hairpin;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Span;
import songscribe.dom.StaffElement;
import songscribe.dom.Trill;
import songscribe.hit.HitTarget;
import songscribe.layout.HitRegionBuilder;
import songscribe.layout.SlideLayout;
import songscribe.ui.component.score.LineComponent;

import static songscribe.NullGuards.assertNonNull;

/**
 * Selects the marks of a line through their hit regions. A song mark, such as the song's tempo, has
 * its region on {@link ScoreDriver#FIRST_LINE}.
 */
final class HitRegionDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    HitRegionDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    HitTarget.Attachment attachmentTarget(ElementLocation location, AttachmentKind<?> kind) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Attachment(score.song().elementAt(location), kind));
    }

    HitTarget.Articulation articulationTarget(ElementLocation noteLocation, ArticulationType type) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Articulation((NoteElement) score.song().elementAt(noteLocation), type));
    }

    HitTarget.Slide slideTarget(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() ->
            (HitTarget.Slide) HitTarget.ofSlide((NoteElement) score.song().elementAt(noteLocation)));
    }

    /**
     * The box in which the layout draws the beam of a note, without its stems, in the layout's
     * line-local, midline-relative staff spaces.
     */
    Rectangle2D beamBoundsSs(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() -> score.lineComponentOf(noteLocation.lineIndex())
            .requireLayoutResult()
            .requireBeamLayout(beamOnEventThread(noteLocation))
            .boundsSs());
    }

    /** It reads the live song, so call it on the event thread. */
    private Beam beamOnEventThread(ElementLocation noteLocation) {
        var line = score.song().getLine(noteLocation.lineIndex());

        return assertNonNull(
            line.spanRegistry().findBeamJoining(noteLocation.elementIndex()), "the note is in no beam");
    }

    /**
     * How far inside an end of the box of {@link #beamBoundsInLine} a measurement of the beam stops, so that
     * it holds no stem.
     */
    static final double STEM_CLEARANCE_SS = 0.5;

    /** The box of {@link #beamBoundsSs}, in the pixels of the note's line component. */
    Rectangle beamBoundsInLine(ElementLocation noteLocation) {
        var boundsSs = beamBoundsSs(noteLocation);

        return AppDriver.readOnEventThread(
            () -> score.layoutRectInLine(score.lineComponentOf(noteLocation.lineIndex()), boundsSs));
    }

    /** The box in which the layout draws the fall of a note, in the pixels of its line component. */
    Rectangle fallBoundsInLine(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(noteLocation.lineIndex());
            var note = (NoteElement) score.song().elementAt(noteLocation);
            var fall = (SlideLayout.Fall) assertNonNull(
                lineComponent.requireLayoutResult().getSlideLayout(note), "the note owns no drawn slide");

            return score.layoutRectInLine(lineComponent, fall.inkRectSs());
        });
    }

    HitTarget.Lyric lyricTarget(ElementLocation noteLocation, Script script) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Lyric(score.song().elementAt(noteLocation), script));
    }

    /** @param anchorLocation a tied note */
    HitTarget.Tie tieTarget(ElementLocation anchorLocation) {
        return AppDriver.readOnEventThread(() -> {
            var anchor = (NoteElement) score.song().elementAt(anchorLocation);

            return new HitTarget.Tie(assertNonNull(anchor.tie(), "the note is not tied"));
        });
    }

    /** @param noteLocation a beamed note */
    HitTarget.Beam beamTarget(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Beam(beamOnEventThread(noteLocation)));
    }

    /** @param noteLocation a note of a tuplet */
    HitTarget.Tuplet tupletTarget(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() -> {
            var line = score.song().getLine(noteLocation.lineIndex());
            var tuplet = line.spanRegistry().findTupletAt(noteLocation.elementIndex());

            return new HitTarget.Tuplet(assertNonNull(tuplet, "the note is in no tuplet"));
        });
    }

    /** @param anchorLocation the first note of a trill */
    HitTarget.Trill trillTarget(ElementLocation anchorLocation) {
        return AppDriver.readOnEventThread(() -> {
            var song = score.song();
            var trills = song.getLine(anchorLocation.lineIndex()).spanRegistry().findSpans(Trill.class);

            return new HitTarget.Trill(
                spanStartingOn(trills, song.elementAt(anchorLocation), "no trill starts on the note"));
        });
    }

    private static <T extends Span<?>> T spanStartingOn(List<T> spans, StaffElement anchor, String messageWhenNone) {
        return spans.stream()
            .filter(candidate -> candidate.getAnchorElement() == anchor)
            .findFirst()
            .orElseThrow(() -> new AssertionError(messageWhenNone));
    }

    /** @param anchorLocation the element that an ending opens on */
    HitTarget.Ending endingTarget(ElementLocation anchorLocation) {
        return AppDriver.readOnEventThread(() -> {
            var song = score.song();
            var endings = song.getLine(anchorLocation.lineIndex()).spanRegistry().findEndings();

            return new HitTarget.Ending(
                spanStartingOn(endings, song.elementAt(anchorLocation), "no ending opens on the element"));
        });
    }

    /** @param anchorLocation the element that a hairpin starts on */
    HitTarget.Hairpin hairpinTarget(ElementLocation anchorLocation) {
        return AppDriver.readOnEventThread(() -> {
            var song = score.song();
            var hairpins = song.getLine(anchorLocation.lineIndex()).spanRegistry().findSpans(Hairpin.class);

            return new HitTarget.Hairpin(
                spanStartingOn(hairpins, song.elementAt(anchorLocation), "no hairpin starts on the element"));
        });
    }

    <T extends HitTarget.Selectable> T selectDecoration(int lineIndex, T target) {
        score.enterSelectMode();
        app.clickAt(screenPointOf(lineIndex, target));

        return target;
    }

    /** A point on the screen at which a click reaches the target. */
    Point screenPointOf(int lineIndex, HitTarget target) {
        return AppDriver.readOnEventThread(() -> {
            var lineComponent = score.lineComponentOf(lineIndex);
            var hits = hitPixelsOnEventThread(lineComponent, target);
            var centerX = hits.stream().mapToDouble(hit -> hit.x).average().orElseThrow();
            var centerY = hits.stream().mapToDouble(hit -> hit.y).average().orElseThrow();
            var clickPixel = hits.stream()
                .min(Comparator.comparingDouble(hit -> hit.distanceSq(centerX, centerY)))
                .orElseThrow();
            var locationOnScreen = lineComponent.getLocationOnScreen();

            return new Point(locationOnScreen.x + clickPixel.x, locationOnScreen.y + clickPixel.y);
        });
    }

    /** The box around the hit region of the target, in the pixels of its line component. */
    Rectangle boundsInLine(int lineIndex, HitTarget target) {
        return AppDriver.readOnEventThread(() -> {
            var hits = hitPixelsOnEventThread(score.lineComponentOf(lineIndex), target);
            var bounds = new Rectangle(hits.getFirst());
            hits.forEach(bounds::add);

            return bounds;
        });
    }

    /** The selected target, or {@code null} when nothing is selected or the selection is a run of notes. */
    HitTarget.@Nullable Selectable selectedTarget() {
        return GuiActionRunner.execute(() -> ScoreDriver.scoreView().getSelectionCoordinator().getSelectedTarget());
    }

    /**
     * The pixels of the line component at which the registry answers {@code target}. A part of the target's
     * region that a region of higher priority covers is not a hit, which is also true of a click.
     *
     * <p>It reads a live line component, so call it on the event thread.
     */
    private List<Point> hitPixelsOnEventThread(LineComponent lineComponent, HitTarget target) {
        var registry = HitRegionBuilder.build(lineComponent.requireLayoutResult());
        var pixelsPerSs = ScoreDriver.scoreView().getViewScale().viewPxPerSs();
        var hits = new ArrayList<Point>();

        for (var y = 0; y < lineComponent.getHeight(); y++) {
            // The Y is converted to the layout space as LineComponent converts that of a mouse event.
            var ySs = lineComponent.getMiddleLine().toLayoutYSs(y / pixelsPerSs);

            for (var x = 0; x < lineComponent.getWidth(); x++) {
                var xSs = lineComponent.layoutXSs(x);

                if (target.equals(registry.hitTest(new Point2D.Double(xSs, ySs)))) {
                    hits.add(new Point(x, y));
                }
            }
        }

        if (hits.isEmpty()) {
            throw new AssertionError("a click on the line reaches no region for " + target);
        }

        return hits;
    }
}
