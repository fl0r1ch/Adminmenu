package win.neverland.lbmenu;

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
        this.ui = new MenuUi(Config.get(), Presets.get(), nick, LbMenuMod::send);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        ui.render(new McGfx(g, this.font, this.minecraft), this.width, this.height, mx, my);
        if (ui.shouldClose()) this.onClose();
    }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }
    @Override public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) { return ui.click(e.x(), e.y(), e.button()); }
    @Override public boolean keyPressed(KeyEvent e) { return ui.key(e.key(), e.modifiers()); }
    @Override public boolean charTyped(CharacterEvent e) { return ui.typed(e.codepoint()); }
    @Override public boolean mouseScrolled(double x, double y, double sx, double sy) { return ui.scroll(sy); }
    @Override public boolean isPauseScreen() { return false; }
}
