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
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.checks.TestName;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Edits one tempo: the song's own, or a tempo change on an element.
 */
@TestName("tempo")
public class TempoDialog extends MarkDialog<Tempo> {

    public static final String TEMPO_TYPE_COMBO = TempoSection.TEMPO_TYPE_COMBO;
    public static final String TEMPO_SPINNER = TempoSection.TEMPO_SPINNER;
    public static final String TEMPO_DESCRIPTION_COMBO = TempoSection.TEMPO_DESCRIPTION_COMBO;
    public static final String TEMPO_SHOW_ONLY_DESCRIPTION = TempoSection.TEMPO_SHOW_ONLY_DESCRIPTION;

    /**
     * Which tempo the dialog edits. A description relative to the tempo before it, such as
     * "Slower", is offered only for a tempo change.
     */
    public enum Subject {
        SONG(Strings.DIALOG_TEMPO_TITLE, List.of(ConfList.TEMPOS)),
        CHANGE(Strings.DIALOG_TEMPO_CHANGE_TITLE, List.of(ConfList.TEMPO_CHANGES, ConfList.TEMPOS));

        private final Strings.PlainKey titleKey;
        private final List<ConfList> descriptionLists;

        Subject(Strings.PlainKey titleKey, List<ConfList> descriptionLists) {
            this.titleKey = titleKey;
            this.descriptionLists = descriptionLists;
        }

        private List<String> descriptions() {
            return descriptionLists.stream().flatMap(list -> list.read().stream()).toList();
        }
    }

    private final TempoSection tempoSection;

    public TempoDialog(
        MainFrame mainFrame,
        MessageCenter messageCenter,
        Subject subject,
        DialogOps<? extends @Nullable Tempo, Tempo> ops
    ) {
        super(mainFrame, subject.titleKey.get(), ops);

        var descriptions = new OtherValueComboBox.Choices(subject.descriptions(), descriptionPrompt());
        tempoSection = new TempoSection(mainFrame, messageCenter, descriptions, bindings());
        contentPanel.add(BorderLayout.CENTER, tempoSection);
    }

    private static OtherValuePrompt descriptionPrompt() {
        return new OtherValuePrompt(
            Strings.DIALOG_TEMPO_TITLE.get(),
            Strings.LABEL_TEMPO_OTHER_PROMPT.get(),
            TempoMarking.DESCRIPTION_RULE::clean
        );
    }

    @Override
    protected void populate(@Nullable Tempo existingChange) {
        tempoSection.setTempo(existingChange != null ? existingChange : Tempo.DEFAULT);
    }

    @Override
    protected Tempo gather() {
        return tempoSection.getTempo();
    }
}
