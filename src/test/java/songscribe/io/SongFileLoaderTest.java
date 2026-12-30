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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.semver4j.Semver;
import org.xml.sax.SAXException;

import songscribe.Fixtures;
import songscribe.UnitTest;
import songscribe.Version;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.ConflictingHostSyllableException;
import songscribe.dom.Key;
import songscribe.dom.SamePitchGracePairException;
import songscribe.dom.SongFactory;
import songscribe.dom.SpeedOutOfRangeException;
import songscribe.dom.TempoSongs;
import songscribe.io.musicxml.SongScribeDocument;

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
import static songscribe.io.XmlFixtures.replacingPresent;

/**
 * {@link SongFileLoader#load}: a document of either format that holds a key change restating the
 * key already in effect is refused as a stranded key change on its line, whichever reader read it;
 * a MusicXML document refused for its content is an invalid MusicXML document, whatever the category of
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

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.StrandedKeyChange.class, refused ->
                assertThat(refused.cause().lineNumber()).isEqualTo(STRANDED_LINE_NUMBER));
    }

    /**
     * A MusicXML document that SongScribe refuses for its content.
     *
     * @param description the category of refusal, as the test's display name
     * @param document    the document's text
     * @param cause       the type of the refusal that the result carries as its cause, which shows
     *                    that the row reached its case; {@link Throwable} for a row that names none
     */
    private record RefusedMusicXmlCase(String description, String document, Class<? extends Throwable> cause) {

        RefusedMusicXmlCase(String description, String document) {
            this(description, document, Throwable.class);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedMusicXmlCases")
    void testEachMusicXmlDocumentRefusedForItsContentIsAnInvalidMusicXmlDocument(
        RefusedMusicXmlCase testCase, @TempDir Path directory) throws IOException {
        var file = directory.resolve("refused.musicxml");
        Files.writeString(file, testCase.document());

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.InvalidMusicXmlDocument.class, invalid ->
                assertThat(invalid.cause()).isInstanceOf(testCase.cause()));
    }

    static Stream<RefusedMusicXmlCase> refusedMusicXmlCases() {
        var document = openableMusicXmlDocument();

        return Stream.of(
            new RefusedMusicXmlCase("a document that is not well formed", document.substring(0, document.length() / 2)),
            new RefusedMusicXmlCase("a document with the wrong root element", "<?xml version=\"1.0\"?><other/>"),
            new RefusedMusicXmlCase("a value damaged beyond reading", inserted(document, MUSIC_SOURCE_FIELD, DAMAGED_UNOFFICIAL_FLAG)),
            new RefusedMusicXmlCase("a value that SongScribe never writes", replacingPresent(document, CROTCHET_TYPE, UNKNOWN_NOTE_TYPE)),
            new RefusedMusicXmlCase("a speed out of range", slowestMusicXmlSongWithBeatChangeThatSlowsIt(), SpeedOutOfRangeException.class),
            new RefusedMusicXmlCase("a MusicXML version SongScribe does not read", replacingPresent(document, WRITTEN_VERSION, UNREAD_VERSION)));
    }

    /**
     * A beat change from a semibreve to a quaver: the speed becomes an eighth of itself, so on a
     * song that starts at {@link BeatsPerMinute#MIN} the speed after it is below the range.
     */
    private static final BeatChangeAttachment EIGHTH_SPEED_BEAT_CHANGE =
        new BeatChangeAttachment(new BeatChange(BeatUnit.SEMI_BREVE, BeatUnit.QUAVER));

    private static String slowestMusicXmlSongWithBeatChangeThatSlowsIt() {
        return XmlFixtures.musicXmlDocument(TempoSongs.songOfElements(
            TempoSongs.tempo(BeatUnit.CROTCHET, BeatsPerMinute.MIN),
            List.of(List.of(crotchet(), TempoSongs.marked(crotchet(), EIGHTH_SPEED_BEAT_CHANGE)))));
    }

    private static final String WRITTEN_VERSION = "<score-partwise version=\"4.0\"";

    /** A MusicXML version older than the one the reader accepts. */
    private static final String UNREAD_VERSION = "<score-partwise version=\"3.1\"";

    /** The document's unofficial-translation flag, stated with a value that is no flag. */
    private static final String DAMAGED_UNOFFICIAL_FLAG =
        "<miscellaneous-field name=\"unofficial-translation\">tru</miscellaneous-field>";

    /** A field that every written document holds, before which the damaged flag goes. */
    private static final String MUSIC_SOURCE_FIELD = "<miscellaneous-field name=\"music-source\">";

    private static final String CROTCHET_TYPE = "<type>quarter</type>";

    private static final String UNKNOWN_NOTE_TYPE = "<type>crotchet</type>";

    private static String inserted(String document, String before, String insertion) {
        return replacingPresent(document, before, insertion + before);
    }

    /** A document that is refused for its content, unless it is refused first for who wrote it. */
    private static SongScribeDocument garbledDocument() {
        return new SongScribeDocument(
            replacingPresent(openableMusicXmlDocument(), CROTCHET_TYPE, UNKNOWN_NOTE_TYPE));
    }

    @Test
    void testAMusicXmlFileOfANewerSongScribeMajorVersionIsANewerVersionWhateverItHolds(@TempDir Path directory)
        throws IOException {
        var nextMajor = new Semver(Version.PUBLIC_VERSION).nextMajor().getVersion();
        var file = directory.resolve("newer.musicxml");
        Files.writeString(file, garbledDocument().writtenBySongScribe(nextMajor));

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOf(SongLoadResult.NewerVersion.class);
    }

    private static final String FOREIGN_SOFTWARE = "OtherProgram 3.1";

    /**
     * A {@code <software>} line another program could write.
     *
     * @param description the case, as the test's display name
     * @param rewrite     sets the line in a document
     * @param software    the program the result names, or null when the line names none
     */
    private record ForeignSoftwareCase(
        String description,
        Function<SongScribeDocument, String> rewrite,
        @Nullable String software
    ) {}

    static Stream<ForeignSoftwareCase> foreignSoftwareCases() {
        return Stream.of(
            new ForeignSoftwareCase(
                "a named program", document -> document.withSoftware(FOREIGN_SOFTWARE), FOREIGN_SOFTWARE),
            new ForeignSoftwareCase("a blank software line", document -> document.withSoftware(""), null),
            new ForeignSoftwareCase("no software line", SongScribeDocument::withoutSoftware, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foreignSoftwareCases")
    void testAMusicXmlFileAnotherProgramWroteIsWrongSoftwareWhateverItHolds(
        ForeignSoftwareCase testCase, @TempDir Path directory) throws IOException {
        var file = directory.resolve("foreign.musicxml");
        Files.writeString(file, testCase.rewrite().apply(garbledDocument()));

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.WrongSoftware.class, wrong ->
                assertThat(wrong.software()).isEqualTo(testCase.software()));
    }

    /** A version that no SongScribe wrote MusicXML under: older than the first, or no version at all. */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"1.0.0", "not-a-version"})
    void testAMusicXmlFileOfAVersionNoSongScribeWroteIsAnUnsupportedVersionWhateverItHolds(
        String version, @TempDir Path directory) throws IOException {
        var file = directory.resolve("unsupported.musicxml");
        Files.writeString(file, garbledDocument().writtenBySongScribe(version));

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOfSatisfying(SongLoadResult.UnsupportedVersion.class, unsupported ->
                assertThat(unsupported.version()).isEqualTo(version));
    }

    static Stream<StrandedFileCase> strandedFileCases() {
        return Stream.of(
            new StrandedFileCase("a legacy document", "stranded.mssw", LEGACY_DOCUMENT),
            new StrandedFileCase("a MusicXML document", "stranded.musicxml", strandedKeyChangeMusicXmlDocument()));
    }

    @Test
    void testTheDocumentThatTheRefusedRowsEditOpens(@TempDir Path directory) throws IOException {
        var file = directory.resolve("openable.musicxml");
        Files.writeString(file, openableMusicXmlDocument());

        assertThat(Fixtures.loadFile(file.toFile()))
            .isInstanceOf(SongLoadResult.Success.class);
    }

    /**
     * A legacy document that cannot be opened.
     *
     * @param description  the case, as the test's display name
     * @param document     the document's text
     * @param expected     the result type that names its fault
     * @param cause        the exact type of the exception that the result carries as its cause
     * @param causeMessage text that the cause's message contains, for a fault that has no
     *     exception type of its own; null when the type alone shows the case
     */
    private record UnopenableLegacyCase(
        String description,
        String document,
        Class<? extends SongLoadResult> expected,
        Class<? extends Throwable> cause,
        @Nullable String causeMessage) {

        UnopenableLegacyCase(String description, String document, Class<? extends SongLoadResult> expected, Class<? extends Throwable> cause) {
            this(description, document, expected, cause, null);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unopenableLegacyCases")
    void testEachLegacyDocumentThatCannotBeOpenedGivesTheResultThatNamesItsFault(
        UnopenableLegacyCase testCase, @TempDir Path directory) throws IOException {
        var file = directory.resolve("unopenable.mssw");
        Files.writeString(file, testCase.document());

        var result = Fixtures.loadFile(file.toFile());

        assertThat(result).isInstanceOf(testCase.expected());

        var cause = causeOf(result);

        assertThat(cause).isExactlyInstanceOf(testCase.cause());

        if (testCase.causeMessage() != null) {
            assertThat(cause).hasMessageContaining(testCase.causeMessage());
        }
    }

    private static Throwable causeOf(SongLoadResult result) {
        return switch (result) {
            case SongLoadResult.DamagedLegacyDocument damaged -> damaged.cause();
            case SongLoadResult.NewerVersion newer -> newer.cause();
            default -> throw new AssertionError("A " + result.getClass().getSimpleName() + " carries no cause.");
        };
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
            legacyNote("GRACE_QUAVER", LEGACY_GLISSANDO, legacySyllable("a")),
            legacyNote("CROTCHET", HOST_STAFF_POSITION, legacySyllable("b"))));
    }

    private static final String LEGACY_GLISSANDO = element("glissando", "CONNECTED");

    /** Not the position of the grace note in front of the host. */
    private static final int HOST_STAFF_POSITION = 2;

    private static String pairedGraceAndHostOfOnePitch() {
        return legacyDocument("", legacyLine(
            "", legacyNote("GRACE_QUAVER", LEGACY_GLISSANDO), legacyNote("CROTCHET")));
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

        assertThat(Fixtures.loadFile(file.toFile())).isInstanceOf(testCase.expected());
    }

    static Stream<MissingFileCase> missingFileCases() {
        return Stream.of(
            new MissingFileCase("a legacy file", "missing.mssw", SongLoadResult.FileNotFound.class),
            new MissingFileCase("a MusicXML file", "missing.musicxml", SongLoadResult.FileNotFound.class),
            new MissingFileCase("a file of no format SongScribe opens", "missing.txt", SongLoadResult.UnsupportedExtension.class));
    }

    @Test
    void testMissingFileCasesCoverEveryFormat() {
        assertThat(missingFileCases().map(testCase -> SongFormat.of(new File(testCase.fileName())))
            .filter(Objects::nonNull))
            .containsExactlyInAnyOrder(SongFormat.values());
    }

    @Test
    void testStrandedFileCasesCoverEveryFormat() {
        assertThat(strandedFileCases().map(testCase -> SongFormat.of(new File(testCase.fileName()))))
            .containsExactlyInAnyOrder(SongFormat.values());
    }

    @Test
    void testUnreadableFileNamesCoverEveryFormat() {
        assertThat(unreadableFileNames().map(fileName -> SongFormat.of(new File(fileName))))
            .containsExactlyInAnyOrder(SongFormat.values());
    }

    static Stream<String> unreadableFileNames() {
        return Stream.of("a.mssw", "a.musicxml");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unreadableFileNames")
    void testAFileThatExistsButCannotBeReadIsAnUnreadableFile(String fileName, @TempDir Path directory) throws IOException {
        var unreadable = Files.createDirectory(directory.resolve(fileName));

        assertThat(Fixtures.loadFile(unreadable.toFile()))
            .isInstanceOf(SongLoadResult.UnreadableFile.class);
    }

    /**
     * Opens every song fixture that the unit and e2e tests open, in {@code src/test/resources/fixtures/}, plus
     * the two refusal fixtures {@code damaged.mssw} and {@code newer-version.mssw}.
     */
    @Test
    void testEveryFixtureOpensExceptTheTwoThatAreRefused() throws URISyntaxException {
        var results = new TreeMap<String, SongLoadResult>();

        for (var file : Fixtures.allFiles()) {
            results.put(file.getName(), Fixtures.loadFile(file));
        }

        assertThat(results).isNotEmpty();
        results.forEach((name, result) -> {
            if (REFUSED_FIXTURES.containsKey(name)) {
                assertThat(result).as(name).isInstanceOf(REFUSED_FIXTURES.get(name));
            } else {
                assertThat(result).as(name).isInstanceOf(SongLoadResult.Success.class);
            }
        });
    }

    private static final Map<String, Class<? extends SongLoadResult>> REFUSED_FIXTURES = Map.of(
        "damaged.mssw", SongLoadResult.DamagedLegacyDocument.class,
        "newer-version.mssw", SongLoadResult.NewerVersion.class);

    /** Any speed that a tempo can have, for a tempo change that is refused for its position. */
    private static final int STATED_SPEED = 120;

    static Stream<UnopenableLegacyCase> unopenableLegacyCases() {
        var damaged = SongLoadResult.DamagedLegacyDocument.class;

        return Stream.of(
            new UnopenableLegacyCase("a document with no song element", "<?xml version=\"1.0\"?><other/>", damaged, SAXException.class, "has no <song> or <composition> element"),
            new UnopenableLegacyCase("a song element with no version attribute", "<?xml version=\"1.0\"?><song/>", damaged, SAXException.class, "has no version attribute"),
            new UnopenableLegacyCase("a version with no period", songWithVersion("2"), damaged, SAXException.class, "is not two whole numbers"),
            new UnopenableLegacyCase("a version that is not numbers", songWithVersion("a.b"), damaged, SAXException.class, "is not two whole numbers"),
            new UnopenableLegacyCase("a version older than the first", songWithVersion("0.9"), damaged, SAXException.class, "is older than the first version"),
            new UnopenableLegacyCase("a damaged unofficial-translation flag", legacyDocument("<unofficialTranslation>tru</unofficialTranslation>"), damaged, DamagedDocumentException.class),
            new UnopenableLegacyCase("a lyric number that is no number", legacyDocument("", legacyLine("", legacyNote("NOTE", openTag("lyric", "number", "x") + closeTag("lyric")))), damaged, DamagedDocumentException.class),
            new UnopenableLegacyCase("a note with no type in a later version", legacyDocument("", legacyLine("", openTag("note") + closeTag("note"))), damaged, DamagedDocumentException.class),
            new UnopenableLegacyCase("a note with no type in version 1.0", originalDocument("", openTag("note") + closeTag("note")), damaged, DamagedDocumentException.class),
            new UnopenableLegacyCase("a version 1.0 tempo change with no position", originalDocument("", originalNote(0), originalTempoChangeWithPositionElement("")), damaged, DamagedDocumentException.class, "has no position"),
            new UnopenableLegacyCase("a version 1.0 tempo change with no position after one that has a position", originalDocument("", originalNote(0) + originalNote(0), originalTempoChange(1, STATED_SPEED), originalTempoChangeWithPositionElement("")), damaged, DamagedDocumentException.class, "has no position"),
            new UnopenableLegacyCase("a version 1.0 tempo change whose position is no number", originalDocument("", originalNote(0), originalTempoChangeWithPositionElement(element(TempoIO.XML_POS, "abc"))), damaged, DamagedDocumentException.class, "malformed position value"),
            new UnopenableLegacyCase("a speed out of range", slowestSongWithBeatChangeThatSlowsIt(), damaged, SpeedOutOfRangeException.class),
            new UnopenableLegacyCase("a glissando from a grace note to a note of the same pitch", pairedGraceAndHostOfOnePitch(), damaged, SamePitchGracePairException.class),
            new UnopenableLegacyCase("a host syllable that its paired grace note conflicts with", pairedGraceAndHostBothSung(), damaged, ConflictingHostSyllableException.class),
            new UnopenableLegacyCase("a version newer than the program reads", songWithVersion("99.0"), SongLoadResult.NewerVersion.class, SongIO.NewerVersionException.class));
    }

    /** @param positionElement stands in place of the position element; empty to state no position */
    private static String originalTempoChangeWithPositionElement(String positionElement) {
        return replacingPresent(originalTempoChange(0, STATED_SPEED), element(TempoIO.XML_POS, "0"), positionElement);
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

    /** A song of two crotchets that opens, with nothing a load refuses. */
    private static String openableMusicXmlDocument() {
        return XmlFixtures.musicXmlDocument(SongFactory.songOfLines(List.of(crotchet(), crotchet())));
    }

    private static String strandedKeyChangeMusicXmlDocument() {
        return XmlFixtures.musicXmlDocument(buildSongHoldingStrandedKeyChange(line -> {
            line.line().setKey(DOCUMENT_KEY);
            notesAroundKeyChange(line, DOCUMENT_KEY);
            line.append(crotchet());
        }));
    }
}
