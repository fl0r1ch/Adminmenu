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
    public boolean silent = false;         // добавлять -s (тихое наказание)
    public boolean closeAfterSend = true;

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
                c.silent = b(p, "silent", c.silent);
                c.closeAfterSend = b(p, "closeAfterSend", c.closeAfterSend);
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
        p.setProperty("silent", String.valueOf(silent));
        p.setProperty("closeAfterSend", String.valueOf(closeAfter()));
        try (OutputStream out = Files.newOutputStream(file)) { p.store(out, "LiteBans Menu"); }
        catch (IOException e) { e.printStackTrace(); }
    }

    private boolean closeAfter() { return closeAfterSend; }
    private static boolean b(Properties p, String k, boolean d) { return Boolean.parseBoolean(p.getProperty(k, String.valueOf(d))); }
}
