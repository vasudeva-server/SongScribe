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

package songscribe.ui.component;

import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.font.SourceSans3Font;

import static org.assertj.core.api.Assertions.assertThat;

class WidestTextLabelTest extends UnitTest {

    /** The size is that of {@code defaultFont} in {@code FlatLaf.properties}. */
    private static final Font LABEL_FONT = new Font(SourceSans3Font.FAMILY, Font.PLAIN, 16);

    static Stream<String> widestTexts() {
        return Stream.of(
            Strings.DIALOG_SONG_SETTINGS_COMPOSER,
            Strings.DIALOG_SONG_SETTINGS_SOURCE,
            Strings.DIALOG_SONG_SETTINGS_PLACE,
            Strings.DIALOG_SONG_SETTINGS_WORDS_MUSIC,
            Strings.LABEL_PREFS_PLAY_SCALE,
            Strings.LABEL_PREFS_STOP_SCALE
        ).map(Strings.PlainKey::get);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("widestTexts")
    void testTheWidestTextIsShownWhole(String text) {
        var label = new WidestTextLabel(text, List.of(text));
        label.setFont(LABEL_FONT);
        var frame = new JFrame();

        try {
            frame.setLayout(new FlowLayout());
            frame.add(label);
            // Gives the label the metrics of its screen without showing the window.
            frame.pack();

            assertThat(shownText(label)).isEqualTo(text);
        } finally {
            frame.dispose();
        }
    }

    /** The text that the label draws, which ends with an ellipsis when the label is too narrow. */
    private static String shownText(JLabel label) {
        // Swing lays out a label's text with these metrics when it paints the label.
        var metrics = label.getFontMetrics(label.getFont());

        return SwingUtilities.layoutCompoundLabel(
            label, metrics, label.getText(), null,
            label.getVerticalAlignment(), label.getHorizontalAlignment(),
            label.getVerticalTextPosition(), label.getHorizontalTextPosition(),
            new Rectangle(label.getSize()), new Rectangle(), new Rectangle(),
            label.getIconTextGap());
    }
}
