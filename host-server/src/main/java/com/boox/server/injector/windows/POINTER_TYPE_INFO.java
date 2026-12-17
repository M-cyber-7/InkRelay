package com.boox.server.injector.windows;

import com.sun.jna.Structure;
import com.sun.jna.Union;

/** Matches winuser.h, including the alignment and full size of the native union. */
@Structure.FieldOrder({"type", "data"})
public class POINTER_TYPE_INFO extends Structure {
    public int type = WindowsConstants.PT_PEN;
    public PointerData data = new PointerData();

    public POINTER_TYPE_INFO() {
        data.setType(POINTER_PEN_INFO.class);
    }

    public static class PointerData extends Union {
        public POINTER_INFO pointerInfo;
        public POINTER_PEN_INFO penInfo = new POINTER_PEN_INFO();
        public TouchInfo touchInfo;
    }

    @Structure.FieldOrder({"pointerInfo", "touchFlags", "touchMask",
            "contact", "contactRaw", "orientation", "pressure"})
    public static class TouchInfo extends Structure {
        public POINTER_INFO pointerInfo;
        public int touchFlags;
        public int touchMask;
        public com.sun.jna.platform.win32.WinDef.RECT contact;
        public com.sun.jna.platform.win32.WinDef.RECT contactRaw;
        public int orientation;
        public int pressure;
    }
}
