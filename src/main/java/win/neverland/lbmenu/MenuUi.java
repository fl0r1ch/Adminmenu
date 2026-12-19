package win.neverland.lbmenu;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Меню наказаний. Без зависимостей от Minecraft: рисует через Gfx.
 * Цвет акцента, масштаб, положение окна и язык берутся из Config и меняются на вкладке «Настройки».
 */
public final class MenuUi {
    static final int TEXT = 0xFFF7EEF0, MUTE = 0xFFA8959B, DIM = 0xFF6B5A5F, CREAM = 0xFFEFE4D6;
    static final int CH = 36, GAP = 6;
    static final String[] TYPES = {"tempban", "ban", "tempmute", "mute", "warn", "kick", "unban", "unmute"};
    /** Точки выбора цвета акцента. */
    public static final int[] ACCENTS = {0xE8203A, 0xFF8A3D, 0xF5C542, 0x3DDC84, 0x38BDF8, 0x8B7BFF, 0xF05AA8};

    // Тема: пересчитывается каждый кадр от (плавно меняющегося) цвета акцента.
    private int RED = 0xFFE8203A, RED_D, RED_L, RED_HI, GR_T, GR_B;
    private int PANEL, CARD, CARD_H, CARD_SEL, LINE, DARK, DARK_B, DARK_HOV, TAB_BG, TAB_HOV, FIELD_F, TOAST_BG, SW_OFF;
    private float ar, ag, ab;
    private boolean themeInit;

    private final Config cfg;
    private final Presets presets;
    private final Consumer<String> sender;
    private final Supplier<List<String>> recent;
    private int tab = 0;
    private int typeIdx = 0;
    private Presets.Preset selected;

    private final Field fNick = new Field(16), fTime = new Field(10), fReason = new Field(120);
    private Field focus;
    private boolean recentOpen;

    // анимация
    private final long t0 = System.nanoTime();
    private long last = t0, tabT0 = t0, closeT0 = 0, toastT0 = 0;
    private boolean closing;
    private float dt, ga = 1f, scroll, scrollTarget, tabX, tabW;
    private boolean tabInit;
    private String toast = "";
    private final Map<String, Float> anim = new HashMap<>();
    private final Map<String, Long> flashT = new HashMap<>();

    // перетаскивание: окно, ползунки
    private static final int D_NONE = 0, D_PANEL = 1, D_SCALE = 2, D_HUE = 3, D_DIM = 4;
    private int dragMode = D_NONE;
    private double grabX, grabY;
    private float scalePrev, scaleT0, poseScaleStart;
    private double scaleRaw0, scaleTrackRaw;
    private boolean poseScale;

    /** true: масштаб окна делает экран матрицей отрисовки (1.21.9+), меню получает уже «логические» координаты. */
    public void setPoseScale(boolean on) { poseScale = on; }
    /** Во сколько раз экран должен увеличить/уменьшить отрисовку (при poseScale), иначе 1. Меняется вживую при перетаскивании ползунка. */
    public float renderScale() { return poseScale ? (dragMode == D_SCALE ? scalePrev : cfg.uiScale) : 1f; }

    // частицы
    private static final int PN = 30;
    private final float[][] pr = new float[PN][5];

    // раскладка
    private int w, h, px, py, pw, ph, bx, by, bw, bh, cw;
    private int[] tabXs = new int[0], tabWs = new int[0];
    private float contentH;

    public MenuUi(Config cfg, Presets presets, String nick, Consumer<String> sender, Supplier<List<String>> recent) {
        this.cfg = cfg; this.presets = presets; this.sender = sender;
        this.recent = recent == null ? List::of : recent;
        fNick.set(nick == null ? "" : nick);
        if (fNick.s.isEmpty()) { focus = fNick; recentOpen = !this.recent.get().isEmpty(); }
        fReason.set("");
        fTime.set("1d");
        scalePrev = cfg.uiScale;
        Random rnd = new Random(7);
        for (float[] p : pr) for (int i = 0; i < p.length; i++) p[i] = rnd.nextFloat();
        buildSettings();
    }

    private int customTab() { return presets.categories.size(); }
    private int settingsTab() { return presets.categories.size() + 1; }
    private int tabCount() { return presets.categories.size() + 2; }
    private Presets.Category cat() { return tab < presets.categories.size() ? presets.categories.get(tab) : null; }
    private String tabName(int i) { return i < presets.categories.size() ? presets.categories.get(i).name : tr(i == customTab() ? "Своё" : "Настройки"); }

    public boolean shouldClose() { return closing && (!cfg.animations || (System.nanoTime() - closeT0) > 170_000_000L); }
    public void startClose() { if (!closing) { closing = true; closeT0 = System.nanoTime(); } }

