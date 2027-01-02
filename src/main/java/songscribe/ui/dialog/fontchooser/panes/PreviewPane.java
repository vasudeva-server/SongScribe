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

package songscribe.ui.dialog.fontchooser.panes;

import java.awt.Dimension;
import java.awt.Insets;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import songscribe.Strings;
import songscribe.font.DocumentFont;
import songscribe.message.MessageCenter;
import songscribe.ui.ViewScale;
import songscribe.ui.component.BaseTextArea;
import songscribe.ui.dialog.LabeledField;

public class PreviewPane extends JScrollPane implements LabeledField.Composite {

    private final JTextArea previewText;

    public PreviewPane(MessageCenter messageCenter) {
        previewText = new BaseTextArea(messageCenter);
        previewText.setText(Strings.LABEL_FONT_PREVIEW_TEXT.get());
        previewText.setMargin(new Insets(5, 5, 5, 5));
        setPreferredSize(new Dimension(200, 80));
        setViewportView(previewText);
    }

    @Override
    public JComponent labeledControl() {
        return previewText;
    }

    public void setPreviewFont(DocumentFont font) {
        // A view pixel is not a document pixel on most displays.
        previewText.setFont(ViewScale.NATURAL.toOutputFont(font.resolve()));
    }
}
