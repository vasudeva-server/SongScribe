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
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.font.SourceSans3Font;

import static org.assertj.core.api.Assertions.assertThat;

class WidestTextLabelTest extends UnitTest {

    private static final Font LABEL_FONT =
        new Font(SourceSans3Font.FAMILY, Font.PLAIN, UIManager.getFont("Label.font").getSize());

    static Stream<List<String>> labelTexts() {
        return Stream.of(
            texts(Strings.DIALOG_SONG_SETTINGS_YEAR, Strings.DIALOG_SONG_SETTINGS_PLACE),
            texts(Strings.DIALOG_SONG_SETTINGS_WORDS_MUSIC, Strings.DIALOG_SONG_SETTINGS_DATE_PLACE),
            texts(Strings.DIALOG_SONG_SETTINGS_WORDS, Strings.DIALOG_SONG_SETTINGS_SOURCE),
            texts(Strings.DIALOG_SONG_SETTINGS_COMPOSER, Strings.DIALOG_SONG_SETTINGS_SOURCE),
            texts(Strings.LABEL_PREFS_PLAY_SCALE, Strings.LABEL_PREFS_STOP_SCALE)
        );
    }

    private static List<String> texts(Strings.PlainKey first, Strings.PlainKey second) {
        return List.of(first.get(), second.get());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("labelTexts")
    void testTheLabelIsAlwaysAsWideAsItsWidestText(List<String> texts) {
        var frame = new JFrame();

        try {
            frame.setLayout(new FlowLayout());
            var labels = texts.stream().map(text -> new WidestTextLabel(text, texts)).toList();

            for (var label : labels) {
                label.setFont(LABEL_FONT);
                frame.add(label);
            }

            // Gives the labels the metrics of their screen without showing the window.
            frame.pack();

            var metrics = labels.getFirst().getFontMetrics(LABEL_FONT);
            ToIntFunction<WidestTextLabel> textWidth = label -> metrics.stringWidth(label.getText());

            assertThat(texts.stream().map(metrics::stringWidth)).doesNotHaveDuplicates();

            var byTextWidth = labels.stream().sorted(Comparator.comparingInt(textWidth)).toList();
            var narrower = byTextWidth.getFirst();
            var widest = byTextWidth.getLast();
            var widestText = widest.getText();
            var width = widest.getWidth();

            assertThat(narrower.getWidth()).isEqualTo(width);
            assertThat(shownText(widest)).isEqualTo(widestText);

            narrower.setText(widestText);
            frame.pack();

            assertThat(narrower.getWidth()).isEqualTo(width);
            assertThat(shownText(narrower)).isEqualTo(widestText);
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
