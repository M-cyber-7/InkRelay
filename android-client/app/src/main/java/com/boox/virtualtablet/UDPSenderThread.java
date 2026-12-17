package com.boox.virtualtablet;

import android.util.Log;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;

/**
 * Background thread that continuously drains a lock-free queue of stylus events
 * and transmits them to the host PC as compact UDP datagrams.
 *
 * Packet format (binary, little-endian, 20 bytes total):
 *   [0]    uint8   magic   = 0xBE (identifies our protocol)
 *   [1]    uint8   version = 0x01
 *   [2]    uint8   action  (0=DOWN, 1=MOVE, 2=UP, 3=HOVER_MOVE, 4=HOVER_ENTER, 5=HOVER_EXIT)
 *   [3]    uint8   buttons (bitmask: bit0=primary, bit1=secondary)
 *   [4-7]  float32 x       (normalized 0.0–1.0)
 *   [8-11] float32 y       (normalized 0.0–1.0)
 *   [12-15] float32 pressure (0.0–1.0)
 *   [16]   uint8   tool    (0=pen, 1=eraser)
 *   [17-19] reserved (padding to 20 bytes)
 *
 * This binary format is chosen over text (CSV) to minimize packet size and
 * eliminate parsing overhead on the server. 20 bytes fits in a single Ethernet
 * frame with massive headroom.
 */
public class UDPSenderThread extends Thread {

    private static final String TAG = "UDPSender";
    private static final int PACKET_SIZE = 20;
    private static final byte MAGIC = (byte) 0xBE;
    private static final byte VERSION = 0x01;

    // Queue capacity: 512 events ~ 8 seconds at 60Hz.
    // If the queue fills up (network stall), old events are dropped.
    private static final int QUEUE_CAPACITY = 512;

    private final String hostIp;
    private final int hostPort;
    private volatile boolean running = true;

    private static class StylusEvent {
        int action;
        float x, y, pressure;
        int buttons;
        int tool;

        void set(int action, float x, float y, float pressure, int buttons, int tool) {
            this.action = action;
            this.x = x;
            this.y = y;
            this.pressure = pressure;
            this.buttons = buttons;
            this.tool = tool;
        }
    }

    private final ArrayBlockingQueue<StylusEvent> queue = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final java.util.concurrent.ConcurrentLinkedQueue<StylusEvent> pool = new java.util.concurrent.ConcurrentLinkedQueue<>();

    public UDPSenderThread(String hostIp, int hostPort) {
        super("UDP-Sender");
        this.hostIp = hostIp;
        this.hostPort = hostPort;
        setDaemon(true);
        for (int i = 0; i < QUEUE_CAPACITY + 10; i++) {
            pool.offer(new StylusEvent());
        }
    }

    public void enqueue(int action, float x, float y, float pressure, int buttons, int tool) {
        StylusEvent evt = pool.poll();
        if (evt == null) evt = new StylusEvent(); // Fallback if pool is empty
        evt.set(action, x, y, pressure, buttons, tool);

        if (!queue.offer(evt)) {
            StylusEvent dropped = queue.poll();
            if (dropped != null) {
                pool.offer(dropped);
            }
            queue.offer(evt);
        }
    }

    /**
     * Signal the thread to stop.
     */
    public void shutdown() {
        running = false;
        this.interrupt();
    }

    @Override
    public void run() {
        DatagramSocket socket = null;
        try {
            socket = new DatagramSocket();
            InetAddress address = InetAddress.getByName(hostIp);
            ByteBuffer buffer = ByteBuffer.allocate(PACKET_SIZE);
            buffer.order(ByteOrder.LITTLE_ENDIAN);

            byte[] packetData = new byte[PACKET_SIZE];
            DatagramPacket packet = new DatagramPacket(packetData, PACKET_SIZE, address, hostPort);

            Log.i(TAG, "UDP sender ready: " + hostIp + ":" + hostPort);

            while (running) {
                try {
                    // Block until an event is available (or interrupted)
                    StylusEvent evt = queue.take();

                    // Serialize into binary packet
                    buffer.clear();
                    buffer.put(MAGIC);                           // [0]
                    buffer.put(VERSION);                         // [1]
                    buffer.put((byte) evt.action);               // [2]
                    buffer.put((byte) evt.buttons);              // [3]
                    buffer.putFloat(evt.x);                      // [4-7]
                    buffer.putFloat(evt.y);                      // [8-11]
                    buffer.putFloat(evt.pressure);               // [12-15]
                    buffer.put((byte) evt.tool);                 // [16]
                    buffer.put((byte) 0);                        // [17] reserved
                    buffer.put((byte) 0);                        // [18] reserved
                    buffer.put((byte) 0);                        // [19] reserved

                    buffer.flip();
                    buffer.get(packetData);

                    packet.setData(packetData, 0, PACKET_SIZE);
                    socket.send(packet);

                    // Recycle the event back into the pool
                    pool.offer(evt);

                } catch (InterruptedException e) {
                    // Shutdown signal
                    break;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "UDP sender error: " + e.getMessage(), e);
        } finally {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
            Log.i(TAG, "UDP sender stopped.");
        }
    }
}
