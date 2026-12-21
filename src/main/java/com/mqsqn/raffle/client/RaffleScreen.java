package com.mqsqn.raffle.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Main menu: one panel, settings on the left, entrants and winner on the right. */
public final class RaffleScreen extends Screen {
    private static final int PW = 400;
    private static final int PH = 250;
    private static final int LIST_ROWS = 15;
    private static final int LIST_W = 156;

    private EditBox prizeBox, keywordBox, userBox, durBox;
    private long openedAt;
    private Flat startBtn, drawBtn, hudBtn, editHudBtn, modeBtn;
    private int left, top, scroll;
    private boolean keywordBad, durBad;
    private String notice = "";
    private long noticeUntil;

    public RaffleScreen() {
        super(Component.literal("mqsqn Raffle"));
    }

    @Override
    protected void init() {
        left = (width - PW) / 2;
        top = (height - PH) / 2;
        int x0 = left + 14;
        int fw = 200;
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        Ui.apply();

        addRenderableWidget(new Flat("Theme", left + 108, top + 3, 70, 16, b -> {
            RaffleConfig.theme = (RaffleConfig.theme + 1) % Ui.THEMES.length;
            Ui.apply();
            b.setMessage(Component.literal(Ui.THEMES[RaffleConfig.theme]));
        })).setMessage(Component.literal(Ui.THEMES[RaffleConfig.theme]));
        addRenderableWidget(new Flat("Opacity " + RaffleConfig.opacity + "%", left + 181, top + 3, 76, 16, b -> {
            RaffleConfig.opacity = RaffleConfig.opacity >= 100 ? 40 : RaffleConfig.opacity + 10;
            Ui.apply();
            b.setMessage(Component.literal("Opacity " + RaffleConfig.opacity + "%"));
        }));
        addRenderableWidget(new Flat(RaffleConfig.animations ? "Motion on" : "Motion off", left + 260, top + 3, 58, 16, b -> {
            RaffleConfig.animations = !RaffleConfig.animations;
            b.setMessage(Component.literal(RaffleConfig.animations ? "Motion on" : "Motion off"));
        }));

        prizeBox = box(x0, top + 37, fw, 60, "What are you giving away?", RaffleConfig.prize);
        prizeBox.setResponder(v -> RaffleConfig.prize = v.trim());

        keywordBox = box(x0, top + 67, fw, 24, "enter", RaffleConfig.keyword);
        keywordBox.setResponder(v -> {
            keywordBad = !RaffleConfig.validKeyword(v.trim());
            if (!keywordBad) RaffleConfig.keyword = v.trim();
            keywordBox.setTextColor(keywordBad ? Ui.RED : Ui.WHITE);
        });

        userBox = box(x0, top + 97, fw, 30, "@yourtiktok", RaffleConfig.tiktokUsername.isEmpty() ? "" : "@" + RaffleConfig.tiktokUsername);
        userBox.setResponder(v -> {
            String n = RaffleConfig.normalizeUsername(v);
            if (v.isBlank() || !n.isEmpty()) RaffleConfig.tiktokUsername = n;
            userBox.setTextColor(!v.isBlank() && n.isEmpty() ? Ui.RED : Ui.WHITE);
        });

        durBox = box(x0, top + 127, 84, 12, "5m", compactDuration(RaffleConfig.durationSeconds));
        durBox.setResponder(v -> {
            int s = RaffleConfig.parseDuration(v);
            durBad = s < 0;
            if (!durBad) RaffleConfig.durationSeconds = s;
            durBox.setTextColor(durBad ? Ui.RED : Ui.WHITE);
        });
        addRenderableWidget(new Flat("1m", x0 + 88, top + 127, 36, 18, b -> durBox.setValue("1m")));
        addRenderableWidget(new Flat("5m", x0 + 126, top + 127, 36, 18, b -> durBox.setValue("5m")));
        addRenderableWidget(new Flat("10m", x0 + 164, top + 127, 36, 18, b -> durBox.setValue("10m")));

        modeBtn = addRenderableWidget(new Flat("MODE", x0, top + 174, fw, 20, b -> {
            RaffleConfig.mode = RaffleConfig.mode.next();
            RaffleConfig.save();
            refresh();
        }));

        startBtn = addRenderableWidget(new Flat("START GIVEAWAY", x0, top + 198, 99, 20, b -> onStart()));
        drawBtn = addRenderableWidget(new Flat("DRAW WINNER", x0 + 101, top + 198, 99, 20, b -> onDraw()));
        hudBtn = addRenderableWidget(new Flat("HUD", x0, top + 222, 99, 20, b -> {
            RaffleConfig.showHud = !RaffleConfig.showHud;
            refresh();
        }));
        editHudBtn = addRenderableWidget(new Flat("MOVE / SCALE HUD", x0 + 101, top + 222, 99, 20, b -> {
            RaffleConfig.save();
            minecraft.setScreen(new HudEditScreen(this));
        }));
        refresh();
    }

