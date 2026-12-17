package com.boox.server.injector.linux;

import com.boox.server.injector.InputInjector;
import com.sun.jna.Pointer;

import static com.boox.server.injector.linux.LinuxConstants.*;

/**
 * Linux Input Injector — creates a virtual Wacom-like tablet via /dev/uinput.
 *
 * This injector works on both X11 and Wayland because it creates a real evdev
 * device in the kernel input subsystem. The compositor (GNOME, KDE, Sway, etc.)
 * sees it as a native tablet device with pressure support.
 *
 * Device setup sequence:
 *   1. Open /dev/uinput (O_WRONLY | O_NONBLOCK)
 *   2. Enable event types (EV_KEY, EV_ABS) via UI_SET_EVBIT ioctl
 *   3. Enable specific keys (BTN_TOUCH, BTN_TOOL_PEN, BTN_STYLUS) via UI_SET_KEYBIT
 *   4. Enable absolute axes (ABS_X, ABS_Y, ABS_PRESSURE) via UI_SET_ABSBIT
 *   5. Configure each axis range via UI_ABS_SETUP ioctl
 *   6. Set device identity (name, vendor/product) via UI_DEV_SETUP ioctl
 *   7. Create the device via UI_DEV_CREATE ioctl
 *
 * Event injection:
 *   Write input_event structs to the fd:
 *   - BTN_TOOL_PEN + BTN_TOUCH for pen down/up state
 *   - ABS_X, ABS_Y, ABS_PRESSURE for position and pressure
 *   - EV_SYN/SYN_REPORT to commit each event frame
 *
 * Requires: User must have write access to /dev/uinput.
 *   - Either run as root, OR
 *   - Add user to the 'input' group: sudo usermod -aG input $USER
 *   - Set udev rule: KERNEL=="uinput", MODE="0660", GROUP="input"
 */
public class LinuxUInputInjector implements InputInjector {

    private static final String UINPUT_PATH = "/dev/uinput";
    private static final String DEVICE_NAME = "Virtual Boox Tablet";

    private final CLib clib;
    private final int fd;
    private final InputEvent event;
    private final int monitorWidth;
    private final int monitorHeight;

    // Track pen state for proper event sequencing
    private boolean penInContact = false;
    private boolean penInRange = false;
    private boolean lastEraserMode = false;

    public LinuxUInputInjector(int monitorX, int monitorY, int monitorWidth, int monitorHeight) {
        this.clib = CLib.INSTANCE;
        this.monitorWidth = monitorWidth;
        this.monitorHeight = monitorHeight;

        // Allocate a reusable InputEvent structure (avoids per-event allocation)
        this.event = new InputEvent();

        // Step 1: Open /dev/uinput
        System.out.println("[uinput] Opening " + UINPUT_PATH);
        fd = clib.open(UINPUT_PATH, O_WRONLY | O_NONBLOCK);
        if (fd < 0) {
            throw new RuntimeException(
                    "Failed to open " + UINPUT_PATH + " (fd=" + fd + "). " +
                    "Make sure you have write permission. " +
                    "Try: sudo chmod 666 /dev/uinput  OR  run as root");
        }
        System.out.println("[uinput] Opened fd=" + fd);

        try {
            setupDevice();
        } catch (Exception e) {
            clib.close(fd);
            throw e;
        }
    }

