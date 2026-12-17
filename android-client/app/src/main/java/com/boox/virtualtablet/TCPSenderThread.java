package com.boox.virtualtablet;

import android.util.Log;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ArrayBlockingQueue;

/**
 * Background thread for sending stylus events over TCP (USB ADB mode) with minimal latency.
 */
public class TCPSenderThread extends Thread {

    private static final String TAG = "VirtualTablet-TCP";
    private static final int QUEUE_CAPACITY = 256;
    private static final int PACKET_SIZE = 20;

    private static final byte MAGIC = (byte) 0xBE;
    private static final byte VERSION = 0x01;

    private final String hostIp;
    private final int hostPort;
    private volatile boolean running = true;
    private Socket socket;
    private DataOutputStream out;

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

    public TCPSenderThread(String hostIp, int hostPort) {
        super("TCP-Sender");
        this.hostIp = hostIp;
        this.hostPort = hostPort;
        setDaemon(true);
        for (int i = 0; i < QUEUE_CAPACITY + 10; i++) {
            pool.offer(new StylusEvent());
        }
    }

    public void enqueue(int action, float x, float y, float pressure, int buttons, int tool) {
        StylusEvent evt = pool.poll();
        if (evt == null) evt = new StylusEvent();
        evt.set(action, x, y, pressure, buttons, tool);

        if (!queue.offer(evt)) {
            StylusEvent dropped = queue.poll();
            if (dropped != null) {
                pool.offer(dropped);
            }
            queue.offer(evt);
        }
    }

    public void shutdown() {
        running = false;
        interrupt();
        if (socket != null && !socket.isClosed()) {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    @Override
    public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);

        while (running) {
            try {
                Log.i(TAG, "Connecting to TCP host: " + hostIp + ":" + hostPort);
                socket = new Socket(hostIp, hostPort);
                socket.setTcpNoDelay(true);
                out = new DataOutputStream(socket.getOutputStream());
                
                Log.i(TAG, "TCP connection established.");

                ByteBuffer buffer = ByteBuffer.allocate(PACKET_SIZE);
                buffer.order(ByteOrder.LITTLE_ENDIAN);
                byte[] packetData = new byte[PACKET_SIZE];

                while (running && socket.isConnected() && !socket.isClosed()) {
                    StylusEvent evt = queue.take();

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

                    out.write(packetData);
                    out.flush();

                    pool.offer(evt);
                }

            } catch (InterruptedException e) {
                break;
            } catch (Exception e) {
                if (running) {
                    Log.e(TAG, "TCP error, retrying in 2 seconds: " + e.getMessage());
                    try { Thread.sleep(2000); } catch (InterruptedException ignored) { break; }
                }
            } finally {
                if (socket != null && !socket.isClosed()) {
                    try { socket.close(); } catch (IOException ignored) {}
                }
            }
        }
    }
}
