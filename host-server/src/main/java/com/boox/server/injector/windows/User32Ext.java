package com.boox.server.injector.windows;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

public interface User32Ext extends StdCallLibrary {
    User32Ext INSTANCE = Native.load("user32", User32Ext.class, W32APIOptions.DEFAULT_OPTIONS);

    Pointer CreateSyntheticPointerDevice(int pointerType, int maxCount, int mode);
    boolean InjectSyntheticPointerInput(Pointer device, POINTER_TYPE_INFO pointerInfo, int count);
    void DestroySyntheticPointerDevice(Pointer device);
    Pointer SetThreadDpiAwarenessContext(Pointer context);
    int GetSystemMetrics(int index);
}
