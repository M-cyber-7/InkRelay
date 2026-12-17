package com.boox.server.injector.linux;

import com.sun.jna.Structure;

/**
 * JNA mapping for: struct uinput_abs_setup (from linux/uinput.h)
 *
 * C definition:
 *   struct uinput_abs_setup {
 *       __u16              code;    // 2 bytes
 *       // 2 bytes padding (alignment to 4-byte boundary)
 *       struct input_absinfo absinfo; // 24 bytes
 *   };
 *
 * Total size: 28 bytes (with padding)
 *
 * Used with the UI_ABS_SETUP ioctl to configure each absolute axis
 * (ABS_X, ABS_Y, ABS_PRESSURE) with its range and resolution.
 */
@Structure.FieldOrder({"code", "padding", "absinfo"})
public class UInputAbsSetup extends Structure {
    public short code;         // ABS_X, ABS_Y, ABS_PRESSURE
    public short padding;      // Explicit alignment padding
    public InputAbsInfo absinfo;

    public UInputAbsSetup() {
        super();
    }
}
