package com.mqsqn.raffle.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Tiny drawing helpers. Colors are ARGB; alpha must be set or text/fills are invisible in 1.21.6+. */
final class Ui {
    static int BG = 0xF0141420;
    static int PANEL = 0xFF1E1E2E;
    static int PANEL_LIGHT = 0xFF2A2A3E;
    static int ACCENT = 0xFFFE2C55;
    static int CYAN = 0xFF25F4EE;
    static final int WHITE = 0xFFFFFFFF;
    static final int GRAY = 0xFFA0A0B8;
    static final int GREEN = 0xFF5CE08A;
    static final int YELLOW = 0xFFFFD34D;
    static final int RED = 0xFFFF6B6B;
    static final int FAINT = 0x88A0A0B8;

    private Ui() {}

    static final String[] THEMES = {"Violet", "Ocean", "Sunset", "Mint", "Mono"};
    private static final int[][] COLORS = { // accent, second accent, background, panel, light panel
            {0x8B5CF6, 0xEC4899, 0x0F0D1A, 0x1A1729, 0x252038},
            {0x3B82F6, 0x22D3EE, 0x0A111E, 0x121C2E, 0x1B2940},
            {0xF97316, 0xF43F5E, 0x170F12, 0x24171C, 0x332127},
            {0x10B981, 0xA3E635, 0x0A1412, 0x12201D, 0x1A2E29},
            {0xE5E7EB, 0x9CA3AF, 0x0E0F12, 0x191B20, 0x25282F}};

    /** Applies the chosen theme and opacity. */
    static void apply() {
        int[] c = COLORS[Math.floorMod(RaffleConfig.theme, COLORS.length)];
        int alpha = RaffleConfig.opacity * 255 / 100;
        ACCENT = 0xFF000000 | c[0];
        CYAN = 0xFF000000 | c[1];
        BG = alpha(c[2], alpha);
        PANEL = alpha(c[3], alpha);
        PANEL_LIGHT = alpha(c[4], alpha);
    }

    static int alpha(int color, int a) {
        return (color & 0xFFFFFF) | (Math.max(0, Math.min(255, a)) << 24);
    }

    static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int x = (a >>> shift) & 255, y = (b >>> shift) & 255;
            out |= (int) (x + (y - x) * t) << shift;
        }
        return out;
    }

    static void rounded(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 3, y, x + w - 3, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, color);
        g.fill(x, y + 3, x + w, y + h - 3, color);
        g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, color);
        g.fill(x + 3, y + h - 1, x + w - 3, y + h, color);
    }

    /** A thin line that flows between the two theme colors. */
    static void flow(GuiGraphics g, int x, int y, int w, int h) {
        double t = RaffleConfig.animations ? System.currentTimeMillis() / 700.0 : 0;
        for (int i = 0; i < w; i += 4) {
            float k = (float) (0.5 + 0.5 * Math.sin(i / 45.0 - t));
            g.fill(x + i, y, x + Math.min(w, i + 4), y + h, mix(ACCENT, CYAN, k));
        }
    }

    static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    static void text(GuiGraphics g, Font font, String s, int x, int y, int color) {
        g.drawString(font, s, x, y, color, false);
    }

    static void centered(GuiGraphics g, Font font, String s, int cx, int y, int color) {
        g.drawString(font, s, cx - font.width(s) / 2, y, color, false);
    }

    static void big(GuiGraphics g, Font font, String s, int cx, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate((float) cx, (float) y);
        g.pose().scale(scale, scale);
        g.drawString(font, s, -font.width(s) / 2, 0, color, true);
        g.pose().popMatrix();
    }

    static String fit(Font font, String s, int maxWidth) {
        if (font.width(s) <= maxWidth) return s;
        return font.plainSubstrByWidth(s, maxWidth - font.width("...")) + "...";
    }
}
