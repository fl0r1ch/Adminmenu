package win.neverland.lbmenu;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Клик по нику в чате: открывает меню наказаний. Вызывается из Compat (хук зависит от версии Minecraft). */
public final class ChatClick {
    private ChatClick() { }

    /** @return true, если клик «съеден» (ванильную обработку нужно отменить). */
    public static boolean handle(Minecraft mc, double x, double y, int button) {
        Config c = Config.get();
        if (!((button == 1 && c.chatRmb) || (button == 0 && c.chatLmb))) return false;
        if (mc.player == null) return false;
        Style st = Compat.chatStyleAt(mc, x, y);
        String raw = st == null ? null : st.toString();
        String nick = null;
        if (raw != null) {
            // У ника в чате обычно есть клик (/msg Ник), подсказка или вставка с именем: ищем в них имя игрока.
            nick = ChatTracker.findOnline(raw);
            if (nick == null) nick = ChatTracker.findCommandTarget(raw);
        }
        if (c.debugChat) {
            String shown = raw == null ? "null (под курсором нет текста чата)" : (raw.length() > 400 ? raw.substring(0, 400) + "…" : raw);
            mc.player.displayClientMessage(Component.literal("[LB] кнопка=" + button + " ник=" + nick + " стиль=" + shown), false);
        }
        if (nick == null) return false;
        mc.setScreen(new MenuScreen(nick));
        return true;
    }
}
