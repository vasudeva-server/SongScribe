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

package songscribe.e2e;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.JWindow;
import javax.swing.ScrollPaneConstants;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.LabelView;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;

import org.jspecify.annotations.Nullable;

import songscribe.font.LocalFonts;
import songscribe.font.SourceSans3Font;

/**
 * The log of an e2e run: the counts of passed, failed and remaining tests, and below them one line
 * for each test under the classes that contain it. Its window is at the right edge of the main
 * display. The window never takes the focus and never comes to the front, so a window that the
 * application shows later is in front of it.
 *
 * <p>Lives from its construction, which shows it, to the end of the JVM. Use it on the event thread
 * only.
 */
final class RunLog {

    private static final int WIDTH_VIEW_PX = 520;
    private static final int PADDING_VIEW_PX = 8;
    private static final int DIVIDER_GAP_VIEW_PX = 6;
    private static final int DOT_VIEW_PX = 1;
    private static final int DOT_GAP_VIEW_PX = 2;
    private static final int COUNT_GAP_VIEW_PX = 16;
    private static final int INDENT_VIEW_PX = 16;
    private static final int NO_RUNNING_LINE = -1;
    private static final float FONT_SIZE_PT = 16;
    private static final float CONTAINER_FONT_SIZE_PT = 18;

    private static final Font TEXT_FONT = LocalFonts.load(SourceSans3Font.STYLE_REGULAR, FONT_SIZE_PT);
    private static final Font SEMIBOLD_FONT = LocalFonts.load(SourceSans3Font.STYLE_SEMIBOLD, FONT_SIZE_PT);
    private static final Font CONTAINER_FONT = SEMIBOLD_FONT.deriveFont(CONTAINER_FONT_SIZE_PT);
    private static final Font DIVIDER_END_FONT = TEXT_FONT.deriveFont(1f);

    private static final Color PASS_COLOR = new Color(0x4caf50);
    private static final Color FAIL_COLOR = new Color(0xf44336);

    /** Text with this attribute is in the font of the text pane, which has a glyph for every mark. */
    private static final Object MARK_ATTRIBUTE = new Object();

    /** Text with this attribute is in {@link #CONTAINER_FONT}. */
    private static final Object CONTAINER_ATTRIBUTE = new Object();

    /**
     * Text with this attribute is light gray on a dark text pane and dark gray on a light one, at
     * each paint.
     */
    private static final Object RUNNING_ATTRIBUTE = new Object();

    /** Text with this attribute is in {@link #SEMIBOLD_FONT}. */
    private static final Object METHOD_ATTRIBUTE = new Object();

    /**
     * Text with this attribute is in {@link #DIVIDER_END_FONT}. A row is as high as its highest
     * text, and the line break that ends the row of a divider is text.
     */
    private static final Object DIVIDER_END_ATTRIBUTE = new Object();

    private static final SimpleAttributeSet CONTAINER_STYLE = new SimpleAttributeSet();
    private static final SimpleAttributeSet METHOD_STYLE = new SimpleAttributeSet();
    private static final SimpleAttributeSet DIVIDER_END_STYLE = new SimpleAttributeSet();

    static {
        DIVIDER_END_STYLE.addAttribute(DIVIDER_END_ATTRIBUTE, true);
        CONTAINER_STYLE.addAttribute(CONTAINER_ATTRIBUTE, true);
        METHOD_STYLE.addAttribute(METHOD_ATTRIBUTE, true);
    }

    /**
     * One result of the log.
     *
     * @param classes the names of the classes that contain the method, outermost first
     * @param invocation the name of one invocation of a method that runs more than once, such as
     *     one case of a parameterized test, or null for a method that runs once
     */
    record Entry(List<String> classes, String method, @Nullable String invocation) {
    }

    /**
     * The numbers in the header of the log.
     *
     * @param remaining the methods with no result yet, the one that runs included. A method that runs
     *     more than once counts as one here, and once for each invocation in the other two.
     */
    record Counts(int passed, int failed, int remaining) {
    }

    private enum Outcome {
        RUNNING("▸"),
        PASSED("✓", PASS_COLOR),
        FAILED("✗", FAIL_COLOR);

        private final String mark;
        private final SimpleAttributeSet style = new SimpleAttributeSet();
        private final SimpleAttributeSet markStyle = new SimpleAttributeSet();

        /** The line takes its color from {@link #RUNNING_ATTRIBUTE}. */
        Outcome(String mark) {
            this.mark = mark;
            style.addAttribute(RUNNING_ATTRIBUTE, true);
            markStyle.addAttribute(RUNNING_ATTRIBUTE, true);
            markStyle.addAttribute(MARK_ATTRIBUTE, true);
        }

