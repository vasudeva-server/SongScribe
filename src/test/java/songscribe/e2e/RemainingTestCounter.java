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

package songscribe.e2e;

import java.util.HashSet;
import java.util.Set;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

/**
 * Tells {@link ResultTracker} how many test methods of the run have no result yet. A method that runs
 * more than once counts as one, because JUnit learns the number of its invocations only when it
 * starts it.
 *
 * <p>JUnit builds it from {@code META-INF/services}, in the JVM of the unit tests also.
 */
public final class RemainingTestCounter implements TestExecutionListener {

    private final Set<UniqueId> remainingMethods = new HashSet<>();

    @Override
    public void testPlanExecutionStarted(TestPlan testPlan) {
        remainingMethods.clear();

        for (var root : testPlan.getRoots()) {
            for (var identifier : testPlan.getDescendants(root)) {
                if (identifier.getSource().filter(MethodSource.class::isInstance).isPresent()) {
                    remainingMethods.add(identifier.getUniqueIdObject());
                }
            }
        }

        ResultTracker.showRemaining(remainingMethods.size());
    }

    @Override
    public void executionSkipped(TestIdentifier testIdentifier, String reason) {
        remove(testIdentifier);
    }

    @Override
    public void executionFinished(TestIdentifier testIdentifier, TestExecutionResult testExecutionResult) {
        remove(testIdentifier);
    }

    // JUnit reports nothing for the methods of a class that it skips, or whose setup fails, so the
    // end of a container removes every method in it.
    private void remove(TestIdentifier testIdentifier) {
        var endedId = testIdentifier.getUniqueIdObject();

        if (remainingMethods.removeIf(methodId -> methodId.hasPrefix(endedId))) {
            ResultTracker.showRemaining(remainingMethods.size());
        }
    }
}
