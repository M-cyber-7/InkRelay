package com.boox.server.injector;

/**
 * Abstract interface for OS-specific input injection.
 *
 * Implementations create a virtual input device (via uinput on Linux or
 * Synthetic Pointer on Windows) and inject stylus events into the OS input
 * pipeline with full pressure sensitivity support.
 *
 * Coordinate values (x, y) are normalized to the 0.0–1.0 range representing
 * the active monitor area (already mapped through the AspectRatioMapper).
 */
public interface InputInjector extends AutoCloseable {

    /** Action: Pen touched the surface (begin stroke) */
    int ACTION_DOWN = 0;
    /** Action: Pen is moving while in contact */
    int ACTION_MOVE = 1;
    /** Action: Pen lifted from surface (end stroke) */
    int ACTION_UP = 2;
    /** Action: Pen is hovering (proximity, no contact) */
    int ACTION_HOVER_MOVE = 3;
    /** Action: Pen entered proximity range */
    int ACTION_HOVER_ENTER = 4;
    /** Action: Pen left proximity range */
    int ACTION_HOVER_EXIT = 5;

    /** Tool type: Pen (normal drawing) */
    int TOOL_PEN = 0;
    /** Tool type: Eraser */
    int TOOL_ERASER = 1;

    /**
     * Inject a single stylus event into the OS.
     *
     * @param action   One of ACTION_DOWN, ACTION_MOVE, ACTION_UP, ACTION_HOVER_*
     * @param x        Normalized X coordinate (0.0–1.0, already aspect-mapped)
     * @param y        Normalized Y coordinate (0.0–1.0, already aspect-mapped)
     * @param pressure Pen pressure (0.0–1.0; 0 when hovering)
     * @param buttons  Button bitmask (bit0=primary stylus btn, bit1=secondary)
     * @param tool     TOOL_PEN or TOOL_ERASER
     */
    void injectEvent(int action, float x, float y, float pressure, int buttons, int tool);

    default void reset() {}

    default String getInputError() { return null; }

    /**
     * Clean up the virtual device. Called on shutdown.
     */
    @Override
    void close();
}

