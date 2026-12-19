package win.neverland.lbmenu;

import java.util.*;
import java.util.function.Consumer;

/**
 * Радиальное многоуровневое меню наказаний. Открывается Shift + ПКМ по игроку: нажал один раз, отпустил клавиши и кликаешь.
 * Кольцо 1: категории (Бан, Мут, ...). Кольцо 2: сроки (15 дн, 3 дн, ...) или сразу нарушения. Кольцо 3: нарушения.
 * Без зависимостей от Minecraft: рисует через Gfx, сектора собираются из горизонтальных полос.
 */
public final class RadialUi {
    static final class Node {
        final String label, note, badge, command; final boolean menu; final List<Node> kids = new ArrayList<>();
        Node(String label, String note, String badge, String command, boolean menu) { this.label = label; this.note = note; this.badge = badge; this.command = command; this.menu = menu; }
        boolean leaf() { return kids.isEmpty(); }
    }

    private static final int TEXT = 0xFFF7EEF0, MUTE = 0xFFA8959B, DIM = 0xFF6B5A5F;
    private static final double TAU = Math.PI * 2;
    private static final float R0 = 24f, T = 44f, T_LEAF = 27f, GAP = 3f;
    private static final int MAX_RINGS = 3;

    private final Config cfg;
    private final String nick;
    private final Consumer<String> sender;
    private final Runnable openFull;
    private final Node root = new Node("", "", "", null, false);
    private final List<Integer> path = new ArrayList<>();
    private final float[] ringP = new float[MAX_RINGS + 1];
    private final float[] gi = new float[MAX_RINGS + 1], go = new float[MAX_RINGS + 1]; // радиусы колец без масштаба
    private final Map<String, Float> anim = new HashMap<>();

    private Gfx g;
    private final List<Runnable> deferred = new ArrayList<>(); // подписи рисуем после всех секторов
    private final long t0 = System.nanoTime();
    private long last = t0, closeT0;
    private boolean closing;
    private float dt, ga = 1f, f = 1f, fBase = -1f;
    private int w, h, cx, cy;
    private int cRed, cRedL, cRedD, cCard, cCardH, cLine;
    private String toast = ""; private long toastT0;

    public RadialUi(Config cfg, Presets presets, String nick, Consumer<String> sender, Runnable openFull) {
        this.cfg = cfg; this.nick = nick == null ? "" : nick; this.sender = sender; this.openFull = openFull;
        for (Presets.Category c : presets.categories) {
            Node cn = new Node(c.name, "", "", null, false);
            LinkedHashMap<String, List<Presets.Preset>> groups = new LinkedHashMap<>();
            for (Presets.Preset p : c.list) groups.computeIfAbsent(p.badge, k -> new ArrayList<>()).add(p);
            boolean mixed = false;
            for (List<Presets.Preset> l : groups.values()) if (l.size() > 1) mixed = true;
            if (groups.size() <= 1 || !mixed) { // лишний уровень не нужен: сразу нарушения
                for (Presets.Preset p : c.list) cn.kids.add(leaf(p));
            } else {
                for (Map.Entry<String, List<Presets.Preset>> e : groups.entrySet()) {
                    if (e.getValue().size() == 1) { // одиночное нарушение в кольце сроков: подпись = срок, название в строке сверху
                        Presets.Preset p = e.getValue().get(0);
                        cn.kids.add(new Node(p.badge, p.name + (p.note.isEmpty() ? "" : "  ·  " + p.note), p.badge, p.command, false));
                    } else {
                        Node gn = new Node(e.getKey(), e.getValue().size() + "×", e.getKey(), null, false);
                        for (Presets.Preset p : e.getValue()) gn.kids.add(leaf(p));
                        cn.kids.add(gn);
                    }
                }
            }
            if (!cn.kids.isEmpty()) root.kids.add(cn);
        }
        root.kids.add(new Node("Меню", "полное меню", "", null, true));
    }

    private static Node leaf(Presets.Preset p) { return new Node(p.name, p.note, p.badge, p.command, false); }

