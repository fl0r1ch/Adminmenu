package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/**
 * Масштаб окна меню. Пока меню открыто, меняем GUI-масштаб игры на base * uiScale (дробное значение допустимо),
 * при закрытии возвращаем как было. Мышь и отрисовка Minecraft пересчитывает сам.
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
        // если масштаб сбросила сама игра (изменили размер окна), это новая «базовая» величина
        if (applied < 0 || Math.abs(cur - applied) > 1e-6) base = cur;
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
