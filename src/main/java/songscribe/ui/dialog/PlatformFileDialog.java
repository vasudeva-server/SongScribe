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

import java.io.File;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.JOptionPane;

import com.formdev.flatlaf.util.SystemFileChooser;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.io.SongFormat;
import songscribe.ui.component.MainFrame;

/**
 * The native windows in which the user chooses a file to open or to save. Use them on the EDT
 * only.
 */
public final class PlatformFileDialog {

    private static final int REPLACE_BUTTON = 0;
    private static final int CANCEL_BUTTON = 1;

    static {
        SystemFileChooser.setStateStore(new FileDialogStateStore());
    }

    private PlatformFileDialog() {}

    /** @return the chosen file, or null if the user cancels */
    public static @Nullable File showOpenDialog(MainFrame mainFrame) {
        var chooser = newChooser();
        chooser.setDialogTitle(Strings.get(Strings.DIALOG_OPEN_TITLE));
        chooser.setDialogType(SystemFileChooser.OPEN_DIALOG);

        var allSupported = newFilter(Strings.get(Strings.FILTER_ALL_SUPPORTED), SongFormat.allExtensions());
        chooser.addChoosableFileFilter(allSupported);

        for (var format : SongFormat.values()) {
            chooser.addChoosableFileFilter(newFilter(format.displayName(), format.extensions()));
        }

        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(allSupported);

        int option = mainFrame.holdOpenRequests(() -> chooser.showOpenDialog(mainFrame));

        if (option != SystemFileChooser.APPROVE_OPTION) {
            return null;
        }

        return chooser.getSelectedFile();
    }

    /**
     * A file that exists at the returned path is one that the user agreed, in the window, to
     * replace.
     *
     * @return the chosen file, with the extension of a saved song added when it does not have it, or
     * null if the user cancels
     */
    public static @Nullable File showSaveDialog(MainFrame mainFrame, String suggestedFileName) {
        var chooser = newChooser();
        chooser.setDialogTitle(Strings.get(Strings.DIALOG_SAVE_AS_TITLE));
        chooser.setDialogType(SystemFileChooser.SAVE_DIALOG);
        chooser.setFileFilter(newFilter(
            SongFormat.saveFormat().displayName(),
            List.of(SongFormat.savedExtension())
        ));
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setSelectedFile(new File(suggestedFileName));
        chooser.setApproveCallback(PlatformFileDialog::approveSave);

        int option = mainFrame.holdOpenRequests(() -> chooser.showSaveDialog(mainFrame));

        if (option != SystemFileChooser.APPROVE_OPTION) {
            return null;
        }

        return SongFormat.withSavedExtension(chooser.getSelectedFile());
    }

    // The window asks before it replaces the file that the user named, not the one that the added
    // extension names. A native window calls this off the event thread, where only the context can
    // show an alert over it (SystemFileChooser.setApproveCallback).
    private static int approveSave(File[] selectedFiles, SystemFileChooser.ApproveContext context) {
        var chosen = selectedFiles[0];
        var saved = SongFormat.withSavedExtension(chosen);

        if (saved.equals(chosen) || !saved.exists()) {
            return SystemFileChooser.APPROVE_OPTION;
        }

        var button = context.showMessageDialog(
            JOptionPane.WARNING_MESSAGE,
            Strings.get(Strings.CONFIRM_REPLACE_FILE, saved.getName()),
            null,
            CANCEL_BUTTON,
            Strings.get(Strings.BUTTON_REPLACE),
            Strings.get(Strings.BUTTON_CANCEL)
        );

        // A dismissed alert gives -1, so only the Replace button approves
        return button == REPLACE_BUTTON ? SystemFileChooser.APPROVE_OPTION : SystemFileChooser.CANCEL_OPTION;
    }

    private static SystemFileChooser.FileNameExtensionFilter newFilter(String name, List<String> extensions) {
        var patterns = extensions.stream()
            .map(extension -> "*." + extension)
            .collect(Collectors.joining(", "));

        return new SystemFileChooser.FileNameExtensionFilter(
            Strings.get(Strings.FILTER_DESCRIPTION, name, patterns),
            extensions.toArray(String[]::new)
        );
    }

    private static SystemFileChooser newChooser() {
        var chooser = new SystemFileChooser();

        // FlatLaf asks for the current directory on a thread of its own while the window is shown
        // (SystemFileChooserProvider.showDialog), and Prefs allows the event thread only. The
        // chooser keeps what it reads here.
        chooser.getCurrentDirectory();

        return chooser;
    }
}
