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

package songscribe.ui.component.score;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JPanel;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.font.FontKey;
import songscribe.layout.PageFooter;
import songscribe.layout.PageGeometry;
import songscribe.layout.PageNumbering;
import songscribe.layout.ScorePages;
import songscribe.layout.ScoreTextBlock;
import songscribe.layout.TextBlockKind;
import songscribe.message.MessageCenter;
import songscribe.ui.ViewScale;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.LineHighlights;

/**
 * The content of a score, from the title to the footnotes, on the pages of the song.
 * <p>
 * Ask {@link #pages} about the song as it is now, and {@link #shownPageStack} about what is on the
 * screen. They differ between an edit and the next validation, when the components still have the bounds
 * of the shown pages.
 * <p>
 * It measures the text above and below the staves, and the footer, only in {@link #songDidChange},
 * {@link #allTextsDidChange}, {@link #titlesDidChange}, {@link #lyricsDidChange} and
 * {@link #footnotesDidChange}, so a change of that text shows only after one of these calls.
 */
public class MainPanel extends JPanel {

    private final ScoreView scoreView;

    private PageFooter pageFooter;

    private final LineComponents lineComponents;

    private final Map<TitleKind, TitleComponent> titleComponents = new EnumMap<>(TitleKind.class);

    private final Map<TextBlockKind, TextBlockComponent> textBlockComponents =
        new EnumMap<>(TextBlockKind.class);

    private ScoreTextBlock title;

    private ScoreTextBlock subtitle;

    /** No entry for a kind that the song has no text for. */
    private final Map<TextBlockKind, ScoreTextBlock> textBlocks = new EnumMap<>(TextBlockKind.class);

    /** Null before the first ask. */
    private @Nullable ScorePages heldPages = null;

    private PageStack shownPageStack;

    public MainPanel(ScoreView scoreView, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        setLayout(new ScorePagesLayout(this));
        setOpaque(false);

        lineComponents = new LineComponents(scoreView, this, messageCenter);

        for (var kind : TitleKind.values()) {
            var component = new TitleComponent(scoreView, kind);
            titleComponents.put(kind, component);
            add(component);
        }

        for (var kind : TextBlockKind.values()) {
            var component = new TextBlockComponent(scoreView, ComponentNames.textBlock(kind));
            textBlockComponents.put(kind, component);
            add(component);
        }

        measureTitles();
        measureTextBlocks(TextBlockKind.values());
        measureFooter();
        var geometry = pageGeometry();
        shownPageStack = new PageStack(
            geometry.footerRows(PageNumbering.fromPreference(), 1), geometry, scoreView.getViewScale());
    }

    private PageGeometry pageGeometry() {
        return new PageGeometry(scoreView.getSong().getPageSetup(), pageFooter);
    }

    /** The bounds of a text component can reach into those of a line. */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }

    /** The pages of the song as it is now, which can differ from the pages on the screen. */
    public ScorePages pages() {
        // The lines come first, because a line that is laid out here takes the current metrics.
        var lines = lineComponents.layOutLines();
        var input = new ScorePages.Input(
            lines,
            scoreView.getLyricFontMetrics(),
            title,
            subtitle,
            textBlocks,
            pageGeometry(),
            PageNumbering.fromPreference());
        var held = heldPages;

        // Do not tie the held pages to invalidateLayout: a container that is already invalid gets no
        // further invalidateLayout call, so pages built between two edits would stay. A layout and a
        // measured text are replaced and never mutated, and have no equality but identity, so equal
        // inputs are the same inputs.
        if (held != null && held.areOf(input)) {
            return held;
        }

        var pages = ScorePages.of(input);
        heldPages = pages;

        return pages;
    }

    /** Where {@link #pages} go on the screen at the current zoom, which the next validation shows. */
    public PageStack pageStack() {
        var pages = pages();

        return new PageStack(pages.footerRows(), pages.geometry(), viewScale());
    }

    /** The pages that are on the screen. It is one page before the first layout. */
    public PageStack shownPageStack() {
        return shownPageStack;
    }

    void setShownPageStack(PageStack shownPageStack) {
        this.shownPageStack = shownPageStack;
        scoreView.requestPageStatusRead();
    }

    ViewScale viewScale() {
        return scoreView.getViewScale();
    }

    Map<TitleKind, TitleComponent> titleComponents() {
        return Collections.unmodifiableMap(titleComponents);
    }

    Map<TextBlockKind, TextBlockComponent> textBlockComponents() {
        return Collections.unmodifiableMap(textBlockComponents);
    }

    private void measureTitles() {
        var song = scoreView.getSong();
        title = TitleKind.TITLE.block(song);
        subtitle = TitleKind.SUBTITLE.block(song);
    }

    /** The page number has the lyrics font, because the song states no font for it. */
    private void measureFooter() {
        pageFooter = PageFooter.withNumbersIn(scoreView.getSong().getFonts().getFont(FontKey.LYRICS));
    }

    private void measureTextBlocks(TextBlockKind... kinds) {
        var song = scoreView.getSong();

        for (var kind : kinds) {
            var block = kind.block(song);

            if (block == null) {
                textBlocks.remove(kind);
            } else {
                textBlocks.put(kind, block);
            }
        }
    }

    /** Call after the score view installs a new song. */
    public void songDidChange() {
        measureTitles();
        measureTextBlocks(TextBlockKind.values());
        measureFooter();
        lineComponents.rebuildLineComponents();
    }

    /** The staff lines are not included: call {@link #invalidateLineLayouts()} for them. */
    public void allTextsDidChange() {
        titlesDidChange();
        lyricsDidChange();
        footnotesDidChange();
        measureFooter();
    }

    public void titlesDidChange() {
        measureTitles();
        revalidate();
    }

    public void footnotesDidChange() {
        measureTextBlocks(TextBlockKind.FOOTNOTES);
        revalidate();
    }

    /** The lyrics below the staves and their translation, with its header. */
    public void lyricsDidChange() {
        measureTextBlocks(TextBlockKind.UNDER_LYRICS, TextBlockKind.BANGLA, TextBlockKind.TRANSLATION);
        revalidate();
    }

    /** Call after the song gains or loses a line. */
    public void rebuildLineComponents() {
        lineComponents.rebuildLineComponents();
    }

    public void invalidateLineLayouts() {
        lineComponents.invalidateLineLayouts();
    }

    public void invalidateLineLayouts(Set<Line> lines) {
        lineComponents.invalidateLineLayouts(lines);
    }

    public void invalidateFirstLineLayout() {
        lineComponents.invalidateFirstLineLayout();
    }

    /**
     * @param playing the note that plays, or null when no note plays
     */
    public void setPlayingNote(LineHighlights.@Nullable Playing playing) {
        lineComponents.setPlayingNote(playing);
    }

    /**
     * @return null when no component was built for the line, as for a line that left the song
     */
    public @Nullable LineComponent findLineComponent(Line line) {
        return lineComponents.findLineComponent(line);
    }

    List<LineComponent> getLineComponents() {
        return lineComponents.getLineComponents();
    }
}
