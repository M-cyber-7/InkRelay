package com.boox.server.injector.windows;

import com.boox.server.injector.InputInjector;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.awt.Rectangle;

import static com.boox.server.injector.windows.WindowsConstants.*;

public class WindowsSyntheticPointerInjector implements InputInjector {
    private final User32Ext user32 = User32Ext.INSTANCE;
    private final Pointer device;
    private final Rectangle monitor;
    private final Rectangle desktop;
    private final boolean pressureEnabled;
    private final POINTER_TYPE_INFO input = new POINTER_TYPE_INFO();
    private final POINTER_PEN_INFO pen = input.data.penInfo;
    private boolean inRange;
    private boolean touching;
    private volatile String error;

    public WindowsSyntheticPointerInjector(Rectangle monitor, boolean pressureEnabled) {
        this.monitor = new Rectangle(monitor);
        this.desktop = WindowsDisplays.desktopBounds();
        this.pressureEnabled = pressureEnabled;
        device = user32.CreateSyntheticPointerDevice(PT_PEN, 1, 3); // POINTER_FEEDBACK_NONE
        if (device == null) {
            throw new IllegalStateException("Could not create a Windows Ink pen (Windows error "
                    + Native.getLastError() + ").");
        }
        pen.pointerInfo.pointerType = PT_PEN;
        pen.pointerInfo.pointerId = 1;
    }

    @Override
    public void injectEvent(int action, float x, float y, float pressure, int buttons, int tool) {
        if (!inRange && (action == ACTION_UP || action == ACTION_HOVER_EXIT)) {
            return;
        }

        int pixelX = monitor.x - desktop.x + Math.round(x * (monitor.width - 1));
        int pixelY = monitor.y - desktop.y + Math.round(y * (monitor.height - 1));
        boolean nextTouch = action == ACTION_DOWN || action == ACTION_MOVE;
        boolean nextRange = action != ACTION_HOVER_EXIT;
        int flags = nextRange ? POINTER_FLAG_INRANGE : 0;
        if (nextTouch) {
            flags |= POINTER_FLAG_INCONTACT | POINTER_FLAG_FIRSTBUTTON
                    | (touching ? POINTER_FLAG_UPDATE : POINTER_FLAG_DOWN);
        } else if (touching) {
            flags |= POINTER_FLAG_UP;
            // Finish a stroke at its last accepted contact position.
            pixelX = pen.pointerInfo.ptPixelLocation.x;
            pixelY = pen.pointerInfo.ptPixelLocation.y;
        } else {
            flags |= POINTER_FLAG_UPDATE;
        }

        int force = nextTouch ? (pressureEnabled ? Math.round(pressure * MAX_PEN_PRESSURE)
                : MAX_PEN_PRESSURE) : 0;
        int penFlags = tool == TOOL_ERASER ? PEN_FLAG_INVERTED | PEN_FLAG_ERASER : 0;
        if ((buttons & 1) != 0 && nextRange) {
            penFlags |= PEN_FLAG_BARREL;
        }
        send(flags, pixelX, pixelY, penFlags, force, nextRange, nextTouch);
    }

    private void send(int flags, int x, int y, int penFlags, int pressure,
                      boolean nextRange, boolean nextTouch) {
        POINT location = pen.pointerInfo.ptPixelLocation;
        int previousX = location.x;
        int previousY = location.y;
        location.x = x;
        location.y = y;
        pen.pointerInfo.pointerFlags = flags;
        pen.penMask = PEN_MASK_PRESSURE;
        pen.penFlags = penFlags;
        pen.pressure = pressure;

        if (user32.InjectSyntheticPointerInput(device, input, 1)) {
            inRange = nextRange;
            touching = nextTouch;
        } else {
            int code = Native.getLastError();
            location.x = previousX;
            location.y = previousY;
            String message = "Windows Ink injection failed (error " + code + ").";
            if (!message.equals(error)) {
                System.err.println(message + " Pointer flags: 0x" + Integer.toHexString(flags));
            }
            error = message;
        }
    }

    @Override
    public String getInputError() {
        return error;
    }

    @Override
    public void reset() {
        if (inRange) {
            POINT location = pen.pointerInfo.ptPixelLocation;
            send(touching ? POINTER_FLAG_UP : POINTER_FLAG_UPDATE,
                    location.x, location.y, pen.penFlags, 0, false, false);
        }
    }

    @Override
    public void close() {
        try {
            reset();
        } finally {
            user32.DestroySyntheticPointerDevice(device);
        }
    }
}
