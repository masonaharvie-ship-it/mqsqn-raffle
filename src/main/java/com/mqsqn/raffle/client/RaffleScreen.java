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
    private static final int PH = 248;
    private static final int LIST_ROWS = 14;
    private static final int LIST_W = 156;

    private EditBox prizeBox, keywordBox, userBox, durBox;
    private long openedAt, switchedAt;
    private int tab, slideDir = 1;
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
        top = (height - PH) / 2 + 9;
        int x0 = left + 14;
        int fw = 200;
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        Ui.apply();

        addRenderableWidget(new Flat("GIVEAWAY", left + 120, top - 19, 76, 16, f -> switchTab(0))).selected = tab == 0;
        addRenderableWidget(new Flat("VISUALS", left + 204, top - 19, 76, 16, f -> switchTab(1))).selected = tab == 1;
        cycle(Ui.THEMES[RaffleConfig.theme], 108, 3, 70, () -> RaffleConfig.theme = (RaffleConfig.theme + 1) % Ui.THEMES.length);
        cycle("Opacity " + RaffleConfig.opacity + "%", 181, 3, 76, () -> RaffleConfig.opacity = RaffleConfig.opacity >= 100 ? 40 : RaffleConfig.opacity + 10);
        cycle(RaffleConfig.animations ? "Motion on" : "Motion off", 260, 3, 58, () -> RaffleConfig.animations = !RaffleConfig.animations);
        if (tab == 1) {
            for (int i = 0; i < Ui.THEMES.length; i++) {
                final int n = i;
                addRenderableWidget(new Flat(Ui.THEMES[i], left + 14 + i * 75, top + 50, 70, 24, f -> {
                    RaffleConfig.theme = n;
                    Ui.apply();
                    rebuildWidgets();
                })).selected = RaffleConfig.theme == i;
            }
            cycle("Background: " + RaffleConfig.BACKDROPS[RaffleConfig.backdrop], 14, 96, 180, () -> RaffleConfig.backdrop = (RaffleConfig.backdrop + 1) % RaffleConfig.BACKDROPS.length);
            cycle("Motion blur: " + onOff(RaffleConfig.blur), 206, 96, 180, () -> RaffleConfig.blur = !RaffleConfig.blur);
            cycle("Confetti: " + onOff(RaffleConfig.confetti), 14, 124, 180, () -> RaffleConfig.confetti = !RaffleConfig.confetti);
            cycle("Sounds: " + onOff(RaffleConfig.sounds), 206, 124, 180, () -> RaffleConfig.sounds = !RaffleConfig.sounds);
            return;
        }

        prizeBox = box(x0 + 22, top + 39, fw - 22, 60, "What are you giving away?", RaffleConfig.prize);
        prizeBox.setResponder(v -> RaffleConfig.prize = v.trim());

        keywordBox = box(x0 + 22, top + 66, fw - 22, 24, "enter", RaffleConfig.keyword);
        keywordBox.setResponder(v -> {
            keywordBad = !RaffleConfig.validKeyword(v.trim());
            if (!keywordBad) RaffleConfig.keyword = v.trim();
            keywordBox.setTextColor(keywordBad ? Ui.RED : Ui.WHITE);
        });

        userBox = box(x0 + 22, top + 93, fw - 22, 30, "@yourtiktok", RaffleConfig.tiktokUsername.isEmpty() ? "" : "@" + RaffleConfig.tiktokUsername);
        userBox.setResponder(v -> {
            String n = RaffleConfig.normalizeUsername(v);
            if (v.isBlank() || !n.isEmpty()) RaffleConfig.tiktokUsername = n;
            userBox.setTextColor(!v.isBlank() && n.isEmpty() ? Ui.RED : Ui.WHITE);
        });

        durBox = box(x0 + 22, top + 108, 62, 12, "5m", compactDuration(RaffleConfig.durationSeconds));
        durBox.setResponder(v -> {
            int s = RaffleConfig.parseDuration(v);
            durBad = s < 0;
            if (!durBad) RaffleConfig.durationSeconds = s;
            durBox.setTextColor(durBad ? Ui.RED : Ui.WHITE);
        });
        addRenderableWidget(new Flat("1m", x0 + 88, top + 108, 36, 18, b -> durBox.setValue("1m")));
        addRenderableWidget(new Flat("5m", x0 + 126, top + 108, 36, 18, b -> durBox.setValue("5m")));
        addRenderableWidget(new Flat("10m", x0 + 164, top + 108, 36, 18, b -> durBox.setValue("10m")));

        modeBtn = addRenderableWidget(new Flat("MODE", x0, top + 153, fw, 18, b -> {
            RaffleConfig.mode = RaffleConfig.mode.next();
            RaffleConfig.save();
            refresh();
        }));

        startBtn = addRenderableWidget(new Flat("START GIVEAWAY", x0, top + 175, 99, 20, b -> onStart()));
        drawBtn = addRenderableWidget(new Flat("DRAW WINNER", x0 + 101, top + 175, 99, 20, b -> onDraw()));
        hudBtn = addRenderableWidget(new Flat("HUD", x0, top + 199, 99, 18, b -> {
            RaffleConfig.showHud = !RaffleConfig.showHud;
            refresh();
        }));
        editHudBtn = addRenderableWidget(new Flat("MOVE / SCALE HUD", x0 + 101, top + 199, 99, 18, b -> {
            RaffleConfig.save();
            minecraft.setScreen(new HudEditScreen(this));
        }));
        startBtn.selected = true;
        addRenderableWidget(new Flat("TEST WITH 20 FAKE PEOPLE", x0, top + 221, fw, 20, f -> onTest()));
        refresh();
    }

    private static String onOff(boolean b) { return b ? "on" : "off"; }

    private void cycle(String label, int dx, int dy, int w, Runnable change) {
        addRenderableWidget(new Flat(label, left + dx, top + dy, w, dy < 22 ? 16 : 20, f -> {
            change.run();
            Ui.apply();
            rebuildWidgets();
        }));
    }

    private void switchTab(int next) {
        if (next == tab) return;
        slideDir = next > tab ? 1 : -1;
        tab = next;
        switchedAt = System.currentTimeMillis();
        rebuildWidgets();
    }

    private void onTest() {
        if (active(RaffleManager.INSTANCE.state())) { notice("Cancel the current giveaway first."); return; }
        RaffleConfig.showHud = true;
        RaffleConfig.save();
        RaffleManager.INSTANCE.startTest(RaffleConfig.prize, RaffleConfig.keyword, RaffleConfig.mode);
        minecraft.setScreen(null);
    }

    private EditBox box(int x, int y, int w, int maxLen, String hint, String value) {
        EditBox b = new EditBox(font, x + 6, y + 5, w - 12, 10, Component.empty());
        b.setBordered(false);
        b.setY(y + 4);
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
        if (tab != 0) return;
        RaffleManager m = RaffleManager.INSTANCE;
        RaffleManager.State st = m.state();
        RaffleManager.Mode cm = RaffleConfig.mode;
        startBtn.setMessage(Component.literal(active(st) ? "CANCEL" : "START GIVEAWAY"));
        drawBtn.active = st == RaffleManager.State.RUNNING || st == RaffleManager.State.ENDED;
        String drawLabel;
        if (st == RaffleManager.State.RUNNING) {
            drawLabel = cm == RaffleManager.Mode.LAST_STANDING ? "END & ELIMINATE"
                    : (cm == RaffleManager.Mode.WHEEL || cm == RaffleManager.Mode.SLOTS) ? "END & SPIN" : "END & DRAW";
        } else if (st == RaffleManager.State.ENDED && m.winner() != null) {
            drawLabel = (cm == RaffleManager.Mode.WHEEL || cm == RaffleManager.Mode.SLOTS) ? "SPIN AGAIN" : "REROLL";
        } else {
            drawLabel = cm == RaffleManager.Mode.LAST_STANDING ? "ELIMINATE"
                    : (cm == RaffleManager.Mode.WHEEL || cm == RaffleManager.Mode.SLOTS) ? "SPIN" : "DRAW WINNER";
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
        icon(g, GIFT, left + 10, top + 7, Ui.ACCENT);
        Ui.text(g, font, "MQSQN", left + 23, top + 8, Ui.WHITE);
        Ui.text(g, font, "RAFFLE", left + 26 + font.width("MQSQN"), top + 8, Ui.ACCENT);

        RaffleManager m = RaffleManager.INSTANCE;
        String state = switch (m.state()) {
            case IDLE -> "READY";
            case RUNNING -> "LIVE " + RaffleConfig.formatDuration((m.remainingMs() + 999) / 1000);
            case ELIMINATING -> "ELIMINATING";
            case SPINNING -> "SPINNING";
            case ENDED -> "ENDED";
        };
        Ui.text(g, font, state, left + PW - 8 - font.width(state), top + 8, m.state() == RaffleManager.State.ENDED ? Ui.GRAY : Ui.GREEN);

        // page slide when switching tabs, with trailing streaks as motion blur
        float t = RaffleConfig.animations ? Math.min(1f, (System.currentTimeMillis() - switchedAt) / 260f) : 1f;
        float off = (1f - t) * (1f - t) * (1f - t) * 90f * slideDir;
        if (RaffleConfig.blur && t < 1f) {
            for (int i = 1; i <= 4; i++) {
                int sx = (int) (off * (1f + i * 0.25f));
                Ui.rounded(g, left + 14 + Math.max(0, sx), top + 30, PW - 28 - Math.abs(sx), PH - 38, Ui.alpha(Ui.ACCENT, (int) ((1f - t) * 30)));
            }
        }
        g.pose().pushMatrix();
        g.pose().translate(off, 0f);
        if (tab == 0) {
            int x0 = left + 14;
            card(g, x0, top + 27, 200, 24, GIFT, "PRIZE", prizeBox);
            card(g, x0, top + 54, 200, 24, CHAT, "ENTRY WORD  (viewers type this)", keywordBox);
            card(g, x0, top + 81, 200, 24, NOTE, "TIKTOK ACCOUNT", userBox);
            card(g, x0, top + 108, 86, 18, CLOCK, "", durBox);
            paintStatus(g, x0, top + 130);
            paintRight(g);
        } else {
            Ui.text(g, font, "THEME", left + 14, top + 36, Ui.GRAY);
            Ui.text(g, font, "EFFECTS", left + 14, top + 84, Ui.GRAY);
            Ui.text(g, font, "Changes save when you close the menu.", left + 14, top + 160, Ui.FAINT);
        }
        super.render(g, mouseX, mouseY, delta);
        g.pose().popMatrix();
        g.pose().popMatrix();
    }

    private static final String[] GIFT = {".##..##.", "...##...", "########", "###..###", ".##..##.", ".##..##.", ".##..##."};
    private static final String[] CHAT = {"########", "#......#", "#.####.#", "#......#", "########", "..##....", ".#......"};
    private static final String[] NOTE = {"....#...", "....##..", "....#.##", "....#...", ".####...", "#####...", ".###...."};
    private static final String[] CLOCK = {"..####..", ".#.#..#.", "#..#...#", "#..###.#", "#......#", ".#....#.", "..####.."};

    private void icon(GuiGraphics g, String[] rows, int x, int y, int color) {
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
            }
        }
    }

    private void card(GuiGraphics g, int x, int y, int w, int h, String[] icon, String label, EditBox box) {
        Ui.rounded(g, x, y, w, h, Ui.PANEL_LIGHT);
        icon(g, icon, x + 8, y + (h - 7) / 2, Ui.ACCENT);
        if (!label.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate((float) (x + 28), (float) (y + 3));
            g.pose().scale(0.75f, 0.75f);
            Ui.text(g, font, label, 0, 0, Ui.GRAY);
            g.pose().popMatrix();
        }
        if (box.isFocused()) g.fill(x + 3, y + h - 1, x + w - 3, y + h, Ui.ACCENT);
    }

    /** Soft color wash with slowly rising, twinkling dots. */
    private void paintBackdrop(GuiGraphics g) {
        g.fillGradient(0, 0, width, height, 0xB0050508, Ui.alpha(Ui.ACCENT, 90));
        if (!RaffleConfig.animations || RaffleConfig.backdrop == 3) return;
        if (RaffleConfig.backdrop == 1) { // aurora: slow drifting bands of color
            double a = System.currentTimeMillis() / 1500.0;
            for (int x = 0; x < width; x += 4) {
                int h = (int) (height * (0.3 + 0.12 * Math.sin(x / 70.0 + a) + 0.08 * Math.sin(x / 31.0 - a * 1.7)));
                g.fillGradient(x, 0, x + 4, h, Ui.alpha(Ui.mix(Ui.ACCENT, Ui.CYAN, (float) (0.5 + 0.5 * Math.sin(x / 90.0 - a))), 110), 0);
            }
            return;
        }
        if (RaffleConfig.backdrop == 2) { // scrolling grid
            int shift = (int) (System.currentTimeMillis() / 60 % 24);
            for (int x = shift; x < width; x += 24) g.fill(x, 0, x + 1, height, Ui.alpha(Ui.ACCENT, 45));
            for (int y = shift; y < height; y += 24) g.fill(0, y, width, y + 1, Ui.alpha(Ui.ACCENT, 45));
            return;
        }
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
        boolean selected;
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
            int fill = Ui.mix(Ui.PANEL_LIGHT, Ui.alpha(Ui.ACCENT, 255), selected ? 0.55f + hover * 0.25f : hover * 0.6f);
            if (selected || hover > 0f) {
                Ui.rounded(g, getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, Ui.alpha(Ui.ACCENT, selected ? 90 : (int) (hover * 90)));
            }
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
        g.fill(x, wy - 4, x + w, wy - 3, Ui.PANEL_LIGHT);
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
        if (tab != 0) return false;
        if (mouseX >= x && mouseX <= x + LIST_W && mouseY >= y && mouseY <= y + LIST_ROWS * 10 + 6) {
            scroll -= (int) Math.signum(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