    // ---------- состояние ----------
    /** Для тестов и предпросмотра: выбрать путь по индексам. */
    public void select(int... idx) { path.clear(); for (int i : idx) path.add(i); }
    public boolean shouldClose() { return closing && (!cfg.animations || (System.nanoTime() - closeT0) > 150_000_000L); }
    public void startClose() { if (!closing) { closing = true; closeT0 = System.nanoTime(); } }

    private List<List<Node>> rings() {
        List<List<Node>> r = new ArrayList<>();
        Node cur = root; int i = 0;
        while (true) {
            r.add(cur.kids);
            if (i >= path.size()) break;
            int k = Math.min(path.get(i), cur.kids.size() - 1);
            Node n = cur.kids.get(k);
            if (n.leaf() || r.size() >= MAX_RINGS) break;
            cur = n; i++;
        }
        return r;
    }

    private Node nodeAt(int ring, int k) {
        Node cur = root;
        for (int i = 0; i < ring; i++) cur = cur.kids.get(path.get(i));
        return cur.kids.get(k);
    }

    private Node curLeaf() {
        if (path.isEmpty()) return null;
        Node n = nodeAt(path.size() - 1, path.get(path.size() - 1));
        return n.leaf() && !n.menu ? n : null;
    }

    private String commandOf(Node n) { return Cmds.forSend(n.command.replace("{p}", nick.isEmpty() ? "<ник>" : nick), cfg); }

    // ---------- цвета ----------
    private int al(int c, float k) { int a = Math.round(((c >>> 24) & 255) * k * ga); return (a << 24) | (c & 0xFFFFFF); }
    private static int mix(int a, int b, float t) {
        int r = 0; for (int s = 24; s >= 0; s -= 8) r |= (Math.round(((a >>> s) & 255) * (1 - t) + ((b >>> s) & 255) * t) & 255) << s; return r;
    }
    private static float clamp(float v) { return v < 0 ? 0 : Math.min(v, 1); }
    private static float ease(float t) { t = clamp(t); float u = 1 - t; return 1 - u * u * u; }
    private static float back(float t) { t = clamp(t) - 1; return 1 + t * t * (2.7f * t + 1.7f); }
    private float hov(String key, boolean on, float speed) {
        float v = anim.getOrDefault(key, 0f);
        v += ((on ? 1f : 0f) - v) * Math.min(1f, dt * speed);
        if (!cfg.animations) v = on ? 1f : 0f;
        anim.put(key, v); return v;
    }
    private String tr(String ru) {
        if (!"en".equals(cfg.lang)) return ru;
        return switch (ru) { case "Меню" -> "Menu"; case "полное меню" -> "full menu"; case "Выдать" -> "Issue"; case "Отправлено: /" -> "Sent: /"; default -> ru; };
    }

    private void theme() {
        float[] hs = MenuUi.toHsv(0xFF000000 | cfg.accent);
        float hh = hs[0], s = hs[1], v = hs[2];
        cRed = 0xFF000000 | cfg.accent;
        cRedL = MenuUi.hsv(hh, s * 0.82f, 1f);
        cRedD = MenuUi.hsv(hh, Math.min(1f, s * 1.05f), v * 0.62f);
        cCard = MenuUi.hsv(hh, 0.43f, 0.085f);
        cCardH = MenuUi.hsv(hh, 0.62f, 0.165f);
        cLine = MenuUi.hsv(hh, 0.58f, 0.17f);
    }

    // ---------- рисование секторов ----------
    private void fill(int x1, int y1, int x2, int y2, int c, float k) { if (x2 > x1 && y2 > y1) g.fill(x1, y1, x2, y2, al(c, k)); }

