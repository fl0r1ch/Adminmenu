package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Minecraft 1.21.9 – 1.21.11 (новые объекты событий ввода).
 * Масштаб меню делаем матрицей отрисовки: он дробный и меняется вживую. Меню при этом работает в «логических» координатах,
 * поэтому все координаты мыши делим на масштаб.
 */
public final class MenuScreen extends Screen {
    private final MenuUi ui;

    public MenuScreen(String nick) {
        super(Component.literal("LiteBans Menu"));
        this.ui = new MenuUi(Config.get(), Presets.get(), nick, LbMenuMod::send, ChatTracker::recent);
        this.ui.setPoseScale(true);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        Window win = this.minecraft.getWindow();
        float s = ui.renderScale();
        int lw = (int) Math.ceil(win.getGuiScaledWidth() / s), lh = (int) Math.ceil(win.getGuiScaledHeight() / s);
        g.pose().pushMatrix();
        g.pose().scale(s, s);
        ui.render(new McGfx(g, this.font, this.minecraft), lw, lh, (int) (mx / s), (int) (my / s));
        g.pose().popMatrix();
        if (ui.shouldClose()) this.onClose();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) { float s = ui.renderScale(); return ui.click(e.x() / s, e.y() / s, e.button()); }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { float s = ui.renderScale(); return ui.drag(e.x() / s, e.y() / s); }
    @Override public boolean mouseReleased(MouseButtonEvent e) { ui.release(); return true; }
    @Override public boolean keyPressed(KeyEvent e) { return ui.key(e.key(), e.modifiers()); }
    @Override public boolean charTyped(CharacterEvent e) { return ui.typed(e.codepoint()); }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { return ui.scroll(sy); }
    @Override public boolean isPauseScreen() { return false; }
}
