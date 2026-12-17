package com.boox.server.injector.windows;

import com.sun.jna.Structure;

/**
 * JNA mapping for: POINT (from windef.h)
 *
 * typedef struct tagPOINT {
 *     LONG x;
 *     LONG y;
 * } POINT;
 *
 * Size: 8 bytes
 */
@Structure.FieldOrder({"x", "y"})
public class POINT extends Structure {
    public int x;
    public int y;

    public POINT() { super(); }

    public POINT(int x, int y) {
        super();
        this.x = x;
        this.y = y;
    }
}
