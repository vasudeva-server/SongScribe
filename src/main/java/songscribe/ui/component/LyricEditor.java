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

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.plaf.basic.BasicTextUI;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.FieldView;
import javax.swing.text.PlainDocument;
import javax.swing.text.View;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.AtRepeat;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricChain;
import songscribe.dom.LyricEdit;
import songscribe.dom.LyricPosition;
import songscribe.dom.LyricWrite;
import songscribe.dom.Script;
import songscribe.dom.Ss;
import songscribe.dom.SyllableEnd;
import songscribe.dom.SyllableText;
import songscribe.dom.TextRule;
import songscribe.dom.ViewPx;
import songscribe.font.FontKey;
import songscribe.hit.HitTarget;
import songscribe.layout.EditFitGate;
import songscribe.layout.LineStartMarkLayout;
import songscribe.layout.LyricFitCalculator;
import songscribe.layout.LyricMeasurement;
import songscribe.message.MessageCenter;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification.TextEditing;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.FitRefusals;
import songscribe.ui.FlatLafKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.UIUtils;
import songscribe.ui.action.LineStartAction;
import songscribe.ui.component.score.LineComponent;
import songscribe.ui.component.score.LinePosition;
import songscribe.ui.renderer.LyricTextRenderer;
import songscribe.undo.OpNames;
import songscribe.util.LogUtils;
import songscribe.util.RenderingQuality;

/**
 * The text field over the score in which the user types the lyric of one element.
 * <p>
 * At most one editor is open, and it edits the script that the view showed when it opened, even if
 * the view shows another later. It holds a position in the song, and what is typed in it is not in
 * the song yet. So a command that reads or changes the song must be disabled while the editor is
 * open, or must first end the edit. The slash key is the one change of the song that is made with the
 * editor open.
 * <p>
 * Slash starts a line of the lyrics at the element, or stops starting one, as the lyrics in the song
 * permit. Text that is typed and not written yet does not count, and it stays in the field.
 * <p>
 * Enter, Tab, Shift-Tab, a loss of the focus and a click on the score or in the Messages panel write
 * what the field holds into the song. A menu, and a control that takes no focus, such as a zoom
 * control, leave the editor open with its text. Escape writes nothing that was typed. On an element
 * that had no lyric, Escape also settles a word that the syllable before left open: the word runs on
 * to its next syllable, or ends when none follows.
 * <p>
 * A commit that would make a line that fits overflow the staff is not made, and the user sees one
 * alert. On a press on the score or in the Messages panel, the editor then does what Escape does and
 * closes, the press does what it does with no editor open, and the alert shows at its release. In
 * every other case the editor stays open with its text.
 * <p>
 * Alt with A or N types ā or ñ, and Shift makes it a capital. The character that macOS types for the
 * same key press does not appear. A paste keeps only the word that it starts with. A change that
 * would make the lyric longer than the limit is refused with a beep, and typing over selected text
 * still works at the limit.
 */
public final class LyricEditor extends BaseTextField {

    private static final Logger LOG = LoggerFactory.getLogger(LyricEditor.class);

    private static final int MAX_LENGTH_CHARS = 32;

    private static final char HYPHEN_KEY = '-';
    private static final char UNDERSCORE_KEY = '_';

    private static final LyricEdit ERASURE = new LyricEdit.Write(new LyricWrite.Erase());

    /**
     * A letter that lyrics need and that a keyboard layout does not type directly.
     */
    private enum AccentedLetter {
        /**
         * Transliterated Sanskrit lyrics need it constantly, and no keyboard layout in common use
         * types it directly.
         */
        LONG_A(KeyEvent.VK_A, "key ALT-A", new Cases("ā", "Ā")),

        /**
         * Transliterated Bengali lyrics need it, and on the US macOS layout Option-N is a dead key
         * that waits for a second keystroke instead of typing the character directly.
         */
        N_TILDE(KeyEvent.VK_N, "key ALT-N", new Cases("ñ", "Ñ"));

        /** The two forms of one letter. */
        private record Cases(String small, String capital) {}

        private final int keyCode;
        private final String logLabel;
        private final Cases cases;

        AccentedLetter(int keyCode, String logLabel, Cases cases) {
            this.keyCode = keyCode;
            this.logLabel = logLabel;
            this.cases = cases;
        }

        /**
         * Ctrl, Meta and AltGraph are excluded so the mapping never shadows a system shortcut or an
         * AltGr combination.
         */
        private static @Nullable AccentedLetter typedBy(KeyEvent event) {
            if (!event.isAltDown() || event.isControlDown() || event.isMetaDown() || event.isAltGraphDown()) {
                return null;
            }

            for (var letter : values()) {
                if (letter.keyCode == event.getKeyCode()) {
                    return letter;
                }
            }

            return null;
        }
    }

