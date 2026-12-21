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

package songscribe.io;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.semver4j.Semver;

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.Version;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ConflictingHostSyllableException;
import songscribe.dom.Key;
import songscribe.dom.SongFactory;
import songscribe.dom.SpeedOutOfRangeException;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSongHoldingStrandedKeyChange;
import static songscribe.dom.SongFactory.notesAroundKeyChange;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.XmlFixtures.legacyDocument;
import static songscribe.io.XmlFixtures.legacyLine;
import static songscribe.io.XmlFixtures.legacyNote;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.XmlFixtures.originalDocument;
import static songscribe.io.XmlFixtures.originalNote;
import static songscribe.io.XmlFixtures.originalTempoChange;
import static songscribe.io.musicxml.SoftwareLines.withSoftware;
import static songscribe.io.musicxml.SoftwareLines.writtenBySongScribe;

/**
 * {@link SongFileLoader#load}: a document of either format that holds a key change restating the
 * key already in effect is refused as a stranded key change on its line, whichever reader read it;
 * a MusicXML document refused for its content is an invalid file format, whatever the category of
 * the refusal, unless a SongScribe of a newer major version wrote it, which makes it a newer version
 * whatever it holds; a {@code .mssw} file that cannot be read gives the result that names its
 * fault; a file that is missing, unreadable or of no known format gives the result that says so;
 * and every song fixture gives the result its file is known to give.
 */
class SongFileLoaderTest extends UnitTest {

    private static final Key DOCUMENT_KEY = Key.NO_ACCIDENTALS;

    /** Each document's one line holds the stranded key change. */
    private static final int STRANDED_LINE_NUMBER = 1;

