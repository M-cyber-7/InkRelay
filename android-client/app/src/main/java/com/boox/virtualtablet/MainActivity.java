package com.boox.virtualtablet;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

/**
 * Main drawing surface Activity.
 *
 * This activity presents a full-screen black canvas optimized for e-ink displays.
 * It captures all stylus MotionEvents, extracts position/pressure/button data,
 * normalizes coordinates to 0.0–1.0 range, and dispatches them to the host PC
 * via UDP in a background thread.
 *
 * Finger touches are explicitly filtered out — only TOOL_TYPE_STYLUS and
 * TOOL_TYPE_ERASER events are processed.
 *
 * Press the hardware BACK button to open connection settings.
 */
public class MainActivity extends Activity {

    private static final String TAG = "VirtualTablet";
    private static final String PREFS_NAME = "VirtualTabletPrefs";
    private static final String KEY_HOST_IP = "host_ip";
    private static final String KEY_PORT = "port";
    private static final String DEFAULT_HOST = "";
    private static final int DEFAULT_PORT = 9999;

    // Actions sent over the wire
    public static final int ACTION_STYLUS_DOWN = 0;
    public static final int ACTION_STYLUS_MOVE = 1;
    public static final int ACTION_STYLUS_UP = 2;
    public static final int ACTION_STYLUS_HOVER_MOVE = 3;
    public static final int ACTION_STYLUS_HOVER_ENTER = 4;
    public static final int ACTION_STYLUS_HOVER_EXIT = 5;

