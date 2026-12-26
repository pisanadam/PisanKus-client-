package com.pisankus.glass.mc;

import com.pisankus.glass.model.Features;
import com.pisankus.glass.model.Waypoints;
import com.pisankus.glass.model.hud.Pen;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/** Words that hang in the world: the marks of the player, and the time a TNT has left. */
final class Labels {
    static void draw(Minecraft minecraft, Pen pen) {
        if (Features.MARKS.on()) {
            for (Waypoints.Mark mark : Waypoints.here()) mark(minecraft, pen, mark);
        }
        if (Features.TNT.on()) {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof PrimedTnt tnt) tnt(minecraft, pen, tnt);
            }
        }
    }

    private static void mark(Minecraft minecraft, Pen pen, Waypoints.Mark mark) {
        float[] at = View.project(minecraft, mark.x() + 0.5, mark.y() + 1.5, mark.z() + 0.5);
        if (at == null || at[2] < 2) return;
        String text = mark.name();
        if (Features.MARKS.away.on()) text += "  " + (at[2] < 1000 ? Math.round(at[2]) + " m" : String.format("%.1f km", at[2] / 1000));
        sign(pen, text, at, 0.8f, Features.MARKS.color.argb(), true);
    }

    private static void tnt(Minecraft minecraft, Pen pen, PrimedTnt tnt) {
        // Only what the player can see: walls stay walls.
        if (tnt.distanceTo(minecraft.player) > 48 || !minecraft.player.hasLineOfSight(tnt)) return;
        Vec3 place = tnt.getPosition(View.partial());
        float[] at = View.project(minecraft, place.x, place.y + 1.4, place.z);
        if (at == null) return;
        //? >=1.17
        float left = Math.max(0, (tnt.getFuse() - View.partial()) / 20);
        //? else
        //~ float left = Math.max(0, (tnt.getLife() - View.partial()) / 20);
        //? end
        int color = 0xFFFFFFFF;
        if (Features.TNT.tint.on()) {
            float calm = Math.min(1, left / 4);
            color = 0xFF000000 | (int) (calm < 0.5 ? 255 : 255 * 2 * (1 - calm)) << 16 | (int) (calm > 0.5 ? 255 : 255 * 2 * calm) << 8 | 0x30;
        }
        sign(pen, String.format("%.1f", left), at, Math.max(0.6f, Math.min(1.8f, 8 / at[2])), color, false);
    }

    /** {@code dot} puts the colour into a spot in front of the text instead of into the text. */
    private static void sign(Pen pen, String text, float[] at, float scale, int color, boolean dot) {
        int width = pen.measure(text) + (dot ? 9 : 0);
        if (at[0] < -width || at[0] > pen.width() + width || at[1] < -20 || at[1] > pen.height() + 20) return;
        pen.push(at[0], at[1], scale);
        pen.panel(-width / 2f - 4, -7, width + 8, 14, 5, 0x90101418);
        if (dot) pen.panel(-width / 2f, -2.5f, 5, 5, 2.5f, color);
        pen.text(text, -width / 2f + (dot ? 9 : 0), -4, dot ? 0xFFFFFFFF : color, true);
        pen.pop();
    }

    private Labels() {
    }
}
