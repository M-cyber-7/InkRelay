package com.boox.server.injector.linux;

/**
 * Linux kernel constants for uinput and evdev.
 *
 * These values are from the Linux kernel headers:
 *   - linux/input.h
 *   - linux/input-event-codes.h
 *   - linux/uinput.h
 *
 * All ioctl request codes are computed using the standard Linux ioctl macros:
 *   _IOW(type, nr, size) = ((1 << 30) | (type << 8) | nr | (size << 16))
 *   _IO(type, nr)        = ((type << 8) | nr)
 *
 * IMPORTANT: These constants are architecture-specific (amd64/x86_64).
 * The struct sizes in ioctl codes assume standard LP64 layout.
 */
public final class LinuxConstants {

    private LinuxConstants() {}

    // ─────────────────────────────────────────────────────────────────────
    // File open flags (from fcntl.h)
    // ─────────────────────────────────────────────────────────────────────
    public static final int O_WRONLY   = 0x0001;
    public static final int O_NONBLOCK = 0x0800;

    // ─────────────────────────────────────────────────────────────────────
    // Event types (EV_*) from linux/input-event-codes.h
    // ─────────────────────────────────────────────────────────────────────
    public static final int EV_SYN = 0x00;  // Synchronization event
    public static final int EV_KEY = 0x01;  // Key/button event
    public static final int EV_ABS = 0x03;  // Absolute axis event

    // ─────────────────────────────────────────────────────────────────────
    // Synchronization codes (SYN_*)
    // ─────────────────────────────────────────────────────────────────────
    public static final int SYN_REPORT = 0x00;  // End of event frame

    // ─────────────────────────────────────────────────────────────────────
    // Key/button codes (BTN_*) from linux/input-event-codes.h
    // ─────────────────────────────────────────────────────────────────────
    public static final int BTN_TOUCH    = 0x14A;  // Pen touching surface
    public static final int BTN_TOOL_PEN = 0x140;  // Pen tool in range
    public static final int BTN_TOOL_RUBBER = 0x141;  // Eraser tool in range
    public static final int BTN_STYLUS  = 0x14B;   // Stylus side button 1
    public static final int BTN_STYLUS2 = 0x14C;   // Stylus side button 2

    // ─────────────────────────────────────────────────────────────────────
    // Absolute axis codes (ABS_*) from linux/input-event-codes.h
    // ─────────────────────────────────────────────────────────────────────
    public static final int ABS_X        = 0x00;  // X coordinate
    public static final int ABS_Y        = 0x01;  // Y coordinate
    public static final int ABS_PRESSURE = 0x18;  // Pressure (0x18 = 24)

    // ─────────────────────────────────────────────────────────────────────
    // uinput ioctl request codes
    //
    // Computed from linux/uinput.h using the ioctl macro:
    //   _IOW(type='U'=0x55, nr, size)
    //   _IO(type='U'=0x55, nr)
    // ─────────────────────────────────────────────────────────────────────

    // _IOW('U', 100, int) — UI_SET_EVBIT: Enable an event type
    // = (1<<30) | (0x55<<8) | 100 | (4<<16)
    // = 0x40045564
    public static final long UI_SET_EVBIT = 0x40045564L;

    // _IOW('U', 101, int) — UI_SET_KEYBIT: Enable a key/button code
    // = 0x40045565
    public static final long UI_SET_KEYBIT = 0x40045565L;

    // _IOW('U', 103, int) — UI_SET_ABSBIT: Enable an absolute axis
    // = 0x40045567
    public static final long UI_SET_ABSBIT = 0x40045567L;

    // _IO('U', 1) — UI_DEV_CREATE: Create the virtual device
    // = (0x55 << 8) | 1 = 0x5501
    public static final long UI_DEV_CREATE = 0x5501L;

    // _IO('U', 2) — UI_DEV_DESTROY: Destroy the virtual device
    // = 0x5502
    public static final long UI_DEV_DESTROY = 0x5502L;

    // _IOW('U', 3, struct uinput_setup) — UI_DEV_SETUP
    // struct uinput_setup is 92 bytes on x86_64
    // = (1<<30) | (0x55<<8) | 3 | (92<<16)
    // = 0x405c5503
    public static final long UI_DEV_SETUP = 0x405c5503L;

    // _IOW('U', 4, struct uinput_abs_setup) — UI_ABS_SETUP
    // struct uinput_abs_setup is 28 bytes on x86_64
    // = (1<<30) | (0x55<<8) | 4 | (28<<16)
    // = 0x401c5504
    public static final long UI_ABS_SETUP = 0x401c5504L;

    // ─────────────────────────────────────────────────────────────────────
    // Bus types (for struct input_id)
    // ─────────────────────────────────────────────────────────────────────
    public static final short BUS_VIRTUAL = 0x06;

    // ─────────────────────────────────────────────────────────────────────
    // Maximum values for our virtual tablet axes
    // ─────────────────────────────────────────────────────────────────────
    public static final int MAX_ABS_X = 32767;       // High resolution for smooth curves
    public static final int MAX_ABS_Y = 32767;
    public static final int MAX_ABS_PRESSURE = 8191;  // 8192 pressure levels (like Wacom)
}
