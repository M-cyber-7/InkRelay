package com.boox.server;

/**
 * Aspect Ratio Mapper — maps normalized tablet coordinates (0.0–1.0) to
 * normalized monitor coordinates (0.0–1.0) while preserving drawing proportions.
 *
 * The BOOX Note Air 4C has a portrait-oriented screen (1404×1872, aspect ~3:4).
 * A typical PC monitor is landscape (e.g. 16:9). Without mapping, drawing a
 * circle on the tablet would produce an ellipse on the monitor.
 *
 * Two mapping modes are supported:
 *
 * 1. LETTERBOX (default):
 *    Maps the tablet's full area to the largest centered rectangle on the
 *    monitor that preserves the tablet's aspect ratio. Unused monitor regions
 *    become dead zones (the pen cannot reach them). This preserves 1:1
 *    proportions — circles remain circles.
 *
 * 2. STRETCH:
 *    Maps the tablet's full area to the monitor's full area. Uses the entire
 *    monitor surface but introduces aspect ratio distortion — circles may
 *    become ellipses. Useful when full monitor coverage is more important
 *    than exact proportions.
 *
 *
 * Visual example (Letterbox, 3:4 tablet → 16:9 monitor):
 *
 *   Monitor: ┌────────────────────────────────┐
 *            │░░░░░│                    │░░░░░│
 *            │░░░░░│   Active drawing   │░░░░░│
 *            │░░░░░│       area         │░░░░░│
 *            │░░░░░│                    │░░░░░│
 *            └────────────────────────────────┘
 *             dead                       dead
 *             zone                       zone
 */
public class AspectRatioMapper {

    private final int monitorWidth;
    private final int monitorHeight;
    private final float tabletAspect;  // width/height of tablet
    private final String mode;

    // Precomputed letterbox parameters (in normalized 0–1 space)
    private final float activeX;      // Start X of active region (0–1)
    private final float activeY;      // Start Y of active region (0–1)
    private final float activeW;      // Width of active region (0–1)
    private final float activeH;      // Height of active region (0–1)

    /**
     * @param monitorWidth  Monitor width in pixels
     * @param monitorHeight Monitor height in pixels
     * @param tabletAspect  Tablet width / tablet height (e.g. 1404/1872 ≈ 0.75)
     * @param mode          "letterbox" or "stretch"
     */
    public AspectRatioMapper(int monitorWidth, int monitorHeight,
                             float tabletAspect, String mode) {
        if (monitorWidth <= 0 || monitorHeight <= 0) {
            java.awt.Dimension screenSize = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            this.monitorWidth = screenSize.width;
            this.monitorHeight = screenSize.height;
        } else {
            this.monitorWidth = monitorWidth;
            this.monitorHeight = monitorHeight;
        }
        this.tabletAspect = tabletAspect;
        this.mode = mode;

        if ("letterbox".equals(mode)) {
            float monitorAspect = (float) monitorWidth / monitorHeight;

            if (tabletAspect < monitorAspect) {
                // Tablet is taller (narrower) than monitor
                // Fit by height → use full monitor height, center horizontally
                activeH = 1.0f;
                activeW = tabletAspect / monitorAspect;
                activeX = (1.0f - activeW) / 2.0f;
                activeY = 0.0f;
            } else {
                // Tablet is wider than monitor (unusual, but handle it)
                // Fit by width → use full monitor width, center vertically
                activeW = 1.0f;
                activeH = monitorAspect / tabletAspect;
                activeX = 0.0f;
                activeY = (1.0f - activeH) / 2.0f;
            }

            System.out.println("    Letterbox active region: " +
                    String.format("(%.3f, %.3f) size %.3f x %.3f", activeX, activeY, activeW, activeH));
            System.out.println("    Pixel region: " +
                    String.format("(%d, %d) to (%d, %d)",
                            (int)(activeX * monitorWidth), (int)(activeY * monitorHeight),
                            (int)((activeX + activeW) * monitorWidth),
                            (int)((activeY + activeH) * monitorHeight)));
        } else {
            // Stretch mode: active region is the entire monitor
            activeX = 0.0f;
            activeY = 0.0f;
            activeW = 1.0f;
            activeH = 1.0f;
        }
    }

    /**
     * Map normalized tablet X (0.0–1.0) to normalized monitor X (0.0–1.0).
     */
    public float mapX(float tabletX) {
        float monitorX = activeX + tabletX * activeW;
        return Math.max(0f, Math.min(1f, monitorX));
    }

    /**
     * Map normalized tablet Y (0.0–1.0) to normalized monitor Y (0.0–1.0).
     */
    public float mapY(float tabletY) {
        float monitorY = activeY + tabletY * activeH;
        return Math.max(0f, Math.min(1f, monitorY));
    }

    public int getMonitorWidth() { return monitorWidth; }
    public int getMonitorHeight() { return monitorHeight; }
}
