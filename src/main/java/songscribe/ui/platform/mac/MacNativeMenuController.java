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

package songscribe.ui.platform.mac;

import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.List;

import net.engio.mbassy.listener.Handler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.message.MessageSubscription;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction.AppMenuAction;

/**
 * Disables native macOS application menu items while a blocking dialog is
 * visible.
 * <p>
 * The About and Preferences handlers bypass the Swing action system, so disabling the
 * corresponding {@code UIAction} has no effect on the native menu.
 * <p>
 * Each managed {@code NSMenuItem} is {@code -retain}ed and never released: the controller lives
 * for the process, so the OS reclaims the retains at exit.
 */
public class MacNativeMenuController {

    private static final Logger LOG = LoggerFactory.getLogger(MacNativeMenuController.class);

    // The application menu is always the first item of the main menu bar.
    private static final long APP_MENU_INDEX = 0;

    private final List<MemorySegment> managedItems;

    public MacNativeMenuController(Actions actions) {
        var titlePrefixes = actions.getAppMenuActions()
            .stream()
            .map(AppMenuAction::getNativeMenuTitle)
            .toList();
        managedItems = discoverNativeItems(titlePrefixes);
        MessageSubscription.addProcessListener(this);
    }

    @Handler()
    public void dialogVisibilityDidChange(DialogVisibilityDidChangeNotification notification) {
        var enabled = notification.dialogs() == Dialogs.NONE_ON_SCREEN;

        ObjC.onMainThread(() -> {
            var setEnabled = ObjC.selector("setEnabled:");

            for (var item : managedItems) {
                ObjC.msgSendVoid(item, setEnabled, enabled);
            }
        });
    }

    private static List<MemorySegment> discoverNativeItems(List<String> titlePrefixes) {
        try {
            return ObjC.onMainThread(() -> collectManagedItems(titlePrefixes));
        } catch (Throwable e) {
            LOG.warn("Failed to discover native app menu items", e);
            return List.of();
        }
    }

    private static List<MemorySegment> collectManagedItems(List<String> titlePrefixes) {
        var items = new ArrayList<MemorySegment>();

        var app = ObjC.msgSend(ObjC.objcClass("NSApplication"), ObjC.selector("sharedApplication"));
        var mainMenu = ObjC.msgSend(app, ObjC.selector("mainMenu"));
        var appMenuItem = ObjC.msgSend(mainMenu, ObjC.selector("itemAtIndex:"), APP_MENU_INDEX);

        if (!ObjC.msgSendBoolean(appMenuItem, ObjC.selector("hasSubmenu"))) {
            LOG.warn("macOS app menu has no submenu — no native items will be managed");
            return items;
        }

        var appMenu = ObjC.msgSend(appMenuItem, ObjC.selector("submenu"));
        ObjC.msgSendVoid(appMenu, ObjC.selector("setAutoenablesItems:"), false);
        var itemCount = ObjC.msgSendLong(appMenu, ObjC.selector("numberOfItems"));

        var itemAtIndex = ObjC.selector("itemAtIndex:");
        var titleSelector = ObjC.selector("title");

        for (var titlePrefix : titlePrefixes) {
            var matched = false;

            for (var i = 0L; i < itemCount; i++) {
                var item = ObjC.msgSend(appMenu, itemAtIndex, i);
                var title = ObjC.nsStringToJava(ObjC.msgSend(item, titleSelector));

                if (title != null && title.startsWith(titlePrefix)) {
                    // Retain so the pointer outlives this autorelease pool and stays
                    // valid across runloop ticks; -retain returns the same id.
                    items.add(ObjC.msgSend(item, ObjC.selector("retain")));
                    matched = true;
                    break;
                }
            }

            if (!matched) {
                LOG.warn("No native menu item matched prefix '{}' — it will not be managed", titlePrefix);
            }
        }

        return items;
    }
}