    // ---------- язык ----------
    private static final Map<String, String> EN = new HashMap<>();
    private static void e(String ru, String en) { EN.put(ru, en); }
    static {
        e("Своё", "Custom"); e("Настройки", "Settings"); e("ник игрока…", "player nick…");
        e("Тип наказания", "Punishment type"); e("Срок (30m, 2h, 7d)", "Duration (30m, 2h, 7d)");
        e("Причина", "Reason"); e("например: Читы (п. 4.1)", "e.g. Cheats (rule 4.1)");
        e("Нажми на тип, чтобы переключить. Enter в поле причины выдаёт наказание.", "Click the type to switch. Enter in the reason field issues it.");
        e("тихий режим (-s)", "silent mode (-s)"); e("игрокам будет видно сообщение", "players will see the message");
        e("Изменения сохраняются сразу", "Changes are saved instantly");
        e("Выбери нарушение из списка", "Pick a violation from the list"); e("Заполни поля", "Fill in the fields");
        e("Выдать", "Issue"); e("Выбрать", "Select");
        e("Укажи ник игрока", "Enter a player nick"); e("Отправлено: /", "Sent: /");
        e("Недавно в чате", "Recently in chat"); e("Пока никого", "Nobody yet");
        e("Язык", "Language"); e("Масштаб интерфейса", "Interface scale");
        e("Применяется при отпускании ползунка", "Applied when you release the slider");
        e("Цвет акцента", "Accent color"); e("свой оттенок", "custom hue"); e("Затемнение фона", "Background dim");
        e("Сбросить положение окна", "Reset window position");
        e("Окно можно двигать мышью за шапку и пустые места.", "Drag the window by the header or any empty spot.");
        e("Клавиша открытия: Настройки → Управление → LiteBans Menu", "Open key: Options → Controls → LiteBans Menu");
        e("Пресеты: config/litebansmenu/presets.txt", "Presets: config/litebansmenu/presets.txt");
        e("ПКМ по игроку", "RMB on player"); e("Открывать меню правым кликом по игроку", "Open the menu by right-clicking a player");
        e("Только с Shift", "Shift only"); e("ПКМ работает, только когда зажат Shift", "RMB works only while holding Shift");
        e("Подтверждение", "Confirmation"); e("Сначала выбрать, потом нажать «Выдать»", "Select first, then press “Issue”");
        e("Анимации", "Animations"); e("Плавное появление и подсветка", "Smooth appearing and highlights");
        e("Частицы", "Particles"); e("Лёгкие искры на фоне меню", "Light sparks in the menu background");
        e("Тихие наказания", "Silent punishments"); e("Добавлять флаг -s к командам", "Add the -s flag to commands");
        e("Закрывать после выдачи", "Close after issuing"); e("Меню закрывается после отправки команды", "Menu closes after the command is sent");
        e("Префикс litebans:", "litebans: prefix"); e("Команды идут как /litebans:ban, плагины не перебьют", "Sent as /litebans:ban, other plugins can't override");
        e("ПКМ по нику в чате", "RMB on chat nick"); e("Открывать меню правым кликом по нику", "Open the menu by right-clicking a nick");
        e("ЛКМ по нику в чате", "LMB on chat nick"); e("То же левым кликом (вместо /msg)", "Same with left click (replaces /msg)");
        e("Радиальное меню", "Radial menu"); e("Shift + ПКМ по игроку: колесо выбора", "Shift + RMB on a player: choice wheel");
        e("Отладка чата", "Chat debug"); e("Писать в чат, что мод видит под курсором", "Print what the mod sees under the cursor");
    }
    private String tr(String ru) { return "en".equals(cfg.lang) ? EN.getOrDefault(ru, ru) : ru; }

    // ---------- цвета ----------
    static float[] toHsv(int c) {
        float r = (c >> 16 & 255) / 255f, gg = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        float mx = Math.max(r, Math.max(gg, b)), mn = Math.min(r, Math.min(gg, b)), d = mx - mn, hh;
        if (d == 0) hh = 0;
        else if (mx == r) hh = 60f * (((gg - b) / d) % 6f);
        else if (mx == gg) hh = 60f * ((b - r) / d + 2f);
        else hh = 60f * ((r - gg) / d + 4f);
        if (hh < 0) hh += 360f;
        return new float[]{hh, mx == 0 ? 0 : d / mx, mx};
    }
    static int hsv(float hh, float s, float v) {
        hh = ((hh % 360f) + 360f) % 360f; s = Math.max(0f, Math.min(1f, s)); v = Math.max(0f, Math.min(1f, v));
        float c = v * s, x = c * (1 - Math.abs((hh / 60f) % 2f - 1)), m = v - c, r, gg, b;
        switch ((int) (hh / 60f)) {
            case 0 -> { r = c; gg = x; b = 0; }
            case 1 -> { r = x; gg = c; b = 0; }
            case 2 -> { r = 0; gg = c; b = x; }
            case 3 -> { r = 0; gg = x; b = c; }
            case 4 -> { r = x; gg = 0; b = c; }
            default -> { r = c; gg = 0; b = x; }
        }
        return 0xFF000000 | Math.round((r + m) * 255) << 16 | Math.round((gg + m) * 255) << 8 | Math.round((b + m) * 255);
    }
    /** Поворот оттенка с сохранением прозрачности. */
    private static int rot(int argb, float deg) {
        float[] f = toHsv(argb);
        return (argb & 0xFF000000) | (hsv(f[0] + deg, f[1], f[2]) & 0xFFFFFF);
    }