        Outcome(String mark, Color color) {
            this.mark = mark;
            StyleConstants.setForeground(style, color);
            StyleConstants.setForeground(markStyle, color);
            markStyle.addAttribute(MARK_ATTRIBUTE, true);
        }
    }

    private enum DividerLine {
        SOLID(new BasicStroke(1)),
        DOTTED(new BasicStroke(
            1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{DOT_VIEW_PX, DOT_GAP_VIEW_PX}, 0));

        private final BasicStroke stroke;

        DividerLine(BasicStroke stroke) {
            this.stroke = stroke;
        }
    }

    private static final class Divider extends JComponent {

        private final DividerLine line;

        Divider(int width, DividerLine line) {
            this.line = line;
            setAlignmentY(BOTTOM_ALIGNMENT);
            setPreferredSize(new Dimension(width, DIVIDER_GAP_VIEW_PX + 1));
        }

        @Override
        protected void paintComponent(Graphics g) {
            var graphics2d = (Graphics2D) g.create();
            var y = getHeight() - 1;

            graphics2d.setColor(Color.GRAY);
            graphics2d.setStroke(line.stroke);
            graphics2d.drawLine(0, y, getWidth(), y);
            graphics2d.dispose();
        }
    }

    private static final class WrappingEditorKit extends StyledEditorKit {

        @Override
        public ViewFactory getViewFactory() {
            var defaultFactory = super.getViewFactory();

            return element -> {
                if (AbstractDocument.ContentElementName.equals(element.getName())) {
                    return new LogTextView(element);
                }

                return defaultFactory.create(element);
            };
        }
    }

    private static final class LogTextView extends LabelView {

        LogTextView(Element element) {
            super(element);
        }

        // The minimum span of a GlyphView is the width of its longest word, and a paragraph never
        // makes a row narrower than that (javax.swing.text.GlyphView.getMinimumSpan). With no
        // minimum, the paragraph breaks a word that is wider than the row between two characters.
        @Override
        public float getMinimumSpan(int axis) {
            if (axis == View.X_AXIS) {
                return 0;
            }

            return super.getMinimumSpan(axis);
        }

        @Override
        public Font getFont() {
            var attributes = getAttributes();

            if (attributes.isDefined(MARK_ATTRIBUTE)) {
                return super.getFont().deriveFont(FONT_SIZE_PT);
            }

            if (attributes.isDefined(DIVIDER_END_ATTRIBUTE)) {
                return DIVIDER_END_FONT;
            }

            if (attributes.isDefined(METHOD_ATTRIBUTE)) {
                return SEMIBOLD_FONT;
            }

            return attributes.isDefined(CONTAINER_ATTRIBUTE) ? CONTAINER_FONT : TEXT_FONT;
        }

        @Override
        public Color getForeground() {
            if (!getAttributes().isDefined(RUNNING_ATTRIBUTE)) {
                return super.getForeground();
            }

            var textPane = getContainer();

            return brightness(textPane.getBackground()) < brightness(textPane.getForeground())
                ? Color.LIGHT_GRAY
                : Color.DARK_GRAY;
        }

        private static int brightness(Color color) {
            return color.getRed() + color.getGreen() + color.getBlue();
        }
    }

    private final JWindow window = new JWindow();
    private final JLabel passLabel = new JLabel();
    private final JLabel failLabel = new JLabel();
    private final JLabel remainingLabel = new JLabel();
    private final JTextPane textPane = new JTextPane();

    private List<String> shownClasses = List.of();

    /** Null when the line above is the name of a class, or when the log is empty. */
    private @Nullable String shownMethod = null;

    private int runningLineOffset = NO_RUNNING_LINE;

    RunLog(Counts counts) {
        passLabel.setForeground(PASS_COLOR);
        passLabel.setFont(SEMIBOLD_FONT);
        failLabel.setForeground(FAIL_COLOR);
        failLabel.setFont(SEMIBOLD_FONT);
        remainingLabel.setFont(SEMIBOLD_FONT);
        showCounts(counts);

        var countPanel = new JPanel(new FlowLayout(FlowLayout.LEADING, COUNT_GAP_VIEW_PX, PADDING_VIEW_PX));
        countPanel.add(passLabel);
        countPanel.add(failLabel);
        countPanel.add(remainingLabel);

        textPane.setEditorKit(new WrappingEditorKit());
        textPane.setEditable(false);
        textPane.setBorder(BorderFactory.createEmptyBorder(
            PADDING_VIEW_PX, PADDING_VIEW_PX, PADDING_VIEW_PX, PADDING_VIEW_PX));

        var contentPane = new JPanel(new BorderLayout());
        contentPane.add(countPanel, BorderLayout.NORTH);
        // A divider takes the width of the text pane when it goes in, so that width must not change.
        contentPane.add(
            new JScrollPane(
                textPane,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
            ),
            BorderLayout.CENTER
        );

        window.setContentPane(contentPane);
        window.setFocusableWindowState(false);
        window.setAutoRequestFocus(false);
        pinToRightEdge();
        window.setVisible(true);
    }

