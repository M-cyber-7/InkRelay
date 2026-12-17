package com.boox.server.injector.windows;

import com.boox.server.injector.InputInjector;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.LONG;
import com.sun.jna.platform.win32.WinUser.INPUT;

import java.awt.Rectangle;

/** Optional mouse-only output for Windows programs that require mouse input. */
public final class WindowsMouseInjector implements InputInjector {
    private static final int MOUSE_MOVE = 0x0001;
    private static final int LEFT_DOWN = 0x0002;
    private static final int LEFT_UP = 0x0004;
    private static final int VIRTUAL_DESKTOP = 0x4000;
    private static final int ABSOLUTE = 0x8000;

    private final Rectangle monitor;
    private final Rectangle desktop = WindowsDisplays.desktopBounds();
    private final INPUT[] input = (INPUT[]) new INPUT().toArray(1);
    private boolean touching;
    private volatile String error;

    public WindowsMouseInjector(Rectangle monitor) {
        this.monitor = new Rectangle(monitor);
        input[0].type = new DWORD(INPUT.INPUT_MOUSE);
        input[0].input.setType("mi");
    }

    @Override
    public void injectEvent(int action, float x, float y, float pressure, int buttons, int tool) {
        boolean nextTouch = action == ACTION_DOWN || action == ACTION_MOVE;
        boolean exit = action == ACTION_HOVER_EXIT;
        if (exit && !touching) {
            return;
        }

        int flags = 0;
        if (!exit) {
            double pixelX = monitor.x - desktop.x + x * (monitor.width - 1);
            double pixelY = monitor.y - desktop.y + y * (monitor.height - 1);
            input[0].input.mi.dx = new LONG(normalize(pixelX, desktop.width));
            input[0].input.mi.dy = new LONG(normalize(pixelY, desktop.height));
            flags = MOUSE_MOVE | ABSOLUTE | VIRTUAL_DESKTOP;
        }
        if (touching != nextTouch) {
            flags |= nextTouch ? LEFT_DOWN : LEFT_UP;
        }
        if (send(flags)) {
            touching = nextTouch;
        }
    }

    private static long normalize(double pixel, int dimension) {
        return Math.max(0L, Math.min(65535L, Math.round((pixel + 0.5) * 65536 / Math.max(1, dimension))));
    }

    private boolean send(int flags) {
        input[0].input.mi.dwFlags = new DWORD(flags);
        if (User32.INSTANCE.SendInput(new DWORD(1), input, input[0].size()).intValue() == 1) {
            return true;
        }
        error = "Windows mouse injection failed (error " + Native.getLastError() + ").";
        return false;
    }

    @Override
    public String getInputError() {
        return error;
    }

    @Override
    public void reset() {
        if (touching && send(LEFT_UP)) {
            touching = false;
        }
    }

    @Override
    public void close() {
        reset();
    }
}

