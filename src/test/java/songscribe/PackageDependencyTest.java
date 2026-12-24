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

package songscribe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.assertj.core.api.Assertions.assertThat;

class PackageDependencyTest extends UnitTest {

    private static final Path SRC_ROOT = Paths.get("src/main/java");

    /**
     * @param description    the rule, as the test's display name and failure message
     * @param scannedDir     the directory under {@link #SRC_ROOT} the rule binds, empty for all of it
     * @param exemptDir      the directory under {@link #SRC_ROOT} the rule does not bind, or null
     * @param forbiddenPrefix what no bound file may import
     */
    private record DependencyRule(
        String description,
        String scannedDir,
        @Nullable String exemptDir,
        String forbiddenPrefix
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static DependencyRule mustNotImport(String scannedPackage, String forbiddenPackage) {
        return new DependencyRule(
            "songscribe." + scannedPackage + " must not import songscribe." + forbiddenPackage,
            "songscribe/" + scannedPackage, null, "songscribe." + forbiddenPackage);
    }

    static Stream<DependencyRule> dependencyRules() {
        return Stream.of(
            mustNotImport("dom", "layout"),
            mustNotImport("dom", "ui"),
            mustNotImport("lint", "ui"),
            mustNotImport("shape", "layout"),
            mustNotImport("layout", "ui"),
            new DependencyRule("no file outside songscribe.io may import songscribe.io.LyricNumbers",
                "", "songscribe/io", "songscribe.io.LyricNumbers")
        );
    }

    // Collect all import lines, plain and static, in .java files under a directory that match
    // the forbidden prefix.
    private List<String> findForbiddenImports(Path dir, @Nullable Path exemptDir, String forbiddenPrefix)
        throws IOException {
        var violations = new ArrayList<String>();

        try (var walk = Files.walk(dir)) {
            walk.filter(p -> p.toString().endsWith(".java"))
                .filter(p -> exemptDir == null || !p.startsWith(exemptDir))
                .forEach(file -> {
                    try (var lines = Files.lines(file)) {
                        lines
                            .filter(line -> line.startsWith("import " + forbiddenPrefix)
                                || line.startsWith("import static " + forbiddenPrefix))
                            .map(line -> file + ": " + line.strip())
                            .forEach(violations::add);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
        }

        return violations;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dependencyRules")
    void testNoBoundFileImportsTheForbiddenPrefix(DependencyRule rule) throws IOException {
        var exemptDir = rule.exemptDir() == null ? null : SRC_ROOT.resolve(rule.exemptDir());
        var violations = findForbiddenImports(
            SRC_ROOT.resolve(rule.scannedDir()), exemptDir, rule.forbiddenPrefix());

        assertThat(violations)
            .as(rule.description())
            .isEmpty();
    }
}
