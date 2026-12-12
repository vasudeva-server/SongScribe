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

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;

/**
 * A speed, stated in quarter notes per minute whatever the beat is.
 *
 * <p>The speed is the exact fraction {@code numerator / denominator} in lowest terms, so two
 * speeds are {@link #equals equal} exactly when they are the same speed, whatever chain of beat
 * changes led to each.
 *
 * <p>A song holds no speed outside {@link #MIN} to {@link #MAX}. A speed outside that range exists
 * only until the edit or the load that made it is judged, which is why the constructor accepts one.
 *
 * @param numerator   positive
 * @param denominator positive
 */
public record QuarterNotesPerMinute(BigInteger numerator, BigInteger denominator)
    implements Comparable<QuarterNotesPerMinute> {

    private static final Comparator<BeatUnit> BY_LENGTH = Comparator.comparingInt(BeatUnit::ticks);

    /**
     * The slowest speed that a {@link Tempo} can state.
     */
    public static final QuarterNotesPerMinute MIN = of(
        new BeatsPerMinute(BeatsPerMinute.MIN), Collections.min(Arrays.asList(BeatUnit.values()), BY_LENGTH));

    /**
     * The fastest speed that a {@link Tempo} can state.
     */
    public static final QuarterNotesPerMinute MAX = of(
        new BeatsPerMinute(BeatsPerMinute.MAX), Collections.max(Arrays.asList(BeatUnit.values()), BY_LENGTH));

    // BigInteger, because a chain of beat changes has no limit on its length, and each change can
    // lengthen both terms.
    public QuarterNotesPerMinute {
        if (numerator.signum() <= 0 || denominator.signum() <= 0) {
            throw new IllegalArgumentException(
                "Speed " + numerator + '/' + denominator + " does not have two positive terms");
        }

        var commonDivisor = numerator.gcd(denominator);
        numerator = numerator.divide(commonDivisor);
        denominator = denominator.divide(commonDivisor);
    }

    public static QuarterNotesPerMinute of(BeatsPerMinute beatsPerMinute, BeatUnit beat) {
        return new QuarterNotesPerMinute(
            BigInteger.valueOf((long) beatsPerMinute.value() * beat.ticks()),
            BigInteger.valueOf(BeatUnit.CROTCHET.ticks()));
    }

    /**
     * This speed multiplied by {@code multiplier / divisor}. The result can be out of range.
     *
     * @param multiplier positive
     * @param divisor    positive
     */
    public QuarterNotesPerMinute scaledBy(int multiplier, int divisor) {
        return new QuarterNotesPerMinute(
            numerator.multiply(BigInteger.valueOf(multiplier)),
            denominator.multiply(BigInteger.valueOf(divisor)));
    }

    /**
     * This speed in beats of {@code beat} per minute, as the whole number that a {@link Tempo} can
     * state: the nearest whole number, with a half rounded up. A result below
     * {@link BeatsPerMinute#MIN} gives {@link BeatsPerMinute#MIN}, and a result above
     * {@link BeatsPerMinute#MAX} gives {@link BeatsPerMinute#MAX}, so for such a speed the answer
     * states a different speed.
     *
     * @param beat it need not be the beat that this speed was first stated in
     * @return the limited whole number of beats; at 200/3 quarter notes per minute, 67 for a
     *     crotchet
     * @invariant {@code of(beatsPerMinute, beat).wholeBeatsPerMinute(beat)} equals
     *     {@code beatsPerMinute}
     */
    public BeatsPerMinute wholeBeatsPerMinute(BeatUnit beat) {
        var beats = scaledBy(BeatUnit.CROTCHET.ticks(), beat.ticks());
        var wholeBeats = new BigDecimal(beats.numerator)
            .divide(new BigDecimal(beats.denominator), 0, RoundingMode.HALF_UP)
            .toBigInteger();

        return new BeatsPerMinute(
            wholeBeats
                .max(BigInteger.valueOf(BeatsPerMinute.MIN))
                .min(BigInteger.valueOf(BeatsPerMinute.MAX))
                .intValueExact());
    }

    /**
     * Both {@link #MIN} and {@link #MAX} are in range.
     */
    public boolean isInRange() {
        return compareTo(MIN) >= 0 && compareTo(MAX) <= 0;
    }

    /**
     * A slower speed comes before a faster one.
     */
    @Override
    public int compareTo(QuarterNotesPerMinute other) {
        return numerator.multiply(other.denominator).compareTo(other.numerator.multiply(denominator));
    }
}
