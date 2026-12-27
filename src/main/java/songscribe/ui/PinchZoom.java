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

package songscribe.ui;

import songscribe.ui.ViewScale.ZoomPercent;

/**
 * The zoom that a trackpad pinch asks of one view, as a series of steps that can each be worth
 * less than a whole percent.
 */
public final class PinchZoom {

    private double unroundedPercent = ZoomPercent.NATURAL.value();

    /**
     * The zoom after one more step of a pinch.
     *
     * @param present the zoom that the view has now
     * @param magnification the size of this step as a fraction of the present size. A step of
     *     {@code m} multiplies the size by 1 + {@code m}, so a positive step zooms in and a
     *     negative one zooms out.
     * @invariant While {@code present} is the result of the step before it, the result is the whole
     *     percent nearest to the product of all the steps, so the same movement gives the same
     *     zoom in few steps or in many.
     * @invariant When {@code present} is any other percent, the pinch starts again from it.
     * @invariant A step past a limit gives the limit, and the next step starts from the limit.
     */
    public ZoomPercent step(ZoomPercent present, double magnification) {
        if (!ZoomPercent.nearestTo(unroundedPercent).equals(present)) {
            unroundedPercent = present.value();
        }

        unroundedPercent = Math.clamp(
            unroundedPercent * (1 + magnification),
            ZoomPercent.MIN.value(),
            ZoomPercent.MAX.value()
        );

        return ZoomPercent.nearestTo(unroundedPercent);
    }
}
