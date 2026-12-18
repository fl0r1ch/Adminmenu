package win.neverland.lbmenu;

/** Минимальный набор рисования. Реализация для Minecraft: McGfx. */
public interface Gfx {
    void fill(int x1, int y1, int x2, int y2, int argb);
    void text(String s, int x, int y, int argb, boolean shadow);
    int width(String s);
    int lineHeight();
    void scissor(int x1, int y1, int x2, int y2);
    void noScissor();
    String clipboard();
    void setClipboard(String s);
}
