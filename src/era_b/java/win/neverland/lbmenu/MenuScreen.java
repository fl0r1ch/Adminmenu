package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Minecraft 1.21.9 – 1.21.11 (новые объекты событий ввода) */
public final class MenuScreen extends Screen {
    private final MenuUi ui;

    public MenuScreen(String nick) {
        super(Component.literal("LiteBans Menu"));
        this.ui = new MenuUi(Config.get(), Presets.get(), nick, LbMenuMod::send, ChatTracker::recent);
    }

    @Override protected void init() { UiScale.enter(this.minecraft); }
    @Override public void removed() { UiScale.exit(this.minecraft); }
    @Override public void tick() { UiScale.tick(this.minecraft); }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        // размеры берём у окна, а не из this.width/height: масштаб меню меняется на лету
        Window win = this.minecraft.getWindow();
        ui.render(new McGfx(g, this.font, this.minecraft), win.getGuiScaledWidth(), win.getGuiScaledHeight(), mx, my);
        if (ui.shouldClose()) this.onClose();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) { return ui.click(e.x(), e.y(), e.button()); }
    @Override public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { return ui.drag(e.x(), e.y()); }
    @Override public boolean mouseReleased(MouseButtonEvent e) { if (ui.release()) UiScale.tick(this.minecraft); return true; }
    @Override public boolean keyPressed(KeyEvent e) { return ui.key(e.key(), e.modifiers()); }
    @Override public boolean charTyped(CharacterEvent e) { return ui.typed(e.codepoint()); }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { return ui.scroll(sy); }
    @Override public boolean isPauseScreen() { return false; }
}