    /**
     * Configure and create the virtual uinput device.
     */
    private void setupDevice() {
        // Step 2: Enable event types
        System.out.println("[uinput] Enabling event types...");
        ioctlOrDie(UI_SET_EVBIT, EV_KEY, "UI_SET_EVBIT(EV_KEY)");
        ioctlOrDie(UI_SET_EVBIT, EV_ABS, "UI_SET_EVBIT(EV_ABS)");

        // Step 3: Enable key/button codes
        System.out.println("[uinput] Enabling button codes...");
        ioctlOrDie(UI_SET_KEYBIT, BTN_TOUCH, "UI_SET_KEYBIT(BTN_TOUCH)");
        ioctlOrDie(UI_SET_KEYBIT, BTN_TOOL_PEN, "UI_SET_KEYBIT(BTN_TOOL_PEN)");
        ioctlOrDie(UI_SET_KEYBIT, BTN_TOOL_RUBBER, "UI_SET_KEYBIT(BTN_TOOL_RUBBER)");
        ioctlOrDie(UI_SET_KEYBIT, BTN_STYLUS, "UI_SET_KEYBIT(BTN_STYLUS)");
        ioctlOrDie(UI_SET_KEYBIT, BTN_STYLUS2, "UI_SET_KEYBIT(BTN_STYLUS2)");

        // Step 4: Enable absolute axes
        System.out.println("[uinput] Enabling absolute axes...");
        ioctlOrDie(UI_SET_ABSBIT, ABS_X, "UI_SET_ABSBIT(ABS_X)");
        ioctlOrDie(UI_SET_ABSBIT, ABS_Y, "UI_SET_ABSBIT(ABS_Y)");
        ioctlOrDie(UI_SET_ABSBIT, ABS_PRESSURE, "UI_SET_ABSBIT(ABS_PRESSURE)");

        // Step 5: Configure absolute axis ranges via UI_ABS_SETUP
        System.out.println("[uinput] Configuring axis ranges...");
        setupAbsAxis(ABS_X, 0, MAX_ABS_X, 0, 0, 100);
        setupAbsAxis(ABS_Y, 0, MAX_ABS_Y, 0, 0, 100);
        setupAbsAxis(ABS_PRESSURE, 0, MAX_ABS_PRESSURE, 0, 0, 0);

        // Step 6: Set device identity via UI_DEV_SETUP
        System.out.println("[uinput] Setting device identity...");
        UInputSetup setup = new UInputSetup();
        setup.id.bustype = BUS_VIRTUAL;
        setup.id.vendor = 0x1234;
        setup.id.product = (short) 0xBEEF;
        setup.id.version = 1;
        setup.setName(DEVICE_NAME);
        setup.ff_effects_max = 0;
        setup.write();  // Flush JNA struct to native memory

        int ret = clib.ioctl(fd, UI_DEV_SETUP, setup.getPointer());
        if (ret < 0) {
            throw new RuntimeException("UI_DEV_SETUP failed (ret=" + ret + ")");
        }

        // Step 7: Create the device
        System.out.println("[uinput] Creating virtual device...");
        ret = clib.ioctl(fd, UI_DEV_CREATE, 0);
        if (ret < 0) {
            throw new RuntimeException("UI_DEV_CREATE failed (ret=" + ret + ")");
        }

        System.out.println("[uinput] Virtual tablet '" + DEVICE_NAME + "' created successfully!");
        System.out.println("[uinput] Axes: X=[0," + MAX_ABS_X + "] Y=[0," + MAX_ABS_Y +
                "] Pressure=[0," + MAX_ABS_PRESSURE + "]");

        // Give the kernel a moment to register the device
        try { Thread.sleep(500); } catch (InterruptedException ignored) {}
    }

    /**
     * Configure a single absolute axis via UI_ABS_SETUP ioctl.
     */
    private void setupAbsAxis(int code, int min, int max, int fuzz, int flat, int resolution) {
        UInputAbsSetup absSetup = new UInputAbsSetup();
        absSetup.code = (short) code;
        absSetup.padding = 0;
        absSetup.absinfo.value = 0;
        absSetup.absinfo.minimum = min;
        absSetup.absinfo.maximum = max;
        absSetup.absinfo.fuzz = fuzz;
        absSetup.absinfo.flat = flat;
        absSetup.absinfo.resolution = resolution;
        absSetup.write();

        int ret = clib.ioctl(fd, UI_ABS_SETUP, absSetup.getPointer());
        if (ret < 0) {
            throw new RuntimeException("UI_ABS_SETUP failed for axis " + code + " (ret=" + ret + ")");
        }
    }

    /**
     * Inject a stylus event into the virtual device.
     *
     * Maps normalized coordinates to the device's absolute axis range,
     * handles pen down/up transitions with proper BTN_TOUCH and BTN_TOOL_PEN
     * events, and always commits with a SYN_REPORT.
     */
    @Override
    public void injectEvent(int action, float x, float y, float pressure,
                            int buttons, int tool) {
        // Map normalized 0.0–1.0 to device axis range
        int absX = Math.round(x * MAX_ABS_X);
        int absY = Math.round(y * MAX_ABS_Y);
        int absPressure = Math.round(pressure * MAX_ABS_PRESSURE);

        // Clamp to valid range
        absX = Math.max(0, Math.min(MAX_ABS_X, absX));
        absY = Math.max(0, Math.min(MAX_ABS_Y, absY));
        absPressure = Math.max(0, Math.min(MAX_ABS_PRESSURE, absPressure));

        boolean isEraser = (tool == TOOL_ERASER);

        switch (action) {
            case ACTION_DOWN:
                // Pen entered contact
                if (!penInRange) {
                    emitToolEvent(isEraser, true);
                    penInRange = true;
                }
                if (!penInContact) {
                    writeEvent(EV_KEY, BTN_TOUCH, 1);
                    penInContact = true;
                }
                writeEvent(EV_ABS, ABS_X, absX);
                writeEvent(EV_ABS, ABS_Y, absY);
                writeEvent(EV_ABS, ABS_PRESSURE, absPressure);
                writeButtonState(buttons);
                writeSync();
                break;

            case ACTION_MOVE:
                // Pen moving in contact
                writeEvent(EV_ABS, ABS_X, absX);
                writeEvent(EV_ABS, ABS_Y, absY);
                writeEvent(EV_ABS, ABS_PRESSURE, absPressure);
                writeButtonState(buttons);
                writeSync();
                break;

            case ACTION_UP:
                // Pen lifted
                writeEvent(EV_ABS, ABS_PRESSURE, 0);
                writeEvent(EV_KEY, BTN_TOUCH, 0);
                penInContact = false;
                writeButtonState(0); // Release all buttons on up
                writeSync();
                break;

            case ACTION_HOVER_ENTER:
                // Pen entered proximity (not touching)
                if (!penInRange) {
                    emitToolEvent(isEraser, true);
                    penInRange = true;
                }
                writeEvent(EV_ABS, ABS_X, absX);
                writeEvent(EV_ABS, ABS_Y, absY);
                writeEvent(EV_ABS, ABS_PRESSURE, 0);
                writeSync();
                break;

            case ACTION_HOVER_MOVE:
                // Pen hovering (moving in proximity)
                if (!penInRange) {
                    emitToolEvent(isEraser, true);
                    penInRange = true;
                }
                writeEvent(EV_ABS, ABS_X, absX);
                writeEvent(EV_ABS, ABS_Y, absY);
                writeEvent(EV_ABS, ABS_PRESSURE, 0);
                writeSync();
                break;

            case ACTION_HOVER_EXIT:
                writeButtonState(0);
                // Pen left proximity
                if (penInContact) {
                    writeEvent(EV_ABS, ABS_PRESSURE, 0);
                    writeEvent(EV_KEY, BTN_TOUCH, 0);
                    penInContact = false;
                }
                emitToolEvent(lastEraserMode, false);
                penInRange = false;
                writeSync();
                break;
        }
    }