    /**
     * A file that holds a stranded key change.
     *
     * @param description the format, as the test's display name
     * @param fileName    the file's name, whose extension picks the reader
     * @param content     the file's text
     */
    private record StrandedFileCase(String description, String fileName, String content) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("strandedFileCases")
    void testAFileHoldingAStrandedKeyChangeIsRefusedNamingItsLine(StrandedFileCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve(testCase.fileName());
        Files.writeString(file, testCase.content());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.StrandedKeyChange.class, refused ->
                assertThat(refused.cause().lineNumber()).isEqualTo(STRANDED_LINE_NUMBER));
    }

    /**
     * A MusicXML document that SongScribe refuses for its content.
     *
     * @param description the category of refusal, as the test's display name
     * @param document    the document's text
     */
    private record RefusedMusicXmlCase(String description, String document) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedMusicXmlCases")
    void testEachMusicXmlDocumentRefusedForItsContentIsAnInvalidFileFormat(
        RefusedMusicXmlCase testCase, @TempDir Path directory) throws IOException {
        var file = directory.resolve("refused.musicxml");
        Files.writeString(file, testCase.document());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOf(SongLoadResult.InvalidMusicXmlDocument.class);
    }

    static Stream<RefusedMusicXmlCase> refusedMusicXmlCases() {
        var document = musicXmlDocument();

        return Stream.of(
            new RefusedMusicXmlCase("a document that is not well formed", document.substring(0, document.length() / 2)),
            new RefusedMusicXmlCase("a document with the wrong root element", "<?xml version=\"1.0\"?><other/>"),
            new RefusedMusicXmlCase("a value damaged beyond reading", inserted(document, MUSIC_SOURCE_FIELD, DAMAGED_UNOFFICIAL_FLAG)),
            new RefusedMusicXmlCase("a value that SongScribe never writes", replaced(document, CROTCHET_TYPE, UNKNOWN_NOTE_TYPE)));
    }

    /** The document's unofficial-translation flag, stated with a value that is no flag. */
    private static final String DAMAGED_UNOFFICIAL_FLAG =
        "<miscellaneous-field name=\"unofficial-translation\">tru</miscellaneous-field>";

    /** A field that every written document holds, before which the damaged flag goes. */
    private static final String MUSIC_SOURCE_FIELD = "<miscellaneous-field name=\"music-source\">";

    private static final String CROTCHET_TYPE = "<type>quarter</type>";

    private static final String UNKNOWN_NOTE_TYPE = "<type>crotchet</type>";

    private static String inserted(String document, String before, String insertion) {
        return replaced(document, before, insertion + before);
    }

    /** Fails the case's arrangement, rather than leave the document whole, when it lacks {@code target}. */
    private static String replaced(String document, String target, String replacement) {
        assertThat(document).contains(target);
        return document.replace(target, replacement);
    }

    @Test
    void testAMusicXmlFileOfANewerSongScribeMajorVersionIsANewerVersionWhateverItHolds(@TempDir Path directory)
        throws IOException {
        var nextMajor = new Semver(Version.PUBLIC_VERSION).nextMajor().getVersion();
        var garbled = replaced(musicXmlDocument(), CROTCHET_TYPE, UNKNOWN_NOTE_TYPE);
        var file = directory.resolve("newer.musicxml");
        Files.writeString(file, writtenBySongScribe(garbled, nextMajor));

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOf(SongLoadResult.NewerVersion.class);
    }

    private static final String FOREIGN_SOFTWARE = "OtherProgram 3.1";

    @Test
    void testAMusicXmlFileAnotherProgramWroteIsWrongSoftwareWhateverItHolds(@TempDir Path directory)
        throws IOException {
        var garbled = replaced(musicXmlDocument(), CROTCHET_TYPE, UNKNOWN_NOTE_TYPE);
        var file = directory.resolve("foreign.musicxml");
        Files.writeString(file, withSoftware(garbled, FOREIGN_SOFTWARE));

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.WrongSoftware.class, wrong ->
                assertThat(wrong.software()).isEqualTo(FOREIGN_SOFTWARE));
    }

    /** A version that no SongScribe wrote MusicXML under: older than the first, or no version at all. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"1.0.0", "not-a-version"})
    void testAMusicXmlFileOfAVersionNoSongScribeWroteIsAnUnsupportedVersionWhateverItHolds(
        String version, @TempDir Path directory) throws IOException {
        var garbled = replaced(musicXmlDocument(), CROTCHET_TYPE, UNKNOWN_NOTE_TYPE);
        var file = directory.resolve("unsupported.musicxml");
        Files.writeString(file, writtenBySongScribe(garbled, version));

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.UnsupportedVersion.class, unsupported ->
                assertThat(unsupported.version()).isEqualTo(version));
    }

    static Stream<StrandedFileCase> strandedFileCases() {
        return Stream.of(
            new StrandedFileCase("a legacy document", "stranded.mssw", LEGACY_DOCUMENT),
            new StrandedFileCase("a MusicXML document", "stranded.musicxml", musicXmlDocument()));
    }

    /**
     * A legacy document that cannot be read.
     *
     * @param description the case, as the test's display name
     * @param document    the document's text
     * @param expected    the result type that names its fault
     */
    private record UnreadableCase(String description, String document, Class<? extends SongLoadResult> expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableCases")
    void testEachLegacyDocumentThatCannotBeReadGivesTheResultThatNamesItsFault(
        UnreadableCase testCase, @TempDir Path directory) throws IOException {
        var file = directory.resolve("unreadable.mssw");
        Files.writeString(file, testCase.document());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH)).isInstanceOf(testCase.expected());
    }

    /**
     * A legacy document that the load refuses after reading it whole.
     *
     * @param description the refusal, as the test's display name
     * @param document    the document's text
     * @param refusal     the refusal that the result carries as its cause
     */
    private record RefusedLegacyCase(String description, String document, Class<? extends Throwable> refusal) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedLegacyCases")
    void testALegacyDocumentTheLoadRefusesAfterReadingItIsDamaged(RefusedLegacyCase testCase, @TempDir Path directory)
        throws IOException {
        var file = directory.resolve("refused.mssw");
        Files.writeString(file, testCase.document());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOfSatisfying(SongLoadResult.DamagedLegacyDocument.class, damaged ->
                assertThat(damaged.cause()).isInstanceOf(testCase.refusal()));
    }

    static Stream<RefusedLegacyCase> refusedLegacyCases() {
        return Stream.of(
            new RefusedLegacyCase("a speed out of range", slowestSongWithBeatChangeThatSlowsIt(), SpeedOutOfRangeException.class),
            new RefusedLegacyCase("a host syllable that its paired grace note conflicts with", pairedGraceAndHostBothSung(), ConflictingHostSyllableException.class));
    }

    /** Each beat change scales the speed by two thirds, so this many of them in a row take the slowest song out of range. */
    private static final int SLOWING_BEAT_CHANGES = 12;

    private static String slowestSongWithBeatChangeThatSlowsIt() {
        return originalDocument(
            "",
            originalNote(0) + originalBeatChangeNote("DOTTED_CROCHET_EQUALS_CROCHET").repeat(SLOWING_BEAT_CHANGES),
            originalTempoChange(0, BeatsPerMinute.MIN));
    }

    private static String originalBeatChangeNote(String beatChange) {
        return openTag("note", "type", "CROTCHET")
            + element("staffposition", "0")
            + element("beatchange", beatChange)
            + closeTag("note");
    }

    private static String pairedGraceAndHostBothSung() {
        return legacyDocument("", legacyLine(
            "",
            legacyNote("GRACE_QUAVER", element("glissando", "CONNECTED"), legacySyllable("a")),
            legacyNote("CROTCHET", legacySyllable("b"))));
    }

    private static String legacySyllable(String text) {
        return openTag("lyric", "number", "1") + element("text", text) + closeTag("lyric");
    }

    /**
     * A file name that gives a result whatever the file holds.
     *
     * @param description the case, as the test's display name
     * @param fileName    the name of a file that does not exist
     * @param expected    the result type the name gives
     */
    private record MissingFileCase(String description, String fileName, Class<? extends SongLoadResult> expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("missingFileCases")
    void testAFileThatDoesNotExistGivesTheResultThatNamesWhyItIsNotOpened(
        MissingFileCase testCase, @TempDir Path directory) {
        var file = directory.resolve(testCase.fileName());

        assertThat(SongFileLoader.load(file.toFile(), SongFactory.TEST_LINE_WIDTH)).isInstanceOf(testCase.expected());
    }

    static Stream<MissingFileCase> missingFileCases() {
        return Stream.of(
            new MissingFileCase("a legacy file", "missing.mssw", SongLoadResult.FileNotFound.class),
            new MissingFileCase("a MusicXML file", "missing.musicxml", SongLoadResult.FileNotFound.class),
            new MissingFileCase("a file of no format SongScribe opens", "missing.txt", SongLoadResult.UnsupportedExtension.class));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"a.mssw", "a.musicxml"})
    void testAFileThatExistsButCannotBeReadIsAnIoError(String fileName, @TempDir Path directory) throws IOException {
        var unreadable = Files.createDirectory(directory.resolve(fileName));

        assertThat(SongFileLoader.load(unreadable.toFile(), SongFactory.TEST_LINE_WIDTH))
            .isInstanceOf(SongLoadResult.IoError.class);
    }

    @Test
    void testEveryFixtureOpensAsItsFormatExceptTheTwoThatAreRefused() throws URISyntaxException {
        var results = new TreeMap<String, SongLoadResult>();

        for (var file : Fixtures.allFiles()) {
            results.put(file.getName(), SongFileLoader.load(file, SongFactory.TEST_LINE_WIDTH));
        }

        assertThat(results).isNotEmpty();
        results.forEach((name, result) -> {
            if (REFUSED_FIXTURES.containsKey(name)) {
                assertThat(result).as(name).isInstanceOf(REFUSED_FIXTURES.get(name));
            } else {
                assertThat(result).as(name).isInstanceOfSatisfying(SongLoadResult.Success.class, success ->
                    assertThat(success.format()).isEqualTo(SongFormat.of(new File(name))));
            }
        });
    }

    private static final Map<String, Class<? extends SongLoadResult>> REFUSED_FIXTURES = Map.of(
        "damaged.mssw", SongLoadResult.DamagedLegacyDocument.class,
        "newer-version.mssw", SongLoadResult.NewerVersion.class);

    static Stream<UnreadableCase> unreadableCases() {
        return Stream.of(
            new UnreadableCase("a document with no song element", "<?xml version=\"1.0\"?><other/>", SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a song element with no version attribute", "<?xml version=\"1.0\"?><song/>", SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a version with no period", songWithVersion("2"), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a version that is not numbers", songWithVersion("a.b"), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a version older than the first", songWithVersion("0.9"), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a damaged unofficial-translation flag", legacyDocument("<unofficialTranslation>tru</unofficialTranslation>"), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a lyric number that is no number", legacyDocument("", legacyLine("", legacyNote("NOTE", openTag("lyric", "number", "x") + closeTag("lyric")))), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a note with no type in a later version", legacyDocument("", legacyLine("", openTag("note") + closeTag("note"))), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a note with no type in version 1.0", originalDocument("", openTag("note") + closeTag("note")), SongLoadResult.DamagedLegacyDocument.class),
            new UnreadableCase("a version newer than the program reads", songWithVersion("99.0"), SongLoadResult.NewerVersion.class));
    }

    private static String songWithVersion(String version) {
        return "<?xml version=\"1.0\"?><song version=\"" + version + "\"/>";
    }

    /** One line in the document key holding a key change that restates it. */
    private static final String LEGACY_DOCUMENT = legacyDocument("", legacyLine(
        "",
        legacyNote("CROTCHET"),
        legacyNote("SINGLE_BARLINE"),
        legacyNote("KEY_CHANGE"),
        legacyNote("CROTCHET"),
        legacyNote("FINAL_DOUBLE_BARLINE")));

    private static String musicXmlDocument() {
        return XmlFixtures.musicXmlDocument(buildSongHoldingStrandedKeyChange(line -> {
            line.line().setKey(DOCUMENT_KEY);
            notesAroundKeyChange(line, DOCUMENT_KEY);
            line.append(crotchet());
        }));
    }
}
