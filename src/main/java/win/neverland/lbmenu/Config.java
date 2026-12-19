package win.neverland.lbmenu;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Настройки мода (config/litebansmenu/config.properties). */
public final class Config {
    public boolean rmbEnabled = true;      // ПКМ по игроку открывает меню
    public boolean requireShift = false;   // ... только с зажатым Shift
    public boolean confirm = true;         // подтверждение перед выдачей
    public boolean animations = true;
    public boolean particles = true;       // искры на фоне меню
    public boolean silent = false;         // добавлять -s (тихое наказание)
    public boolean closeAfterSend = true;
    public boolean usePrefix = true;       // слать команды как /litebans:ban, чтобы другие плагины не перебивали
    public String prefix = "litebans:";
    public boolean chatRmb = true;         // ПКМ по нику в чате
    public boolean chatLmb = true;         // ЛКМ по нику в чате
    public boolean radial = true;          // Shift + ПКМ по игроку: радиальное меню
    public boolean debugChat = false;      // показывать в чате, что мод видит под курсором

    public String lang = "ru";             // ru / en
    public float uiScale = 1.0f;           // масштаб окна меню (0.6 .. 1.5)
    public int accent = 0xE8203A;          // цвет акцента, RGB
    public float dim = 0.72f;              // затемнение фона (0 .. 0.9)
    public float posX = 0.5f, posY = 0.5f; // положение окна: доля свободного места (0.5 = по центру)

    private static Config inst = new Config();
    private static Path file;

    public static Config get() { return inst; }

    public static void load(Path dir) {
        try {
            Files.createDirectories(dir);
            file = dir.resolve("config.properties");
            Config c = new Config();
            if (Files.exists(file)) {
                Properties p = new Properties();
                try (InputStream in = Files.newInputStream(file)) { p.load(in); }
                c.rmbEnabled = b(p, "rmbEnabled", c.rmbEnabled);
                c.requireShift = b(p, "requireShift", c.requireShift);
                c.confirm = b(p, "confirm", c.confirm);
                c.animations = b(p, "animations", c.animations);
                c.particles = b(p, "particles", c.particles);
                c.silent = b(p, "silent", c.silent);
                c.closeAfterSend = b(p, "closeAfterSend", c.closeAfterSend);
                c.usePrefix = b(p, "usePrefix", c.usePrefix);
                c.prefix = p.getProperty("prefix", c.prefix).strip();
                if (c.prefix.isEmpty()) c.prefix = "litebans:";
                c.chatRmb = b(p, "chatRmb", c.chatRmb);
                c.chatLmb = b(p, "chatLmb", c.chatLmb);
                c.radial = b(p, "radial", c.radial);
                c.debugChat = b(p, "debugChat", c.debugChat);
                c.lang = "en".equalsIgnoreCase(p.getProperty("lang", c.lang).strip()) ? "en" : "ru";
                c.uiScale = clamp(f(p, "uiScale", c.uiScale), 0.6f, 1.5f);
                c.dim = clamp(f(p, "dim", c.dim), 0f, 0.9f);
                c.posX = clamp(f(p, "posX", c.posX), 0f, 1f);
                c.posY = clamp(f(p, "posY", c.posY), 0f, 1f);
                try { c.accent = Integer.parseInt(p.getProperty("accent", String.format("%06X", c.accent)).strip().replace("#", ""), 16) & 0xFFFFFF; }
                catch (NumberFormatException ignored) { }
            }
            inst = c;
            c.save();
        } catch (IOException e) { e.printStackTrace(); }
    }

    public void save() {
        if (file == null) return;
        Properties p = new Properties();
        p.setProperty("rmbEnabled", String.valueOf(rmbEnabled));
        p.setProperty("requireShift", String.valueOf(requireShift));
        p.setProperty("confirm", String.valueOf(confirm));
        p.setProperty("animations", String.valueOf(animations));
        p.setProperty("particles", String.valueOf(particles));
        p.setProperty("silent", String.valueOf(silent));
        p.setProperty("closeAfterSend", String.valueOf(closeAfterSend));
        p.setProperty("usePrefix", String.valueOf(usePrefix));
        p.setProperty("prefix", prefix);
        p.setProperty("chatRmb", String.valueOf(chatRmb));
        p.setProperty("chatLmb", String.valueOf(chatLmb));
        p.setProperty("radial", String.valueOf(radial));
        p.setProperty("debugChat", String.valueOf(debugChat));
        p.setProperty("lang", lang);
        p.setProperty("uiScale", String.format(java.util.Locale.ROOT, "%.2f", uiScale));
        p.setProperty("dim", String.format(java.util.Locale.ROOT, "%.2f", dim));
        p.setProperty("posX", String.format(java.util.Locale.ROOT, "%.4f", posX));
        p.setProperty("posY", String.format(java.util.Locale.ROOT, "%.4f", posY));
        p.setProperty("accent", String.format("%06X", accent & 0xFFFFFF));
        try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "LiteBans Menu"); }
        catch (IOException e) { e.printStackTrace(); }
    }

    private static boolean b(Properties p, String k, boolean d) { return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d)).strip()); }
    private static float f(Properties p, String k, float d) {
        try { return Float.parseFloat(p.getProperty(k, String.valueOf(d)).strip()); } catch (NumberFormatException e) { return d; }
    }
    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : Math.min(v, hi); }
}
