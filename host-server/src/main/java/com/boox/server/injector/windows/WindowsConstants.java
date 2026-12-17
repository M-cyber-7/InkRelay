package com.boox.server.injector.windows;

/**
 * Windows API constants for the Synthetic Pointer API and related pen input.
 *
 * These values are from the Windows SDK headers:
 *   - winuser.h (pointer input)
 *   - pointerInfo.h
 *
 * References:
 *   - https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-createsyntheticpointerdevice
 *   - https://learn.microsoft.com/en-us/windows/win32/api/winuser/ns-winuser-pointer_pen_info
 */
public final class WindowsConstants {

    private WindowsConstants() {}

    // ─────────────────────────────────────────────────────────────────────
    // Pointer type (POINTER_INPUT_TYPE enum)
    // Used with CreateSyntheticPointerDevice
    // ─────────────────────────────────────────────────────────────────────
    public static final int PT_POINTER = 0x00000001;  // Generic pointer
    public static final int PT_TOUCH   = 0x00000002;  // Touch input
    public static final int PT_PEN     = 0x00000003;  // Pen/stylus input
    public static final int PT_MOUSE   = 0x00000004;  // Mouse input

    // ─────────────────────────────────────────────────────────────────────
    // POINTER_FLAGS — bitmask for POINTER_INFO.pointerFlags
    // These control the pointer state machine.
    // ─────────────────────────────────────────────────────────────────────
    public static final int POINTER_FLAG_NONE       = 0x00000000;
    public static final int POINTER_FLAG_NEW        = 0x00000001;  // New pointer
    public static final int POINTER_FLAG_INRANGE    = 0x00000002;  // Pointer is in detection range
    public static final int POINTER_FLAG_INCONTACT  = 0x00000004;  // Pointer is in contact (touching)
    public static final int POINTER_FLAG_FIRSTBUTTON = 0x00000010; // Primary button (tip)
    public static final int POINTER_FLAG_SECONDBUTTON = 0x00000020; // Secondary button (barrel)
    public static final int POINTER_FLAG_THIRDBUTTON = 0x00000040;
    public static final int POINTER_FLAG_PRIMARY    = 0x00002000;  // Primary pointer
    public static final int POINTER_FLAG_CONFIDENCE = 0x00004000;  // Input is intentional
    public static final int POINTER_FLAG_CANCELED   = 0x00008000;  // Input canceled
    public static final int POINTER_FLAG_DOWN       = 0x00010000;  // Pointer transitioned to down
    public static final int POINTER_FLAG_UPDATE     = 0x00020000;  // Pointer update (move)
    public static final int POINTER_FLAG_UP         = 0x00040000;  // Pointer transitioned to up
    public static final int POINTER_FLAG_WHEEL      = 0x00080000;
    public static final int POINTER_FLAG_HWHEEL     = 0x00100000;
    public static final int POINTER_FLAG_CAPTURECHANGED = 0x00200000;

    // ─────────────────────────────────────────────────────────────────────
    // PEN_FLAGS — bitmask for POINTER_PEN_INFO.penFlags
    // ─────────────────────────────────────────────────────────────────────
    public static final int PEN_FLAG_NONE     = 0x00000000;
    public static final int PEN_FLAG_BARREL   = 0x00000001;  // Barrel button pressed
    public static final int PEN_FLAG_INVERTED = 0x00000002;  // Eraser end is being used
    public static final int PEN_FLAG_ERASER   = 0x00000004;  // Eraser mode

    // ─────────────────────────────────────────────────────────────────────
    // PEN_MASK — which fields of POINTER_PEN_INFO are valid
    // ─────────────────────────────────────────────────────────────────────
    public static final int PEN_MASK_NONE      = 0x00000000;
    public static final int PEN_MASK_PRESSURE  = 0x00000001;
    public static final int PEN_MASK_ROTATION  = 0x00000002;
    public static final int PEN_MASK_TILT_X    = 0x00000004;
    public static final int PEN_MASK_TILT_Y    = 0x00000008;

    // ─────────────────────────────────────────────────────────────────────
    // Pointer type enum for POINTER_INFO.pointerType
    // ─────────────────────────────────────────────────────────────────────
    public static final int POINTER_TYPE_PEN = PT_PEN;

    // ─────────────────────────────────────────────────────────────────────
    // Pressure range for Windows Ink
    // ─────────────────────────────────────────────────────────────────────
    public static final int MAX_PEN_PRESSURE = 1024;

    // ─────────────────────────────────────────────────────────────────────
    // GetSystemMetrics constants
    // ─────────────────────────────────────────────────────────────────────
    public static final int SM_CXSCREEN = 0;
    public static final int SM_CYSCREEN = 1;
}
