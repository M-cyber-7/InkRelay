package com.boox.server;

import com.boox.server.injector.InputInjector;
import com.boox.server.injector.linux.LinuxUInputInjector;
import com.boox.server.injector.windows.WindowsDisplays;
import com.boox.server.injector.windows.WindowsMouseInjector;
import com.boox.server.injector.windows.WindowsSyntheticPointerInjector;

import javax.swing.SwingUtilities;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Locale;

public class VirtualTabletServer {
    private ServerConnection listener;
    private volatile InputInjector injector;
    private Thread serverThread;
    private volatile String listenerError;

    public static void main(String[] args) {
        VirtualTabletServer server = new VirtualTabletServer();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stopServer));
        if (args.length == 0 || (args.length == 1 && "--gui".equals(args[0]))) {
            SwingUtilities.invokeLater(() -> new ServerGUI(server).setVisible(true));
            return;
        }

        try {
            int offset = "--headless".equals(args[0]) ? 1 : 0;
            int count = args.length - offset;
            if (count > 4 || count == 2) {
                throw new IllegalArgumentException("Usage: --headless [port [width height [letterbox|stretch]]]");
            }
            int port = count > 0 ? Integer.parseInt(args[offset]) : 9999;
            Rectangle monitor = isWindows() ? WindowsDisplays.monitors().get(0).bounds()
                    : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
            if (count >= 3) {
                monitor = new Rectangle(monitor.x, monitor.y,
                        Integer.parseInt(args[offset + 1]), Integer.parseInt(args[offset + 2]));
            }
            String mapping = count == 4 ? args[offset + 3] : "letterbox";
            server.startServer(false, port, null, monitor, mapping, false, true, false, null);
            System.out.println("Listening on UDP port " + port + ". Press Ctrl+C to stop.");
        } catch (Exception e) {
            System.err.println("Failed to start: " + e.getMessage());
            System.exit(1);
        }
    }

    static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    }

    public synchronized void startServer(boolean usb, int port, InetAddress tablet, Rectangle monitor,
                                         String mapping, boolean landscape, boolean pressureEnabled,
                                         boolean mouseOnly, ServerConnection.PacketListener onPacket) throws IOException {
        if (serverThread != null) {
            throw new IllegalStateException("Stop the current session first.");
        }
        if (port < 1 || port > 65535 || monitor.width < 1 || monitor.height < 1
                || (!"letterbox".equals(mapping) && !"stretch".equals(mapping))) {
            throw new IllegalArgumentException("Choose a valid port, monitor size, and mapping.");
        }

        float tabletAspect = landscape ? 4f / 3 : 3f / 4;
        AspectRatioMapper mapper = new AspectRatioMapper(monitor.width, monitor.height, tabletAspect, mapping);
        InputInjector input = createInjector(monitor, pressureEnabled, mouseOnly);
        ServerConnection connection = usb ? new TCPListener(port, input, mapper)
                : new UDPListener(port, tablet, input, mapper);
        try {
            connection.setPacketListener(onPacket);
            connection.bind();
        } catch (IOException | RuntimeException e) {
            connection.stop();
            input.close();
            throw e;
        }

        listenerError = null;
        listener = connection;
        injector = input;
        serverThread = new Thread(() -> {
            try {
                connection.start();
            } catch (IOException | RuntimeException e) {
                listenerError = "Connection stopped: " + e.getMessage();
                System.err.println(listenerError);
            }
        }, "Tablet receiver");
        serverThread.start();
    }

    private InputInjector createInjector(Rectangle monitor, boolean pressureEnabled, boolean mouseOnly) {
        if (isWindows()) {
            return mouseOnly ? new WindowsMouseInjector(monitor)
                    : new WindowsSyntheticPointerInjector(monitor, pressureEnabled);
        }
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("linux")) {
            return new LinuxUInputInjector(monitor.x, monitor.y, monitor.width, monitor.height);
        }
        throw new IllegalStateException("This host supports Windows and Linux.");
    }

    public String getError() {
        InputInjector input = injector;
        return listenerError != null || input == null ? listenerError : input.getInputError();
    }

    public synchronized void stopServer() {
        if (serverThread == null) {
            return;
        }

        listener.stop();
        boolean interrupted = false;
        while (serverThread.isAlive()) {
            try {
                serverThread.join();
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        try {
            injector.close();
        } finally {
            serverThread = null;
            listener = null;
            injector = null;
            listenerError = null;
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
