package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minecraft 1.21.1 – 1.21.8 */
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
    @Override public boolean mouseClicked(double x, double y, int button) { return ui.click(x, y, button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return ui.drag(x, y); }
    @Override public boolean mouseReleased(double x, double y, int button) { if (ui.release()) UiScale.tick(this.minecraft); return true; }
    @Override public boolean keyPressed(int key, int scan, int mods) { return ui.key(key, mods); }
    @Override public boolean charTyped(char c, int mods) { return ui.typed(c); }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { return ui.scroll(sy); }
    @Override public boolean isPauseScreen() { return false; }
}
