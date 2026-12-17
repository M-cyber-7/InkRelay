package com.boox.server;

import com.boox.server.injector.InputInjector;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * TCP Listener — receives stylus events from the Android client via TCP (USB adb reverse).
 */
public class TCPListener implements ServerConnection {

    private static final int PACKET_SIZE = 20;
    private static final byte EXPECTED_MAGIC = (byte) 0xBE;
    private static final byte EXPECTED_VERSION = 0x01;

    private final int port;
    private final InputInjector injector;
    private final AspectRatioMapper mapper;
    private PacketListener packetListener;
    private volatile boolean running = true;
    private ServerSocket serverSocket;
    private volatile Socket clientSocket;

    public TCPListener(int port, InputInjector injector, AspectRatioMapper mapper) {
        this.port = port;
        this.injector = injector;
        this.mapper = mapper;
    }

    @Override
    public void setPacketListener(PacketListener listener) {
        this.packetListener = listener;
    }

    @Override
    public void bind() throws IOException {
        serverSocket = new ServerSocket(port, 50, java.net.InetAddress.getByName("127.0.0.1"));
    }

    @Override
    public void start() throws IOException {
        System.out.println("[*] Listening for TCP connections on 127.0.0.1:" + port + " (USB ADB mode)...");
        
        while (running) {
            try {
                System.out.println("[*] Waiting for BOOX client connection over TCP...");
                clientSocket = serverSocket.accept();
                System.out.println("[*] TCP Client connected!");
                
                DataInputStream in = new DataInputStream(clientSocket.getInputStream());
                byte[] buffer = new byte[PACKET_SIZE];
                ByteBuffer bb = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN);

                while (running && !clientSocket.isClosed()) {
                    in.readFully(buffer);
                    
                    bb.rewind();
                    byte magic = bb.get();
                    byte version = bb.get();
                    int action = bb.get() & 0xFF;
                    int buttons = bb.get() & 0xFF;
                    float rawX = bb.getFloat();
                    float rawY = bb.getFloat();
                    float pressure = bb.getFloat();
                    int tool = bb.get() & 0xFF;

                    if (magic != EXPECTED_MAGIC || version != EXPECTED_VERSION || action > InputInjector.ACTION_HOVER_EXIT
                            || !Float.isFinite(rawX) || !Float.isFinite(rawY) || !Float.isFinite(pressure)) {
                        continue;
                    }

                    rawX = Math.max(0f, Math.min(1f, rawX));
                    rawY = Math.max(0f, Math.min(1f, rawY));
                    pressure = Math.max(0f, Math.min(1f, pressure));

                    float mappedX = mapper.mapX(rawX);
                    float mappedY = mapper.mapY(rawY);

                    injector.injectEvent(action, mappedX, mappedY, pressure, buttons, tool);

                    if (packetListener != null) {
                        packetListener.onPacketReceived(rawX, rawY, mappedX, mappedY, pressure, action);
                    }
                }
            } catch (IOException e) {
                if (running) {
                    System.err.println("[!] TCP connection error or client disconnected: " + e.getMessage());
                }
            } finally {
                if (clientSocket != null && !clientSocket.isClosed()) {
                    try { clientSocket.close(); } catch (IOException ignored) {}
                    injector.reset();
                }
            }
        }
        System.out.println("[*] TCP listener stopped.");
    }

    @Override
    public void stop() {
        running = false;
        if (clientSocket != null && !clientSocket.isClosed()) {
            try { clientSocket.close(); } catch (IOException ignored) {}
        }
        if (serverSocket != null && !serverSocket.isClosed()) {
            try { serverSocket.close(); } catch (IOException ignored) {}
        }
    }
}

