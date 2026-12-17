package com.boox.server.injector.linux;

import com.sun.jna.Structure;

/**
 * JNA mapping for: struct input_event (from linux/input.h)
 *
 * C definition:
 *   struct input_event {
 *       struct timeval time;  // 16 bytes on 64-bit (tv_sec=8, tv_usec=8)
 *       __u16 type;
 *       __u16 code;
 *       __s32 value;
 *   };
 *
 * Total size: 24 bytes on x86_64 (LP64)
 *
 * This is the fundamental event struct written to /dev/uinput to inject
 * input events. Each "frame" consists of multiple input_events followed
 * by a SYN_REPORT event to commit the frame atomically.
 *
 * NOTE on timeval: The kernel accepts {0, 0} for the timestamp and
 * will fill in the actual time. We always write zeros for simplicity
 * and to avoid calling gettimeofday().
 */
@Structure.FieldOrder({"tv_sec", "tv_usec", "type", "code", "value"})
public class InputEvent extends Structure {
    public long tv_sec;    // time_t  (8 bytes on 64-bit)
    public long tv_usec;   // suseconds_t (8 bytes on 64-bit)
    public short type;     // Event type (EV_ABS, EV_KEY, EV_SYN, etc.)
    public short code;     // Event code (ABS_X, BTN_TOUCH, SYN_REPORT, etc.)
    public int value;      // Event value (coordinate, 0/1 for buttons, etc.)

    public InputEvent() {
        super();
    }

    /**
     * Convenience: set this event's fields and return the struct size.
     */
    public void set(int type, int code, int value) {
        this.tv_sec = 0;
        this.tv_usec = 0;
        this.type = (short) type;
        this.code = (short) code;
        this.value = value;
    }
}
