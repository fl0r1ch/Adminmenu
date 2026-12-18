package win.neverland.lbmenu;

import java.util.*;
import java.util.function.Consumer;

/** Красно-чёрное меню наказаний. Без зависимостей от Minecraft: рисует через Gfx. */
public final class MenuUi {
    static final int RED = 0xFFE8203A, RED_D = 0xFF8F0B1C, RED_L = 0xFFFF4A62;
    static final int GR_T = 0xFFE8404F, GR_B = 0xFF9A1B27;          // градиент кнопок как на сайте
    static final int TEXT = 0xFFF7EEF0, MUTE = 0xFFA8959B, DIM = 0xFF6B5A5F;
    static final int PANEL = 0xF40B0709, CARD = 0xFF150C10, CARD_H = 0xFF2A1016, LINE = 0xFF2B1219;
    static final int DARK = 0xFF1A0F14, DARK_B = 0xFF2E2127, CREAM = 0xFFEFE4D6;
    static final int CH = 36, GAP = 6;
    static final String[] TYPES = {"tempban", "ban", "tempmute", "mute", "warn", "kick", "unban", "unmute"};

    private final Config cfg;
    private final Presets presets;
    private final Consumer<String> sender;
    private final List<String> tabNames = new ArrayList<>();
    private int tab = 0;
    private int typeIdx = 0;
    private Presets.Preset selected;

    private final Field fNick = new Field(16), fTime = new Field(10), fReason = new Field(120);
    private Field focus;

    // анимация
    private final long t0 = System.nanoTime();
    private long last = t0, tabT0 = t0, closeT0 = 0, toastT0 = 0;
    private boolean closing;
    private float dt, ga = 1f, scroll, scrollTarget, tabX, tabW;
    private boolean tabInit;
    private String toast = "";
    private final Map<String, Float> anim = new HashMap<>();

    // раскладка
    private int w, h, px, py, pw, ph, bx, by, bw, bh, cw;
    private int[] tabXs = new int[0], tabWs = new int[0];
    private float contentH;

    public MenuUi(Config cfg, Presets presets, String nick, Consumer<String> sender) {
        this.cfg = cfg; this.presets = presets; this.sender = sender;
        for (Presets.Category c : presets.categories) tabNames.add(c.name);
        tabNames.add("Своё");
        tabNames.add("Настройки");
        fNick.set(nick == null ? "" : nick);
        if (fNick.s.isEmpty()) focus = fNick;
        fReason.set("");
        fTime.set("1d");
    }

    private int customTab() { return presets.categories.size(); }
    private int settingsTab() { return presets.categories.size() + 1; }
    private Presets.Category cat() { return tab < presets.categories.size() ? presets.categories.get(tab) : null; }

    public boolean shouldClose() { return closing && (!cfg.animations || (System.nanoTime() - closeT0) > 170_000_000L); }
    public void startClose() { if (!closing) { closing = true; closeT0 = System.nanoTime(); } }

