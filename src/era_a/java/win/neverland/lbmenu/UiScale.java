package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/**
 * Minecraft 1.21.1 – 1.21.8: масштаб окна меню через целочисленный GUI-масштаб игры (на 1.21.9+ вместо этого матрица, см. era_b).
 * Пока меню открыто, GUI-масштаб = round(база * uiScale), при закрытии возвращается как был.
 */
public final class UiScale {
    private static boolean active;
    private static double base = -1, applied = -1;

    private UiScale() { }

    public static void enter(Minecraft mc) {
        if (!active) { active = true; base = -1; applied = -1; }
        tick(mc);
    }

    /** Вызывается из tick экрана и сразу после отпускания ползунка. Не вызывать посреди рендера кадра. */
    public static void tick(Minecraft mc) {
        if (!active || mc == null) return;
        Window w = mc.getWindow();
        double cur = w.getGuiScale();
        if (applied < 0 || Math.abs(cur - applied) > 1e-6) base = cur; // масштаб сбросила игра (смена размера окна)
        int target = (int) Math.max(1, Math.round(base * Config.get().uiScale));
        if (Math.abs(cur - target) > 1e-6) w.setGuiScale(target);
        applied = target;
    }

    public static void exit(Minecraft mc) {
        if (!active) return;
        if (mc != null && base > 0) mc.getWindow().setGuiScale((int) Math.round(base));
        active = false; base = -1; applied = -1;
    }
}
