package win.neverland.lbmenu;

import java.util.Set;

/** Подготовка команд: префикс litebans:, чтобы /ban, /mute и т.п. не перехватывали другие плагины (Essentials, CMI...). */
public final class Cmds {
    /** Команды самого LiteBans. Остальные (например, чужие) префикс не получают. */
    private static final Set<String> LITEBANS = Set.of(
        "ban", "tempban", "ipban", "unban", "mute", "tempmute", "ipmute", "unmute",
        "warn", "tempwarn", "unwarn", "kick", "banlist", "mutelist", "warnings", "history",
        "checkban", "checkmute", "lastuuid", "iphistory", "dupeip", "staffhistory", "staffrollback",
        "geoip", "togglebans");

    private Cmds() { }

    /** "tempmute Nick 1h Флуд" -> "litebans:tempmute Nick 1h Флуд". Уже содержащие ':' команды не трогает. */
    public static String prefixed(String cmd, Config c) {
        if (cmd == null || !c.usePrefix) return cmd;
        String s = cmd.startsWith("/") ? cmd.substring(1) : cmd;
        int sp = s.indexOf(' ');
        String first = sp < 0 ? s : s.substring(0, sp);
        if (first.contains(":") || !LITEBANS.contains(first.toLowerCase(java.util.Locale.ROOT))) return s;
        String pre = c.prefix.endsWith(":") ? c.prefix : c.prefix + ":";
        return pre + s;
    }
}
