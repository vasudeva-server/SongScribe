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
package songscribe.ui.platform;

import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SegmentAllocator;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.util.OptionalDouble;
import java.util.OptionalInt;

import com.formdev.flatlaf.util.SystemInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.util.LengthUnit;

/** The physical facts of the main display. */
public final class MainDisplay {

    private static final Logger LOG = LoggerFactory.getLogger(MainDisplay.class);

    private static final OptionalInt physicalDpi;

    static {
        if (GraphicsEnvironment.isHeadless()) {
            physicalDpi = OptionalInt.empty();
        } else {
            physicalDpi = OptionalInt.of(
                computePhysicalDpi(GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice()));
        }
    }

    private MainDisplay() {}

    /**
     * @return the screen points per physical inch of the main display when the app started, or
     *     empty when there is no display
     */
    public static OptionalInt physicalDpi() {
        return physicalDpi;
    }

    private static int computePhysicalDpi(GraphicsDevice gd) {
        var bounds = gd.getDefaultConfiguration().getBounds();

        if (SystemInfo.isMacOS) {
            var widthMm = macPhysicalWidthMm();

            if (widthMm.isPresent()) {
                var widthInches = widthMm.getAsDouble() / LengthUnit.MILLIMETERS_PER_INCH;
                var computedDpi = (int) Math.round(bounds.width / widthInches);
                LOG.info("Screen: {}x{} px, physical width {} mm, DPI {}",
                    bounds.width, bounds.height, String.format("%.1f", widthMm.getAsDouble()), computedDpi);
                return computedDpi;
            }
        }

        var fallbackDpi = Toolkit.getDefaultToolkit().getScreenResolution();
        LOG.info("Screen: {}x{} px, DPI {} (system fallback)", bounds.width, bounds.height, fallbackDpi);
        return fallbackDpi;
    }

    private static OptionalDouble macPhysicalWidthMm() {
        try (var arena = Arena.ofConfined()) {
            var linker = Linker.nativeLinker();
            var coreGraphics = SymbolLookup.libraryLookup(
                "/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics", arena);

            var mainDisplayId = linker.downcallHandle(
                coreGraphics.find("CGMainDisplayID").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT));

            var cgSizeLayout = MemoryLayout.structLayout(
                ValueLayout.JAVA_DOUBLE.withName("width"),
                ValueLayout.JAVA_DOUBLE.withName("height"));

            var screenSize = linker.downcallHandle(
                coreGraphics.find("CGDisplayScreenSize").orElseThrow(),
                FunctionDescriptor.of(cgSizeLayout, ValueLayout.JAVA_INT));

            var displayId = (int) mainDisplayId.invoke();
            var size = (MemorySegment) screenSize.invoke((SegmentAllocator) arena, displayId);

            // width is the first field of the CGSize struct (offset 0).
            var widthMm = size.get(ValueLayout.JAVA_DOUBLE, 0);
            return widthMm > 0 ? OptionalDouble.of(widthMm) : OptionalDouble.empty();
        } catch (Throwable throwable) {
            LOG.warn("Could not measure the physical width of the main display", throwable);
            return OptionalDouble.empty();
        }
    }
}
