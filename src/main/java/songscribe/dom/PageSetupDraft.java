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

import songscribe.util.Copyable;

/**
 * A page setup that nothing has judged yet: what a file states, or what the controls of the Page Setup
 * dialog say. Its margins can be ones that no page may have.
 */
public record PageSetupDraft(PaperSize paper, PageMargins margins, MarginMirroring mirroring)
    implements Copyable<PageSetupDraft> {

    public static PageSetupDraft of(PageSetup pageSetup) {
        return new PageSetupDraft(pageSetup.paper(), pageSetup.margins(), pageSetup.mirroring());
    }

    /**
     * The margins must be legal for the paper, by {@link MarginLimits}.
     */
    public PageSetup toPageSetup() {
        return new PageSetup(paper, margins, mirroring);
    }

    @Override
    public PageSetupDraft copy() {
        return this;
    }
}
