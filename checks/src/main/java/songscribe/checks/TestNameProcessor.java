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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

/**
 * Fails the compilation when a {@link TestName} rule is broken.
 *
 * <p>The rules:
 * <ul>
 *   <li>No two classes carry the same {@link TestName} value. Each class with the value gets an
 *       error.</li>
 *   <li>A concrete class that inherits {@link RequiresTestName} carries a {@link TestName}. A class
 *       that does not gets an error.</li>
 * </ul>
 */
@SupportedAnnotationTypes({"songscribe.checks.TestName", "songscribe.checks.RequiresTestName"})
public final class TestNameProcessor extends AbstractProcessor {

    private final Map<String, TypeElement> classByTestName = new HashMap<>();

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (var element : round.getElementsAnnotatedWith(TestName.class)) {
            recordTestName((TypeElement) element);
        }

        for (var element : round.getElementsAnnotatedWith(RequiresTestName.class)) {
            requireTestName((TypeElement) element);
        }

        return false;
    }

    private void recordTestName(TypeElement type) {
        var testName = type.getAnnotation(TestName.class).value();
        var other = classByTestName.putIfAbsent(testName, type);

        if (other != null) {
            error(type, "@TestName(\"%s\") is also on %s", testName, other.getQualifiedName());
            error(other, "@TestName(\"%s\") is also on %s", testName, type.getQualifiedName());
        }
    }

    private void requireTestName(TypeElement type) {
        var concrete = type.getKind() == ElementKind.CLASS && !type.getModifiers().contains(Modifier.ABSTRACT);

        if (concrete && type.getAnnotation(TestName.class) == null) {
            error(type, "%s needs a @TestName", type.getQualifiedName());
        }
    }

    private void error(Element element, String format, Object... args) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, format.formatted(args), element);
    }
}
