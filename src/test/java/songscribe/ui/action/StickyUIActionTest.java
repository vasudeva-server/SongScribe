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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import javax.swing.JCheckBoxMenuItem;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a click on a menu item does to an action that the user can check but not uncheck.
 */
class StickyUIActionTest extends UnitTest {

    private static final class CountingAction extends StickyUIAction {

        private int applyCount = 0;

        private CountingAction(MainFrame mainFrame) {
            super(mainFrame, ActionPresentation.named("counting"), AvailabilityRules.DEFAULT);
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
            applyCount++;
        }
    }

    private CountingAction action;
    private JCheckBoxMenuItem menuItem;

    @BeforeEach
    void setUp() {
        action = new CountingAction(MockEnvHelper.setupMockEnv().frame());
        menuItem = new JCheckBoxMenuItem(action);
    }

    private void clickMenuItem() {
        menuItem.doClick(0);
    }

    @Test
    void testAClickOnACheckedActionLeavesItCheckedAndAppliesNothing() {
        action.setSelected(true);

        clickMenuItem();

        assertThat(action.isSelected()).as("the action is checked").isTrue();
        assertThat(menuItem.isSelected()).as("the menu item is checked").isTrue();
        assertThat(action.applyCount).isZero();
    }

    @Test
    void testAClickOnAnUncheckedActionChecksItAndAppliesItOnce() {
        clickMenuItem();

        assertThat(action.isSelected()).isTrue();
        assertThat(action.applyCount).isEqualTo(1);
    }
}