    /** Пересчёт темы. Цвет акцента меняется плавно, тёмные поверхности «подкрашиваются» в тот же оттенок. */
    private void theme() {
        int tgt = cfg.accent & 0xFFFFFF;
        float tr = tgt >> 16 & 255, tg = tgt >> 8 & 255, tb = tgt & 255;
        if (!themeInit || !cfg.animations) { ar = tr; ag = tg; ab = tb; themeInit = true; }
        else {
            float k = Math.min(1f, dt * 9f);
            ar += (tr - ar) * k; ag += (tg - ag) * k; ab += (tb - ab) * k;
        }
        int a = 0xFF000000 | Math.round(ar) << 16 | Math.round(ag) << 8 | Math.round(ab);
        float[] f = toHsv(a);
        float hh = f[0], s = f[1], v = f[2];
        RED = a;
        RED_L = hsv(hh, s * 0.82f, 1f);
        RED_HI = hsv(hh, s * 0.58f, 1f);
        RED_D = hsv(hh, Math.min(1f, s * 1.05f), v * 0.62f);
        GR_T = hsv(hh, s * 0.83f, v);
        GR_B = hsv(hh, s * 0.95f, v * 0.66f);
        float sh = hh - 352f; // исходная тема была красной (оттенок ~352°)
        PANEL = rot(0xF40B0709, sh); CARD = rot(0xFF150C10, sh); CARD_H = rot(0xFF2A1016, sh); CARD_SEL = rot(0xFF2E1018, sh);
        LINE = rot(0xFF2B1219, sh); DARK = rot(0xFF1A0F14, sh); DARK_B = rot(0xFF2E2127, sh); DARK_HOV = rot(0xFF2A171D, sh);
        TAB_BG = rot(0xFF120A0D, sh); TAB_HOV = rot(0xFF241218, sh); FIELD_F = rot(0xFF1E0E13, sh);
        TOAST_BG = rot(0xFF1A0A0F, sh); SW_OFF = rot(0xFF2A2024, sh);
    }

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
    /** Красная кнопка как «Корзина» на сайте. */
    private void redBtn(int x1, int y1, int x2, int y2, int r, float hover, float flash, float sheen) {
        glow(x1, y1, x2, y2, r, RED, 0.5f + hover * 0.9f);
        grad(x1, y1, x2, y2, r, mix(GR_T, RED_HI, hover * 0.5f + flash * 0.5f), mix(GR_B, RED, hover * 0.5f), 1f, sheen);
        ring(x1, y1, x2, y2, r, 0xFFFFFFFF, 0.22f + 0.15f * hover);
    }
    /** Тёмная кнопка как «RU ₽» / меню на сайте. */
    private void darkBtn(int x1, int y1, int x2, int y2, int r, float hover) {
        rr(x1, y1, x2, y2, r, mix(DARK, DARK_HOV, hover), 1f);
        ring(x1, y1, x2, y2, r, mix(DARK_B, RED, hover * 0.55f), 1f);
    }
    private float flash(String key) {
        Long t = flashT.get(key); if (t == null) return 0f;
        return clamp(1f - (System.nanoTime() - t) / 260e6f);
    }
    private void poke(String key) { flashT.put(key, System.nanoTime()); }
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
        pw = Math.min(450, sw - 16); ph = Math.min(336, sh - 16);
        px = Math.round((sw - pw) * clamp(cfg.posX));
        py = Math.round((sh - ph) * clamp(cfg.posY)) + Math.round((1 - ob) * 18);
        bx = px + 12; by = py + 94; bw = pw - 24; bh = ph - 94 - 50;
        cw = (bw - 8) / 2;
        int n = tabCount();
        tabXs = new int[n]; tabWs = new int[n];
        tabsY = py + 56;
        int x = px + 12 + 4;
        for (int i = 0; i < n; i++) { tabWs[i] = g.width(tabName(i)) + 22; tabXs[i] = x; x += tabWs[i] + 2; }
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
        theme();
        layout(sw, sh, ob);
        scroll += (scrollTarget - scroll) * (cfg.animations ? Math.min(1f, dt * 16f) : 1f);

        // затемнение + свечение акцентного цвета снизу
        g.fill(0, 0, sw, sh, al(((int) (cfg.dim * 255) & 255) << 24, 1f));
        for (int i = 0; i < 8; i++) g.fill(0, sh - 8 * (i + 1), sw, sh - 8 * i, al((0x14 << 24) | (RED & 0xFFFFFF), 1f));

        // панель
        float pulse = (float) (0.5 + 0.5 * Math.sin((now - t0) / 4.5e8));
        float grab = hov("grab", dragMode == D_PANEL, 12);
        glow(px, py, px + pw, py + ph, 14, RED, Math.min(1.2f, 0.5f + 0.4f * pulse + 0.35f * grab));
        rr(px, py, px + pw, py + ph, 14, PANEL, 1f);
        ring(px, py, px + pw, py + ph, 14, mix(LINE, RED, 0.25f + 0.25f * pulse + 0.3f * grab), 1f);
        Fk(px + 20, py + 1, px + pw - 20, py + 2, RED_L, 0.25f + 0.3f * pulse);
        drawParticles(now);

