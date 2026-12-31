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
package songscribe.ui.action;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import javax.swing.KeyStroke;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.OptionDialogs;
import songscribe.ui.Output;
import songscribe.ui.ScorePrintable;
import songscribe.ui.UIUtils;
import songscribe.ui.dialog.PrintingWindow;

/**
 * The Print command.
 */
public final class PrintAction extends UIAction {

    private static final Logger LOG = LoggerFactory.getLogger(PrintAction.class);

    public static PrintAction createAction(ActionContext context) {
        return new PrintAction(context);
    }

    private PrintAction(ActionContext context) {
        super(
            context,
            ActionPresentation.named(Strings.ACTION_FILE_PRINT.get())
                .withCommand("print-document")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_P, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.OPENS_DIALOG)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        var scoreView = getScoreView();

        if (!scoreView.confirmOutput(Output.PRINT)) {
            return;
        }

        var printerJob = PrinterJob.getPrinterJob();
        printerJob.setJobName(scoreView.getSong().getMetadata().title().text());
        printerJob.setPageable(new ScorePrintable(scoreView.pages()));

        if (!printerJob.printDialog()) {
            return;
        }

        try {
            PrintingWindow.show(getMainFrame(), printerJob::print);
        } catch (PrinterException exception) {
            LOG.error("Could not print '{}'", printerJob.getJobName(), exception);
            OptionDialogs.showErrorMessage(
                getMainFrame(), Strings.ALERT_TITLE_PRINT, LocalizedMessage.of(Strings.ALERT_PRINT_FAILED));
        }
    }
}
