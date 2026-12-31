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

package songscribe.ui.component;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.BarElement;
import songscribe.dom.BreathMarkElement;
import songscribe.dom.DiatonicPitch;
import songscribe.dom.DottableElement;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PositionedPreviewDidChangeNotification;
import songscribe.ui.FlatLafKey;
import songscribe.ui.UIUtils;
import songscribe.ui.action.Actions;
import songscribe.util.LetterCase;

/**
 * Status bar pinned at the bottom of the main window. In insert mode, it names the current preview
 * element. For a note, that is the letter and the octave of its staff position and the name of its
 * duration with its dots, never its accidental, because a preview note that adopts what is in force
 * has no pitch until it is placed. For a rest, it is the name alone. For any other element, it shows
 * nothing. Each name starts with a capital.
 */
public final class StatusBar extends ToolbarSurfacePanel {

    private static final String EMPTY_CONTENT = " ";

    private final JLabel baseLabel = new JLabel(EMPTY_CONTENT);
    private final JLabel octaveDurationLabel = new JLabel();

    public StatusBar(ScoreView scoreView, Actions actions, MessageCenter messageCenter) {
        super(new GridBagLayout());
        setOpaque(true);
        setBorder(BorderFactory.createCompoundBorder(
            new ThemeAwareMatteBorder(Set.of(ThemeAwareMatteBorder.Side.TOP), FlatLafKey.TOOLBAR_SEPARATOR_COLOR),
            UIUtils.spacingBorder(FlatLafKey.STATUS_BAR_PADDING)
        ));

        var zoomPanel = new ZoomStatusBarPanel(scoreView, actions);

        // At least as wide as the zoom panel: equal side cells keep the page indicator in the
        // middle of the bar, where a change of the note text does not move it.
        var notePanel = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0)) {
            @Override
            public Dimension getPreferredSize() {
                var size = super.getPreferredSize();
                size.width = Math.max(size.width, zoomPanel.getPreferredSize().width);

                return size;
            }
        };
        notePanel.setOpaque(false);
        notePanel.add(baseLabel);
        notePanel.add(octaveDurationLabel);

        // BorderLayout stretches CENTER/LINE_END children to the bar's full height, but
        // FlowLayout only centers a row within its own natural height, leaving the shorter
        // panel's content pinned at the top. GridBagLayout's LINE_START/LINE_END anchors
        // center vertically while still packing each side panel to its leading/trailing edge.
        var noteConstraints = new GridBagConstraints();
        noteConstraints.gridx = 0;
        noteConstraints.weightx = 1.0;
        noteConstraints.anchor = GridBagConstraints.LINE_START;
        add(notePanel, noteConstraints);

        var pageConstraints = new GridBagConstraints();
        pageConstraints.gridx = 1;
        add(new PageStatusBarPanel(scoreView), pageConstraints);

        var zoomConstraints = new GridBagConstraints();
        zoomConstraints.gridx = 2;
        zoomConstraints.weightx = 1.0;
        zoomConstraints.anchor = GridBagConstraints.LINE_END;
        add(zoomPanel, zoomConstraints);

        messageCenter.addProcessListener(this);
    }

    @Handler
    public void positionedPreviewDidChange(PositionedPreviewDidChangeNotification message) {
        setContent(message.getPositionedElement());
    }

    private void setContent(@Nullable StaffElement positionedElement) {
        if (positionedElement == null) {
            showWithoutNoteDetails(EMPTY_CONTENT);
            return;
        }

        switch (positionedElement) {
            case RestElement rest -> showWithoutNoteDetails(getDurationText(rest));
            case NoteElement note -> setNoteContent(note);
            case BreathMarkElement _, BarElement _, KeyChangeElement _ -> showWithoutNoteDetails(EMPTY_CONTENT);
        }
    }

    private void showWithoutNoteDetails(String text) {
        baseLabel.setText(text);
        octaveDurationLabel.setVisible(false);
    }

    private void setNoteContent(NoteElement note) {
        var pitch = DiatonicPitch.at(note.getStaffPosition().value());
        baseLabel.setText(pitch.pitchClass().name());

        octaveDurationLabel.setText(
            Strings.STATUS_BAR_OCTAVE_DURATION.format(pitch.octave(), getDurationText(note))
        );
        octaveDurationLabel.setVisible(true);
    }

    private static String getDurationText(DottableElement element) {
        return LetterCase.CAPITALIZED_START.apply(element.label());
    }
}