    private EditBox box(int x, int y, int w, int maxLen, String hint, String value) {
        EditBox b = new EditBox(font, x + 6, y + 5, w - 12, 10, Component.empty());
        b.setBordered(false);
        b.setMaxLength(maxLen);
        b.setHint(Component.literal(hint));
        b.setValue(value);
        return addRenderableWidget(b);
    }

    private static String compactDuration(int s) {
        if (s % 3600 == 0) return (s / 3600) + "h";
        if (s % 60 == 0) return (s / 60) + "m";
        return s + "s";
    }

    private void notice(String msg) {
        notice = msg;
        noticeUntil = System.currentTimeMillis() + 4000;
    }

    private static boolean active(RaffleManager.State st) {
        return st == RaffleManager.State.RUNNING || st == RaffleManager.State.ELIMINATING
                || st == RaffleManager.State.SPINNING;
    }

    private void onStart() {
        RaffleManager m = RaffleManager.INSTANCE;
        if (active(m.state())) {
            m.cancel();
            notice("Giveaway cancelled.");
            return;
        }
        if (keywordBad || !RaffleConfig.validKeyword(RaffleConfig.keyword)) { notice("Entry word: letters/numbers only, up to 24."); return; }
        if (durBad) { notice("Duration: use 5m, 90s or 1:30."); return; }
        if (RaffleConfig.prize.isBlank()) { notice("Type a prize first."); return; }
        RaffleConfig.save();
        m.start(RaffleConfig.durationSeconds * 1000L, RaffleConfig.prize, RaffleConfig.keyword, RaffleConfig.mode);
        scroll = 0;
        notice("Giveaway started.");
    }

    private void onDraw() {
        RaffleManager m = RaffleManager.INSTANCE;
        if (m.state() == RaffleManager.State.RUNNING) {
            m.end(true);
        } else if (m.state() == RaffleManager.State.ENDED && !m.reroll()) {
            notice("No more entrants to draw.");
        }
        scroll = 0;
    }

    private void refresh() {
        RaffleManager m = RaffleManager.INSTANCE;
        RaffleManager.State st = m.state();
        RaffleManager.Mode cm = RaffleConfig.mode;
        startBtn.setMessage(Component.literal(active(st) ? "CANCEL" : "START GIVEAWAY"));
        drawBtn.active = st == RaffleManager.State.RUNNING || st == RaffleManager.State.ENDED;
        String drawLabel;
        if (st == RaffleManager.State.RUNNING) {
            drawLabel = cm == RaffleManager.Mode.LAST_STANDING ? "END & ELIMINATE"
                    : cm == RaffleManager.Mode.WHEEL ? "END & SPIN" : "END & DRAW";
        } else if (st == RaffleManager.State.ENDED && m.winner() != null) {
            drawLabel = cm == RaffleManager.Mode.WHEEL ? "SPIN AGAIN" : "REROLL";
        } else {
            drawLabel = cm == RaffleManager.Mode.LAST_STANDING ? "ELIMINATE"
                    : cm == RaffleManager.Mode.WHEEL ? "SPIN" : "DRAW WINNER";
        }
        drawBtn.setMessage(Component.literal(drawLabel));
        modeBtn.setMessage(Component.literal("MODE: " + RaffleConfig.mode.label));
        modeBtn.active = !active(st);
        hudBtn.setMessage(Component.literal(RaffleConfig.showHud ? "HUD: ON" : "HUD: OFF"));
    }

    @Override
    public void tick() {
        refresh();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        RaffleConfig.save();
    }