        drawHeader(mx, my);
        drawTabs(mx, my);
        g.scissor(bx - 3, by, bx + bw + 3, by + bh);
        if (cat() != null) drawCards(mx, my);
        else if (tab == customTab()) drawCustom(mx, my);
        else drawSettings(mx, my);
        g.noScissor();
        drawScrollbar();
        drawFooter(mx, my);
        drawRecent(mx, my);
        drawToast(now);
    }

    /** Лёгкие искры, поднимающиеся внутри окна. */
    private void drawParticles(long now) {
        if (!cfg.particles) return;
        float t = (now - t0) / 1e9f;
        for (float[] p : pr) {
            float yy = 1f - ((t * (0.035f + 0.05f * p[2]) + p[1]) % 1f);
            float xx = p[0] + (float) Math.sin(t * 0.7f + p[3] * 6.28f) * 0.012f;
            int x = px + 8 + Math.round(xx * (pw - 16)), y = py + 6 + Math.round(yy * (ph - 12));
            float fade = (float) Math.sin(Math.PI * yy);
            int s = p[2] > 0.72f ? 2 : 1;
            Fk(x, y, x + s, y + s, RED_L, (0.08f + 0.30f * fade * (0.4f + 0.6f * p[4])));
        }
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
        rr(fx, fy, fx + fw, fy + 20, 10, f ? FIELD_F : mix(CARD, CARD_H, k), 1f);
        ring(fx, fy, fx + fw, fy + 20, 10, f ? RED : mix(DARK_B, RED, k * 0.5f), 1f);
        if (f) glow(fx, fy, fx + fw, fy + 20, 10, RED, 0.4f);
        String shown = fNick.s.isEmpty() && !f ? tr("ник игрока…") : fNick.s;
        T(fit(shown, fw - 34), fx + 10, fy + 6, fNick.s.isEmpty() && !f ? DIM : TEXT);
        if (f) caret(fNick, fx + 10, fy + 5);
        // стрелочка: список ников из чата
        boolean hch = in(mx, my, fx + fw - 22, fy, fx + fw, fy + 20);
        float kch = hov("chev", hch || recentOpen, 14);
        int cx = fx + fw - 17, cy = fy + 8 + (recentOpen ? 0 : 0);
        int cc = mix(MUTE, RED_L, kch);
        if (recentOpen) { F(cx + 3, cy, cx + 4, cy + 1, cc); F(cx + 2, cy + 1, cx + 5, cy + 2, cc); F(cx + 1, cy + 2, cx + 6, cy + 3, cc); F(cx, cy + 3, cx + 7, cy + 4, cc); }
        else { F(cx, cy, cx + 7, cy + 1, cc); F(cx + 1, cy + 1, cx + 6, cy + 2, cc); F(cx + 2, cy + 2, cx + 5, cy + 3, cc); F(cx + 3, cy + 3, cx + 4, cy + 4, cc); }
        // ручка перетаскивания: окно можно двигать за шапку
        boolean hg = dragMode == D_PANEL;
        int gc = mix(DIM, RED_L, hov("gripc", hg, 14));
        for (int i = 0; i < 3; i++) for (int j = 0; j < 2; j++) F(px + pw - 58 + j * 4, py + 15 + i * 4, px + pw - 56 + j * 4, py + 17 + i * 4, gc);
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
        int top = tabsY, n = tabCount();
        rr(px + 12, top, tabsEnd, top + 30, 15, TAB_BG, 1f);
        ring(px + 12, top, tabsEnd, top + 30, 15, DARK_B, 1f);
        for (int i = 0; i < n; i++) {
            boolean on = i == tab, hv = in(mx, my, tabXs[i], top + 4, tabXs[i] + tabWs[i], top + 26);
            float k = hov("tab" + i, hv && !on, 14);
            if (!on && k > 0.02f) { rr(tabXs[i], top + 4, tabXs[i] + tabWs[i], top + 26, 11, TAB_HOV, k); }
        }
        if (!tabInit) { tabX = tabXs[tab]; tabW = tabWs[tab]; tabInit = true; }
        float sp = cfg.animations ? Math.min(1f, dt * 15f) : 1f;
        tabX += (tabXs[tab] - tabX) * sp; tabW += (tabWs[tab] - tabW) * sp;
        float sheen = cfg.animations ? ((System.nanoTime() - t0) % 3_200_000_000L) / 1.6e9f - 0.3f : -1f;
        redBtn(Math.round(tabX), top + 4, Math.round(tabX + tabW), top + 26, 11, 0f, flash("tab" + tab), sheen > 1f ? -1f : sheen);
        for (int i = 0; i < n; i++) {
            float k = anim.getOrDefault("tab" + i, 0f);
            boolean on = i == tab;
            T(tabName(i), tabXs[i] + 11, top + 11, on ? TEXT : mix(MUTE, TEXT, k));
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
            boolean hv = in(mx, my, x, y, x + cw, y + CH) && in(mx, my, bx, by, bx + bw, by + bh) && !popupHit(mx, my);
            boolean sel = p == selected;
            float k = hov("c" + tab + "_" + i, hv, 16), fl = flash("c" + tab + "_" + i);
            int yy = y - Math.round(k), pad = fl > 0.4f ? 1 : 0;
            if (sel || k > 0.05f) glow(x, yy, x + cw, yy + CH, 8, RED, e * Math.max(sel ? 0.7f : 0f, k * 0.6f));
            rr(x + pad, yy + pad, x + cw - pad, yy + CH - pad, 8, mix(sel ? CARD_SEL : CARD, CARD_H, k * 0.8f + fl * 0.4f), e);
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
        T(tr("Тип наказания"), bx + 4, y, MUTE);
        int tbx = bx, tby = y + 12, tbw = 150;
        boolean hv = in(mx, my, tbx, tby, tbx + tbw, tby + 24);
        float k = hov("type", hv, 16), fl = flash("type");
        darkBtn(tbx, tby - Math.round(k), tbx + tbw, tby + 24 - Math.round(k), 12, Math.max(k, fl));
        T("/" + TYPES[typeIdx], tbx + 14, tby + 8 - Math.round(k), TEXT);
        T("‹ ›", tbx + tbw - 26, tby + 8 - Math.round(k), mix(MUTE, RED_L, k));
        if (tempType()) {
            T(tr("Срок (30m, 2h, 7d)"), bx + 168, y, MUTE);
            fieldBox(fTime, bx + 164, tby, 130, "1d", mx, my);
        }
        if (needsReason()) {
            int ry = tby + 42;
            T(tr("Причина"), bx + 4, ry, MUTE);
            fieldBox(fReason, bx, ry + 12, bw, tr("например: Читы (п. 4.1)"), mx, my);
        }
        int hy = tby + 42 + (needsReason() ? 52 : 0);
        T(fit(tr("Нажми на тип, чтобы переключить. Enter в поле причины выдаёт наказание."), bw - 8), bx + 4, hy, DIM);
    }

    private void fieldBox(Field f, int x, int y, int wd, String hint, int mx, int my) {
        boolean on = focus == f, hv = in(mx, my, x, y, x + wd, y + 24);
        float k = hov("f" + System.identityHashCode(f), hv || on, 14);
        rr(x, y, x + wd, y + 24, 12, on ? FIELD_F : mix(CARD, CARD_H, k), 1f);
        ring(x, y, x + wd, y + 24, 12, on ? RED : mix(DARK_B, RED, k * 0.5f), 1f);
        if (on) glow(x, y, x + wd, y + 24, 12, RED, 0.4f);
        boolean empty = f.s.isEmpty();
        T(fit(empty && !on ? hint : f.s, wd - 28), x + 13, y + 8, empty && !on ? DIM : TEXT);
        if (on) caret(f, x + 13, y + 7);
    }

    // ----- настройки -----
    private static final int K_LANG = 0, K_SCALE = 1, K_COLOR = 2, K_DIM = 3, K_TOG = 4, K_RESET = 5, K_NOTE = 6;
    private static final String[][] TOGGLES = {
        {"ПКМ по игроку", "Открывать меню правым кликом по игроку"},
        {"Только с Shift", "ПКМ работает, только когда зажат Shift"},
        {"Подтверждение", "Сначала выбрать, потом нажать «Выдать»"},
        {"Анимации", "Плавное появление и подсветка"},
        {"Частицы", "Лёгкие искры на фоне меню"},
        {"Тихие наказания", "Добавлять флаг -s к командам"},
        {"Закрывать после выдачи", "Меню закрывается после отправки команды"},
        {"Префикс litebans:", "Команды идут как /litebans:ban, плагины не перебьют"},
        {"ПКМ по нику в чате", "Открывать меню правым кликом по нику"},
        {"ЛКМ по нику в чате", "То же левым кликом (вместо /msg)"},
        {"Радиальное меню", "Shift + ПКМ по игроку: колесо выбора"},
        {"Отладка чата", "Писать в чат, что мод видит под курсором"},
    };
    private int[] sKind, sArg, sH, sY;
    private int sN, settingsH;

    private void buildSettings() {
        List<int[]> r = new ArrayList<>();
        r.add(new int[]{K_LANG, 0, 46}); r.add(new int[]{K_SCALE, 0, 52}); r.add(new int[]{K_COLOR, 0, 70}); r.add(new int[]{K_DIM, 0, 46});
        for (int i = 0; i < TOGGLES.length; i++) r.add(new int[]{K_TOG, i, 30});
        r.add(new int[]{K_RESET, 0, 30}); r.add(new int[]{K_NOTE, 0, 38});
        sN = r.size(); sKind = new int[sN]; sArg = new int[sN]; sH = new int[sN]; sY = new int[sN];
        int y = 0;
        for (int i = 0; i < sN; i++) { sKind[i] = r.get(i)[0]; sArg[i] = r.get(i)[1]; sH[i] = r.get(i)[2]; sY[i] = y; y += sH[i] + 4; }
        settingsH = y + 2;
    }

    private boolean getS(int i) {
        return switch (i) {
            case 0 -> cfg.rmbEnabled; case 1 -> cfg.requireShift; case 2 -> cfg.confirm; case 3 -> cfg.animations; case 4 -> cfg.particles;
            case 5 -> cfg.silent; case 6 -> cfg.closeAfterSend; case 7 -> cfg.usePrefix; case 8 -> cfg.chatRmb; case 9 -> cfg.chatLmb; case 10 -> cfg.radial; default -> cfg.debugChat;
        };
    }
    private void setS(int i, boolean v) {
        switch (i) {
            case 0 -> cfg.rmbEnabled = v; case 1 -> cfg.requireShift = v; case 2 -> cfg.confirm = v; case 3 -> cfg.animations = v; case 4 -> cfg.particles = v;
            case 5 -> cfg.silent = v; case 6 -> cfg.closeAfterSend = v; case 7 -> cfg.usePrefix = v; case 8 -> cfg.chatRmb = v; case 9 -> cfg.chatLmb = v; case 10 -> cfg.radial = v; default -> cfg.debugChat = v;
        }
        cfg.save();
    }

    private void card(int y, int hh, float k) {
        rr(bx, y, bx + bw, y + hh, 10, mix(CARD, CARD_H, k), 1f);
        ring(bx, y, bx + bw, y + hh, 10, mix(LINE, RED, k * 0.6f), 1f);
    }

    private int sx1() { return bx + 14; }
    private int sx2() { return bx + bw - 14; }
    private boolean sliderHit(double mx, double my, int ty) { return in(mx, my, sx1() - 6, ty - 8, sx2() + 6, ty + 10); }

    private void slider(String key, int ty, float t, boolean hue, boolean active, boolean inView, int mx, int my) {
        int x1 = sx1(), x2 = sx2();
        float k = hov(key, (inView && sliderHit(mx, my, ty)) || active, 16);
        t = clamp(t);
        int tx = x1 + Math.round(t * (x2 - x1));
        if (hue) {
            for (int x = x1; x < x2; x++) Fk(x, ty - 2, x + 1, ty + 3, hsv((x - x1) / (float) (x2 - x1) * 359f, 0.86f, 0.93f), 1f);
        } else {
            rr(x1, ty - 2, x2, ty + 2, 2, SW_OFF, 1f);
            if (tx - x1 > 0) rr(x1, ty - 2, Math.max(x1 + 4, tx), ty + 2, 2, RED, 1f);
        }
        int r = 5 + Math.round(k);
        glow(tx - r, ty - r, tx + r, ty + r, r, RED, 0.35f + 0.65f * k);
        rr(tx - r, ty - r, tx + r, ty + r, r, TEXT, 1f);
        rr(tx - 2, ty - 2, tx + 2, ty + 2, 2, RED, 1f);
    }

    private void drawSettings(int mx, int my) {
        contentH = settingsH;
        clampScroll();
        long now = System.nanoTime();
        boolean inView = in(mx, my, bx, by, bx + bw, by + bh) && !popupHit(mx, my);
        for (int i = 0; i < sN; i++) {
            int y = by + sY[i] - Math.round(scroll), hh = sH[i];
            if (y + hh < by - 4 || y > by + bh + 4) continue;
            float e = cfg.animations ? ease((now - tabT0 - i * 20_000_000L) / 220e6f) : 1f;
            if (e <= 0) continue;
            float eb = cfg.animations ? back((now - tabT0 - i * 20_000_000L) / 300e6f) : 1f;
            float savedGa = ga; ga = savedGa * e;
            int yy = y + Math.round((1 - eb) * 10);
            boolean hv = inView && in(mx, my, bx, y, bx + bw, y + hh);
            float k = hov("s" + i, hv, 14);
            switch (sKind[i]) {
                case K_LANG -> {
                    card(yy, hh, k);
                    T(tr("Язык"), bx + 14, yy + 7, TEXT);
                    int lx = bx + 14, ly = yy + 21, lw = 150;
                    float kb = hov("lang", inView && in(mx, my, lx, y + 21, lx + lw, y + 41), 16);
                    int off = Math.round(kb);
                    darkBtn(lx, ly - off, lx + lw, ly + 20 - off, 10, Math.max(kb, flash("lang")));
                    T("en".equals(cfg.lang) ? "English" : "Русский", lx + 12, ly + 6 - off, TEXT);
                    T("‹ ›", lx + lw - 26, ly + 6 - off, mix(MUTE, RED_L, kb));
                }
                case K_SCALE -> {
                    card(yy, hh, k);
                    T(tr("Масштаб интерфейса"), bx + 14, yy + 7, TEXT);
                    float val = dragMode == D_SCALE ? scalePrev : cfg.uiScale;
                    String vs = String.format(Locale.ROOT, "%.2f", val);
                    T(vs, bx + bw - 14 - g.width(vs), yy + 7, RED_L);
                    slider("sl_sc", yy + 30, (val - 0.6f) / 0.9f, false, dragMode == D_SCALE, inView, mx, my);
                    T(fit(tr("Применяется при отпускании ползунка"), bw - 28), bx + 14, yy + 40, DIM);
                }
                case K_COLOR -> {
                    card(yy, hh, k);
                    T(tr("Цвет акцента"), bx + 14, yy + 7, TEXT);
                    String hint = tr("свой оттенок");
                    T(hint, bx + bw - 14 - g.width(hint), yy + 7, DIM);
                    for (int d = 0; d < ACCENTS.length; d++) {
                        int dx = bx + 14 + d * 26, dy = yy + 22;
                        boolean sel = (cfg.accent & 0xFFFFFF) == ACCENTS[d];
                        boolean hd = inView && in(mx, my, dx, y + 22, dx + 18, y + 40);
                        float kk = hov("dot" + d, hd, 18), sk = hov("dsel" + d, sel, 14);
                        int col = 0xFF000000 | ACCENTS[d];
                        if (sk > 0.02f || kk > 0.05f) glow(dx, dy, dx + 18, dy + 18, 9, col, Math.max(sk, kk * 0.6f));
                        int ins = (sel || hd) ? 1 : 2;
                        rr(dx + ins, dy + ins, dx + 18 - ins, dy + 18 - ins, 8, col, 1f);
                        if (sk > 0.02f) ring(dx, dy, dx + 18, dy + 18, 9, 0xFFFFFFFF, sk * 0.9f);
                    }
                    float hueT = toHsv(0xFF000000 | cfg.accent)[0] / 359f;
                    slider("sl_hue", yy + 54, hueT, true, dragMode == D_HUE, inView, mx, my);
                }
                case K_DIM -> {
                    card(yy, hh, k);
                    T(tr("Затемнение фона"), bx + 14, yy + 7, TEXT);
                    String vs = Math.round(cfg.dim * 100) + "%";
                    T(vs, bx + bw - 14 - g.width(vs), yy + 7, RED_L);
                    slider("sl_dim", yy + 32, cfg.dim / 0.9f, false, dragMode == D_DIM, inView, mx, my);
                }
                case K_TOG -> {
                    int a = sArg[i];
                    card(yy, hh, k);
                    T(tr(TOGGLES[a][0]), bx + 14, yy + 6, TEXT);
                    T(fit(tr(TOGGLES[a][1]), bw - 100), bx + 14, yy + 17, MUTE);
                    float on = hov("sw" + a, getS(a), 16);
                    int sx = bx + bw - 46, sy = yy + 7;
                    if (on > 0.05f) glow(sx, sy, sx + 32, sy + 16, 8, RED, on * 0.7f);
                    rr(sx, sy, sx + 32, sy + 16, 8, mix(SW_OFF, GR_T, on), 1f);
                    ring(sx, sy, sx + 32, sy + 16, 8, mix(DARK_B, 0xFFFFFFFF, on * 0.3f), 1f);
                    int kx = sx + 2 + Math.round(on * 16);
                    rr(kx, sy + 2, kx + 12, sy + 14, 6, TEXT, 1f);
                }
                case K_RESET -> {
                    float kb = hov("reset", hv, 16);
                    int off = Math.round(kb);
                    darkBtn(bx, yy - off, bx + bw, yy + 30 - off, 10, Math.max(kb, flash("reset")));
                    String s = tr("Сбросить положение окна");
                    T(s, bx + bw / 2 - g.width(s) / 2, yy + 11 - off, mix(MUTE, TEXT, kb));
                }
                default -> {
                    T(fit(tr("Окно можно двигать мышью за шапку и пустые места."), bw - 8), bx + 4, yy + 2, DIM);
                    T(fit(tr("Клавиша открытия: Настройки → Управление → LiteBans Menu"), bw - 8), bx + 4, yy + 14, DIM);
                    T(fit(tr("Пресеты: config/litebansmenu/presets.txt"), bw - 8), bx + 4, yy + 26, DIM);
                }
            }
            ga = savedGa;
        }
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

    // ----- список ников из чата -----
    private static final int RW = 170, RH = 18;
    private List<String> recentList() { List<String> l = recent.get(); return l.size() > 8 ? l.subList(0, 8) : l; }
    private int popX() { return px + 54; }
    private int popY() { return py + 46; }
    private int popH() { return 22 + Math.max(1, recentList().size()) * RH + 4; }
    private boolean popupHit(double mx, double my) { return recentOpen && in(mx, my, popX(), popY(), popX() + RW, popY() + popH()); }

    private void drawRecent(int mx, int my) {
        float k = hov("recent", recentOpen, 18);
        if (k < 0.03f) return;
        List<String> l = recentList();
        int x = popX(), y = popY() - Math.round((1 - k) * 6), hh = popH();
        float saved = ga; ga = saved * k;
        glow(x, y, x + RW, y + hh, 10, RED, 0.9f);
        rr(x, y, x + RW, y + hh, 10, 0xFF000000 | CARD, 1f);
        ring(x, y, x + RW, y + hh, 10, mix(LINE, RED, 0.5f), 1f);
        T(tr("Недавно в чате"), x + 10, y + 6, DIM);
        Fk(x + 8, y + 18, x + RW - 8, y + 19, LINE, 1f);
        if (l.isEmpty()) T(tr("Пока никого"), x + 10, y + 26, DIM);
        for (int i = 0; i < l.size(); i++) {
            int ry = y + 22 + i * RH;
            boolean hv = recentOpen && in(mx, my, x + 4, ry, x + RW - 4, ry + RH - 2);
            float kk = hov("rc" + i, hv, 18);
            if (kk > 0.02f) rr(x + 4, ry, x + RW - 4, ry + RH - 2, 6, CARD_H, kk);
            rr(x + 10, ry + 6, x + 13, ry + 9, 1, mix(RED_D, RED_L, kk), 1f);
            T(fit(l.get(i), RW - 36), x + 19, ry + 4, mix(TEXT, 0xFFFFFFFF, kk));
        }
        ga = saved;
    }

    private boolean clickRecent(double mx, double my) {
        if (!recentOpen) return false;
        List<String> l = recentList();
        int x = popX(), y = popY();
        if (popupHit(mx, my)) {
            for (int i = 0; i < l.size(); i++) {
                int ry = y + 22 + i * RH;
                if (in(mx, my, x + 4, ry, x + RW - 4, ry + RH - 2)) { fNick.set(l.get(i)); recentOpen = false; focus = null; poke("nick"); }
            }
            return true;
        }
        if (in(mx, my, px + 54, py + 23, px + 224, py + 43)) return false; // поле ника само переключит список
        recentOpen = false;
        return false;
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
            T(cfg.silent ? tr("тихий режим (-s)") : tr("игрокам будет видно сообщение"), px + 16, fy + 23, DIM);
        } else {
            T(tab == settingsTab() ? tr("Изменения сохраняются сразу") : (cat() != null ? tr("Выбери нарушение из списка") : tr("Заполни поля")), px + 16, fy + 16, DIM);
        }
        boolean can = cmd != null && tab != settingsTab();
        boolean hv = can && in(mx, my, btnX, btnY, btnX + BTN_W, btnY + BTN_H) && !popupHit(mx, my);
        float k = hov("send", hv, 16), fl = flash("send");
        int yy = btnY - Math.round(k), pad = fl > 0.4f ? 1 : 0;
        String lb = tr(cfg.confirm || tab == customTab() ? "Выдать" : "Выбрать");
        String badge = cat() != null && selected != null ? selected.badge : null;
        if (can) {
            float sheen = cfg.animations ? ((System.nanoTime() - t0) % 2_600_000_000L) / 1.3e9f - 0.4f : -1f;
            redBtn(btnX + pad, yy + pad, btnX + BTN_W - pad, yy + BTN_H - pad, 14, k, fl, sheen > 1f ? -1f : sheen);
            int lx = btnX + 14;
            // молоточек
            F(lx + 3, yy + 8, lx + 10, yy + 12, TEXT); F(lx + 2, yy + 9, lx + 3, yy + 11, TEXT); F(lx + 10, yy + 9, lx + 11, yy + 11, TEXT);
            for (int i = 0; i < 6; i++) F(lx + 4 - i / 2, yy + 12 + i, lx + 6 - i / 2, yy + 13 + i, TEXT);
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
        rr(x, y, x + tw, y + 22, 11, TOAST_BG, e);
        ring(x, y, x + tw, y + 22, 11, RED, e);
        Tk(toast, x + 15, y + 7, TEXT, e);
    }

    // ---------- команды ----------
    private static final Set<String> SILENT_AFTER_PLAYER = Set.of("ban", "tempban", "mute", "tempmute", "ipban", "ipmute");

    /** Итоговая команда без «/»: с флагом -s (если включён) и префиксом litebans: (если включён). */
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
        return Cmds.prefixed(cmd, cfg);
    }

    private void trySend() {
        if (!fNick.s.strip().matches("[A-Za-z0-9_.]{1,16}")) { toast(tr("Укажи ник игрока")); focus = fNick; return; }
        String cmd = currentCommand();
        if (cmd == null) return;
        sender.accept(cmd);
        toast(tr("Отправлено: /") + cmd);
        if (cfg.closeAfterSend) startClose();
    }

    private void toast(String s) { toast = fit(s, 360); toastT0 = System.nanoTime(); }

    // ---------- ввод ----------
    private void switchTab(int i) {
        if (i == tab) return;
        tab = i; selected = null; scroll = scrollTarget = 0; tabT0 = System.nanoTime();
        if (focus != fNick) focus = null;
    }

    private void beginScaleDrag(double mx) {
        float s0 = renderScale();               // масштаб, в котором пришла эта координата мыши
        scaleT0 = clamp((float) ((mx - sx1()) / (double) (sx2() - sx1())));
        scaleRaw0 = mx * s0; scaleTrackRaw = (sx2() - sx1()) * (double) s0;
        scalePrev = cfg.uiScale;
        dragMode = D_SCALE;
        scalePrev = Math.round((0.6f + scaleT0 * 0.9f) * 20f) / 20f;
    }

    private void sliderTo(double mx) {
        float t = clamp((float) ((mx - sx1()) / (double) (sx2() - sx1())));
        switch (dragMode) {
            case D_SCALE -> {
                if (poseScale) t = clamp(scaleT0 + (float) ((mx * renderScale() - scaleRaw0) / scaleTrackRaw));
                scalePrev = Math.round((0.6f + t * 0.9f) * 20f) / 20f;
            }
            case D_HUE -> cfg.accent = hsv(t * 359f, 0.86f, 0.93f) & 0xFFFFFF;
            case D_DIM -> cfg.dim = Math.round(t * 0.9f * 20f) / 20f;
            default -> { }
        }
    }

    public boolean click(double mx, double my, int btn) {
        if (closing) return true;
        if (clickRecent(mx, my)) return true;
        if (btn != 0) return true;
        if (!in(mx, my, px, py, px + pw, py + ph)) { startClose(); return true; }
        if (in(mx, my, px + pw - 36, py + 10, px + pw - 14, py + 32)) { poke("close"); startClose(); return true; }
        if (in(mx, my, px + 54 + 148, py + 23, px + 224, py + 43)) { recentOpen = !recentOpen; poke("nick"); return true; }
        if (in(mx, my, px + 54, py + 23, px + 224, py + 43)) { focus = fNick; fNick.caret = fNick.s.length(); return true; }
        for (int i = 0; i < tabCount(); i++)
            if (in(mx, my, tabXs[i], tabsY + 4, tabXs[i] + tabWs[i], tabsY + 26)) { poke("tab" + i); switchTab(i); return true; }
        int fy = py + ph - 46, btnX = px + pw - 12 - BTN_W, btnY = fy + 9;
        if (in(mx, my, btnX, btnY, btnX + BTN_W, btnY + BTN_H)) {
            if (currentCommand() != null && tab != settingsTab()) { poke("send"); trySend(); }
            return true;
        }
        if (!in(mx, my, bx, by, bx + bw, by + bh)) {
            // пустое место шапки, вкладок или низа: берём окно и тащим
            focus = focus == fNick ? fNick : null;
            dragMode = D_PANEL; grabX = mx - px; grabY = my - py;
            return true;
        }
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
            focus = focus == fNick ? null : focus;
            for (int i = 0; i < sN; i++) {
                int y = by + sY[i] - Math.round(scroll);
                if (my < y || my >= y + sH[i]) continue;
                switch (sKind[i]) {
                    case K_LANG -> { if (in(mx, my, bx + 14, y + 21, bx + 14 + 150, y + 41)) { poke("lang"); cfg.lang = "en".equals(cfg.lang) ? "ru" : "en"; cfg.save(); } }
                    case K_SCALE -> { if (sliderHit(mx, my, y + 30)) beginScaleDrag(mx); }
                    case K_COLOR -> {
                        for (int d = 0; d < ACCENTS.length; d++) {
                            int dx = bx + 14 + d * 26;
                            if (in(mx, my, dx, y + 22, dx + 18, y + 40)) { cfg.accent = ACCENTS[d]; cfg.save(); poke("dot" + d); }
                        }
                        if (sliderHit(mx, my, y + 54)) { dragMode = D_HUE; sliderTo(mx); }
                    }
                    case K_DIM -> { if (sliderHit(mx, my, y + 32)) { dragMode = D_DIM; sliderTo(mx); } }
                    case K_TOG -> { if (in(mx, my, bx, y, bx + bw, y + 30)) setS(sArg[i], !getS(sArg[i])); }
                    case K_RESET -> { cfg.posX = 0.5f; cfg.posY = 0.5f; cfg.save(); poke("reset"); }
                    default -> { }
                }
                return true;
            }
        }
        return true;
    }

    /** Мышь двигается с зажатой кнопкой: тащим окно или ползунок. */
    public boolean drag(double mx, double my) {
        if (closing) return true;
        if (dragMode == D_PANEL) {
            float fw = w - pw, fh = h - ph;
            cfg.posX = fw <= 0 ? 0.5f : clamp((float) (mx - grabX) / fw);
            cfg.posY = fh <= 0 ? 0.5f : clamp((float) (my - grabY) / fh);
        } else if (dragMode != D_NONE) sliderTo(mx);
        return true;
    }

    /** Кнопка мыши отпущена: сохраняем. Масштаб применяется именно сейчас, чтобы ползунок не «убегал» из-под курсора. */
    public boolean release() {
        boolean scaleChanged = false;
        if (dragMode == D_SCALE) { scaleChanged = Math.abs(cfg.uiScale - scalePrev) > 1e-4f; cfg.uiScale = scalePrev; cfg.save(); }
        else if (dragMode != D_NONE) cfg.save();
        dragMode = D_NONE;
        return scaleChanged;
    }

    public boolean key(int key, int mods) {
        if (closing) return true;
        boolean ctrl = (mods & 2) != 0 || (mods & 8) != 0;
        if (key == 256) { if (recentOpen) recentOpen = false; else if (focus != null) focus = null; else startClose(); return true; }
        if (focus != null) {
            if (key == 257 || key == 335) {
                if (focus == fReason && tab == customTab()) trySend(); else focus = null;
                return true;
            }
            if (focus == fNick) recentOpen = false;
            focus.edit(key, ctrl, g);
            return true;
        }
        if (key == 257 || key == 335) { if (tab != settingsTab()) trySend(); return true; }
        if (key == 262 || key == 263) { int n = tabCount(); switchTab((tab + (key == 262 ? 1 : n - 1)) % n); return true; }
        return true;
    }

    public boolean typed(int cp) {
        if (closing || focus == null || cp < 32 || cp == 167 || cp == 127) return true;
        if (focus == fNick) recentOpen = false;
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
