package win.neverland.lbmenu;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Радиальное меню. Minecraft 1.21.9 – 1.21.11 */
public final class RadialScreen extends Screen {
    private final RadialUi ui;

    public RadialScreen(String nick) {
        super(Component.literal("LiteBans Radial"));
        this.ui = new RadialUi(Config.get(), Presets.get(), nick, LbMenuMod::send, () -> Minecraft.getInstance().setScreen(new MenuScreen(nick)));
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        Window win = this.minecraft.getWindow();
        ui.render(new McGfx(g, this.font, this.minecraft), win.getGuiScaledWidth(), win.getGuiScaledHeight(), mx, my);
        if (ui.shouldClose()) this.onClose();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) { return ui.click(e.x(), e.y(), e.button()); }
    @Override public boolean keyPressed(KeyEvent e) { return ui.key(e.key()); }
    @Override public boolean isPauseScreen() { return false; }
}