    void showCounts(Counts counts) {
        passLabel.setText(counts.passed() + " passed");
        failLabel.setText(counts.failed() + " failed");
        remainingLabel.setText(counts.remaining() + " remaining");
    }

    /** The line of this test stays until {@link #passed} or {@link #failed} replaces it. */
    void started(Entry test) {
        write(test, Outcome.RUNNING);
    }

    void passed(Entry test) {
        write(test, Outcome.PASSED);
    }

    void failed(Entry entry, Throwable cause) {
        var depth = write(entry, Outcome.FAILED);

        var firstLineOfCause = cause.toString().lines().findFirst().orElseThrow();
        append(firstLineOfCause + "\n", Outcome.FAILED.style, depth + 1);
    }

    /** @return the depth of the line that shows the outcome */
    private int write(Entry entry, Outcome outcome) {
        removeRunningLine();
        showClasses(entry.classes());

        var depth = entry.classes().size();
        var method = entry.method();
        var invocation = entry.invocation();

        if (!method.equals(shownMethod)) {
            if (shownMethod != null) {
                appendDivider(DividerLine.DOTTED);
            }

            if (invocation != null) {
                append(method + "\n", METHOD_STYLE, depth);
            }

            shownMethod = method;
        }

        if (outcome == Outcome.RUNNING) {
            runningLineOffset = textPane.getDocument().getLength();
        }

        var name = method;

        if (invocation != null) {
            name = invocation;
            depth++;
        }

        append(outcome.mark + " ", outcome.markStyle, depth);
        append(name + "\n", outcome.style, depth);

        return depth;
    }

    private void removeRunningLine() {
        if (runningLineOffset == NO_RUNNING_LINE) {
            return;
        }

        var document = textPane.getDocument();

        try {
            document.remove(runningLineOffset, document.getLength() - runningLineOffset);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }

        runningLineOffset = NO_RUNNING_LINE;
    }

    private void showClasses(List<String> classes) {
        var depth = 0;

        while (depth < Math.min(classes.size(), shownClasses.size())
            && classes.get(depth).equals(shownClasses.get(depth))) {
            depth++;
        }

        if (depth == 0 && !shownClasses.isEmpty()) {
            appendDivider(DividerLine.SOLID);
        }

        for (; depth < classes.size(); depth++) {
            append(classes.get(depth) + "\n", CONTAINER_STYLE, depth);
            shownMethod = null;
        }

        shownClasses = classes;
    }

    private void appendDivider(DividerLine line) {
        var insets = textPane.getInsets();
        var divider = new Divider(textPane.getWidth() - insets.left - insets.right, line);
        var dividerStyle = new SimpleAttributeSet();
        StyleConstants.setComponent(dividerStyle, divider);
        append(" ", dividerStyle, 0);
        append("\n", DIVIDER_END_STYLE, 0);
    }

    /** @param depth the number of indents of the paragraph that the text goes into */
    private void append(String text, AttributeSet style, int depth) {
        var document = textPane.getStyledDocument();
        var start = document.getLength();

        try {
            document.insertString(start, text, style);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e);
        }

        var indent = new SimpleAttributeSet();
        StyleConstants.setLeftIndent(indent, depth * INDENT_VIEW_PX);
        document.setParagraphAttributes(start, text.length(), indent, false);
        textPane.setCaretPosition(document.getLength());
    }

    private void pinToRightEdge() {
        var configuration = GraphicsEnvironment.getLocalGraphicsEnvironment()
            .getDefaultScreenDevice()
            .getDefaultConfiguration();
        var bounds = configuration.getBounds();
        var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);

        window.setBounds(
            bounds.x + bounds.width - insets.right - WIDTH_VIEW_PX,
            bounds.y + insets.top,
            WIDTH_VIEW_PX,
            bounds.height - insets.top - insets.bottom
        );
    }
}
