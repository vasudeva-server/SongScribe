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

package songscribe.message.notification;

import songscribe.message.Message;

/**
 * The notification that a lint input changed: a song that an edit, an undo or a redo changed, a
 * document that was installed as the one being edited, or the active script. A lint report stays
 * current until one of its subtypes is posted, so a new kind of lint input needs a subtype.
 */
public abstract sealed class LintInputsDidChangeNotification extends Message
    permits SongDidChangeNotification, DocumentDidLoadNotification, ActiveScriptDidChangeNotification {
}
