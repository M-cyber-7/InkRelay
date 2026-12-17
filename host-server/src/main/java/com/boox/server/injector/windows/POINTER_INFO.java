package com.boox.server.injector.windows;

import com.sun.jna.Pointer;
import com.sun.jna.Structure;

/**
 * JNA mapping for: POINTER_INFO (from winuser.h)
 *
 * This is the base structure for all pointer types. It contains the core
 * pointer state (position, flags, type, ID).
 *
 * typedef struct tagPOINTER_INFO {
 *     POINTER_INPUT_TYPE pointerType;      // 4 bytes (DWORD enum)
 *     UINT32             pointerId;        // 4 bytes
 *     UINT32             frameId;          // 4 bytes
 *     POINTER_FLAGS      pointerFlags;     // 4 bytes (UINT32)
 *     HANDLE             sourceDevice;     // 8 bytes (pointer-sized)
 *     HWND               hwndTarget;       // 8 bytes (pointer-sized)
 *     POINT              ptPixelLocation;  // 8 bytes
 *     POINT              ptHimetricLocation; // 8 bytes
 *     POINT              ptPixelLocationRaw; // 8 bytes
 *     POINT              ptHimetricLocationRaw; // 8 bytes
 *     DWORD              dwTime;           // 4 bytes
 *     UINT32             historyCount;     // 4 bytes
 *     INT32              InputData;        // 4 bytes
 *     DWORD              dwKeyStates;      // 4 bytes
 *     UINT64             PerformanceCount; // 8 bytes
 *     POINTER_BUTTON_CHANGE_TYPE ButtonChangeType; // 4 bytes (DWORD enum)
 * } POINTER_INFO;
 *
 * Size: depends on architecture (pointer size). On x64: ~96 bytes.
 *
 * NOTE: We set most fields to zero/defaults. The critical fields are:
 *   - pointerType (must be PT_PEN)
 *   - pointerId (must be unique, we use 1)
 *   - pointerFlags (controls the state machine)
 *   - ptPixelLocation (screen coordinates)
 */
@Structure.FieldOrder({
        "pointerType", "pointerId", "frameId", "pointerFlags",
        "sourceDevice", "hwndTarget",
        "ptPixelLocation", "ptHimetricLocation",
        "ptPixelLocationRaw", "ptHimetricLocationRaw",
        "dwTime", "historyCount", "InputData", "dwKeyStates",
        "PerformanceCount", "ButtonChangeType"
})
public class POINTER_INFO extends Structure {
    public int pointerType;              // POINTER_INPUT_TYPE (DWORD)
    public int pointerId;                // UINT32
    public int frameId;                  // UINT32
    public int pointerFlags;             // POINTER_FLAGS (UINT32)
    public Pointer sourceDevice;         // HANDLE (8 bytes on x64)
    public Pointer hwndTarget;           // HWND (8 bytes on x64)
    public POINT ptPixelLocation;        // POINT (8 bytes)
    public POINT ptHimetricLocation;     // POINT (8 bytes)
    public POINT ptPixelLocationRaw;     // POINT (8 bytes)
    public POINT ptHimetricLocationRaw;  // POINT (8 bytes)
    public int dwTime;                   // DWORD
    public int historyCount;             // UINT32
    public int InputData;                // INT32
    public int dwKeyStates;              // DWORD
    public long PerformanceCount;        // UINT64
    public int ButtonChangeType;         // POINTER_BUTTON_CHANGE_TYPE (DWORD)

    public POINTER_INFO() {
        super();
    }
}