    /** Часть кольца между радиусами r1..r2 и углами a1..a2 (сумма кусочков не больше 60 градусов). */
    private void sector(float r1, float r2, double a1, double a2, int c, float k) {
        if (r2 <= r1 || a2 <= a1 || k <= 0.01f) return;
        int steps = (int) Math.ceil((a2 - a1) / (Math.PI / 3));
        for (int s = 0; s < steps; s++) piece(r1, r2, a1 + (a2 - a1) * s / steps, a1 + (a2 - a1) * (s + 1) / steps, c, k);
    }

    private void piece(float r1, float r2, double a1, double a2, int c, float k) {
        double u1x = Math.cos(a1), u1y = Math.sin(a1), u2x = Math.cos(a2), u2y = Math.sin(a2);
        int ya = (int) Math.floor(-r2), yb = (int) Math.ceil(r2);
        for (int dy = ya; dy < yb; dy++) {
            double y = dy + 0.5;
            if (Math.abs(y) >= r2) continue;
            double xo = Math.sqrt(r2 * (double) r2 - y * y), xi = Math.abs(y) < r1 ? Math.sqrt(r1 * (double) r1 - y * y) : 0;
            // клин: cross(u1,p) >= 0 и cross(p,u2) >= 0
            double lo = -xo, hi = xo;
            if (u1y > 1e-9) hi = Math.min(hi, u1x * y / u1y); else if (u1y < -1e-9) lo = Math.max(lo, u1x * y / u1y); else if (u1x * y < 0) continue;
            if (u2y > 1e-9) lo = Math.max(lo, y * u2x / u2y); else if (u2y < -1e-9) hi = Math.min(hi, y * u2x / u2y); else if (-y * u2x < 0) continue;
            if (hi <= lo) continue;
            if (xi <= 0) span(lo, hi, dy, c, k);
            else {
                span(lo, Math.min(hi, -xi), dy, c, k);   // левая часть кольца
                span(Math.max(lo, xi), hi, dy, c, k);    // правая часть
            }
        }
    }
    private void span(double lo, double hi, int dy, int c, float k) {
        if (hi <= lo) return;
        int xs = (int) Math.round(cx + lo), xe = (int) Math.round(cx + hi);
        fill(xs, cy + dy, xe, cy + dy + 1, c, k);
    }

    // ---------- рендер ----------
    public void render(Gfx gfx, int sw, int sh, int mx, int my) {
        this.g = gfx; w = sw; h = sh; cx = sw / 2; cy = sh / 2;
        long now = System.nanoTime();
        dt = Math.min(0.05f, (now - last) / 1e9f); last = now;
        float open = cfg.animations ? ease((now - t0) / 220e6f) : 1f;
        float pop = cfg.animations ? back((now - t0) / 340e6f) : 1f;
        if (closing) { open = cfg.animations ? 1f - ease((now - closeT0) / 140e6f) : 0f; pop = open; }
        ga = open;
        theme();
        // размер колеса подстраивается под число открытых колец и меняется плавно
        List<List<Node>> rs = rings();
        float total = layoutRings(rs);
        float want = Math.min(1.45f, (Math.min(sw, sh) / 2f - 38f) / total);
        fBase = fBase < 0 || !cfg.animations ? want : fBase + (want - fBase) * Math.min(1f, dt * 10f);
        f = fBase * (0.82f + 0.18f * pop);

        g.fill(0, 0, sw, sh, al(((int) (cfg.dim * 255) & 255) << 24, 1f));
        for (int i = 0; i < 8; i++) g.fill(0, sh - 8 * (i + 1), sw, sh - 8 * i, al((0x14 << 24) | (cRed & 0xFFFFFF), 1f));

        for (int i = 0; i < ringP.length; i++) {
            boolean shown = i < rs.size();
            ringP[i] += ((shown ? 1f : 0f) - ringP[i]) * (cfg.animations ? Math.min(1f, dt * 13f) : 1f);
            if (!cfg.animations) ringP[i] = shown ? 1f : 0f;
        }
        int[] hv = closing ? null : hit(mx, my);
        Node hovered = hv == null ? null : nodeAt(hv[0], hv[1]);

        for (int i = 0; i < rs.size(); i++) drawRing(i, rs.get(i), hv, now);
        for (Runnable r : deferred) r.run();
        deferred.clear();
        drawCenter(mx, my);
        drawInfo(hovered);
        drawToast(now);
    }

