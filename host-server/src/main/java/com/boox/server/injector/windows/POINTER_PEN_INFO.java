package com.boox.server.injector.windows;

import com.sun.jna.Structure;

/**
 * JNA mapping for: POINTER_PEN_INFO (from winuser.h)
 *
 * typedef struct tagPOINTER_PEN_INFO {
 *     POINTER_INFO pointerInfo;  // Base pointer info (variable size)
 *     PEN_FLAGS    penFlags;     // 4 bytes (UINT32)
 *     PEN_MASK     penMask;      // 4 bytes (UINT32)
 *     UINT32       pressure;     // 4 bytes
 *     UINT32       rotation;     // 4 bytes
 *     INT32        tiltX;        // 4 bytes
 *     INT32        tiltY;        // 4 bytes
 * } POINTER_PEN_INFO;
 *
 * This is the complete structure passed to InjectSyntheticPointerInput()
 * for pen-type synthetic pointers. It extends POINTER_INFO with
 * pen-specific data: pressure, tilt, rotation, and pen flags (barrel/eraser).
 */
@Structure.FieldOrder({
        "pointerInfo", "penFlags", "penMask",
        "pressure", "rotation", "tiltX", "tiltY"
})
public class POINTER_PEN_INFO extends Structure {
    public POINTER_INFO pointerInfo;  // Base pointer state
    public int penFlags;              // PEN_FLAGS (barrel, inverted, eraser)
    public int penMask;               // PEN_MASK (which fields are valid)
    public int pressure;              // Pressure value (0–1024)
    public int rotation;              // Rotation in degrees (0–359)
    public int tiltX;                 // Tilt X in degrees (-90 to +90)
    public int tiltY;                 // Tilt Y in degrees (-90 to +90)

    public POINTER_PEN_INFO() {
        super();
    }

    /**
     * Create an array of POINTER_PEN_INFO with the given size.
     * Required by InjectSyntheticPointerInput which takes an array.
     */
    public static POINTER_PEN_INFO[] createArray(int size) {
        return (POINTER_PEN_INFO[]) new POINTER_PEN_INFO().toArray(size);
    }
}