    private static final Ss EDITOR_VERTICAL_PADDING_SS = new Ss(0.25);

    /**
     * The padding on each side, in which the mark of a line start stands on the left. Swing highlights
     * selected text from the allocation origin to the caret advance, so the frame is centered on that
     * span, not on the glyph ink bounds.
     */
    private static final Ss EDITOR_HORIZONTAL_PADDING_SS = new Ss(LineStartMarkLayout.REACH_LEFT_OF_CONTENT_SS);

    private static final int LINE_BORDER_WIDTH_VIEW_PX = 1;
    private static final int EXTRA_VERTICAL_PADDING_VIEW_PX = 1;

    /**
     * {@link BasicTextUI#getVisibleEditorRect()} leaves one trailing pixel outside the view
     * allocation.
     */
    private static final int TEXT_FIELD_RESERVED_TRAILING_VIEW_PX = 1;

    /**
     * Widening the allocation for non-empty text uncenters the selected span in the frame.
     */
    private static final int MIN_TRAILING_CARET_ROOM_VIEW_PX = 1;

    /**
     * {@link FieldView} clips to the field allocation; some glyph edges land just outside it.
     */
    private static final int LEADING_PAINT_SLACK_VIEW_PX = 1;

    /**
     * Right-edge counterpart of {@link #LEADING_PAINT_SLACK_VIEW_PX}.
     */
    private static final int TRAILING_PAINT_SLACK_VIEW_PX = 1;

    /**
     * Keeps the caret visible and the empty box a clickable target.
     */
    private static final double EMPTY_BOX_MIN_WIDTH_SS = 0.125;  // 1px

    private static final String ACTION_KEY_TAB = "lyric.editor.tab";
    private static final String ACTION_KEY_SHIFT_TAB = "lyric.editor.shift.tab";
    private static final String ACTION_KEY_ENTER = "lyric.editor.enter";
    private static final String ACTION_KEY_ESCAPE = "lyric.editor.escape";

    private final ScoreView score;
    private final LyricPosition<Line> position;
    private final LineComponent lineComponent;

    /** The position that the bounds were computed for; null before the first computation. */
    private @Nullable LinePosition fittedLinePosition = null;

    /**
     * Captured at open: the active script changing under an open editor would split one edit
     * across two languages.
     */
    private final Script activeScript;

    private final LyricChain<Line> lyricChain;

    private boolean hasHadFocus;

    private final AWTEventListener outsideClickListener = createOutsideClickListener();

    /**
     * The element's lyric for {@link #activeScript} when the editor opened, or {@code null} when it
     * had none.
     */
    private final @Nullable Lyric openingLyric;

    /**
     * A modal alert takes the focus from the editor, and a press on its button is a press outside the
     * editor. Neither may end the edit. Set only by {@link #runWithAlerts}.
     */
    private boolean showingAlert;

    /**
     * macOS follows the consumed Alt-A key press with a key typed carrying the layout's Option-A
     * character (å); this drops that one event and leaves every other Option-key character typeable.
     */
    private boolean dropNextTypedChar;

    private final MessageCenter messageCenter;

    /**
     * Call only when no lyric editor is open, and only on an element that can take a syllable.
     */
    static void openOn(ScoreView score, LyricPosition<Line> position, MessageCenter messageCenter) {
        var editor = new LyricEditor(score, position, messageCenter);
        score.addLyricEditor(editor);

        // The editor is placed in the score view's coordinates, which a scroll moves against the
        // line, so the line is brought into view before the bounds are computed.
        editor.revealLine();
        editor.recomputeBounds();
        editor.attachListeners();
        editor.setVisible(true);

        // Defer focus so the toolbar button that triggered the action can finish its
        // own focus dance before we request focus, preventing an immediate focusLost.
        SwingUtilities.invokeLater(editor::requestFocusInWindow);
        score.revalidate();
        score.repaint(editor.getBounds());
        editor.repaintHyphenChainPreview();
    }

    /**
     * {@link JComponent#scrollRectToVisible} moves the viewport only as far as the rectangle
     * needs, so a line already in view does not scroll.
     */
    private void revealLine() {
        lineComponent.scrollRectToVisible(
            new Rectangle(0, 0, lineComponent.getWidth(), lineComponent.getHeight()));
    }

