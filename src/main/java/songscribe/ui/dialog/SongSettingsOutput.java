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

import java.awt.Font;
import java.util.Map;
import java.util.Set;

import songscribe.dom.SongMetadata;
import songscribe.font.FontKey;

/**
 * What {@code SongSettingsDialog} says when OK is pressed — the answering half of
 * {@link SongSettingsInput}.
 *
 * <p><strong>Producible from any state the controls can reach.</strong> Whether the values may
 * be committed is {@link DialogOps#validate()}'s question.
 */
public record SongSettingsOutput(SongMetadata metadata, EditedFonts fonts) {

    /**
     * One font for each role that the dialog edits. Immutable.
     *
     * @param byRole holds exactly the roles of {@link #ROLES}
     */
    public record EditedFonts(Map<FontKey, Font> byRole) {

        static final Set<FontKey> ROLES = Set.of(
            FontKey.TITLE,
            FontKey.SUBTITLE,
            FontKey.ATTRIBUTION,
            FontKey.SUB_ATTRIBUTION,
            FontKey.LYRICS,
            FontKey.ANNOTATION
        );

        public EditedFonts {
            if (!byRole.keySet().equals(ROLES)) {
                throw new IllegalArgumentException("Not the edited font roles: " + byRole.keySet());
            }

            byRole = Map.copyOf(byRole);
        }

        /**
         * @param role one of {@link #ROLES}
         */
        Font getFont(FontKey role) {
            var font = byRole.get(role);

            if (font == null) {
                throw new IllegalArgumentException("Not an edited font role: " + role);
            }

            return font;
        }
    }
}