    private static boolean allLeaf(List<Node> l) { for (Node n : l) if (!n.leaf()) return false; return true; }
    /** Кольцо с нарушениями (все пункты конечные): тонкое, подписи снаружи. */
    private static boolean outsideRing(int i, List<Node> l) { return i >= 1 && allLeaf(l); }

    /** @return внешний радиус колец без масштаба. */
    private float layoutRings(List<List<Node>> rs) {
        float r = R0;
        for (int i = 0; i < rs.size() && i <= MAX_RINGS; i++) {
            gi[i] = r; go[i] = r + (outsideRing(i, rs.get(i)) ? T_LEAF : T); r = go[i] + GAP;
        }
        return go[Math.min(rs.size(), MAX_RINGS + 1) - 1];
    }
    private float inner(int i) { return gi[i] * f; }
    private float outer(int i) { return go[i] * f; }

    private void drawRing(int i, List<Node> nodes, int[] hv, long now) {
        float p = ease(ringP[i]);
        if (p < 0.02f) return;
        int n = nodes.size();
        float r1 = inner(i), r2 = r1 + (outer(i) - r1) * p;
        boolean deepest = i == rings().size() - 1;
        for (int k = 0; k < n; k++) {
            Node nd = nodes.get(k);
            boolean sel = path.size() > i && path.get(i) == k;
            boolean hov = hv != null && hv[0] == i && hv[1] == k;
            float kh = hov("r" + i + "_" + k, hov, 18);
            double a1 = -Math.PI / 2 - Math.PI / n + k * TAU / n, a2 = a1 + TAU / n;
            double mid = (a1 + a2) / 2;
            float rm = (r1 + r2) / 2;
            double gap = n == 1 ? 0 : Math.min(0.12, GAP * 0.5 * f / Math.max(rm, 1));
            float grow = kh * 4f * f;
            int base = sel ? mix(cCardH, cRed, 0.78f) : mix(cCardH, cRed, 0.10f + 0.28f * kh);
            if (!sel && !deepest) base = mix(base, cCard, 0.35f);
            int edge = sel ? cRedL : mix(cLine, cRed, kh * 0.8f);
            float alpha = p * (deepest || sel ? 1f : 0.9f);
            // обводка (чуть больше) и заливка
            sector(r1 - 1, r2 + grow + 1, a1 + gap - 0.01, a2 - gap + 0.01, edge, alpha);
            sector(r1, r2 + grow, a1 + gap, a2 - gap, base, alpha);
            if (sel || kh > 0.05f) sector(r2 + grow - 2, r2 + grow, a1 + gap, a2 - gap, sel ? cRedL : cRed, alpha * Math.max(sel ? 0.9f : 0f, kh * 0.8f));
            // подпись
            double span = (a2 - a1) - 2 * gap;
            if (outsideRing(i, nodes)) {
                final double fm = mid; final float fr = r2 + grow, fa = alpha * (sel || hov ? 1f : 0.85f); final boolean fb = sel || hov;
                deferred.add(() -> outLabel(nd, fm, fr, fa, fb));
            } else {
                double cs = Math.abs(Math.cos(mid)), sn2 = Math.abs(Math.sin(mid));
                double chord = 2 * rm * Math.sin(Math.min(Math.PI / 2, span / 2));
                int avail = (int) Math.max(34, Math.min(100, cs * (r2 - r1) + sn2 * chord - 2));
                if (n == 1) avail = 92;
                final double fm = mid; final float fr = rm + grow / 2, fa = alpha * (sel || hov ? 1f : 0.92f); final boolean fb = sel || hov; final int fv = avail;
                deferred.add(() -> label(nd, fm, fr, fv, fa, fb));
                if (nd.menu || !nd.leaf()) {
                    final float ar2 = r2 + grow - 6 * f, aa = alpha; final int ac = mix(MUTE, cRedL, Math.max(kh, sel ? 1f : 0f));
                    deferred.add(() -> arrow(fm, ar2, ac, aa));
                }
            }
        }
    }

