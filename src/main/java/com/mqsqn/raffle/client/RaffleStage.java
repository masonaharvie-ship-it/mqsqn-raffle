package com.mqsqn.raffle.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** The big centre-of-screen show that plays once the countdown is over. */
final class RaffleStage {
    private static long startedAt;
    private static boolean showing;

    private RaffleStage() {}

    static boolean active() {
        RaffleManager m = RaffleManager.INSTANCE;
        RaffleManager.State st = m.state();
        boolean on = st == RaffleManager.State.SPINNING || st == RaffleManager.State.ELIMINATING
                || (st == RaffleManager.State.ENDED && m.winner() != null
                && System.currentTimeMillis() - m.endedAtMs() < RaffleConfig.winnerSeconds * 1000L);
        if (on && !showing) startedAt = System.currentTimeMillis();
        showing = on;
        return on;
    }

    static void render(GuiGraphics g, Font font) {
        RaffleManager m = RaffleManager.INSTANCE;
        float in = RaffleConfig.animations ? Math.min(1f, (System.currentTimeMillis() - startedAt) / 450f) : 1f;
        float pop = 1f + 2.7f * (float) Math.pow(in - 1, 3) + 1.7f * (float) Math.pow(in - 1, 2); // small overshoot

        g.fill(0, 0, g.guiWidth(), g.guiHeight(), Ui.alpha(0, (int) (130 * in)));
        g.pose().pushMatrix();
        float size = Math.min(RaffleConfig.hudScale, Math.min(g.guiWidth() / 264f, g.guiHeight() / 204f));
        float px = 132 * size + Math.max(0, g.guiWidth() - 264 * size) * RaffleConfig.stageX / 100f;
        float py = 102 * size + Math.max(0, g.guiHeight() - 204 * size) * RaffleConfig.stageY / 100f;
        g.pose().translate(px, py);
        g.pose().scale(pop * size, pop * size);
        Ui.rounded(g, -131, -101, 262, 202, Ui.alpha(Ui.ACCENT, 100));
        Ui.rounded(g, -130, -100, 260, 200, Ui.BG);
        Ui.flow(g, -126, -100, 252, 2);
        Ui.centered(g, font, (m.isTest() ? "TEST  -  " : "") + Ui.fit(font, m.prize(), 180), 0, -90, Ui.GRAY);

        if (m.state() == RaffleManager.State.SPINNING) {
            if (m.mode() == RaffleManager.Mode.SLOTS) reel(g, font, m);
            else {
                RaffleHud.drawWheel(g, 0, -2, 62, m.wheelSize(), m.wheelRotation());
                RaffleManager.Entrant c = m.spinCurrent();
                if (c != null) Ui.big(g, font, Ui.fit(font, c.display(), 150), 0, 70, 1.6f, Ui.WHITE);
            }
        } else if (m.state() == RaffleManager.State.ELIMINATING) {
            lastStanding(g, font, m);
        } else if (m.winner() != null) {
            winner(g, font, m);
        }
        g.pose().popMatrix();
    }

    private static void reel(GuiGraphics g, Font font, RaffleManager m) {
        double pos = m.reelPosition();
        int base = (int) Math.floor(pos);
        float speed = 1f - m.spinProgress();
        Ui.rounded(g, -100, -20, 200, 36, Ui.PANEL_LIGHT);
        for (int i = -2; i <= 3; i++) {
            int y = (int) ((i - (pos - base - 0.5)) * 30) - 7;
            if (y < -70 || y > 64) continue;
            String name = Ui.fit(font, m.reelName(base + i).display(), 110);
            int a = Math.max(40, 255 - Math.abs(y + 2) * 3);
            if (RaffleConfig.blur && speed > 0.2f) {
                for (int k = 1; k <= 3; k++) {
                    Ui.big(g, font, name, 0, y - (int) (k * speed * 6), 1.6f, Ui.alpha(Ui.WHITE, a / (k + 2)));
                }
            }
            Ui.big(g, font, name, 0, y, 1.6f, Ui.alpha(Ui.WHITE, a));
        }
        g.fill(-110, -3, -101, -1, Ui.ACCENT);
        g.fill(101, -3, 110, -1, Ui.ACCENT);
    }

    private static void lastStanding(GuiGraphics g, Font font, RaffleManager m) {
        List<RaffleManager.Entrant> all = m.allEntrants();
        // with a big crowd only the people still in are listed
        if (all.size() > 24) all.removeIf(e -> !m.stillIn(e));
        Ui.centered(g, font, m.remainingCount() + " LEFT", 0, -76, Ui.CYAN);
        for (int i = 0; i < Math.min(24, all.size()); i++) {
            RaffleManager.Entrant e = all.get(i);
            boolean alive = m.stillIn(e);
            int x = -122 + (i % 3) * 82, y = -62 + (i / 3) * 19;
            Ui.rounded(g, x, y, 80, 17, alive ? Ui.PANEL_LIGHT : 0x60501820);
            Ui.centered(g, font, Ui.fit(font, e.display(), 74), x + 40, y + 5, alive ? Ui.WHITE : 0x80FF6B6B);
        }
    }

    private static void winner(GuiGraphics g, Font font, RaffleManager m) {
        double t = (System.currentTimeMillis() - m.endedAtMs()) / 1000.0;
        RaffleManager.Entrant w = m.winner();
        float grow = RaffleConfig.animations ? (float) Math.min(1.0, t / 0.4) : 1f;
        float pulse = RaffleConfig.animations ? (float) Math.sin(t * 4) * 0.08f : 0f;
        Ui.big(g, font, "WINNER", 0, -50, 2f, Ui.YELLOW);
        String name = Ui.fit(font, w.display(), 75);
        Ui.big(g, font, name, 0, -12, 3f * grow + pulse, Ui.WHITE);
        Ui.centered(g, font, w.handle(), 0, 30, Ui.GRAY);
        if (!RaffleConfig.confetti) return;
        int[] colors = {Ui.ACCENT, Ui.CYAN, Ui.YELLOW, Ui.GREEN, Ui.WHITE};
        for (int i = 0; i < 90; i++) {
            double angle = i * 2.399, v = 60 + (i * 37 % 110);
            int x = (int) (Math.cos(angle) * v * t);
            int y = (int) (Math.sin(angle) * v * t + 45 * t * t);
            if (Math.abs(x) > g.guiWidth() / 2 || y > g.guiHeight() / 2) continue;
            g.fill(x, y, x + 2 + i % 2, y + 3, colors[i % colors.length]);
        }
    }
}