    // ---------- вспомогательное рисование ----------
    private Gfx g;
    private int al(int c, float k) { int a = Math.round(((c >>> 24) & 255) * k * ga); return (a << 24) | (c & 0xFFFFFF); }
    private void F(int x1, int y1, int x2, int y2, int c) { if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, al(c, 1f)); }
    private void Fk(int x1, int y1, int x2, int y2, int c, float k) { if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, al(c, k)); }
    private static int inset(int r, int dy) {
        double d = r - (dy + 0.5);
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * (double) r - d * d)));
    }
    /** Скруглённый прямоугольник из горизонтальных полос (с лёгким сглаживанием углов). */
    private void rr(int x1, int y1, int x2, int y2, int r, int c, float k) {
        if (x2 <= x1 || y2 <= y1) return;
        r = Math.max(0, Math.min(r, Math.min((y2 - y1) / 2, (x2 - x1) / 2)));
        for (int dy = 0; dy < r; dy++) {
            int in = inset(r, dy);
            Fk(x1 + in, y1 + dy, x2 - in, y1 + dy + 1, c, k);
            Fk(x1 + in, y2 - dy - 1, x2 - in, y2 - dy, c, k);
            if (in > 0) {
                Fk(x1 + in - 1, y1 + dy, x1 + in, y1 + dy + 1, c, k * 0.35f); Fk(x2 - in, y1 + dy, x2 - in + 1, y1 + dy + 1, c, k * 0.35f);
                Fk(x1 + in - 1, y2 - dy - 1, x1 + in, y2 - dy, c, k * 0.35f); Fk(x2 - in, y2 - dy - 1, x2 - in + 1, y2 - dy, c, k * 0.35f);
            }
        }
        Fk(x1, y1 + r, x2, y2 - r, c, k);
    }
    private void R(int x1, int y1, int x2, int y2, int c) { rr(x1, y1, x2, y2, 6, c, 1f); }
    private void Rk(int x1, int y1, int x2, int y2, int c, float k) { rr(x1, y1, x2, y2, 6, c, k); }
    /** Контур в 1 px по скруглённой форме. */
    private void ring(int x1, int y1, int x2, int y2, int r, int c, float k) {
        r = Math.max(1, Math.min(r, Math.min((y2 - y1) / 2, (x2 - x1) / 2)));
        for (int dy = 0; dy < r; dy++) {
            int o = inset(r, dy);
            if (dy == 0) { Fk(x1 + o, y1, x2 - o, y1 + 1, c, k); Fk(x1 + o, y2 - 1, x2 - o, y2, c, k); continue; }
            int i2 = 1 + (r > 1 ? inset(r - 1, dy - 1) : 0), e = Math.max(o + 1, i2);
            Fk(x1 + o, y1 + dy, x1 + e, y1 + dy + 1, c, k); Fk(x2 - e, y1 + dy, x2 - o, y1 + dy + 1, c, k);
            Fk(x1 + o, y2 - dy - 1, x1 + e, y2 - dy, c, k); Fk(x2 - e, y2 - dy - 1, x2 - o, y2 - dy, c, k);
        }
        Fk(x1, y1 + r, x1 + 1, y2 - r, c, k); Fk(x2 - 1, y1 + r, x2, y2 - r, c, k);
    }
    /** Вертикальный градиент в скруглённой форме + блик (sheen 0..1, <0 выкл). */
    private void grad(int x1, int y1, int x2, int y2, int r, int top, int bot, float k, float sheen) {
        int hgt = y2 - y1; if (hgt <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(hgt / 2, (x2 - x1) / 2)));
        for (int y = y1; y < y2; y++) {
            int dy = y - y1, in = dy < r ? inset(r, dy) : (y2 - 1 - y < r ? inset(r, y2 - 1 - y) : 0);
            int c = mix(top, bot, hgt <= 1 ? 0 : dy / (float) (hgt - 1));
            Fk(x1 + in, y, x2 - in, y + 1, c, k);
            if (sheen >= 0) {
                int cx = x1 - 20 + Math.round(sheen * ((x2 - x1) + 40)) - dy / 2, bl = Math.max(x1 + in, cx), br = Math.min(x2 - in, cx + 14);
                if (br > bl) Fk(bl, y, br, y + 1, 0xFFFFFFFF, k * 0.16f);
            }
        }
    }
    private void glow(int x1, int y1, int x2, int y2, int r, int c, float k) {
        for (int i = 3; i >= 1; i--) rr(x1 - i, y1 - i, x2 + i, y2 + i, r + i, c, k * (0.13f - i * 0.03f));
    }
    private void border(int x1, int y1, int x2, int y2, int c) { ring(x1, y1, x2, y2, 12, c, 1f); }
    /** Красная кнопка как «Корзина» на сайте. */
    private void redBtn(int x1, int y1, int x2, int y2, int r, float hover, float flash, float sheen) {
        glow(x1, y1, x2, y2, r, RED, 0.5f + hover * 0.9f);
        grad(x1, y1, x2, y2, r, mix(GR_T, 0xFFFF6A78, hover * 0.5f + flash * 0.5f), mix(GR_B, RED, hover * 0.5f), 1f, sheen);
        ring(x1, y1, x2, y2, r, 0xFFFFFFFF, 0.22f + 0.15f * hover);
    }
    /** Тёмная кнопка как «RU ₽» / меню на сайте. */
    private void darkBtn(int x1, int y1, int x2, int y2, int r, float hover) {
        rr(x1, y1, x2, y2, r, mix(DARK, 0xFF2A171D, hover), 1f);
        ring(x1, y1, x2, y2, r, mix(DARK_B, RED, hover * 0.55f), 1f);
    }
    private float flash(String key) {
        Long t = flashT.get(key); if (t == null) return 0f;
        return clamp(1f - (System.nanoTime() - t) / 260e6f);
    }
    private void poke(String key) { flashT.put(key, System.nanoTime()); }
    private final Map<String, Long> flashT = new HashMap<>();
    private static float back(float t) { t = clamp(t) - 1; return 1 + t * t * (2.7f * t + 1.7f); }
    private void T(String s, int x, int y, int c) { int col = al(c, 1f); if ((col >>> 24) >= 8) g.text(s, x, y, col, false); }
    private void Tk(String s, int x, int y, int c, float k) { int col = al(c, k); if ((col >>> 24) >= 8) g.text(s, x, y, col, false); }
    private String fit(String s, int max) {
        if (g.width(s) <= max) return s;
        while (s.length() > 1 && g.width(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
    private static float clamp(float v) { return v < 0 ? 0 : Math.min(v, 1); }
    private static float ease(float t) { t = clamp(t); float u = 1 - t; return 1 - u * u * u; }
    private static int mix(int a, int b, float t) {
        int r = 0; for (int s = 24; s >= 0; s -= 8) r |= (Math.round(((a >>> s) & 255) * (1 - t) + ((b >>> s) & 255) * t) & 255) << s; return r;
    }
    private float hov(String key, boolean on, float speed) {
        float v = anim.getOrDefault(key, 0f);
        v += ((on ? 1f : 0f) - v) * Math.min(1f, dt * speed);
        if (!cfg.animations) v = on ? 1f : 0f;
        anim.put(key, v); return v;
    }
    private boolean in(double mx, double my, int x1, int y1, int x2, int y2) { return mx >= x1 && mx < x2 && my >= y1 && my < y2; }

    // ---------- раскладка ----------
    private int tabsY, tabsEnd;

    private void layout(int sw, int sh, float ob) {
        w = sw; h = sh;
        pw = Math.min(450, sw - 16); ph = Math.min(312, sh - 16);
        px = (sw - pw) / 2;
        py = (sh - ph) / 2 + Math.round((1 - ob) * 18);
        bx = px + 12; by = py + 94; bw = pw - 24; bh = ph - 94 - 50;
        cw = (bw - 8) / 2;
        int n = tabNames.size();
        tabXs = new int[n]; tabWs = new int[n];
        tabsY = py + 56;
        int x = px + 12 + 4;
        for (int i = 0; i < n; i++) { tabWs[i] = g.width(tabNames.get(i)) + 22; tabXs[i] = x; x += tabWs[i] + 2; }
        tabsEnd = x - 2 + 4;
    }

    // ---------- рендер ----------
    public void render(Gfx gfx, int sw, int sh, int mx, int my) {
        this.g = gfx;
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - last) / 1e9f); last = now;
        float open = cfg.animations ? ease((now - t0) / 260e6f) : 1f;
        float ob = cfg.animations ? back((now - t0) / 360e6f) : 1f;
        if (closing) { open = cfg.animations ? 1f - ease((now - closeT0) / 160e6f) : 0f; ob = open; }
        ga = open;
        layout(sw, sh, ob);
        scroll += (scrollTarget - scroll) * (cfg.animations ? Math.min(1f, dt * 16f) : 1f);

        // затемнение + красное свечение снизу
        g.fill(0, 0, sw, sh, al(0xB8000000, 1f));
        for (int i = 0; i < 8; i++) g.fill(0, sh - 8 * (i + 1), sw, sh - 8 * i, al(0x14E8203A, 1f));

        // панель
        float pulse = (float) (0.5 + 0.5 * Math.sin((now - t0) / 4.5e8));
        glow(px, py, px + pw, py + ph, 14, RED, 0.5f + 0.4f * pulse);
        rr(px, py, px + pw, py + ph, 14, PANEL, 1f);
        ring(px, py, px + pw, py + ph, 14, mix(LINE, RED, 0.25f + 0.25f * pulse), 1f);
        Fk(px + 20, py + 1, px + pw - 20, py + 2, RED_L, 0.25f + 0.3f * pulse);

        drawHeader(mx, my);
        drawTabs(mx, my);
        g.scissor(bx - 3, by, bx + bw + 3, by + bh);
        if (cat() != null) drawCards(mx, my);
        else if (tab == customTab()) drawCustom(mx, my);
        else drawSettings(mx, my);
        g.noScissor();
        drawScrollbar();
        drawFooter(mx, my);
        drawToast(now);
    }

    private void drawHeader(int mx, int my) {
        grad(px + 14, py + 10, px + 44, py + 40, 10, GR_T, GR_B, 1f, -1);
        ring(px + 14, py + 10, px + 44, py + 40, 10, 0xFFFFFFFF, 0.25f);
        String n = fNick.s.isEmpty() ? "?" : fNick.s.substring(0, 1).toUpperCase();
        T(n, px + 29 - g.width(n) / 2, py + 21, TEXT);
        T("LITEBANS · MENU", px + 54, py + 11, RED_L);
        int fx = px + 54, fy = py + 23, fw = 170;
        boolean f = focus == fNick, hv = in(mx, my, fx, fy, fx + fw, fy + 20);
        float k = hov("nick", hv || f, 14);
        rr(fx, fy, fx + fw, fy + 20, 10, f ? 0xFF1E0E13 : mix(CARD, CARD_H, k), 1f);
        ring(fx, fy, fx + fw, fy + 20, 10, f ? RED : mix(DARK_B, RED, k * 0.5f), 1f);
        if (f) glow(fx, fy, fx + fw, fy + 20, 10, RED, 0.4f);
        String shown = fNick.s.isEmpty() && !f ? "ник игрока…" : fNick.s;
        T(fit(shown, fw - 20), fx + 10, fy + 6, fNick.s.isEmpty() && !f ? DIM : TEXT);
        if (f) caret(fNick, fx + 10, fy + 5);
        // кнопка закрыть: тёмный скруглённый квадрат как «меню» на сайте
        boolean hc = in(mx, my, px + pw - 36, py + 10, px + pw - 14, py + 32);
        float kc = hov("close", hc, 14);
        darkBtn(px + pw - 36, py + 10 - Math.round(kc), px + pw - 14, py + 32 - Math.round(kc), 8, kc);
        T("×", px + pw - 25 - g.width("×") / 2, py + 17 - Math.round(kc), mix(TEXT, RED_L, kc));
    }

    private void caret(Field f, int x, int y) {
        if (((System.nanoTime() - t0) / 450_000_000L) % 2 == 0) {
            int cx = x + g.width(f.s.substring(0, Math.min(f.caret, f.s.length())));
            F(cx, y, cx + 1, y + 10, TEXT);
        }
    }

    /** Вкладки: капсула с «переключателем», как UA / RU на сайте. */
    private void drawTabs(int mx, int my) {
        int top = tabsY;
        rr(px + 12, top, tabsEnd, top + 30, 15, 0xFF120A0D, 1f);
        ring(px + 12, top, tabsEnd, top + 30, 15, DARK_B, 1f);
        for (int i = 0; i < tabNames.size(); i++) {
            boolean on = i == tab, hv = in(mx, my, tabXs[i], top + 4, tabXs[i] + tabWs[i], top + 26);
            float k = hov("tab" + i, hv && !on, 14);
            if (!on && k > 0.02f) { rr(tabXs[i], top + 4, tabXs[i] + tabWs[i], top + 26, 11, 0xFF241218, k); }
        }
        if (!tabInit) { tabX = tabXs[tab]; tabW = tabWs[tab]; tabInit = true; }
        float sp = cfg.animations ? Math.min(1f, dt * 15f) : 1f;
        tabX += (tabXs[tab] - tabX) * sp; tabW += (tabWs[tab] - tabW) * sp;
        float sheen = cfg.animations ? ((System.nanoTime() - t0) % 3_200_000_000L) / 1.6e9f - 0.3f : -1f;
        redBtn(Math.round(tabX), top + 4, Math.round(tabX + tabW), top + 26, 11, 0f, flash("tab" + tab), sheen > 1f ? -1f : sheen);
        for (int i = 0; i < tabNames.size(); i++) {
            float k = anim.getOrDefault("tab" + i, 0f);
            boolean on = i == tab;
            T(tabNames.get(i), tabXs[i] + 11, top + 11, on ? TEXT : mix(MUTE, TEXT, k));
        }
    }

    // ----- карточки пресетов -----
    private void drawCards(int mx, int my) {
        List<Presets.Preset> list = cat().list;
        int rows = (list.size() + 1) / 2;
        contentH = rows * (CH + GAP);
        clampScroll();
        long now = System.nanoTime();
        long base = Math.max(t0 + 100_000_000L, tabT0);
        for (int i = 0; i < list.size(); i++) {
            Presets.Preset p = list.get(i);
            int col = i % 2, row = i / 2;
            int x = bx + col * (cw + 8), y = by + row * (CH + GAP) - Math.round(scroll);
            if (y + CH + 4 < by || y > by + bh) continue;
            float e = cfg.animations ? ease((now - base - i * 22_000_000L) / 220e6f) : 1f;
            if (e <= 0) continue;
            float eb = cfg.animations ? back((now - base - i * 22_000_000L) / 300e6f) : 1f;
            x += Math.round((1 - eb) * 14);
            boolean hv = in(mx, my, x, y, x + cw, y + CH) && in(mx, my, bx, by, bx + bw, by + bh);
            boolean sel = p == selected;
            float k = hov("c" + tab + "_" + i, hv, 16), fl = flash("c" + tab + "_" + i);
            int yy = y - Math.round(k), pad = fl > 0.4f ? 1 : 0;
            if (sel || k > 0.05f) glow(x, yy, x + cw, yy + CH, 8, RED, e * Math.max(sel ? 0.7f : 0f, k * 0.6f));
            rr(x + pad, yy + pad, x + cw - pad, yy + CH - pad, 8, mix(sel ? 0xFF2E1018 : CARD, CARD_H, k * 0.8f + fl * 0.4f), e);
            ring(x + pad, yy + pad, x + cw - pad, yy + CH - pad, 8, sel ? RED : mix(LINE, RED, k * 0.7f), e);
            rr(x + 9, yy + 10, x + 12, yy + CH - 10, 1, sel || hv ? RED_L : RED_D, e);
            int bwid = g.width(p.badge) + 14;
            Tk(fit(p.name, cw - bwid - 38), x + 20, yy + 8, TEXT, e);
            Tk(fit(p.note, cw - bwid - 38), x + 20, yy + 21, mix(DIM, MUTE, k), e);
            int bxr = x + cw - bwid - 9;
            rr(bxr, yy + 10, bxr + bwid, yy + 26, 8, CREAM, e * (sel ? 1f : 0.82f + 0.18f * k));
            Tk(p.badge, bxr + 7, yy + 14, RED_D, e);
        }
    }

    // ----- своё наказание -----
    private boolean tempType() { return TYPES[typeIdx].startsWith("temp"); }
    private boolean needsReason() { String t = TYPES[typeIdx]; return !t.startsWith("un"); }

    private void drawCustom(int mx, int my) {
        int y = by + 4;
        T("Тип наказания", bx + 4, y, MUTE);
        int tbx = bx, tby = y + 12, tbw = 150;
        boolean hv = in(mx, my, tbx, tby, tbx + tbw, tby + 24);
        float k = hov("type", hv, 16), fl = flash("type");
        darkBtn(tbx, tby - Math.round(k), tbx + tbw, tby + 24 - Math.round(k), 12, Math.max(k, fl));
        T("/" + TYPES[typeIdx], tbx + 14, tby + 8 - Math.round(k), TEXT);
        T("‹ ›", tbx + tbw - 26, tby + 8 - Math.round(k), mix(MUTE, RED_L, k));
        if (tempType()) {
            T("Срок (30m, 2h, 7d)", bx + 168, y, MUTE);
            fieldBox(fTime, bx + 164, tby, 130, "1d", mx, my);
        }
        if (needsReason()) {
            int ry = tby + 42;
            T("Причина", bx + 4, ry, MUTE);
            fieldBox(fReason, bx, ry + 12, bw, "например: Читы (п. 4.1)", mx, my);
        }
        int hy = tby + 42 + (needsReason() ? 52 : 0);
        T("Нажми на тип, чтобы переключить. Enter в поле причины выдаёт наказание.", bx + 4, hy, DIM);
    }

    private void fieldBox(Field f, int x, int y, int wd, String hint, int mx, int my) {
        boolean on = focus == f, hv = in(mx, my, x, y, x + wd, y + 24);
        float k = hov("f" + System.identityHashCode(f), hv || on, 14);
        rr(x, y, x + wd, y + 24, 12, on ? 0xFF1E0E13 : mix(CARD, CARD_H, k), 1f);
        ring(x, y, x + wd, y + 24, 12, on ? RED : mix(DARK_B, RED, k * 0.5f), 1f);
        if (on) glow(x, y, x + wd, y + 24, 12, RED, 0.4f);
        boolean empty = f.s.isEmpty();
        T(fit(empty && !on ? hint : f.s, wd - 28), x + 13, y + 8, empty && !on ? DIM : TEXT);
        if (on) caret(f, x + 13, y + 7);
    }

    // ----- настройки -----
    private static final String[][] SETTINGS = {
        {"ПКМ по игроку", "Открывать меню правым кликом по игроку"},
        {"Только с Shift", "ПКМ работает, только когда зажат Shift"},
        {"Подтверждение", "Сначала выбрать, потом нажать «Выдать»"},
        {"Анимации", "Плавное появление и подсветка"},
        {"Тихие наказания", "Добавлять флаг -s к командам"},
        {"Закрывать после выдачи", "Меню закрывается после отправки команды"},
    };
    private boolean getS(int i) {
        return switch (i) { case 0 -> cfg.rmbEnabled; case 1 -> cfg.requireShift; case 2 -> cfg.confirm; case 3 -> cfg.animations; case 4 -> cfg.silent; default -> cfg.closeAfterSend; };
    }
    private void setS(int i, boolean v) {
        switch (i) { case 0 -> cfg.rmbEnabled = v; case 1 -> cfg.requireShift = v; case 2 -> cfg.confirm = v; case 3 -> cfg.animations = v; case 4 -> cfg.silent = v; default -> cfg.closeAfterSend = v; }
        cfg.save();
    }

    private void drawSettings(int mx, int my) {
        int rh = 34;
        contentH = SETTINGS.length * rh + 34;
        clampScroll();
        for (int i = 0; i < SETTINGS.length; i++) {
            int y = by + i * rh - Math.round(scroll);
            boolean hv = in(mx, my, bx, y, bx + bw, y + 30) && in(mx, my, bx, by, bx + bw, by + bh);
            float k = hov("s" + i, hv, 14);
            rr(bx, y, bx + bw, y + 30, 10, mix(CARD, CARD_H, k), 1f);
            ring(bx, y, bx + bw, y + 30, 10, mix(LINE, RED, k * 0.6f), 1f);
            T(SETTINGS[i][0], bx + 14, y + 6, TEXT);
            T(fit(SETTINGS[i][1], bw - 100), bx + 14, y + 17, MUTE);
            float on = hov("sw" + i, getS(i), 16);
            int sx = bx + bw - 46, sy = y + 7;
            if (on > 0.05f) glow(sx, sy, sx + 32, sy + 16, 8, RED, on * 0.7f);
            rr(sx, sy, sx + 32, sy + 16, 8, mix(0xFF2A2024, GR_T, on), 1f);
            ring(sx, sy, sx + 32, sy + 16, 8, mix(DARK_B, 0xFFFFFFFF, on * 0.3f), 1f);
            int kx = sx + 2 + Math.round(on * 16);
            rr(kx, sy + 2, kx + 12, sy + 14, 6, TEXT, 1f);
        }
        int y = by + SETTINGS.length * rh + 6 - Math.round(scroll);
        T("Клавиша открытия: Настройки → Управление → LiteBans Menu", bx + 4, y, DIM);
        T("Пресеты: config/litebansmenu/presets.txt", bx + 4, y + 12, DIM);
    }

    private void drawScrollbar() {
        float max = contentH - bh;
        if (max <= 0) return;
        int th = Math.max(16, Math.round(bh * (bh / contentH)));
        int ty = by + Math.round((bh - th) * (scroll / max));
        rr(bx + bw + 4, by, bx + bw + 6, by + bh, 1, LINE, 1f);
        rr(bx + bw + 4, ty, bx + bw + 6, ty + th, 1, RED, 1f);
    }

    private void clampScroll() {
        float max = Math.max(0, contentH - bh);
        if (scrollTarget > max) scrollTarget = max;
        if (scrollTarget < 0) scrollTarget = 0;
        if (scroll > max) scroll = max;
    }

    // ----- низ -----
    private static final int BTN_W = 128, BTN_H = 28;

    private void drawFooter(int mx, int my) {
        int fy = py + ph - 46;
        Fk(px + 16, fy, px + pw - 16, fy + 1, LINE, 1f);
        String cmd = currentCommand();
        int btnX = px + pw - 12 - BTN_W, btnY = fy + 9;
        if (cmd != null) {
            T(fit("/" + cmd, btnX - px - 30), px + 16, fy + 10, MUTE);
            T(cfg.silent ? "тихий режим (-s)" : "игрокам будет видно сообщение", px + 16, fy + 23, DIM);
        } else {
            T(tab == settingsTab() ? "Изменения сохраняются сразу" : (cat() != null ? "Выбери нарушение из списка" : "Заполни поля"), px + 16, fy + 16, DIM);
        }
        boolean can = cmd != null && tab != settingsTab();
        boolean hv = can && in(mx, my, btnX, btnY, btnX + BTN_W, btnY + BTN_H);
        float k = hov("send", hv, 16), fl = flash("send");
        int yy = btnY - Math.round(k), pad = fl > 0.4f ? 1 : 0;
        String lb = cfg.confirm || tab == customTab() ? "Выдать" : "Выбрать";
        String badge = cat() != null && selected != null ? selected.badge : null;
        if (can) {
            float sheen = cfg.animations ? ((System.nanoTime() - t0) % 2_600_000_000L) / 1.3e9f - 0.4f : -1f;
            redBtn(btnX + pad, yy + pad, btnX + BTN_W - pad, yy + BTN_H - pad, 14, k, fl, sheen > 1f ? -1f : sheen);
            int lx = btnX + 14;
            // молоточек
            F(lx + 3, yy + 8, lx + 10, yy + 12, TEXT); F(lx + 2, yy + 9, lx + 3, yy + 11, TEXT); F(lx + 10, yy + 9, lx + 11, yy + 11, TEXT);
            for (int i = 0; i < 6; i++) F(lx + 4 - i / 2 - (i % 2 == 1 ? 0 : 0), yy + 12 + i, lx + 6 - i / 2, yy + 13 + i, TEXT);
            T(lb, lx + 17, yy + 10, TEXT);
            if (badge != null) {
                int bw2 = g.width(badge) + 12, bxr = btnX + BTN_W - bw2 - 8;
                if (lx + 17 + g.width(lb) + 6 < bxr) { rr(bxr, yy + 6, bxr + bw2, yy + 22, 8, CREAM, 1f); T(badge, bxr + 6, yy + 10, RED_D); }
            }
        } else {
            darkBtn(btnX, btnY, btnX + BTN_W, btnY + BTN_H, 14, 0f);
            T(lb, btnX + BTN_W / 2 - g.width(lb) / 2, btnY + 10, DIM);
        }
    }

    private void drawToast(long now) {
        if (toastT0 == 0) return;
        float t = (now - toastT0) / 1e9f;
        if (t > 2.6f) return;
        float e = ease(t / 0.25f) * (1 - clamp((t - 2.2f) / 0.4f));
        int tw = g.width(toast) + 30, x = (w - tw) / 2, y = 8 - Math.round((1 - clamp(back(t / 0.3f))) * 22);
        glow(x, y, x + tw, y + 22, 11, RED, e);
        rr(x, y, x + tw, y + 22, 11, 0xFF1A0A0F, e);
        ring(x, y, x + tw, y + 22, 11, RED, e);
        Tk(toast, x + 15, y + 7, TEXT, e);
    }

    // ---------- команды ----------
    private static final Set<String> SILENT_AFTER_PLAYER = Set.of("ban", "tempban", "mute", "tempmute", "ipban", "ipmute");

    public String currentCommand() {
        String nick = fNick.s.strip();
        String cmd = null;
        if (cat() != null) { if (selected != null) cmd = selected.command.replace("{p}", nick.isEmpty() ? "<ник>" : nick); }
        else if (tab == customTab()) {
            String type = TYPES[typeIdx];
            StringBuilder sb = new StringBuilder(type).append(' ').append(nick.isEmpty() ? "<ник>" : nick);
            if (tempType()) sb.append(' ').append(fTime.s.strip().isEmpty() ? "1d" : fTime.s.strip());
            if (needsReason() && !fReason.s.strip().isEmpty()) sb.append(' ').append(fReason.s.strip());
            cmd = sb.toString();
        }
        if (cmd == null) return null;
        if (cfg.silent) {
            String[] t = cmd.split(" ", 3);
            if (t.length >= 2) {
                if (t[0].equals("kick")) cmd = "kick -s " + cmd.substring(5);
                else if (SILENT_AFTER_PLAYER.contains(t[0])) cmd = t[0] + " " + t[1] + " -s" + (t.length > 2 ? " " + t[2] : "");
            }
        }
        return cmd;
    }

    private void trySend() {
        if (!fNick.s.strip().matches("[A-Za-z0-9_.]{1,16}")) { toast("Укажи ник игрока"); focus = fNick; return; }
        String cmd = currentCommand();
        if (cmd == null) return;
        sender.accept(cmd);
        toast("Отправлено: /" + cmd);
        if (cfg.closeAfterSend) startClose();
    }

    private void toast(String s) { toast = fit(s, 360); toastT0 = System.nanoTime(); }

    // ---------- ввод ----------
    private void switchTab(int i) {
        if (i == tab) return;
        tab = i; selected = null; scroll = scrollTarget = 0; tabT0 = System.nanoTime();
        if (focus != fNick) focus = null;
    }

    public boolean click(double mx, double my, int btn) {
        if (closing) return true;
        if (btn != 0) return true;
        if (!in(mx, my, px, py, px + pw, py + ph)) { startClose(); return true; }
        if (in(mx, my, px + pw - 36, py + 10, px + pw - 14, py + 32)) { poke("close"); startClose(); return true; }
        if (in(mx, my, px + 54, py + 23, px + 224, py + 43)) { focus = fNick; fNick.caret = fNick.s.length(); return true; }
        for (int i = 0; i < tabNames.size(); i++)
            if (in(mx, my, tabXs[i], tabsY + 4, tabXs[i] + tabWs[i], tabsY + 26)) { poke("tab" + i); switchTab(i); return true; }
        int fy = py + ph - 46, btnX = px + pw - 12 - BTN_W, btnY = fy + 9;
        if (in(mx, my, btnX, btnY, btnX + BTN_W, btnY + BTN_H)) {
            if (currentCommand() != null && tab != settingsTab()) { poke("send"); trySend(); }
            return true;
        }
        if (!in(mx, my, bx, by, bx + bw, by + bh)) { focus = focus == fNick ? fNick : null; return true; }
        if (cat() != null) {
            focus = focus == fNick ? null : focus;
            List<Presets.Preset> list = cat().list;
            for (int i = 0; i < list.size(); i++) {
                int x = bx + (i % 2) * (cw + 8), y = by + (i / 2) * (CH + GAP) - Math.round(scroll);
                if (in(mx, my, x, y, x + cw, y + CH)) {
                    selected = list.get(i);
                    poke("c" + tab + "_" + i);
                    if (!cfg.confirm) trySend();
                    return true;
                }
            }
        } else if (tab == customTab()) {
            int y = by + 4, tby = y + 12;
            if (in(mx, my, bx, tby, bx + 150, tby + 24)) { poke("type"); typeIdx = (typeIdx + 1) % TYPES.length; focus = null; return true; }
            if (tempType() && in(mx, my, bx + 164, tby, bx + 294, tby + 24)) { focus = fTime; fTime.caret = fTime.s.length(); return true; }
            int ry = tby + 42;
            if (needsReason() && in(mx, my, bx, ry + 12, bx + bw, ry + 36)) { focus = fReason; fReason.caret = fReason.s.length(); return true; }
            focus = null;
        } else {
            for (int i = 0; i < SETTINGS.length; i++) {
                int y = by + i * 34 - Math.round(scroll);
                if (in(mx, my, bx, y, bx + bw, y + 30)) { setS(i, !getS(i)); return true; }
            }
        }
        return true;
    }

    public boolean key(int key, int mods) {
        if (closing) return true;
        boolean ctrl = (mods & 2) != 0 || (mods & 8) != 0;
        if (key == 256) { if (focus != null) focus = null; else startClose(); return true; }
        if (focus != null) {
            if (key == 257 || key == 335) {
                if (focus == fReason && tab == customTab()) trySend(); else focus = null;
                return true;
            }
            focus.edit(key, ctrl, g);
            return true;
        }
        if (key == 257 || key == 335) { if (tab != settingsTab()) trySend(); return true; }
        if (key == 262 || key == 263) { int n = tabNames.size(); switchTab((tab + (key == 262 ? 1 : n - 1)) % n); return true; }
        return true;
    }

    public boolean typed(int cp) {
        if (closing || focus == null || cp < 32 || cp == 167 || cp == 127) return true;
        focus.insert(new String(Character.toChars(cp)), focus == fNick);
        return true;
    }

    public boolean scroll(double amount) {
        scrollTarget -= amount * 34;
        clampScroll();
        return true;
    }

    // ---------- поле ввода ----------
    static final class Field {
        final int max; String s = ""; int caret; boolean all;
        Field(int max) { this.max = max; }
        void set(String v) { s = v; caret = v.length(); all = false; }
        void insert(String t, boolean nick) {
            if (all) { s = ""; caret = 0; all = false; }
            for (int i = 0; i < t.length() && s.length() < max; i++) {
                char c = t.charAt(i);
                if (nick ? !(Character.isLetterOrDigit(c) && c < 128 || c == '_' || c == '.') : (c < 32 || c == '§')) continue;
                s = s.substring(0, caret) + c + s.substring(caret); caret++;
            }
        }
        void edit(int key, boolean ctrl, Gfx g) {
            if (ctrl && key == 65) { all = true; return; }
            if (ctrl && key == 67) { g.setClipboard(s); return; }
            if (ctrl && key == 88) { g.setClipboard(s); s = ""; caret = 0; all = false; return; }
            if (ctrl && key == 86) { String c = g.clipboard(); if (c != null) insert(c.replace("\n", " "), max == 16); return; }
            switch (key) {
                case 259 -> { if (all) { s = ""; caret = 0; all = false; } else if (caret > 0) { s = s.substring(0, caret - 1) + s.substring(caret); caret--; } }
                case 261 -> { if (all) { s = ""; caret = 0; all = false; } else if (caret < s.length()) s = s.substring(0, caret) + s.substring(caret + 1); }
                case 263 -> { all = false; if (caret > 0) caret--; }
                case 262 -> { all = false; if (caret < s.length()) caret++; }
                case 268 -> { all = false; caret = 0; }
                case 269 -> { all = false; caret = s.length(); }
                default -> { }
            }
        }
    }
}
