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

import com.formdev.flatlaf.util.SystemFileChooser;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.io.SongFormat;
import songscribe.ui.component.MainFrame;

/** The native windows in which the user chooses a file to open or to save. */
public final class PlatformFileDialog {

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

        int option = mainFrame.holdOpenRequests(() -> chooser.showSaveDialog(mainFrame));

        if (option != SystemFileChooser.APPROVE_OPTION) {
            return null;
        }

        return SongFormat.withSavedExtension(chooser.getSelectedFile());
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
