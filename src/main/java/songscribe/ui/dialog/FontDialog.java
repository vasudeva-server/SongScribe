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
package songscribe.ui.dialog;

import java.awt.BorderLayout;
import javax.swing.JComponent;

import songscribe.Strings;
import songscribe.checks.TestName;
import songscribe.font.DocumentFont;
import songscribe.font.FontKey;
import songscribe.message.MessageCenter;
import songscribe.ui.FlatLafKey;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.fontchooser.FontChooser;

/**
 * The chooser of the font of one role. The font comes back with its stated name unless the user
 * chooses another family or style, also when no installed font has that name.
 */
@TestName("font")
public class FontDialog extends StandardDialog<DocumentFont, DocumentFont> {

    public static final String SEARCH_FIELD = "search-field";
    public static final String FAMILY_LIST = "family-list";
    public static final String SIZE_LIST = "size-list";
    public static final String SIZE_SPINNER = "size-spinner";

    private static final int EXTRA_PREVIEW_HEIGHT = 200;

    private final FontChooser chooser;

    FontDialog(
        MainFrame mainFrame,
        MessageCenter messageCenter,
        FontKey fontKey,
        DialogOps<DocumentFont, DocumentFont> ops
    ) {
        super(mainFrame, Strings.DIALOG_FONT_CHOOSER_TITLE.get(), ops);
        chooser = new FontChooser(messageCenter, bindings(), fontKey);

        contentPanel.add(chooser, BorderLayout.CENTER);
    }

    @Override
    protected JComponent getPaddedComponent() {
        // The insets of contentPanel would indent the button row too.
        return chooser;
    }

    public static DocumentFont showDialog(
        MainFrame mainFrame,
        MessageCenter messageCenter,
        FontKey fontKey,
        DocumentFont initialFont
    ) {
        var controller = new FontDialogController(initialFont);
        var dialog = new FontDialog(mainFrame, messageCenter, fontKey, controller.ops());
        dialog.show();
        return controller.getSelectedFont();
    }

    @Override
    protected boolean isResizable() {
        return true;
    }

    @Override
    protected int getExtraWidth() {
        return FlatLafKey.DIALOG_FONT_EXTRA_WIDTH.get();
    }

    @Override
    protected int getExtraHeight() {
        return EXTRA_PREVIEW_HEIGHT;
    }

    @Override
    protected void populate(DocumentFont font) {
        chooser.setSelectedFont(font);
    }

    @Override
    protected DocumentFont gather() {
        return chooser.getSelectedFont();
    }
}
