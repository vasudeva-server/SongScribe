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

import java.util.Arrays;
import java.util.stream.Stream;

import jakarta.xml.bind.annotation.XmlElementRef;
import jakarta.xml.bind.annotation.XmlElementRefs;
import org.audiveris.proxymusic.Dynamics;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.io.DamagedDocumentException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * {@link DynamicMapping#fromMusicXml} reads the name of every child of {@code <dynamics>} that
 * {@link DynamicMapping#toMusicXml} writes as its dynamic, and refuses every other child that
 * {@code <dynamics>} may hold.
 */
class DynamicMappingTest extends UnitTest {

    /** The field of ProxyMusic's {@link Dynamics} whose annotation lists every child the schema allows. */
    private static final String DYNAMICS_CHILDREN_FIELD = "pOrPpOrPpp";

    static Stream<String> unwrittenNames() throws NoSuchFieldException {
        var written = Arrays.stream(DynamicType.values()).map(DynamicMapping::elementName).toList();
        var children = Dynamics.class.getDeclaredField(DYNAMICS_CHILDREN_FIELD).getAnnotation(XmlElementRefs.class);

        return Arrays.stream(children.value()).map(XmlElementRef::name).filter(name -> !written.contains(name));
    }

    @ParameterizedTest
    @EnumSource(DynamicType.class)
    void testEveryWrittenNameReadsAsItsDynamic(DynamicType type) throws DamagedDocumentException {
        assertThat(DynamicMapping.fromMusicXml(DynamicMapping.elementName(type))).isSameAs(type);
    }

    @ParameterizedTest
    @MethodSource("unwrittenNames")
    void testEveryOtherNameIsRefused(String name) {
        assertThatExceptionOfType(DamagedDocumentException.class)
            .isThrownBy(() -> DynamicMapping.fromMusicXml(name));
    }
}
