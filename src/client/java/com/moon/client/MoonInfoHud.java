package com.moon.client;

import java.util.ArrayList;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small pink info tags in the top-right corner: FPS and coordinates. */
final class MoonInfoHud {
    private MoonInfoHud() {}

    static void hud(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        var cfg = MoonConfig.current;
        if (mc.player == null) {
            return;
        }
        var lines = new ArrayList<String>();
        if (cfg.fps) {
            lines.add(mc.getFps() + " FPS");
        }
        if (cfg.coords) {
            var p = mc.player.blockPosition();
            lines.add("XYZ " + p.getX() + " " + p.getY() + " " + p.getZ());
        }
        int y = 4;
        for (String s : lines) {
            int w = mc.font.width(s) + 10;
            int x = g.guiWidth() - w - 4;
            g.fill(x + 1, y, x + w - 1, y + 13, 0xe6fdf2ff);
            g.fill(x, y + 1, x + w, y + 12, 0xe6fdf2ff);
            g.text(mc.font, s, x + 5, y + 3, 0xff7a4a62, false);
            y += 16;
        }
    }
}