    /** Маленькая точка у внешнего края сектора с продолжением. */
    private void arrow(double a, float r, int c, float k) {
        int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
        fill(x - 1, y - 1, x + 2, y + 2, c, k);
    }

    private void label(Node nd, double ang, float rm, int avail, float k, boolean bright) {
        String s = tr(nd.label);
        String l1 = s, l2 = null;
        if (g.width(s) > avail) {
            int best = -1, mid = s.length() / 2;
            for (int i = 0; i < s.length(); i++) if (s.charAt(i) == ' ' && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) best = i;
            if (best > 0) { l1 = s.substring(0, best); l2 = s.substring(best + 1); }
        }
        l1 = fit(l1, avail); if (l2 != null) l2 = fit(l2, avail);
        int lh = g.lineHeight() + 1, lines = l2 == null ? 1 : 2;
        int tx = cx + (int) Math.round(Math.cos(ang) * rm), ty = cy + (int) Math.round(Math.sin(ang) * rm) - lines * lh / 2 + 1;
        int col = bright ? 0xFFFFFFFF : TEXT;
        text(l1, tx - g.width(l1) / 2, ty, col, k);
        if (l2 != null) text(l2, tx - g.width(l2) / 2, ty + lh, col, k);
    }

    /** Подпись за краем кольца: справа слева-направо, слева справа-налево, сверху и снизу по центру. */
    private void outLabel(Node nd, double ang, float rOut, float k, boolean bright) {
        String s = tr(nd.label);
        double c = Math.cos(ang), sn = Math.sin(ang);
        int ax = cx + (int) Math.round(c * (rOut + 7)), ay = cy + (int) Math.round(sn * (rOut + 7));
        int lh = g.lineHeight();
        String t; int x;
        if (c > 0.3) { t = fit(s, Math.min(170, w - ax - 6)); x = ax; }
        else if (c < -0.3) { t = fit(s, Math.min(170, ax - 6)); x = ax - g.width(t); }
        else { t = fit(s, 170); x = ax - g.width(t) / 2; }
        int y = ay - lh / 2 + (int) Math.round(sn * lh * 0.7);
        text(t, x, y, bright ? 0xFFFFFFFF : TEXT, k);
    }

