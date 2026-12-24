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

import java.util.function.UnaryOperator;

/**
 * What {@link OtherValueDialog} asks for: its wording, and which text is a value. The wording is
 * <strong>resolved display text</strong>, not {@link songscribe.Strings} keys.
 *
 * @param normalizer gives the value as the combo's owner stores it, and {@code ""} for text that is
 *                   no value
 */
record OtherValuePrompt(String title, String label, UnaryOperator<String> normalizer) {}