    private LyricEditor(ScoreView score, LyricPosition<Line> position, MessageCenter messageCenter) {
        super(messageCenter);
        this.messageCenter = messageCenter;
        this.score = score;
        this.position = position;
        activeScript = score.getActiveScript();
        lyricChain = position.run().lyricChain(activeScript);

        openingLyric = position.element().getLyricForScript(activeScript);
        lineComponent = score.requireLineComponent(position.run());

        configureLAF();

        // Tab/Shift-Tab are focus-traversal keys by default; clear both sets so VK_TAB
        // (with and without Shift) reaches the input map rather than moving focus.
        setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, Collections.emptySet());
        setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, Collections.emptySet());

        installKeyBindings();

        if (openingLyric instanceof Lyric.Syllable openingSyllable) {
            // selectAll() leaves the caret at the end of the text (mark at 0, dot at length),
            // which gives "fully selected with caret at end" — no follow-up setCaretPosition
            // needed (and using one would collapse the selection).
            setText(openingSyllable.text().value());
            selectAll();
        } else if (openingLyric instanceof Lyric.Carrier openingCarrier) {
            setText(standInText(openingCarrier.kind()));
            selectAll();
        }

        logState("open");
    }

    // PlainDocument replaces '\n' with space before calling the filter; override to strip instead.
    @Override
    protected Document createDefaultModel() {
        return new NewlineStrippingDocument();
    }

    @Override
    public void updateUI() {
        // super.updateUI() installs the look and feel's text UI. The JTextComponent constructor
        // calls this method before the fields of this class are assigned, so it reads none.
        setUI(new LyricTextFieldUI());
    }

    private void configureLAF() {
        refreshForZoom();
        setOpaque(true);
        setBackground(FlatLafKey.SCORE_PAGE_SCREEN_BACKGROUND.get());
        setForeground(Color.BLACK);
        setCaretColor(Color.BLACK);
        setHorizontalAlignment(LEFT);

    }

    /**
     * Leaves the bounds as they were, so {@link #recomputeBounds} must follow.
     */
    void refreshForZoom() {
        var viewScale = score.getViewScale();
        var viewFont = viewScale.toOutputFont(score.getSong().getFonts().getFont(FontKey.LYRICS));
        setFont(viewFont);

        var topViewPx = viewScale.toViewPx(EDITOR_VERTICAL_PADDING_SS).positionPx();
        var leftViewPx = viewScale.toViewPx(EDITOR_HORIZONTAL_PADDING_SS).positionPx();
        var bottomViewPx = viewScale.toViewPx(EDITOR_VERTICAL_PADDING_SS).positionPx();
        var rightViewPx = viewScale.toViewPx(EDITOR_HORIZONTAL_PADDING_SS).positionPx();
        var rightPaddingViewPx = Math.max(0, rightViewPx - TEXT_FIELD_RESERVED_TRAILING_VIEW_PX);
        setBorder(BorderFactory.createCompoundBorder(
            new LineBorder(Color.BLACK, LINE_BORDER_WIDTH_VIEW_PX),
            new EmptyBorder(
                topViewPx + EXTRA_VERTICAL_PADDING_VIEW_PX,
                leftViewPx,
                bottomViewPx + EXTRA_VERTICAL_PADDING_VIEW_PX,
                rightPaddingViewPx
            )
        ));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        if (position.run().startsLineAt(position.index())) {
            paintLineStartMark(g);
        }
    }

    private void paintLineStartMark(Graphics g) {
        var viewScale = score.getViewScale();
        var insets = getInsets();

        // Measured from the field's text and not from the layout, because what is typed can be wider
        // than the lyric that the layout holds.
        var textLeftSs = viewScale.toSs(new ViewPx(insets.left)).value();
        var mark = new LineStartMarkLayout(
            textLeftSs - LineStartMarkLayout.CENTER_LEFT_OF_CONTENT_SS,
            viewScale.toSs(new ViewPx(insets.top)).value(),
            viewScale.toSs(new ViewPx(getHeight() - insets.bottom)).value());
        var g2 = (Graphics2D) g.create();

        try {
            RenderingQuality.apply(g2);
            g2.scale(viewScale.viewPxPerSs(), viewScale.viewPxPerSs());
            LyricTextRenderer.drawLineStartMark(g2, mark);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Scopes the text-view customization to this overlay, not the global look-and-feel.
     */
    private static final class LyricTextFieldUI extends BasicTextFieldUI {
        @Override
        public View create(Element elem) {
            return new LeadingSlackFieldView(elem);
        }
    }

    /**
     * The paint clip has one extra pixel on the left, so that the edges of the glyphs are not
     * clipped. The caret and the alignment of the lyric do not shift.
     */
    private static final class LeadingSlackFieldView extends FieldView {
        private boolean paintingWithLeadingSlack;

        LeadingSlackFieldView(Element elem) {
            super(elem);
        }

        @Override
        public void paint(Graphics g, Shape a) {
            var expanded = a.getBounds();
            expanded.x -= LEADING_PAINT_SLACK_VIEW_PX;
            expanded.width += LEADING_PAINT_SLACK_VIEW_PX + TRAILING_PAINT_SLACK_VIEW_PX;
            paintingWithLeadingSlack = true;

            try {
                super.paint(g, expanded);
            } finally {
                paintingWithLeadingSlack = false;
            }
        }

        @Override
        protected @Nullable Shape adjustAllocation(@Nullable Shape a) {
            if (paintingWithLeadingSlack && a != null) {
                var textAllocation = a.getBounds();
                textAllocation.x += LEADING_PAINT_SLACK_VIEW_PX;
                textAllocation.width -= LEADING_PAINT_SLACK_VIEW_PX;
                return adjustFromContentOrigin(textAllocation);
            }

            return adjustFromContentOrigin(a);
        }

        private @Nullable Shape adjustFromContentOrigin(@Nullable Shape allocation) {
            var adjusted = super.adjustAllocation(allocation);

            if (allocation == null || adjusted == null) {
                return adjusted;
            }

            var allocationBounds = allocation.getBounds();
            var adjustedBounds = adjusted.getBounds();

            if (adjustedBounds.x < allocationBounds.x) {
                adjustedBounds.x = allocationBounds.x;
                return adjustedBounds;
            }

            return adjusted;
        }
    }

    public HitTarget.Lyric editedLyric() {
        return new HitTarget.Lyric(position.element(), activeScript);
    }

    @Override
    protected void editingFocusGained(FocusEvent e) {
        hasHadFocus = true;
        super.editingFocusGained(e);
    }

    @Override
    protected void editingFocusLost(FocusEvent e) {
        if (showingAlert) {
            return;
        }

        // An open menu takes the focus and gives it back when it closes, so the edit goes on.
        if (getParent() == null || MenuSelectionManager.defaultManager().getSelectedPath().length > 0) {
            return;
        }

        finish();
    }

    @Override
    protected void processInputMethodEvent(InputMethodEvent event) {
        trace("raw processInputMethodEvent: {} sel={}..{} caret={}",
            event, getSelectionStart(), getSelectionEnd(), getCaretPosition());
        super.processInputMethodEvent(event);
    }

    /**
     * A document that removes the line breaks from inserted text.
     */
    @SuppressWarnings("ParameterNameDiffersFromOverriddenParameter")
    private static class NewlineStrippingDocument extends PlainDocument {
        @Override
        public void insertString(int offset, String str, AttributeSet a) throws BadLocationException {
            if (str.indexOf('\n') >= 0) {
                str = str.replace("\n", "");
            }

            super.insertString(offset, str, a);
        }
    }

    /**
     * The rule for the text that can enter the field.
     */
    private final class FirstWordFilter extends EditFilter {
        @Override
        protected Signal applyEdit(FilterBypass fb, ProposedEdit edit) throws BadLocationException {
            var text = edit.text();
            trace("filter edit: offset={} length={} text='{}' sel={}..{} caret={}",
                edit.offset(), edit.length(), text, getSelectionStart(), getSelectionEnd(), getCaretPosition());

            if (text.isEmpty()) {
                accept(fb, edit);
                return Signal.SILENT;
            }

            var candidate = text.length() > 1 ? edit.withText(TextRule.firstWord(text)) : edit;

            if (!candidate.fitsIn(fb.getDocument(), MAX_LENGTH_CHARS)) {
                traceRejection("the edit would exceed " + MAX_LENGTH_CHARS + " characters");
                return Signal.BEEP;
            }

            accept(fb, candidate);

            return Signal.SILENT;
        }
    }

    /**
     * Call after construction-time prefill, so the prefill does not trigger the listeners.
     */
    private void attachListeners() {
        new FirstWordFilter().installOn(this);

        getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                recomputeBounds();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                recomputeBounds();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // Plain-text document: attribute changes don't fire here.
            }
        });

        // Boundary characters are normal printables so they arrive via keyTyped rather
        // than the input map. Consuming the event prevents insertion into the document.
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                trace("raw keyPressed: keyCode={} keyChar={} alt={} shift={} ctrl={} meta={} altGraph={}",
                    e.getKeyCode(), (int) e.getKeyChar(), e.isAltDown(), e.isShiftDown(),
                    e.isControlDown(), e.isMetaDown(), e.isAltGraphDown());

                // Only the key typed event generated by this very press may be dropped.
                dropNextTypedChar = false;

                var letter = AccentedLetter.typedBy(e);

                if (letter != null) {
                    insertAccentedLetter(e, letter);
                }
            }

            @Override
            public void keyTyped(KeyEvent e) {
                trace("raw keyTyped: keyChar={} ({}) dropNextTypedChar={}",
                    (int) e.getKeyChar(), e.getKeyChar(), dropNextTypedChar);

                if (dropNextTypedChar) {
                    dropNextTypedChar = false;
                    e.consume();
                    return;
                }

                // Outside macOS, Java sends a key typed event also for a shortcut, such as Ctrl+- for
                // Zoom Out. Windows reports AltGr as Ctrl+Alt, and AltGr types a character.
                if (UIUtils.isMenuShortcutKeyDown(e) && !e.isAltDown() && !e.isAltGraphDown()) {
                    return;
                }

                switch (e.getKeyChar()) {
                    case ' ' -> {
                        e.consume();
                        logState("key SPACE");

                        // Space ends a word, so over a stand-in it reads as wiping it out:
                        // clearing the field makes the commit erase the carrier.
                        if (intactStandInCarrier() != null) {
                            setText("");
                        }

                        advanceTo(
                            LyricWrite.syllable(commitSyllable(), SyllableEnd.WORD_END),
                            position.nextSyllableSlot(AtRepeat.CROSS));
                    }
                    case HYPHEN_KEY -> { e.consume(); logState("key HYPHEN"); handleHyphen(); }
                    case '=', '+' -> { e.consume(); logState("key COMPOUND"); handleCompound(); }
                    case UNDERSCORE_KEY -> { e.consume(); logState("key UNDERSCORE"); handleUnderscore(); }
                    case LineStartAction.KEY -> {
                        e.consume();
                        logState("key LINE START");
                        runWithAlerts(LyricEditor.this::toggleLineStart);
                    }
                }
            }
        });

        // Registered here, not at construction, because the AWT listener strongly references this
        // editor.
        Toolkit.getDefaultToolkit().addAWTEventListener(outsideClickListener, AWTEvent.MOUSE_EVENT_MASK);
    }

    private void insertAccentedLetter(KeyEvent event, AccentedLetter letter) {
        event.consume();
        dropNextTypedChar = true;
        logState(letter.logLabel);
        replaceSelection(event.isShiftDown() ? letter.cases.capital() : letter.cases.small());
    }

    private void installKeyBindings() {
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), ACTION_KEY_TAB,
            () -> { logState("key TAB"); advance(); });
        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK), ACTION_KEY_SHIFT_TAB,
            () -> { logState("key SHIFT-TAB"); retreat(); });

        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), ACTION_KEY_ENTER,
            () -> { logState("key ENTER"); finish(); });

        bindKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), ACTION_KEY_ESCAPE,
            () -> { logState("key ESCAPE"); discardAndEnd(); });
    }

    /**
     * A press on the score or in the Messages panel ends the edit before it does its work, which a
     * loss of the focus would report too late. A press anywhere else is left to the focus: a control
     * that takes it ends the edit, and one that takes none leaves the editor open.
     */
    private AWTEventListener createOutsideClickListener() {
        return event -> {
            if (event.getID() != MouseEvent.MOUSE_PRESSED) {
                return;
            }

            var source = (Component) event.getSource();

            if (source == this) {
                return;
            }

            // The editor asks for the focus only after it opens, and a further quick press before it
            // has the focus must not close the editor that has just opened.
            if (showingAlert || !hasHadFocus) {
                return;
            }

            if (isOnScoreOrMessages(source)) {
                endOnPress();
            }
        };
    }

    /**
     * Writes what the field holds, or, when that does not fit, nothing that was typed, and closes
     * the editor either way. The press then does its work as it does with no editor open.
     */
    private void endOnPress() {
        logState("press");
        var alerts = score.deferredAlerts();
        alerts.waitForRelease();

        var edit = new LyricEdit.Write(neutralWrite());
        var verdict = judge(edit);

        if (verdict instanceof EditFitGate.Verdict.Fits) {
            writeAndEnd(edit);
        } else {
            alerts.show(() -> tellRefusal(verdict));
            discardAndEnd();
        }
    }

    private static void tellRefusal(EditFitGate.Verdict verdict) {
        FitRefusals.fitsOrTellsUser(verdict, null, new FitRefusals.EditedLineFullAlert(
            Strings.ALERT_TITLE_LINE_TOO_FULL, LocalizedMessage.of(Strings.ERROR_LINE_FULL_LYRIC)));
    }

    private boolean isOnScoreOrMessages(Component component) {
        return SwingUtilities.isDescendingFrom(component, score.getScrollPane().getViewport())
            || SwingUtilities.getAncestorOfClass(ReportPanel.class, component) != null;
    }

    /**
     * Writes nothing that was typed. A word that the commit before this editor left open onto an
     * element with no lyric is still settled: it runs on to its next syllable, or ends when none
     * follows.
     */
    private void discardAndEnd() {
        if (openingLyric == null) {
            setText("");
            commitEdit(ERASURE);
        }

        endEditing();
    }

    private void bindKey(KeyStroke keyStroke, String actionKey, Runnable handler) {
        ComponentKeyBinding.running(ComponentKeyBinding.Scope.FOCUSED, keyStroke, actionKey, handler).bindTo(this);
    }

    /**
     * Call when the line can have moved or changed scale; it is cheap enough for every validation pass.
     * It does nothing when the line is no longer in the score view.
     */
    void followLine() {
        var linePosition = LinePosition.of(lineComponent, score);

        if (linePosition != null && !linePosition.equals(fittedLinePosition)) {
            recomputeBounds();
        }
    }

    void recomputeBounds() {
        fittedLinePosition = LinePosition.of(lineComponent, score);

        var layoutResult = lineComponent.requireLayoutResult();
        var fontMetrics = getFontMetrics(getFont());
        var lyricFontMetrics = score.getLyricFontMetrics();
        var text = getText();
        var boxMetrics = lyricFontMetrics.lyricBoxMetricsSs(text);
        var advanceSs = Math.max(boxMetrics.advanceSs(), EMPTY_BOX_MIN_WIDTH_SS);
        var anchor = layoutResult.getLyricAnchor(position.element());

        var advanceLeftSs = anchor.centerXSs().value() - advanceSs / 2.0;
        var heightSs = lyricFontMetrics.editorBoxHeightSs();

        // The editor is a real overlay component positioned in absolute view pixels, so
        // ss→px conversions here honor the current zoom via the view scale (not the
        // fixed document scale). Sizes round up (sizePx); positions round to nearest.
        var viewScale = score.getViewScale();
        var roundedAdvanceViewPx = viewScale.toViewPx(new Ss(advanceSs)).sizePx();
        var trailingCaretRoomViewPx = text.isEmpty()
            ? MIN_TRAILING_CARET_ROOM_VIEW_PX
            : 0;
        var contentWidthViewPx = roundedAdvanceViewPx + trailingCaretRoomViewPx;
        // editorBoxHeightSs covers only ascent and descent, and Swing's FieldView draws the selection
        // with ascent, descent and leading, so without the leading the selection would be taller than
        // the box.
        var contentHeightViewPx = viewScale.toViewPx(heightSs).sizePx()
            + fontMetrics.getLeading();

        var insets = getInsets();

        // Snap content_left exactly to the advance-origin pixel: JTextField paints there,
        // and any rounding drift would visibly shift the painted text within the box.
        var contentLeftViewPx = viewScale.toViewPx(new Ss(advanceLeftSs)).positionPx();

        var baselineYViewPx = viewScale.toViewPx(anchor.baselineYSs()).positionPx();
        var fieldViewSlopViewPx = contentHeightViewPx - fontMetrics.getHeight();
        var contentTopViewPx = baselineYViewPx - fontMetrics.getAscent() - fieldViewSlopViewPx / 2;

        var xLineViewPx = contentLeftViewPx - insets.left;
        var yLineViewPx = contentTopViewPx - insets.top;
        var widthViewPx = insets.left + contentWidthViewPx + insets.right + TEXT_FIELD_RESERVED_TRAILING_VIEW_PX;
        var heightViewPx = insets.top + contentHeightViewPx + insets.bottom;

        var scoreLocal = SwingUtilities.convertPoint(lineComponent, xLineViewPx, yLineViewPx, score);
        setBounds(scoreLocal.x, scoreLocal.y, widthViewPx, heightViewPx);
    }

    /**
     * Returns false, warning the user and leaving the model untouched, when the edit would turn
     * a fitting line, this one or another, into one that overflows the staff. An
     * already-overflowing line never blocks an edit, and an edit that erases the syllable is never
     * blocked.
     */
    private boolean mayCommit(LyricEdit edit) {
        if (showingAlert) {
            // The Quit command of macOS works while an alert is open, and it asks the editor to
            // finish. Refuse without a second alert.
            return false;
        }

        var verdict = judge(edit);

        if (verdict instanceof EditFitGate.Verdict.Fits) {
            return true;
        }

        runWithAlerts(() -> tellRefusal(verdict));

        return false;
    }

    /**
     * Every alert that shows while the editor is open must come from {@code body}, or it ends the
     * edit.
     */
    void runWithAlerts(Runnable body) {
        showingAlert = true;

        try {
            body.run();
        } finally {
            showingAlert = false;
        }
    }

    private void toggleLineStart() {
        switch (MusicEditOperations.toggleLineStart(position, lyricMeasurement())) {
            case MODIFIED -> {
                // The barline that came or went moved the element.
                recomputeBounds();
                repaint();
            }
            case REFUSED -> reject("no line of the lyrics can start or stop starting here");
            case REPORTED -> { }
        }
    }

    private LyricMeasurement lyricMeasurement() {
        return new LyricMeasurement(score.getLyricFontMetrics(), activeScript);
    }

    private EditFitGate.Verdict judge(LyricEdit edit) {
        if (edit instanceof LyricEdit.Write(LyricWrite.Erase _)) {
            trace("fit check: the commit erases the lyric, allowing it");
            return new EditFitGate.Verdict.Fits();
        }

        var verdict = LyricFitCalculator.judge(position, edit, lyricMeasurement());

        trace("fit check: {} at {}: {}", edit, position.index(), verdict);
        return verdict;
    }

    /**
     * {@code null} while a stand-in is untouched, and for text that makes no syllable.
     * Code that writes the model reads this, never the field text.
     */
    private @Nullable SyllableText commitSyllable() {
        return intactStandInCarrier() != null ? null : SyllableText.from(getText());
    }

    /**
     * The carrier that the editor opened on while the field still holds its stand-in, or
     * {@code null}.
     */
    private Lyric.@Nullable Carrier intactStandInCarrier() {
        if (openingLyric instanceof Lyric.Carrier carrier && getText().equals(standInText(carrier.kind()))) {
            return carrier;
        }

        return null;
    }

    /**
     * What the editor shows on a carrier. It is never text of the lyric: see
     * {@link #commitSyllable()}.
     */
    private static String standInText(Lyric.Carrier.Kind kind) {
        return String.valueOf(kind.isMelisma() ? UNDERSCORE_KEY : HYPHEN_KEY);
    }

    private void logState(String action) {
        if (!LogUtils.isTracingLyrics(LOG)) {
            return;
        }

        LOG.debug("{} | index={} text='{}' commit='{}' opening={} sel={}..{} caret={} | {}",
            action, position.index(), getText(), commitSyllable(), openingLyric,
            getSelectionStart(), getSelectionEnd(), getCaretPosition(),
            lyricChain.lyricRowDescription());
    }

    private static void trace(String format, @Nullable Object... args) {
        if (LogUtils.isTracingLyrics(LOG)) {
            LOG.debug(format, args);
        }
    }

    private void reject(String reason) {
        traceRejection(reason);
        UIUtils.beep();
    }

    private void traceRejection(String reason) {
        if (LogUtils.isTracingLyrics(LOG)) {
            logState("reject (" + reason + ')');
        }
    }

    /**
     * Not called inside an open modification bracket: it opens its own, and labels it before it
     * opens, because the op-name is captured at the depth 0->1 transition only.
     *
     * @return what {@link LyricChain#commit} returns
     */
    private @Nullable LyricPosition<Line> commitEdit(LyricEdit edit) {
        if (LogUtils.isTracingLyrics(LOG)) {
            logState("commit " + edit);
        }

        var index = position.index();
        var result = new AtomicReference<@Nullable LyricPosition<Line>>();
        position.run().getSong().withModification(
            OpNames.lyricName(openingLyric, edit), () -> result.set(lyricChain.commit(index, edit)));

        logState("commit done");
        return result.get();
    }

    private void advance() {
        advanceTo(neutralWrite(), position.nextSyllableSlot(AtRepeat.CROSS));
    }

    private void retreat() {
        advanceTo(neutralWrite(), position.previousSyllableSlot(AtRepeat.CROSS));
    }

    private void advanceTo(LyricWrite write, @Nullable LyricPosition<Line> target) {
        var edit = new LyricEdit.Write(write);

        if (!mayCommit(edit)) {
            trace("advance: refused, the lyric does not fit");
            return;
        }

        commitEdit(edit);
        openOrDismiss(target);
    }

    /**
     * A neutral commit (Tab, Shift-Tab, Enter, focus loss, a click elsewhere) keeps the syllable
     * end that the editor opened on, edited or not: editing a syllable and pressing Tab must not
     * break its hyphen to the next syllable.
     */
    private LyricWrite neutralWrite() {
        // A carrier holds no text of its own, so it survives only while its stand-in is intact.
        // Text typed over the stand-in makes the element a syllable in its own right.
        var carrier = intactStandInCarrier();

        if (carrier != null) {
            trace("neutralWrite: keeping the {} carrier", carrier.kind());
            return new LyricWrite.Store(carrier);
        }

        var end = openingLyric instanceof Lyric.Syllable syllable ? syllable.end() : SyllableEnd.WORD_END;
        return LyricWrite.syllable(commitSyllable(), end);
    }

    private void openOrDismiss(@Nullable LyricPosition<Line> target) {
        if (LogUtils.isTracingLyrics(LOG)) {
            logState(target != null ? "moving to " + describe(target) : "no target element, dismissing");
        }

        if (target != null) {
            close();
            openOn(score, target, messageCenter);
        } else {
            endEditing();
        }
    }

    private String describe(LyricPosition<Line> target) {
        var index = target.index();
        return target.run() == position.run() ? String.valueOf(index) : index + " on another line";
    }

    private void handleHyphen() {
        var next = position.nextSyllableSlot(AtRepeat.STOP);

        if (next == null) {
            reject("hyphen with no element to hyphenate to");
            return;
        }

        var syllable = commitSyllable();

        if (syllable != null) {
            trace("hyphen: committing syllable as word-continuing, advancing to {}", describe(next));
            advanceTo(LyricWrite.syllable(syllable, SyllableEnd.CONTINUES), next);
            return;
        }

        var edit = new LyricEdit.ContinueWord();

        if (!mayCommit(edit)) {
            return;
        }

        if (commitEdit(edit) == null) {
            reject("lone hyphen with no word before it to continue onto this element");
            return;
        }

        trace("hyphen: the word continues onto this element, advancing to {}", describe(next));
        openOrDismiss(next);
    }

    private boolean isCaretAtEnd() {
        return getCaretPosition() == getText().length();
    }

    private void handleCompound() {
        var syllable = commitSyllable();

        if (syllable == null || !isCaretAtEnd()) {
            reject("compound needs non-empty text with the caret at the end");
            return;
        }

        var next = position.nextSyllableSlot(AtRepeat.STOP);

        if (next == null) {
            reject("compound with no element to join to");
            return;
        }

        trace("compound: committing syllable as compound, advancing to {}", describe(next));
        advanceTo(LyricWrite.syllable(syllable, SyllableEnd.CONTINUES_COMPOUND), next);
    }

    private void handleUnderscore() {
        var syllable = commitSyllable();

        if (syllable == null) {
            trace("underscore: empty editor, extending the chain backward");
            extendChainBackward("no preceding lyric to extend a chain from");
            return;
        }

        if (isEntireTextSelected()) {
            trace("underscore: whole syllable selected, replacing it with a carrier");
            extendChainBackward("no preceding lyric for this element to carry a melisma from");
            return;
        }

        if (getSelectionStart() != getSelectionEnd() || !isCaretAtEnd()) {
            reject("underscore needs either the whole text selected or the caret at the end");
            return;
        }

        startMelismaOnNextElement(syllable);
    }

    private boolean isEntireTextSelected() {
        return getSelectionStart() == 0 && getSelectionEnd() == getText().length();
    }

    private void startMelismaOnNextElement(SyllableText syllable) {
        var edit = new LyricEdit.RunMelismaOn(syllable);

        if (!mayCommit(edit)) {
            return;
        }

        var stop = commitEdit(edit);

        if (stop == null) {
            reject("underscore with no free element to carry the melisma");
            return;
        }

        if (LogUtils.isTracingLyrics(LOG)) {
            logState("startMelismaOnNextElement done, carrier at " + describe(stop));
        }

        openOrDismiss(stop.nextSyllableSlot(AtRepeat.CROSS));
    }

    private void extendChainBackward(String noPredecessorReason) {
        var edit = new LyricEdit.ExtendMelismaBack();

        if (!mayCommit(edit)) {
            return;
        }

        if (commitEdit(edit) == null) {
            reject(noPredecessorReason);
            return;
        }

        logState("extendChainBackward done");
        openOrDismiss(position.nextSyllableSlot(AtRepeat.CROSS));
    }

    /**
     * The editor is open.
     *
     * @return false when the lyric does not fit on the line: the user has seen the alert, nothing
     *     is written, and the editor is still open
     */
    boolean finish() {
        if (commitAndEnd()) {
            return true;
        }

        requestFocusInWindow();
        return false;
    }

    /**
     * @return false when the lyric does not fit on the line: the user has seen the alert, nothing
     *     is written, and the editor is still open
     */
    private boolean commitAndEnd() {
        logState("finish");
        var edit = new LyricEdit.Write(neutralWrite());

        if (!mayCommit(edit)) {
            return false;
        }

        writeAndEnd(edit);
        return true;
    }

    private void writeAndEnd(LyricEdit edit) {
        commitEdit(edit);
        endEditing();
    }

    /**
     * Writes nothing into the song. Call only on the open editor.
     */
    void endEditing() {
        close();
        messageCenter.post(new TextEditingDidChangeNotification(TextEditing.ENDED));
    }

    private void close() {
        Toolkit.getDefaultToolkit().removeAWTEventListener(outsideClickListener);

        // Move focus off the text field before removing it, so the
        // KeyboardFocusManager doesn't retain the detached JTextComponent as focus owner.
        score.requestFocusInWindow();

        score.removeLyricEditor(this);
        repaintHyphenChainPreview();
    }

    /**
     * Repaints the whole line: an unclosed hyphen chain starts left of the editor, outside the
     * bounds the open and close paths repaint.
     */
    private void repaintHyphenChainPreview() {
        lineComponent.repaint();
    }
}
