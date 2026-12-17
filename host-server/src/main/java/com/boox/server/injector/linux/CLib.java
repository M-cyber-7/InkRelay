package com.boox.server.injector.linux;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

/**
 * JNA mapping for standard C library (libc) functions needed for uinput.
 *
 * We need: open, close, write, ioctl.
 * These are used to interact with /dev/uinput as a file descriptor.
 */
public interface CLib extends Library {

    CLib INSTANCE = Native.load("c", CLib.class);

    /**
     * Open a file.
     * int open(const char *pathname, int flags);
     */
    int open(String pathname, int flags);

    /**
     * Close a file descriptor.
     * int close(int fd);
     */
    int close(int fd);

    /**
     * Write to a file descriptor.
     * ssize_t write(int fd, const void *buf, size_t count);
     */
    int write(int fd, Pointer buf, int count);

    /**
     * Device I/O control.
     * int ioctl(int fd, unsigned long request, ...);
     *
     * We map multiple overloads since ioctl is variadic.
     */
    int ioctl(int fd, long request, int value);

    int ioctl(int fd, long request, Pointer value);
}