    private UDPSenderThread udpThread;
    private TCPSenderThread tcpThread;
    private DrawingSurfaceView drawingSurface;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Full-screen immersive mode
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        // Create the drawing surface view (full-screen black canvas with visual feedback)
        drawingSurface = new DrawingSurfaceView(this);
        setContentView(drawingSurface);

    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        // Reconnect if settings changed
        startConnectionThread();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopConnectionThread();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopConnectionThread();
    }

    /**
     * Starts (or restarts) the sender thread with current connection settings.
     */
    private void startConnectionThread() {
        stopConnectionThread();

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String mode = prefs.getString("mode", "udp");
        String hostIp = prefs.getString(KEY_HOST_IP, DEFAULT_HOST);
        int port = prefs.getInt(KEY_PORT, DEFAULT_PORT);

        if ("tcp".equals(mode)) {
            tcpThread = new TCPSenderThread("127.0.0.1", port);
            tcpThread.start();
            Log.i(TAG, "USB sender started");
        } else if (!hostIp.isEmpty()) {
            udpThread = new UDPSenderThread(hostIp, port);
            udpThread.start();
            Log.i(TAG, "Wi-Fi sender started");
        }
    }

    /**
     * Stops the sender threads if running.
     */
    private void stopConnectionThread() {
        if (udpThread != null) {
            udpThread.shutdown();
            udpThread = null;
        }
        if (tcpThread != null) {
            tcpThread.shutdown();
            tcpThread = null;
        }
    }

    /**
     * Hides the system UI for full-screen immersive mode.
     */
    private void hideSystemUI() {
        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );
    }

    /**
     * Core stylus event handler. This is the heart of the client.
     *
     * Filtering: Only processes TOOL_TYPE_STYLUS or TOOL_TYPE_ERASER events.
     * Extracts action, normalized X/Y (0.0–1.0), pressure, and button state.
     * Dispatches data to the UDP thread's lock-free queue for zero-alloc sending.
     *
     * Also handles historical batch events (ACTION_MOVE sends batched points)
     * to ensure no intermediate samples are lost.
     */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int toolType = event.getToolType(0);

        // Strict filter: only process stylus or eraser input
        if (toolType != MotionEvent.TOOL_TYPE_STYLUS
                && toolType != MotionEvent.TOOL_TYPE_ERASER) {
            return super.onTouchEvent(event);
        }

        int actionMasked = event.getActionMasked();
        int wireAction;

        switch (actionMasked) {
            case MotionEvent.ACTION_DOWN:
                wireAction = ACTION_STYLUS_DOWN;
                break;
            case MotionEvent.ACTION_MOVE:
                wireAction = ACTION_STYLUS_MOVE;
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                wireAction = ACTION_STYLUS_UP;
                break;
            case MotionEvent.ACTION_HOVER_MOVE:
                wireAction = ACTION_STYLUS_HOVER_MOVE;
                break;
            case MotionEvent.ACTION_HOVER_ENTER:
                wireAction = ACTION_STYLUS_HOVER_ENTER;
                break;
            case MotionEvent.ACTION_HOVER_EXIT:
                wireAction = ACTION_STYLUS_HOVER_EXIT;
                break;
            default:
                return super.onTouchEvent(event);
        }

        // Check stylus button state (side button)
        int buttons = 0;
        if ((event.getButtonState() & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0) {
            buttons |= 1;
        }
        if ((event.getButtonState() & MotionEvent.BUTTON_STYLUS_SECONDARY) != 0) {
            buttons |= 2;
        }

        float viewW = drawingSurface != null && drawingSurface.getWidth() > 0 ? drawingSurface.getWidth() : getResources().getDisplayMetrics().widthPixels;
        float viewH = drawingSurface != null && drawingSurface.getHeight() > 0 ? drawingSurface.getHeight() : getResources().getDisplayMetrics().heightPixels;
        viewW = Math.max(1.0f, viewW);
        viewH = Math.max(1.0f, viewH);

        // For ACTION_MOVE, process all historical (batched) events first
        if (actionMasked == MotionEvent.ACTION_MOVE) {
            int historySize = event.getHistorySize();
            for (int h = 0; h < historySize; h++) {
                float hx = clamp(event.getHistoricalX(h) / viewW);
                float hy = clamp(event.getHistoricalY(h) / viewH);
                float hp = clamp(event.getHistoricalPressure(h));

                enqueueEvent(ACTION_STYLUS_MOVE, hx, hy, hp, buttons, toolType);
            }
        }

        // Process the current event
        float x = clamp(event.getX() / viewW);
        float y = clamp(event.getY() / viewH);
        float pressure = clamp(event.getPressure());


        // Update the drawing surface for visual feedback
        if (drawingSurface != null) {
            drawingSurface.onStylusEvent(event.getX(), event.getY(), pressure, wireAction);
        }

        enqueueEvent(wireAction, x, y, pressure, buttons, toolType);

        return true;
    }

    /**
     * Also capture hover events (pen proximity without touching).
     */
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        int toolType = event.getToolType(0);

        if (toolType != MotionEvent.TOOL_TYPE_STYLUS
                && toolType != MotionEvent.TOOL_TYPE_ERASER) {
            return super.onGenericMotionEvent(event);
        }

        int actionMasked = event.getActionMasked();
        int wireAction;

        switch (actionMasked) {
            case MotionEvent.ACTION_HOVER_MOVE:
                wireAction = ACTION_STYLUS_HOVER_MOVE;
                break;
            case MotionEvent.ACTION_HOVER_ENTER:
                wireAction = ACTION_STYLUS_HOVER_ENTER;
                break;
            case MotionEvent.ACTION_HOVER_EXIT:
                wireAction = ACTION_STYLUS_HOVER_EXIT;
                break;
            default:
                return super.onGenericMotionEvent(event);
        }

        float viewW = drawingSurface != null && drawingSurface.getWidth() > 0 ? drawingSurface.getWidth() : getResources().getDisplayMetrics().widthPixels;
        float viewH = drawingSurface != null && drawingSurface.getHeight() > 0 ? drawingSurface.getHeight() : getResources().getDisplayMetrics().heightPixels;
        viewW = Math.max(1.0f, viewW);
        viewH = Math.max(1.0f, viewH);

        float x = clamp(event.getX() / viewW);
        float y = clamp(event.getY() / viewH);
        float pressure = 0.0f; // No pressure when hovering
        
        Log.d(TAG, String.format("Hover Raw: %.1f,%.1f | Norm: %.4f,%.4f", event.getX(), event.getY(), x, y));

        int buttons = 0;
        if ((event.getButtonState() & MotionEvent.BUTTON_STYLUS_PRIMARY) != 0) {
            buttons |= 1;
        }
        if ((event.getButtonState() & MotionEvent.BUTTON_STYLUS_SECONDARY) != 0) {
            buttons |= 2;
        }

        if (drawingSurface != null) {
            drawingSurface.onStylusEvent(event.getX(), event.getY(), pressure, wireAction);
        }

        enqueueEvent(wireAction, x, y, pressure, buttons, toolType);
        return true;
    }

    /**
     * Enqueue an event to the UDP sender thread.
     */
    private void enqueueEvent(int action, float x, float y, float pressure,
                              int buttons, int toolType) {
        // Tool type flag: 0 = pen, 1 = eraser
        int tool = (toolType == MotionEvent.TOOL_TYPE_ERASER) ? 1 : 0;
        
        if (tcpThread != null) {
            tcpThread.enqueue(action, x, y, pressure, buttons, tool);
        } else if (udpThread != null) {
            udpThread.enqueue(action, x, y, pressure, buttons, tool);
        }
    }

    /**
     * Clamp a float to the [0.0, 1.0] range.
     */
    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    /**
     * Handle back button to open settings.
     */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            Intent intent = new Intent(this, SettingsActivity.class);
            startActivity(intent);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}


