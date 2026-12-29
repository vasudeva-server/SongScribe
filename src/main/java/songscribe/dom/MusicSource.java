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
package songscribe.dom;

import songscribe.Strings;

/**
 * Where the music of a song comes from: a person, or something that is no person, such as
 * "Traditional".
 *
 * <p>The names of the constants are written to MusicXML files. A new name for a constant makes each
 * saved file that holds the old name unreadable.
 */
public enum MusicSource implements CreditSource {
    PERSON(CreditForm.BY, Strings.DIALOG_SONG_SETTINGS_SOURCE_PERSON),
    OTHER(CreditForm.COLON, Strings.DIALOG_SONG_SETTINGS_SOURCE_OTHER);

    private final CreditForm creditForm;
    private final Strings.PlainKey labelKey;

    MusicSource(CreditForm creditForm, Strings.PlainKey labelKey) {
        this.creditForm = creditForm;
        this.labelKey = labelKey;
    }

    @Override
    public CreditForm creditForm() {
        return creditForm;
    }

    @Override
    public ChangeReason.DatedPart datedPart() {
        return ChangeReason.DatedPart.MUSIC;
    }

    @Override
    public String toString() {
        return labelKey.get();
    }
}
