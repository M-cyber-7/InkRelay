package com.boox.server.injector.windows;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinUser.MONITORINFOEX;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Windows Ink uses physical pixels across the virtual desktop. */
public final class WindowsDisplays {
    private WindowsDisplays() {}

    public record Display(String name, Rectangle bounds) {}

    public static List<Display> monitors() {
        return withPhysicalPixels(() -> {
            List<Display> displays = new ArrayList<>();
            User32.INSTANCE.EnumDisplayMonitors(null, null, (monitor, dc, rect, data) -> {
                MONITORINFOEX info = new MONITORINFOEX();
                if (User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) {
                    Display display = new Display(Native.toString(info.szDevice), info.rcMonitor.toRectangle());
                    displays.add((info.dwFlags & 1) != 0 ? 0 : displays.size(), display);
                }
                return 1;
            }, null);
            return displays;
        });
    }

    public static Rectangle desktopBounds() {
        return withPhysicalPixels(() -> {
            User32Ext user32 = User32Ext.INSTANCE;
            return new Rectangle(user32.GetSystemMetrics(76), user32.GetSystemMetrics(77),
                    user32.GetSystemMetrics(78), user32.GetSystemMetrics(79));
        });
    }

    private static <T> T withPhysicalPixels(Supplier<T> operation) {
        User32Ext user32 = User32Ext.INSTANCE;
        Pointer previous = user32.SetThreadDpiAwarenessContext(Pointer.createConstant(-4L));
        try {
            return operation.get();
        } finally {
            if (previous != null) {
                user32.SetThreadDpiAwarenessContext(previous);
            }
        }
    }
}
