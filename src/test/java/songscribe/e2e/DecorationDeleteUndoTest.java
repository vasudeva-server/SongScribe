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

import java.awt.event.KeyEvent;
import java.util.function.Function;
import java.util.stream.Stream;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Slide;
import songscribe.hit.HitTarget;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.DECORATED_NOTES;

/**
 * Delete removes a selected decoration from the element that holds it, and Undo puts back one
 * equal to it. One row is an attachment, one an articulation and one a slide, because the three are
 * selected through different targets; that each kind is removed and restored is unit-tested.
 */
class DecorationDeleteUndoTest extends E2ETest {

    /** The note of {@value AttachmentDialogDriver#DECORATED_NOTES} that holds the fermata. */
    private static final int FERMATA_NOTE = 0;

    /** The note of {@value AttachmentDialogDriver#DECORATED_NOTES} that holds the accent. */
    private static final int ACCENT_NOTE = 1;

    /** The note of {@value AttachmentDialogDriver#DECORATED_NOTES} that holds the fall. */
    private static final int FALL_NOTE = 2;

    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final UndoDriver undo = new UndoDriver(app, score);

    /**
     * One kind of decoration.
     *
     * @param description     names the parameterized case
     * @param decorationClass the class of the decoration that the fixture holds on the target
     * @param target          answers the target of that decoration in the loaded fixture
     */
    private record DeleteCase(
        String description,
        Class<?> decorationClass,
        Function<HitRegionDriver, HitTarget.Selectable> target
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DeleteCase> deleteCases() {
        return Stream.of(
            new DeleteCase(
                "fermata",
                FermataAttachment.class,
                regions -> regions.attachmentTarget(FERMATA_NOTE, AttachmentKind.FERMATA)),
            new DeleteCase(
                "articulation",
                Articulation.class,
                regions -> regions.articulationTarget(ACCENT_NOTE, ArticulationType.ACCENT)),
            new DeleteCase(
                "slide",
                Slide.class,
                regions -> regions.slideTarget(FALL_NOTE))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deleteCases")
    void testDeleteRemovesASelectedDecorationAndUndoPutsBackAnEqualOne(DeleteCase testCase) {
        score.loadFixture(DECORATED_NOTES);
        var target = hitRegions.selectDecoration(testCase.target().apply(hitRegions));
        assertThat(hitRegions.selectedTarget()).as("the click selects the decoration").isEqualTo(target);
        var before = decorationOn(target);
        assertThat(before).as("the element holds the decoration").isInstanceOf(testCase.decorationClass());

        app.pressKey(KeyEvent.VK_DELETE, 0);
        score.performLayout(ScoreDriver.FIRST_LINE);
        assertThat(decorationOn(target)).as("after Delete the element holds none").isNull();

        undo.undo();
        assertThat(decorationOn(target)).as("after Undo the element holds one equal to it")
            .usingRecursiveComparison()
            .withStrictTypeChecking()
            .isEqualTo(before);
    }

    /** The decoration that {@code target} names, or {@code null} when its element holds none. */
    private static @Nullable Object decorationOn(HitTarget.Selectable target) {
        return GuiActionRunner.execute(() -> switch (target) {
            case HitTarget.Attachment(var element, var kind) -> element.findAttachment(kind);
            case HitTarget.Articulation(var note, var type) -> note.findArticulation(type);
            case HitTarget.Slide(var owner) -> owner.getSlide();
            default -> throw new AssertionError("not a decoration: " + target);
        });
    }
}
