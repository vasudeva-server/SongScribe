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
package songscribe.checks;

import java.net.URI;
import java.util.List;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class TestNameProcessorTest extends UnitTest {

    private static final String STUB_PACKAGE = "stub";

    private static final StubSource ROOT =
        new StubSource("Root", "@RequiresTestName public abstract class Root {}");

    @Test
    void testTwoClassesWithTheSameTestNameEachGetAnError() {
        var errors = compile(
            new StubSource("One","@TestName(\"same\") public class One {}"),
            new StubSource("Two", "@TestName(\"same\") public class Two {}"),
            new StubSource("Three", "@TestName(\"other\") public class Three {}")
        );

        assertThat(errors).containsExactlyInAnyOrder("One", "Two");
    }

    @Test
    void testAConcreteSubclassOfAMarkedClassWithoutATestNameGetsAnErrorAndAnAbstractOneDoesNot() {
        var errors = compile(
            ROOT,
            new StubSource("Middle", "public abstract class Middle extends Root {}"),
            new StubSource("Leaf", "public class Leaf extends Middle {}"),
            new StubSource("Outer", "public class Outer { public static class Inner extends Root {} }")
        );

        assertThat(errors).containsExactlyInAnyOrder("Leaf", "Outer");
    }

    @Test
    void testDistinctTestNamesOnEveryConcreteSubclassCompileWithoutAnError() {
        var errors = compile(
            ROOT,
            new StubSource("Left", "@TestName(\"left\") public class Left extends Root {}"),
            new StubSource("Right", "@TestName(\"right\") public class Right extends Root {}"),
            new StubSource("Unrelated", "public class Unrelated {}")
        );

        assertThat(errors).isEmpty();
    }

    /**
     * @return the simple name of the stub that holds each error, one entry per error
     */
    private static List<String> compile(StubSource... sources) {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var task = compiler.getTask(null, null, diagnostics, List.of("-proc:only"), null, List.of(sources));
        task.setProcessors(List.of(new TestNameProcessor()));
        task.call();

        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .map(diagnostic -> ((StubSource) diagnostic.getSource()).simpleName)
            .toList();
    }

    private static final class StubSource extends SimpleJavaFileObject {

        private final String simpleName;
        private final String body;

        StubSource(String simpleName, String body) {
            super(URI.create("string:///" + STUB_PACKAGE + "/" + simpleName + Kind.SOURCE.extension), Kind.SOURCE);
            this.simpleName = simpleName;
            this.body = body;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return "package " + STUB_PACKAGE + "; import songscribe.checks.*; " + body;
        }
    }
}
