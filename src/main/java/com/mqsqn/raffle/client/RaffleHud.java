package com.mqsqn.raffle.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Draws the giveaway overlay. Position and scale come from RaffleConfig (edit them in HudEditScreen). */
public final class RaffleHud {
    public record Data(String prize, String keyword, String timer, int entrants, String winner, boolean ended) {}

    private static final int PAD = 6;
    private static final int ACCENT_W = 3;

    private RaffleHud() {}

    public static Data live() {
        RaffleManager m = RaffleManager.INSTANCE;
        boolean ended = m.state() == RaffleManager.State.ENDED;
        long secs = (m.remainingMs() + 999) / 1000;
        return new Data(m.prize(), m.keyword(), RaffleConfig.formatDuration(secs), m.entrantCount(), m.winner(), ended);
    }

    /** Sample data shown in the HUD editor when no giveaway is running. */
    public static Data demo() {
        return new Data(RaffleConfig.prize, RaffleConfig.keyword, RaffleConfig.formatDuration(RaffleConfig.durationSeconds), 12, "", false);
    }

    private static String prizeLine(Font font, Data d) {
        return Ui.fit(font, "Prize: " + d.prize(), 220);
    }

    private static String instruction(Data d) {
        if (d.ended()) return d.winner().isEmpty() ? "Giveaway ended" : "Giveaway ended - winner drawn!";
        return null; // drawn as colored segments
    }

    private static String bigText(Font font, Data d) {
        if (!d.ended()) return d.timer();
        return d.winner().isEmpty() ? "No winner" : "@" + Ui.fit(font, d.winner(), 110);
    }

    /** Unscaled width and height in GUI pixels. */
    public static int[] size(Font font, Data d) {
        String entered = d.entrants() + " entered";
        int header = font.width("GIVEAWAY") + 12 + font.width(entered);
        int prize = font.width(prizeLine(font, d));
        int instr = d.ended() ? font.width(instruction(d))
                : font.width("Type ") + font.width(d.keyword()) + font.width(" to ENTER");
        int big = font.width(bigText(font, d)) * 2;
        int w = Math.max(Math.max(150, big), Math.max(Math.max(header, prize), instr)) + PAD * 2 + ACCENT_W;
        int h = PAD + 12 + 12 + 14 + 10 + 18 + PAD;
        return new int[]{w, h};
    }

    public static void render(GuiGraphics g, Font font, Data d, int x, int y, float scale) {
        int[] size = size(font, d);
        int w = size[0], h = size[1];
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(scale, scale);

        Ui.rounded(g, 0, 0, w, h, 0xC0101018);
        g.fill(0, 1, ACCENT_W, h - 1, Ui.ACCENT);

        int tx = ACCENT_W + PAD;
        int ty = PAD;
        Ui.text(g, font, "GIVEAWAY", tx, ty, Ui.ACCENT);
        String entered = d.entrants() + " entered";
        Ui.text(g, font, entered, w - PAD - font.width(entered), ty, Ui.GRAY);

        ty += 12;
        Ui.text(g, font, prizeLine(font, d), tx, ty, Ui.YELLOW);

        ty += 12;
        if (d.ended()) {
            Ui.text(g, font, instruction(d), tx, ty, Ui.WHITE);
        } else {
            int cx = tx;
            Ui.text(g, font, "Type ", cx, ty, Ui.WHITE);
            cx += font.width("Type ");
            Ui.text(g, font, d.keyword(), cx, ty, Ui.CYAN);
            cx += font.width(d.keyword());
            Ui.text(g, font, " to ENTER", cx, ty, Ui.WHITE);
        }

        ty += 14;
        Ui.text(g, font, d.ended() ? "WINNER" : "TIME LEFT", tx, ty, Ui.GRAY);

        ty += 10;
        g.pose().pushMatrix();
        g.pose().translate((float) tx, (float) ty);
        g.pose().scale(2f, 2f);
        int color = d.ended() ? Ui.YELLOW : Ui.WHITE;
        Ui.text(g, font, bigText(font, d), 0, 0, color);
        g.pose().popMatrix();

        g.pose().popMatrix();
    }

    public static int clamp(int value, int max) {
        return Math.max(0, Math.min(value, Math.max(0, max)));
    }

    /** Registered with Fabric's HUD API in MqsqnRaffleClient. */
    public static void renderHudElement(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!RaffleConfig.showHud || !RaffleManager.INSTANCE.hudActive()) return;
        if (mc.screen instanceof HudEditScreen) return;
        Font font = mc.font;
        Data d = live();
        int[] size = size(font, d);
        float s = RaffleConfig.hudScale;
        int x = clamp(RaffleConfig.hudX, g.guiWidth() - (int) (size[0] * s));
        int y = clamp(RaffleConfig.hudY, g.guiHeight() - (int) (size[1] * s));
        render(g, font, d, x, y, s);
    }
}
