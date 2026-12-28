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

package songscribe.ui;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.StringJoiner;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.ToolTipManager;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.util.Utils;

/** A tooltip of the app: sections, each shown below the one before it. */
public record ToolTip(List<Section> sections) {

    private static final String SECTION_SEPARATOR = "<br><br>";

    public ToolTip {
        sections = List.copyOf(sections);
    }

    public static ToolTip of(Section section) {
        return new ToolTip(List.of(section));
    }

    /**
     * An action with no {@link Action#SHORT_DESCRIPTION} leaves {@code component} with no
     * tooltip, whatever it had before. Otherwise the tooltip is headed by the action's name, and
     * shows its accelerator when it has one.
     *
     * @param action has a name when it has a description
     */
    public static void describe(JComponent component, Action action) {
        var tip = (String) action.getValue(Action.SHORT_DESCRIPTION);

        if (tip != null) {
            if (!(action.getValue(Action.NAME) instanceof String name)) {
                throw RuntimeError.exit("an action with a description has no name: " + tip);
            }

            var accelerator = (KeyStroke) action.getValue(Action.ACCELERATOR_KEY);
            tip = of(new Section(name, accelerator, tip)).html();
        }

        component.setToolTipText(tip);
    }

    /**
     * While the pointer is over {@code component}, no tooltip of the app closes on its own.
     *
     * @effects when the pointer enters, the dismiss delay of the shared {@link ToolTipManager}
     *     becomes {@link Integer#MAX_VALUE}
     * @effects when the pointer exits, that delay is again the one in force before the pointer
     *     entered the first such component that it has not exited. A component removed from under
     *     the pointer gets no exit, so the delay stays held until the pointer exits one of these
     *     components
     */
    public static void keepOpenWhileHovered(JComponent component) {
        component.addMouseListener(ToolTipHold.INSTANCE);
    }

    /**
     * @return the HTML document to give Swing as the tooltip of a component
     * @invariant the sections show in their order, with a blank line between two of them
     * @invariant a section shows its heading, then its accelerator in parentheses on the same
     *     line when it has one, then its description on the next line
     */
    public String html() {
        var html = new StringJoiner(SECTION_SEPARATOR, "<html>", "</html>");

        for (var section : sections) {
            html.add(section.html());
        }

        return html.toString();
    }

    /**
     * One part of a tooltip. The heading and the description are plain text, shown as
     * {@link UIUtils#plainTextHtml} shows it.
     *
     * @param accelerator shown as the platform writes it, its modifiers before its key;
     *     {@code null} for none
     */
    public record Section(String heading, @Nullable KeyStroke accelerator, String description) {

        public Section(String heading, String description) {
            this(heading, null, description);
        }

        private String html() {
            var html = "<strong>" + UIUtils.plainTextHtml(heading) + "</strong>";

            if (accelerator != null) {
                var modifiers = Utils.getPlatformModifiersString(accelerator);
                var keyName = Utils.getPlatformKeyString(accelerator);
                html += "&nbsp;&nbsp;(" + UIUtils.plainTextHtml(modifiers + keyName) + ')';
            }

            return html + "<br>" + UIUtils.plainTextHtml(description);
        }
    }

    /**
     * One instance serves every component, so a pointer that moves from one such component into
     * another keeps the delay held and restores the delay that was in force before the first.
     */
    private static final class ToolTipHold extends MouseAdapter {

        private static final ToolTipHold INSTANCE = new ToolTipHold();

        /** {@code null} while no delay is held. */
        private @Nullable Integer restoredDismissDelay = null;

        @Override
        public void mouseEntered(MouseEvent event) {
            if (restoredDismissDelay == null) {
                var toolTipManager = ToolTipManager.sharedInstance();
                restoredDismissDelay = toolTipManager.getDismissDelay();
                toolTipManager.setDismissDelay(Integer.MAX_VALUE);
            }
        }

        @Override
        public void mouseExited(MouseEvent event) {
            var delay = restoredDismissDelay;

            if (delay != null) {
                ToolTipManager.sharedInstance().setDismissDelay(delay);
                restoredDismissDelay = null;
            }
        }
    }
}
