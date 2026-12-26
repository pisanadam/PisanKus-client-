package com.pisankus.glass.mc;

import com.pisankus.glass.model.Features;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Where the player looks and how far: zoom, looking around freely, and where a place in the world is on the screen. */
public final class View {
    private static boolean zooming;
    private static double times = 1;
    private static double shown = 1;
    private static long frame;
    private static boolean smoothBefore;

    private static boolean looking;
    private static float yaw;
    private static float pitch;
    private static CameraType typeBefore;

    /** Of the last frame, up and down, in degrees. */
    private static double fov = 70;
    private static float partial;

    // --- Zoom ---

    /** What the game wants to show, and what it gets. Asked once a frame. */
    public static double fov(double wanted, float partialTick) {
        partial = partialTick;
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - frame) / 1e9);
        frame = now;
        double aim = zooming ? times : 1;
        if (Features.ZOOM.smooth.on()) {
            shown += (aim - shown) * (1 - Math.exp(-seconds * 18));
            if (Math.abs(aim - shown) < 0.002) shown = aim;
        } else {
            shown = aim;
        }
        // As a lens does it: twice as near is half as wide on the screen, not half the angle.
        fov = shown == 1 ? wanted : Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(wanted) / 2) / shown));
        return fov;
    }

    /** Whether the wheel was for the zoom. */
    public static boolean scroll(double by) {
        if (!zooming || !Features.ZOOM.scroll.on() || by == 0) return false;
        times = Math.max(1.2, Math.min(60, times * Math.pow(1.18, Math.signum(by))));
        return true;
    }

    private static void zoom(Minecraft minecraft, boolean on) {
        if (on == zooming) return;
        zooming = on;
        if (on) {
            times = Features.ZOOM.times.get();
            smoothBefore = minecraft.options.smoothCamera;
            if (Features.ZOOM.cinema.on()) minecraft.options.smoothCamera = true;
        } else {
            minecraft.options.smoothCamera = smoothBefore;
        }
    }

    // --- Looking around ---

    private static void look(Minecraft minecraft, boolean on) {
        if (on == looking) return;
        looking = on;
        if (on) {
            yaw = minecraft.player.getViewYRot(1);
            pitch = minecraft.player.getViewXRot(1);
            typeBefore = minecraft.options.getCameraType();
            minecraft.options.setCameraType(Features.FREELOOK.from.is("front") ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
        } else {
            minecraft.options.setCameraType(typeBefore);
        }
    }

    /** The mouse turns the camera and not the player. Returns false when it turns the player, as ever. */
    public static boolean turn(double x, double y) {
        if (!looking) return false;
        yaw += (float) (x * 0.15);
        pitch = (float) Math.max(-90, Math.min(90, pitch + y * 0.15));
        return true;
    }

    /** How much of what the mouse did counts. */
    public static double pace() {
        return zooming && Features.ZOOM.slow.on() ? 1 / shown : 1;
    }

    public static float yaw(float player) {
        return looking ? yaw : player;
    }

    public static float pitch(float player) {
        return looking ? pitch : player;
    }

    static void tick(Minecraft minecraft) {
        boolean free = minecraft.gui.screen() == null;
        zoom(minecraft, Features.ZOOM.on() && wanted(Keys.ZOOM, Features.ZOOM.mode.is("toggle"), zooming, free));
        look(minecraft, Features.FREELOOK.on() && wanted(Keys.FREELOOK, Features.FREELOOK.mode.is("toggle"), looking, free));
    }

    private static boolean wanted(Keys.Own key, boolean toggle, boolean now, boolean free) {
        boolean clicked = key.clicks() % 2 == 1;
        if (toggle) return clicked != now;
        return free && key.held();
    }

    /** The world is gone. */
    static void leave(Minecraft minecraft) {
        zoom(minecraft, false);
        look(minecraft, false);
        shown = 1;
    }

    // --- Places on the screen ---

    static float partial() {
        return partial;
    }

    /** Where a place is on the screen, in the units of the interface, and how far away: x, y, blocks. Null when it is behind. */
    static float[] project(Minecraft minecraft, double x, double y, double z) {
        Camera camera = minecraft.gameRenderer.mainCamera();
        Vec3 eye = camera.position();
        double dx = x - eye.x;
        double dy = y - eye.y;
        double dz = z - eye.z;
        double turn = Math.toRadians(camera.yRot());
        double tilt = Math.toRadians(camera.xRot());
        double sin = Math.sin(turn);
        double cos = Math.cos(turn);
        double level = Math.cos(tilt);
        double down = Math.sin(tilt);
        double depth = -sin * level * dx - down * dy + cos * level * dz;
        if (depth < 0.1) return null;
        double right = -cos * dx - sin * dz;
        double up = -sin * down * dx + level * dy + cos * down * dz;
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        double scale = height / 2.0 / Math.tan(Math.toRadians(fov) / 2) / depth;
        return new float[]{(float) (width / 2.0 + right * scale), (float) (height / 2.0 - up * scale),
                (float) Math.sqrt(dx * dx + dy * dy + dz * dz)};
    }

    private View() {
    }
}
