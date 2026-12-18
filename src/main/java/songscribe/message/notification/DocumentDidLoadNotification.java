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

import songscribe.dom.ChangeReport;

/**
 * The notification that a document was installed as the one being edited, whether opened, new or
 * reverted. The report holds what the load changed on its own, and is empty for a new document.
 */
public final class DocumentDidLoadNotification extends LintInputsDidChangeNotification {

    private final ChangeReport report;

    public DocumentDidLoadNotification(ChangeReport report) {
        this.report = report;
    }

    public ChangeReport getReport() {
        return report;
    }
}
