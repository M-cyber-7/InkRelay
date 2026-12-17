package com.boox.server;

import java.io.IOException;

public interface ServerConnection {
    interface PacketListener {
        void onPacketReceived(float rawX, float rawY, float mappedX, float mappedY, float pressure, int action);
    }

    void setPacketListener(PacketListener listener);
    void bind() throws IOException;
    void start() throws IOException;
    void stop();
}

