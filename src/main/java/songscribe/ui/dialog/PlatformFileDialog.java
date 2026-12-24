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

import java.awt.Window;
import java.io.File;

import com.formdev.flatlaf.util.SystemFileChooser;
import org.jspecify.annotations.Nullable;

import songscribe.util.FileUtils;

/** The native windows in which the user chooses a file to open or to save. */
public final class PlatformFileDialog {

    private PlatformFileDialog() {}

    /**
     * @param filters at least one; the first is selected when the window opens
     * @return the chosen file, or null if the user cancels
     */
    public static @Nullable File showOpenDialog(
        Window mainFrame,
        String title,
        SystemFileChooser.FileNameExtensionFilter... filters
    ) {
        var chooser = new SystemFileChooser();
        chooser.setDialogTitle(title);
        chooser.setDialogType(SystemFileChooser.OPEN_DIALOG);

        for (var filter : filters) {
            chooser.addChoosableFileFilter(filter);
        }

        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(filters[0]);

        if (chooser.showOpenDialog(mainFrame) != SystemFileChooser.APPROVE_OPTION) {
            return null;
        }

        return chooser.getSelectedFile();
    }

    /**
     * @param extensions at least one, each lower case and without a period
     * @return the chosen file, with the first of {@code extensions} added if it has none of them,
     * or null if the user cancels
     */
    public static @Nullable File showSaveDialog(
        Window mainFrame,
        String title,
        String filterDescription,
        String suggestedFileName,
        String... extensions
    ) {
        var chooser = new SystemFileChooser();
        chooser.setDialogTitle(title);
        chooser.setDialogType(SystemFileChooser.SAVE_DIALOG);
        chooser.setFileFilter(new SystemFileChooser.FileNameExtensionFilter(filterDescription, extensions));
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setSelectedFile(new File(suggestedFileName));

        if (chooser.showSaveDialog(mainFrame) != SystemFileChooser.APPROVE_OPTION) {
            return null;
        }

        return FileUtils.ensureExtension(chooser.getSelectedFile(), extensions);
    }
}
