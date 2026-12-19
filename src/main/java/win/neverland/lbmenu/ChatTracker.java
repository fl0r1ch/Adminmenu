package win.neverland.lbmenu;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Следит за чатом: запоминает ники игроков, которые только что писали (для списка в меню). */
public final class ChatTracker {
    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_.]{3,16}");
    private static final int MAX = 12;
    private static final LinkedList<String> RECENT = new LinkedList<>();

    private ChatTracker() { }

    public static void init() {
        // сообщения, которые сервер шлёт как системные (так делает большинство плагинов чата)
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) remember(findOnline(message.getString()));
        });
        // обычные подписанные сообщения игроков: ник берём из оформленного имени отправителя
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) -> {
            String n = findOnline(params.name().getString());
            remember(n != null ? n : findOnline(message.getString()));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RECENT.clear());
    }

    private static final Pattern WHISPER = Pattern.compile("(?i)/(?:msg|tell|w|m|pm|whisper|t|r)\\s+([A-Za-z0-9_.]{3,16})");

    /** Ник из команды вида «/msg Ник» в тексте стиля. Не требует, чтобы игрок был в списке игроков (на некоторых серверах он скрыт). */
    public static String findCommandTarget(String text) {
        if (text == null) return null;
        Matcher m = WHISPER.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    /** Последние писавшие игроки, новые в начале. */
    public static List<String> recent() { return RECENT; }

    private static void remember(String nick) {
        if (nick == null) return;
        RECENT.removeIf(s -> s.equalsIgnoreCase(nick));
        RECENT.addFirst(nick);
        while (RECENT.size() > MAX) RECENT.removeLast();
    }

    /** Первое слово текста, которое является ником игрока, сейчас находящегося на сервере (кроме тебя). */
    public static String findOnline(String text) {
        if (text == null || text.isEmpty()) return null;
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener conn = mc.getConnection();
        if (conn == null || mc.player == null) return null;
        String me = mc.player.getName().getString();
        Matcher m = NICK.matcher(text);
        while (m.find()) {
            String t = m.group();
            if (t.equalsIgnoreCase(me)) continue;
            if (conn.getPlayerInfo(t) != null) return t;
        }
        return null;
    }
}
