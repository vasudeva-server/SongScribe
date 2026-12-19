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

import java.time.Clock;
import java.util.ArrayList;
import java.util.IdentityHashMap;

import org.audiveris.proxymusic.ObjectFactory;
import org.audiveris.proxymusic.ScorePartwise;

import songscribe.dom.Song;
import songscribe.dom.TempoMap;
import songscribe.dom.UserOffset;

/**
 * Builds the whole {@link ScorePartwise} graph for a {@link Song}: the header, the single
 * part, its measures, and then the spans that attach to more than one node.
 */
final class ScorePartwiseBuilder {

    private static final String EMPTY_PART_NAME = "";

    private static final String PART_ID = "P1";

    private ScorePartwiseBuilder() {}

    /**
     * The copyright year and the encoding date of the document come from {@code clock}.
     */
    static ScorePartwise build(Song song, Clock clock) {
        var factory = new ObjectFactory();

        // Must be an IdentityHashMap; see BuildIndex.
        var index = new BuildIndex(new IdentityHashMap<>());
        var context = new BuildContext(song, factory, index, TempoMap.from(song));

        var scorePartwise = factory.createScorePartwise();
        scorePartwise.setVersion(MusicXmlTags.VERSION_VALUE);

        var headerText = HeaderBuilder.HeaderText.from(clock);

        HeaderBuilder.buildMovementInfo(context, scorePartwise);
        HeaderBuilder.buildIdentification(context, scorePartwise, headerText);
        HeaderBuilder.buildDefaults(context, scorePartwise);
        HeaderBuilder.buildCredits(context, scorePartwise, headerText);

        buildLines(context, buildPart(context, scorePartwise));

        return scorePartwise;
    }

    /**
     * The {@code ScorePart} instance itself is passed to {@code Part.setId} (an {@code IDREF});
     * the string {@code "P1"} marshals as a reference to nothing.
     */
    private static ScorePartwise.Part buildPart(BuildContext context, ScorePartwise scorePartwise) {
        var factory = context.factory();

        var scorePart = factory.createScorePart();
        scorePart.setId(PART_ID);

        var partName = factory.createPartName();
        partName.setValue(EMPTY_PART_NAME);
        scorePart.setPartName(partName);

        var partList = factory.createPartList();
        partList.getPartGroupOrScorePart().add(scorePart);
        scorePartwise.setPartList(partList);

        var part = factory.createScorePartwisePart();
        part.setId(scorePart);
        scorePartwise.getPart().add(part);

        return part;
    }

    private static void buildLines(BuildContext context, ScorePartwise.Part part) {
        var state = MeasureBuilder.newScoreState(context.song());
        var lines = context.song().getLines();
        var lineOutputs = new ArrayList<MeasureBuilder.LineOutput>(lines.size());

        for (var line : lines) {
            var lineOutput = MeasureBuilder.buildLine(context, state, line);
            lineOutputs.add(lineOutput);
            part.getMeasure().addAll(lineOutput.measures());
        }

        addSongTempoDirection(context, part);
        NoteSpanBuilder.attach(context, lineOutputs);
    }

    /**
     * The song tempo is not bound to a note; the reader recovers it as the first tempo
     * {@code <direction>} in the first {@code <measure>}.
     */
    private static void addSongTempoDirection(BuildContext context, ScorePartwise.Part part) {
        var tempo = DirectionBuilder.buildTempoDirection(context, context.song().getTempo(), UserOffset.NONE);

        part.getMeasure().getFirst().getNoteOrBackupOrForward().add(0, tempo);
    }
}
