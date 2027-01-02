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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;

import songscribe.Strings;
import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.ui.FlatLafKey;

/**
 * The titled section that holds a tab's preview. In a section that is lower than its preferred height,
 * the preview scrolls. Add it to a tab with {@link BaseDialog.Tab#addYielding}.
 *
 * <p>The window follows the height of the preview, so the tab asks for no new height when the preview
 * changes.
 */
final class SongSettingsPreviewSection extends TitledSection {

    /** About one line of text, which is what one step of a mouse wheel is meant to scroll. */
    private static final int SCROLL_STEP_VIEW_PX = 16;

    private final ValueProperty<Integer> previewHeightViewPx = new ValueProperty<>(0);

    /** A section with no rows above the preview. */
    SongSettingsPreviewSection(BaseDialog.Tab tab, JComponent preview, ObservableValue<?> shown) {
        this(tab, List.of(), preview, shown);
    }

    /**
     * @param tab the tab that this section is added to
     * @param rowsAbove these do not scroll with the preview
     * @param shown everything that decides the height of {@code preview}. The preview must already
     *     follow it through the bindings of {@code tab}: the section measures the preview when this
     *     value notifies, and bindings run in the order of their registration, so a preview that
     *     follows later would be measured with its old content.
     */
    SongSettingsPreviewSection(
        BaseDialog.Tab tab, List<? extends JComponent> rowsAbove, JComponent preview, ObservableValue<?> shown
    ) {
        super(Strings.DIALOG_SONG_SETTINGS_SECTION_PREVIEW.get());

        for (var row : rowsAbove) {
            add(row);
            add(Gap.LARGE.vertical());
        }

        var gap = FlatLafKey.DIALOG_COMPONENT_VERTICAL_EXTRA_GAP.get();
        add(new PreviewScrollPane(new SongSettingsPreviewPadding(preview, new Insets(gap, 0, gap, 0))));

        var bindings = tab.bindings();
        bindings.bind(_ -> previewHeightViewPx.set(measuredHeightViewPx(preview)), shown);
        bindings.onNotify(previewHeightViewPx, tab::repackToContent);
    }

    private static int measuredHeightViewPx(JComponent preview) {
        var heightViewPx = preview.getPreferredSize().height;

        // A BoxLayout keeps the sizes that it measured until its container is invalidated, and Swing
        // passes no invalidation on to a container that is already invalid. Without this call, a second
        // change before the next layout would be laid out with the sizes of the first.
        preview.invalidate();

        return heightViewPx;
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Short.MAX_VALUE, getPreferredSize().height);
    }

    private static final class PreviewScrollPane extends JScrollPane {

        private PreviewScrollPane(JComponent view) {
            super(
                view,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
            );
            setBorder(BorderFactory.createEmptyBorder());
            setAlignmentX(Component.LEFT_ALIGNMENT);
            getVerticalScrollBar().setUnitIncrement(SCROLL_STEP_VIEW_PX);
        }

        /**
         * A scroll pane is a validate root in Swing, so a preview that gets higher would not reach the
         * layout of the tab. The preview would then scroll in a tab that has room for it.
         */
        @Override
        public boolean isValidateRoot() {
            return false;
        }
    }
}
