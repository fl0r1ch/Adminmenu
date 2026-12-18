package win.neverland.lbmenu;

import net.minecraft.client.Minecraft;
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
        if (st == null) return false;
        // У ника в чате обычно есть клик (/msg Ник), подсказка или вставка с именем: ищем в них имя онлайн-игрока.
        String nick = ChatTracker.findOnline(st.toString());
        if (nick == null) return false;
        mc.setScreen(new MenuScreen(nick));
        return true;
    }
}
