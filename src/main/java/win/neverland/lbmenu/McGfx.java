package win.neverland.lbmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Gfx поверх GuiGraphics (официальные маппинги Mojang). */
public final class McGfx implements Gfx {
    private final GuiGraphics g;
    private final Font font;
    private final Minecraft mc;

    public McGfx(GuiGraphics g, Font font, Minecraft mc) { this.g = g; this.font = font; this.mc = mc; }

    @Override public void fill(int x1, int y1, int x2, int y2, int argb) { g.fill(x1, y1, x2, y2, argb); }
    @Override public void text(String s, int x, int y, int argb, boolean shadow) { g.drawString(font, s, x, y, argb, shadow); }
    @Override public int width(String s) { return font.width(s); }
    @Override public int lineHeight() { return font.lineHeight; }
    @Override public void scissor(int x1, int y1, int x2, int y2) { g.enableScissor(x1, y1, x2, y2); }
    @Override public void noScissor() { g.disableScissor(); }
    @Override public String clipboard() { return mc.keyboardHandler.getClipboard(); }
    @Override public void setClipboard(String s) { mc.keyboardHandler.setClipboard(s); }
}