    // The default background would draw over our panel, so everything is painted in render() instead.
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        paintBackdrop(g);
        float in = RaffleConfig.animations ? Math.min(1f, (System.currentTimeMillis() - openedAt) / 350f) : 1f;
        float ease = 1f - (1f - in) * (1f - in) * (1f - in);
        g.pose().pushMatrix();
        g.pose().translate(0f, (1f - ease) * 40f);
        Ui.rounded(g, left - 1, top - 1, PW + 2, PH + 2, Ui.alpha(Ui.ACCENT, 70));
        Ui.rounded(g, left, top, PW, PH, Ui.BG);
        Ui.flow(g, left, top + 22, PW, 2);
        Ui.text(g, font, "MQSQN RAFFLE", left + 14, top + 8, Ui.WHITE);
        field(g, left + 14, top + 37, 200, prizeBox);
        field(g, left + 14, top + 67, 200, keywordBox);
        field(g, left + 14, top + 97, 200, userBox);
        field(g, left + 14, top + 127, 84, durBox);

        RaffleManager m = RaffleManager.INSTANCE;
        String state = switch (m.state()) {
            case IDLE -> "READY";
            case RUNNING -> "LIVE  " + RaffleConfig.formatDuration((m.remainingMs() + 999) / 1000);
            case ELIMINATING -> "ELIMINATING";
            case SPINNING -> "SPINNING";
            case ENDED -> "ENDED";
        };
        int stateColor = active(m.state()) ? Ui.GREEN : Ui.GRAY;
        Ui.text(g, font, state, left + PW - 14 - font.width(state), top + 8, stateColor);

        int x0 = left + 14;
        Ui.text(g, font, "PRIZE", x0, top + 28, Ui.GRAY);
        Ui.text(g, font, "ENTRY WORD  (viewers type this in chat)", x0, top + 58, Ui.GRAY);
        Ui.text(g, font, "TIKTOK ACCOUNT", x0, top + 88, Ui.GRAY);
        Ui.text(g, font, "DURATION", x0, top + 118, Ui.GRAY);

        paintStatus(g, x0, top + 150);
        paintRight(g);