    /**
     * Emit tool type events (BTN_TOOL_PEN / BTN_TOOL_RUBBER).
     * Only one should be active at a time. If we're switching from pen
     * to eraser (or vice versa), we release the old tool first.
     */
    private void emitToolEvent(boolean isEraser, boolean entering) {
        if (entering) {
            // If switching tool types, release the previous one
            if (penInRange && isEraser != lastEraserMode) {
                writeEvent(EV_KEY, lastEraserMode ? BTN_TOOL_RUBBER : BTN_TOOL_PEN, 0);
            }
            writeEvent(EV_KEY, isEraser ? BTN_TOOL_RUBBER : BTN_TOOL_PEN, 1);
            lastEraserMode = isEraser;
        } else {
            writeEvent(EV_KEY, lastEraserMode ? BTN_TOOL_RUBBER : BTN_TOOL_PEN, 0);
        }
    }

    /**
     * Emit stylus button state events.
     */
    private void writeButtonState(int buttons) {
        writeEvent(EV_KEY, BTN_STYLUS, (buttons & 1) != 0 ? 1 : 0);
        writeEvent(EV_KEY, BTN_STYLUS2, (buttons & 2) != 0 ? 1 : 0);
    }

    /**
     * Write a single input_event to the uinput file descriptor.
     */
    private void writeEvent(int type, int code, int value) {
        event.set(type, code, value);
        event.write(); // Flush JNA struct to native memory

        int written = clib.write(fd, event.getPointer(), event.size());
        if (written < 0) {
            System.err.println("[uinput] Write failed: type=" + type +
                    " code=" + code + " value=" + value);
        }
    }

    /**
     * Write a SYN_REPORT event to commit the current event frame.
     */
    private void writeSync() {
        writeEvent(EV_SYN, SYN_REPORT, 0);
    }

    /**
     * Convenience wrapper for ioctl with error checking.
     */
    private void ioctlOrDie(long request, int value, String name) {
        int ret = clib.ioctl(fd, request, value);
        if (ret < 0) {
            throw new RuntimeException("ioctl " + name + " failed (ret=" + ret + ")");
        }
    }

    @Override
    public void reset() {
        if (penInRange || penInContact) {
            injectEvent(ACTION_HOVER_EXIT, 0, 0, 0, 0, TOOL_PEN);
        }
    }

    /**
     * Destroy the virtual device and close the file descriptor.
     */
    @Override
    public void close() {
        System.out.println("[uinput] Destroying virtual device...");
        try {
            // Send pen up if still in contact
            if (penInContact) {
                writeEvent(EV_ABS, ABS_PRESSURE, 0);
                writeEvent(EV_KEY, BTN_TOUCH, 0);
                writeSync();
            }
            if (penInRange) {
                emitToolEvent(lastEraserMode, false);
                writeSync();
            }

            clib.ioctl(fd, UI_DEV_DESTROY, 0);
        } catch (Exception e) {
            System.err.println("[uinput] Error during cleanup: " + e.getMessage());
        } finally {
            clib.close(fd);
        }
        System.out.println("[uinput] Virtual device destroyed.");
    }
}

