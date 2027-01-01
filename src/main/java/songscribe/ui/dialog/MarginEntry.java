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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.MarginLimits;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginName;
import songscribe.dom.MarginPosition;
import songscribe.dom.Ss;
import songscribe.ui.LocalizedMessage;

/**
 * What a text in the field of one margin says, apart from what the page permits.
 *
 * @param populated the margin that the field was given, which is at least its least value
 */
record MarginEntry(MarginPosition position, MarginMirroring mirroring, Ss populated, DisplayLength display) {

    MarginEntry withPopulated(Ss margin) {
        return new MarginEntry(position, mirroring, margin, display);
    }

    MarginEntry withMirroring(MarginMirroring newMirroring) {
        return new MarginEntry(position, newMirroring, populated, display);
    }

    private MarginName name() {
        return MarginName.of(position, mirroring);
    }

    String labelText() {
        var key = switch (name()) {
            case TOP -> Strings.DIALOG_PAGE_SETUP_TOP;
            case BOTTOM -> Strings.DIALOG_PAGE_SETUP_BOTTOM;
            case LEFT -> Strings.DIALOG_PAGE_SETUP_LEFT;
            case RIGHT -> Strings.DIALOG_PAGE_SETUP_RIGHT;
            case INSIDE -> Strings.DIALOG_PAGE_SETUP_INSIDE;
            case OUTSIDE -> Strings.DIALOG_PAGE_SETUP_OUTSIDE;
        };

        return key.get();
    }

    String shownText() {
        return display.format(populated);
    }

    /**
     * @return the margin that the text says, or {@code null} when it is no length or is below the
     *     least value. The text that the field was given says {@link #populated} itself and not the
     *     rounded length, so that a margin at its least value is accepted although its text can be
     *     rounded below it, and an OK on an untouched dialog writes nothing
     */
    @Nullable Ss marginOf(String text) {
        if (text.equals(shownText())) {
            return populated;
        }

        var typed = display.parse(text);

        return typed != null && typed.isAtLeast(MarginLimits.least(position)) ? typed : null;
    }

    /**
     * @param refused a text for which {@link #marginOf} answers {@code null}
     */
    LocalizedMessage alertMessage(String refused) {
        if (display.parse(refused) == null) {
            return LocalizedMessage.of(Strings.ALERT_PAGE_SETUP_MARGIN_NO_LENGTH);
        }

        var key = switch (name()) {
            case TOP -> Strings.ALERT_PAGE_SETUP_MARGIN_TOP;
            case BOTTOM -> Strings.ALERT_PAGE_SETUP_MARGIN_BOTTOM;
            case LEFT -> Strings.ALERT_PAGE_SETUP_MARGIN_LEFT;
            case RIGHT -> Strings.ALERT_PAGE_SETUP_MARGIN_RIGHT;
            case INSIDE -> Strings.ALERT_PAGE_SETUP_MARGIN_INSIDE;
            case OUTSIDE -> Strings.ALERT_PAGE_SETUP_MARGIN_OUTSIDE;
        };

        return display.limitMessage(key, MarginLimits.least(position));
    }
}
