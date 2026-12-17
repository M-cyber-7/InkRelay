package com.boox.server;

import com.boox.server.injector.InputInjector;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * UDP Listener — receives stylus event datagrams from the Android client.
 *
 * Parses the compact 20-byte binary protocol and dispatches decoded events
 * to the OS-specific InputInjector after mapping coordinates through the
 * AspectRatioMapper.
 *
 * Packet format (little-endian):
 *   [0]     uint8   magic    = 0xBE
 *   [1]     uint8   version  = 0x01
 *   [2]     uint8   action   (0=DOWN, 1=MOVE, 2=UP, 3=HOVER_MOVE, 4=HOVER_ENTER, 5=HOVER_EXIT)
 *   [3]     uint8   buttons  (bitmask)
 *   [4-7]   float32 x        (0.0–1.0)
 *   [8-11]  float32 y        (0.0–1.0)
 *   [12-15] float32 pressure (0.0–1.0)
 *   [16]    uint8   tool     (0=pen, 1=eraser)
 *   [17-19] reserved
 */
public class UDPListener implements ServerConnection {

    private static final int PACKET_SIZE = 20;
    private static final byte EXPECTED_MAGIC = (byte) 0xBE;
    private static final byte EXPECTED_VERSION = 0x01;

    // Action constants (must match Android client)
    public static final int ACTION_DOWN = 0;
    public static final int ACTION_MOVE = 1;
    public static final int ACTION_UP = 2;
    public static final int ACTION_HOVER_MOVE = 3;
    public static final int ACTION_HOVER_ENTER = 4;
    public static final int ACTION_HOVER_EXIT = 5;

    private final int port;
    private final InetAddress tablet;
    private final InputInjector injector;
    private final AspectRatioMapper mapper;
    private PacketListener packetListener;
    private volatile boolean running = true;
    private DatagramSocket socket;

    // Stats
    private long packetsReceived = 0;
    private long packetsDropped = 0;
    private long lastStatsTime = 0;

    public UDPListener(int port, InetAddress tablet, InputInjector injector, AspectRatioMapper mapper) {
        this.port = port;
        this.tablet = tablet;
        this.injector = injector;
        this.mapper = mapper;
    }

    @Override
    public void setPacketListener(PacketListener listener) {
        this.packetListener = listener;
    }

    @Override
    public void bind() throws IOException {
        socket = new DatagramSocket(port);
        socket.setReceiveBufferSize(65536);
    }

    @Override
    public void start() throws IOException {

        byte[] buffer = new byte[PACKET_SIZE + 1];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        ByteBuffer bb = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN);

        System.out.println("[*] Listening for UDP packets on port " + port + "...");
        System.out.println("[*] Waiting for BOOX client connection...");
        System.out.println();

        lastStatsTime = System.currentTimeMillis();

        while (running) {
            try {
                packet.setLength(buffer.length);
                socket.receive(packet);
                packetsReceived++;

                // Validate packet size
                if (packet.getLength() != PACKET_SIZE || (tablet != null && !tablet.equals(packet.getAddress()))) {
                    packetsDropped++;
                    continue;
                }

                // Parse the packet
                bb.rewind();
                byte magic = bb.get();      // [0]
                byte version = bb.get();     // [1]
                int action = bb.get() & 0xFF;  // [2]
                int buttons = bb.get() & 0xFF; // [3]
                float rawX = bb.getFloat();    // [4-7]
                float rawY = bb.getFloat();    // [8-11]
                float pressure = bb.getFloat(); // [12-15]
                int tool = bb.get() & 0xFF;    // [16]

                // Validate magic and version
                if (magic != EXPECTED_MAGIC || version != EXPECTED_VERSION || action > ACTION_HOVER_EXIT
                        || !Float.isFinite(rawX) || !Float.isFinite(rawY) || !Float.isFinite(pressure)) {
                    packetsDropped++;
                    continue;
                }

                // Clamp input values
                rawX = Math.max(0f, Math.min(1f, rawX));
                rawY = Math.max(0f, Math.min(1f, rawY));
                pressure = Math.max(0f, Math.min(1f, pressure));

                // Map coordinates through aspect ratio mapper
                float mappedX = mapper.mapX(rawX);
                float mappedY = mapper.mapY(rawY);

                // Debug print
                // System.out.printf("[udp] Rx: Raw(%.4f, %.4f) -> Mapped(%.4f, %.4f) Action: %d Pressure: %.2f\n", rawX, rawY, mappedX, mappedY, action, pressure);

                // Dispatch to the native injector
                injector.injectEvent(action, mappedX, mappedY, pressure, buttons, tool);

                if (packetListener != null) {
                    packetListener.onPacketReceived(rawX, rawY, mappedX, mappedY, pressure, action);
                }

                // Print periodic stats
                printStats(false);

            } catch (IOException e) {
                if (running) {
                    throw e;
                }
            }
        }

        printStats(true);
        System.out.println("[*] UDP listener stopped.");
    }

    /**
     * Stop the listener loop.
     */
    public void stop() {
        running = false;
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
    }

    /**
     * Print periodic statistics (every 5 seconds).
     */
    private void printStats(boolean force) {
        long now = System.currentTimeMillis();
        if (force || (now - lastStatsTime >= 5000)) {
            double elapsed = (now - lastStatsTime) / 1000.0;
            double rate = packetsReceived / Math.max(elapsed, 0.001);
            System.out.printf("[stats] %d packets received (%.0f/sec), %d dropped%n",
                    packetsReceived, rate, packetsDropped);
            packetsReceived = 0;
            packetsDropped = 0;
            lastStatsTime = now;
        }
    }
}

