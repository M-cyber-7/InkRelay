package com.boox.server.injector.linux;

import com.sun.jna.Structure;

/**
 * JNA mapping for: struct uinput_setup (from linux/uinput.h)
 *
 * C definition:
 *   struct uinput_setup {
 *       struct input_id id;          // 8 bytes
 *       char            name[80];    // 80 bytes
 *       __u32           ff_effects_max; // 4 bytes
 *   };
 *
 * Total size: 92 bytes
 *
 * Used with the UI_DEV_SETUP ioctl to configure the virtual device's
 * identity (name, vendor/product IDs) before creating it.
 */
@Structure.FieldOrder({"id", "name", "ff_effects_max"})
public class UInputSetup extends Structure {
    public InputId id;
    public byte[] name = new byte[80];
    public int ff_effects_max;

    public UInputSetup() {
        super();
    }

    /**
     * Set the device name as a null-terminated C string.
     */
    public void setName(String deviceName) {
        byte[] nameBytes = deviceName.getBytes();
        int len = Math.min(nameBytes.length, 79); // Leave room for null terminator
        System.arraycopy(nameBytes, 0, this.name, 0, len);
        this.name[len] = 0; // Null terminate
    }
}
