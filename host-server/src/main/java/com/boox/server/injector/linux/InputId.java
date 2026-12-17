package com.boox.server.injector.linux;

import com.sun.jna.Structure;

import java.util.Arrays;
import java.util.List;

/**
 * JNA mapping for: struct input_id (from linux/input.h)
 *
 * C definition:
 *   struct input_id {
 *       __u16 bustype;
 *       __u16 vendor;
 *       __u16 product;
 *       __u16 version;
 *   };
 *
 * Size: 8 bytes
 */
@Structure.FieldOrder({"bustype", "vendor", "product", "version"})
public class InputId extends Structure {
    public short bustype;
    public short vendor;
    public short product;
    public short version;

    public InputId() {
        super();
    }
}
