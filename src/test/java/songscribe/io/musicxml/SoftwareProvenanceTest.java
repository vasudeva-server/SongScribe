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
package songscribe.io.musicxml;

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.semver4j.Semver;

import songscribe.UnitTest;
import songscribe.Version;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Covers {@link SoftwareProvenance#check}: which {@code <software>} values pass, which are
 * refused as written by another program, which as a SongScribe version this program does
 * not read, and which as a SongScribe of a newer major version.
 */
class SoftwareProvenanceTest extends UnitTest {

    private static final Semver CURRENT_VERSION = new Semver(Version.PUBLIC_VERSION);

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedSoftwareValues")
    void testCheckAcceptsSongScribeFromTheMinimumVersionThroughThisMajorVersion(String software) {
        assertThatCode(() -> SoftwareProvenance.check(software)).doesNotThrowAnyException();
    }

    static Stream<String> acceptedSoftwareValues() {
        return Stream.of(
            SoftwareProvenance.SOFTWARE,
            SoftwareProvenance.software(SoftwareProvenance.MIN_VERSION),
            SoftwareProvenance.software(CURRENT_VERSION.nextMinor().getVersion()),
            SoftwareProvenance.software(CURRENT_VERSION.nextPatch().getVersion())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("newerMajorVersionValues")
    void testCheckRefusesSongScribeOfANewerMajorVersion(String software) {
        assertThatExceptionOfType(NewerMajorVersionException.class)
            .isThrownBy(() -> SoftwareProvenance.check(software));
    }

    static Stream<String> newerMajorVersionValues() {
        return Stream.of(SoftwareProvenance.software(CURRENT_VERSION.nextMajor().getVersion()));
    }

    @ParameterizedTest(name = "\"{0}\"")
    @MethodSource("foreignSoftwareValues")
    void testCheckRefusesSoftwareWrittenByAnotherProgram(@Nullable String software) {
        assertThatExceptionOfType(ForeignSoftwareException.class)
            .isThrownBy(() -> SoftwareProvenance.check(software));
    }

    static Stream<@Nullable String> foreignSoftwareValues() {
        return Stream.of(null, "", "MuseScore 4.0", "SongScribeMax 1.0");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unsupportedVersionValues")
    void testCheckRefusesSongScribeVersionThisProgramDoesNotRead(String software) {
        assertThatExceptionOfType(UnsupportedVersionException.class)
            .isThrownBy(() -> SoftwareProvenance.check(software));
    }

    static Stream<String> unsupportedVersionValues() {
        var minimum = Semver.parse(SoftwareProvenance.MIN_VERSION);
        assertThat(minimum).isNotNull();
        var belowMinimum = (minimum.getMajor() - 1) + ".9.9";

        return Stream.of(SoftwareProvenance.software("2.x"), SoftwareProvenance.software(belowMinimum));
    }
}
