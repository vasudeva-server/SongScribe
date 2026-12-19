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

import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.Supports;
import org.audiveris.proxymusic.YesNo;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Which {@code <supports>} entries {@link SupportedFeature#declaredIn} takes as a feature:
 * only an entry naming exactly that feature's element and attribute with {@code type="yes"}.
 */
class SupportedFeatureTest extends UnitTest {

    private static final ObjectFactory FACTORY = new ObjectFactory();

    private static final String STRAY_ATTRIBUTE = MusicXmlRoundTripSupport.ATTR_DEFAULT_X;

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testTheExactEntryWithTypeYesDeclaresOnlyItsFeature(SupportedFeature feature) {
        var declared = SupportedFeature.declaredIn(List.of(entry(feature.element, feature.attribute, YesNo.YES)));

        assertThat(declared).containsExactly(feature);
    }

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testTheExactEntryWithTypeNoDeclaresNothing(SupportedFeature feature) {
        var declared = SupportedFeature.declaredIn(List.of(entry(feature.element, feature.attribute, YesNo.NO)));

        assertThat(declared).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testAnEntryWithAStrayAttributeDeclaresNothing(SupportedFeature feature) {
        var declared = SupportedFeature.declaredIn(List.of(entry(feature.element, STRAY_ATTRIBUTE, YesNo.YES)));

        assertThat(declared).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testAnEntryNamingAnotherElementDeclaresNothing(SupportedFeature feature) {
        var otherElement = feature.element.equals(MusicXmlTags.NOTE) ? MusicXmlTags.BEAM : MusicXmlTags.NOTE;
        var declared = SupportedFeature.declaredIn(List.of(entry(otherElement, feature.attribute, YesNo.YES)));

        assertThat(declared).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testAnEntryNamingTheElementButNoAttributeDeclaresOnlyAWholeElementFeature(SupportedFeature feature) {
        var declared = SupportedFeature.declaredIn(List.of(entry(feature.element, null, YesNo.YES)));

        if (feature.attribute == null) {
            assertThat(declared).containsExactly(feature);
        } else {
            assertThat(declared).isEmpty();
        }
    }

    @ParameterizedTest
    @EnumSource(SupportedFeature.class)
    void testOnlyTheFeatureWhoseEntryIsYesIsDeclaredAmongSeveralEntries(SupportedFeature declaredFeature) {
        var entries = Stream.of(SupportedFeature.values())
            .map(feature -> entry(feature.element, feature.attribute, feature == declaredFeature ? YesNo.YES : YesNo.NO))
            .toList();

        assertThat(SupportedFeature.declaredIn(entries)).containsExactly(declaredFeature);
    }

    @Test
    void testEveryFeatureIsDeclaredWhenEveryEntryIsYes() {
        var entries = Stream.of(SupportedFeature.values())
            .map(feature -> entry(feature.element, feature.attribute, YesNo.YES))
            .toList();

        assertThat(SupportedFeature.declaredIn(entries)).isEqualTo(EnumSet.allOf(SupportedFeature.class));
    }

    private static Supports entry(String element, @Nullable String attribute, YesNo type) {
        var supports = FACTORY.createSupports();
        supports.setElement(element);
        supports.setAttribute(attribute);
        supports.setType(type);
        return supports;
    }
}
