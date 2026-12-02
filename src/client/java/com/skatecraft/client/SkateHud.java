package com.skatecraft.client;

import com.skatecraft.SkateHudState;
import com.skatecraft.entity.SkateboardEntity;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

public class SkateHud implements HudElement {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int YELLOW = 0xFFFFE066;

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Font font = mc.font;
        int w = g.guiWidth();
        int h = g.guiHeight();
        boolean riding = mc.player.getVehicle() instanceof SkateboardEntity;

        if (riding || SkateHudState.totalScore > 0) {
            String score = "SCORE " + String.format("%,d", SkateHudState.totalScore);
            g.drawString(font, score, w - font.width(score) - 6, 6, YELLOW);
            String best = "BEST COMBO " + String.format("%,d", SkateHudState.bestCombo);
            g.drawString(font, best, w - font.width(best) - 6, 17, 0xFFAAAAAA);
        }

        if (mc.player.getVehicle() instanceof SkateboardEntity board) {
            List<String> tricks = board.comboTricks;
            if (!tricks.isEmpty()) {
                int from = Math.max(0, tricks.size() - 4);
                String line = (from > 0 ? "... + " : "") + String.join(" + ", tricks.subList(from, tricks.size()));
                g.drawCenteredString(font, line, w / 2, h / 2 + 30, WHITE);
                String pts = String.format("%,d", board.comboPoints) + " x " + tricks.size();
                g.drawCenteredString(font, pts, w / 2, h / 2 + 42, YELLOW);
            }

            if (board.grinding || board.manualing) {
                drawMeter(g, w / 2, h / 2 - 30, board.balance);
            }

            int charge = board.popCharge();
            if (charge > 0) {
                int bw = 40;
                int x = w / 2 - bw / 2;
                int y = h / 2 + 18;
                g.fill(x, y, x + bw, y + 3, 0x80000000);
                g.fill(x, y, x + bw * charge / 12, y + 3, 0xFF55FF55);
            }
        }

        if (WastedClient.isActive()) {
            drawWasted(g, font, w, h);
            return;
        }

        if (SkateHudState.popupTicks > 0) {
            g.pose().pushMatrix();
            g.pose().translate(w / 2f, h / 3f);
            g.pose().scale(2f, 2f);
            g.drawCenteredString(font, SkateHudState.popup, 0, 0, SkateHudState.popupColor);
            g.pose().popMatrix();
        }
    }

    /** Dark, washed-out screen with a big red WASTED that slams in. */
    private static void drawWasted(GuiGraphics g, Font font, int w, int h) {
        int t = WastedClient.ticks();
        int alpha = Math.min(0xA0, t * 12);
        g.fill(0, 0, w, h, (alpha << 24) | 0x1A1A1A);
        if (t < 6) return;
        // Text punches in big then settles.
        float scale = 4f + Math.max(0f, 8 - t) * 0.6f;
        g.pose().pushMatrix();
        g.pose().translate(w / 2f, h / 2f - 10f);
        g.pose().scale(scale, scale);
        g.drawCenteredString(font, "WASTED", 0, -4, 0xFFD42A2A);
        g.pose().popMatrix();
        if (SkateHudState.popupTicks > 0 || t < 40) {
            g.drawCenteredString(font, SkateHudState.popup, w / 2, h / 2 + 22, 0xFFDDDDDD);
        }
    }

    /** Grind balance bar: keep the marker in the middle with A / D. */
    private static void drawMeter(GuiGraphics g, int cx, int y, float balance) {
        int half = 50;
        g.fill(cx - half, y, cx + half, y + 5, 0x90000000);
        g.fill(cx - 12, y, cx + 12, y + 5, 0x6055FF55);
        int mx = cx + Math.round(balance * half);
        int color = Math.abs(balance) > 0.7f ? 0xFFFF5555 : 0xFFFFFFFF;
        g.fill(mx - 1, y - 2, mx + 2, y + 7, color);
    }
}