        super.render(g, mouseX, mouseY, delta);
        g.pose().popMatrix();
    }

    private void field(GuiGraphics g, int x, int y, int w, EditBox box) {
        Ui.rounded(g, x, y, w, 18, Ui.PANEL_LIGHT);
        if (box.isFocused()) g.fill(x + 3, y + 17, x + w - 3, y + 18, Ui.ACCENT);
    }

    /** Soft color wash with slowly rising, twinkling dots. */
    private void paintBackdrop(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xB0050508, Ui.alpha(Ui.ACCENT, 90));
        if (!RaffleConfig.animations) return;
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 70; i++) {
            double speed = 6 + (i * 7 % 17);
            int y = height - (int) ((t * speed + i * 53) % (height + 10));
            int x = (int) ((i * 97 % Math.max(1, width)) + Math.sin(t * 0.6 + i) * 14);
            int size = 1 + i % 3;
            int a = (int) (70 + 60 * Math.sin(t * 2 + i));
            g.fill(x, y, x + size, y + size, Ui.alpha(i % 2 == 0 ? Ui.ACCENT : Ui.CYAN, a));
        }
    }

    /** Flat rounded button that fades to the accent color on hover. */
    private final class Flat extends AbstractWidget {
        private final java.util.function.Consumer<Flat> action;
        private float hover;
        private long last = System.currentTimeMillis();

        Flat(String label, int x, int y, int w, int h, java.util.function.Consumer<Flat> action) {
            super(x, y, w, h, Component.literal(label));
            this.action = action;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            long now = System.currentTimeMillis();
            float step = (now - last) / 140f;
            last = now;
            hover = active && isHovered() ? Math.min(1f, hover + step) : Math.max(0f, hover - step);
            int fill = Ui.mix(Ui.PANEL_LIGHT, Ui.alpha(Ui.ACCENT, 255), hover * 0.6f);
            Ui.rounded(g, getX(), getY(), getWidth(), getHeight(), fill);
            Ui.centered(g, font, getMessage().getString(), getX() + getWidth() / 2,
                    getY() + (getHeight() - 8) / 2, active ? Ui.WHITE : Ui.FAINT);
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            action.accept(this);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    private void paintStatus(GuiGraphics g, int x, int y) {
        String text;
        int color;
        long since = System.currentTimeMillis() - LocalEntryServer.lastHeartbeat;
        boolean bridgeOk = LocalEntryServer.lastHeartbeat != 0 && since <= 8000
                && LocalEntryServer.bridgeStatus.toUpperCase().startsWith("CONNECTED");
        if (TikTokConnector.connected) {
            text = TikTokConnector.status;
            color = Ui.GREEN;
        } else if (bridgeOk) {
            text = LocalEntryServer.bridgeStatus;
            color = Ui.GREEN;
        } else {
            text = TikTokConnector.status;
            color = text.startsWith("ERROR") ? Ui.RED : Ui.YELLOW;
        }
        Ui.text(g, font, Ui.fit(font, "TikTok: " + text, 200), x, y, color);

        if (System.currentTimeMillis() < noticeUntil) {
            Ui.text(g, font, Ui.fit(font, notice, 200), x, y + 11, Ui.CYAN);
        } else if (durBad) {
            Ui.text(g, font, "Duration: try 5m, 90s or 1:30", x, y + 11, Ui.RED);
        } else {
            Ui.text(g, font, "Runs for " + RaffleConfig.formatDuration(RaffleConfig.durationSeconds), x, y + 11, Ui.GRAY);
        }
    }

    private int listX() { return left + 230; }
    private int listY() { return top + 40; }

    private void paintRight(GuiGraphics g) {
        RaffleManager m = RaffleManager.INSTANCE;
        int x = listX();
        int w = LIST_W;
        List<RaffleManager.Entrant> names = m.visibleEntrants();
        Ui.text(g, font, m.listLabel(), x, top + 28, Ui.GRAY);
        String count = String.valueOf(names.size());
        Ui.text(g, font, count, x + w - font.width(count), top + 28, Ui.WHITE);

        int ly = listY();
        Ui.rounded(g, x, ly, w, LIST_ROWS * 10 + 6, Ui.PANEL);
        if (names.isEmpty()) {
            String hint = m.state() == RaffleManager.State.RUNNING ? "Waiting for chat..." : "No entrants yet";
            Ui.text(g, font, hint, x + 6, ly + 5, Ui.GRAY);
        } else {
            int max = Math.max(0, names.size() - LIST_ROWS);
            scroll = Math.max(0, Math.min(scroll, max));
            for (int i = 0; i < LIST_ROWS && scroll + i < names.size(); i++) {
                RaffleManager.Entrant e = names.get(scroll + i);
                int ry = ly + 4 + i * 10;
                String name = Ui.fit(font, e.display(), w - 18);
                Ui.text(g, font, name, x + 6, ry, Ui.WHITE);
                int used = font.width(name) + 5;
                String at = e.handle();
                if (!e.sameName() && used + font.width(at) <= w - 12) {
                    Ui.text(g, font, at, x + 6 + used, ry, Ui.FAINT);
                }
            }
            if (max > 0) {
                int barH = LIST_ROWS * 10;
                int thumb = Math.max(8, barH * LIST_ROWS / names.size());
                int thumbY = ly + 3 + (barH - thumb) * scroll / max;
                g.fill(x + w - 5, thumbY, x + w - 3, thumbY + thumb, Ui.GRAY);
            }
        }

        int wy = ly + LIST_ROWS * 10 + 14;
        Ui.rounded(g, x, wy, w, 38, Ui.PANEL_LIGHT);
        boolean elim = m.state() == RaffleManager.State.ELIMINATING;
        boolean spin = m.state() == RaffleManager.State.SPINNING;
        RaffleManager.Entrant shown = elim ? m.lastEliminated() : spin ? m.spinCurrent() : m.winner();
        int accent = elim ? Ui.RED : spin ? Ui.WHITE : Ui.YELLOW;
        g.fill(x, wy + 1, x + 2, wy + 37, accent);
        Ui.text(g, font, elim ? "ELIMINATED" : spin ? "SPINNING" : "WINNER", x + 8, wy + 5, Ui.GRAY);
        if (shown != null) {
            Ui.text(g, font, Ui.fit(font, shown.display(), w - 16), x + 8, wy + 16, accent);
            if (!shown.sameName()) Ui.text(g, font, Ui.fit(font, shown.handle(), w - 16), x + 8, wy + 26, Ui.FAINT);
        } else {
            String empty = elim ? "Get ready..." : (m.state() == RaffleManager.State.ENDED ? "Nobody drawn" : "-");
            Ui.text(g, font, empty, x + 8, wy + 16, Ui.GRAY);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int x = listX(), y = listY();
        if (mouseX >= x && mouseX <= x + LIST_W && mouseY >= y && mouseY <= y + LIST_ROWS * 10 + 6) {
            scroll -= (int) Math.signum(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