    private String fit(String s, int max) {
        if (g.width(s) <= max) return s;
        while (s.length() > 1 && g.width(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
    private void text(String s, int x, int y, int c, float k) { int col = al(c, k); if ((col >>> 24) >= 8) g.text(s, x, y, col, false); }

    private void drawCenter(int mx, int my) {
        float r = (R0 - 2) * f;
        boolean hv = !closing && Math.hypot(mx - cx, my - cy) < r;
        float k = hov("center", hv, 18);
        boolean ready = curLeaf() != null;
        float pulse = (float) (0.5 + 0.5 * Math.sin((System.nanoTime() - t0) / 3.5e8));
        sector(0, r + 3, 0, TAU, cRed, 0.18f + 0.22f * pulse * (ready ? 1f : 0.4f));
        sector(0, r + 1, 0, TAU, ready ? cRedL : cLine, 1f);
        sector(0, r, 0, TAU, ready ? mix(cRedD, cRed, 0.5f + 0.5f * k) : mix(cCard, cCardH, k), 1f);
        if (ready) { // галочка: «Выдать»
            for (int i = 0; i < 4; i++) fill(cx - 7 + i, cy - 1 + i, cx - 5 + i, cy + 1 + i, 0xFFFFFFFF, 1f);
            for (int i = 0; i < 8; i++) fill(cx - 3 + i, cy + 3 - i, cx - 1 + i, cy + 5 - i, 0xFFFFFFFF, 1f);
        } else {
            String n = nick.isEmpty() ? "?" : nick.substring(0, 1).toUpperCase();
            text(n, cx - g.width(n) / 2, cy - 4, mix(TEXT, cRedL, k), 1f);
        }
    }

    private void drawInfo(Node hovered) {
        String who = nick.isEmpty() ? "?" : nick;
        text(who, 10, 8, cRedL, 1f);
        Node show = hovered != null ? hovered : curLeaf();
        if (show != null && !show.menu) {
            String line = show.label.equals(show.badge) && !show.note.isEmpty() ? show.note + "  ·  " + show.badge
                : tr(show.label) + (show.note.isEmpty() ? "" : "  ·  " + show.note) + (show.badge.isEmpty() || !show.leaf() || show.label.equals(show.badge) ? "" : "  ·  " + show.badge);
            text(fit(line, Math.max(80, w / 2 - 110)), 10, 20, MUTE, 1f);
            if (show.leaf()) {
                String cmd = fit("/" + commandOf(show), w - 20);
                text(cmd, 10, h - 12, show == curLeaf() ? TEXT : DIM, 1f);
            }
        }
    }

    private void drawToast(long now) {
        if (toastT0 == 0) return;
        float t = (now - toastT0) / 1e9f;
        if (t > 1.8f) return;
        float e = ease(t / 0.2f) * (1 - clamp((t - 1.4f) / 0.4f));
        int tw = g.width(toast) + 24, x = (w - tw) / 2, y = h - 40;
        fill(x - 1, y - 1, x + tw + 1, y + 19, cRed, e);
        fill(x, y, x + tw, y + 18, cCard, e);
        text(toast, x + 12, y + 5, TEXT, e);
    }

    // ---------- ввод ----------
    /** @return {кольцо, сектор} под точкой или null. */
    private int[] hit(double mx, double my) {
        double dx = mx - cx, dy = my - cy, r = Math.hypot(dx, dy);
        List<List<Node>> rs = rings();
        layoutRings(rs);
        for (int i = 0; i < rs.size(); i++) {
            if (r >= inner(i) && r < outer(i) + 4 * f) {
                int n = rs.get(i).size();
                double a = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / n;
                a = ((a % TAU) + TAU) % TAU;
                int k = Math.min(n - 1, (int) (a / (TAU / n)));
                return new int[]{i, k};
            }
        }
        return null;
    }

    private void back() {
        if (path.isEmpty()) startClose(); else path.remove(path.size() - 1);
    }

    private void send(Node leaf) {
        String cmd = commandOf(leaf);
        if (nick.isEmpty() || !nick.matches("[A-Za-z0-9_.]{1,16}")) { toast = tr("Укажи ник игрока"); toastT0 = System.nanoTime(); return; }
        sender.accept(cmd);
        toast = tr("Отправлено: /") + cmd; toastT0 = System.nanoTime();
        startClose();
    }

    public boolean click(double mx, double my, int btn) {
        if (closing) return true;
        if (btn == 1) { back(); return true; }          // ПКМ: шаг назад, на первом кольце закрыть
        if (btn != 0) return true;
        double r = Math.hypot(mx - cx, my - cy);
        if (r < (R0 - 2) * f) {                         // центр: выдать выбранное, иначе шаг назад
            Node lf = curLeaf();
            if (lf != null) send(lf); else back();
            return true;
        }
        int[] hv = hit(mx, my);
        if (hv == null) { if (r > outer(rings().size() - 1) + 10) startClose(); return true; }
        Node n = nodeAt(hv[0], hv[1]);
        while (path.size() > hv[0]) path.remove(path.size() - 1);
        path.add(hv[1]);
        if (n.menu) { startClose(); openFull.run(); return true; }
        if (n.leaf() && !cfg.confirm) send(n);
        return true;
    }

    public boolean key(int key) {
        if (closing) return true;
        if (key == 256) { startClose(); return true; }
        if (key == 259) { back(); return true; }
        if (key == 257 || key == 335) { Node lf = curLeaf(); if (lf != null) send(lf); return true; }
        return true;
    }
}
