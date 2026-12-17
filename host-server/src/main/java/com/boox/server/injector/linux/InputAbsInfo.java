package com.boox.server.injector.linux;

import com.sun.jna.Structure;

/**
 * JNA mapping for: struct input_absinfo (from linux/input.h)
 *
 * C definition:
 *   struct input_absinfo {
 *       __s32 value;
 *       __s32 minimum;
 *       __s32 maximum;
 *       __s32 fuzz;
 *       __s32 flat;
 *       __s32 resolution;
 *   };
 *
 * Total size: 24 bytes
 *
 * Describes the properties of an absolute axis (range, dead zones, resolution).
 */
@Structure.FieldOrder({"value", "minimum", "maximum", "fuzz", "flat", "resolution"})
public class InputAbsInfo extends Structure {
    public int value;       // Current value (not used in setup)
    public int minimum;     // Minimum axis value
    public int maximum;     // Maximum axis value
    public int fuzz;        // Noise filter threshold
    public int flat;        // Dead zone around center
    public int resolution;  // Units per millimeter (for physical mapping)

    public InputAbsInfo() {
        super();
    }
}
