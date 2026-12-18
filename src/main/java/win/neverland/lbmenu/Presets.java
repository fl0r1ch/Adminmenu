package win.neverland.lbmenu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Пресеты наказаний. Лежат в config/litebansmenu/presets.txt, формат:
 *   [id] Название вкладки
 *   Название | примечание | плашка | команда с {p}
 * Чтобы вернуть стандартные, удали файл presets.txt.
 */
public final class Presets {
    public static final class Preset {
        public final String name, note, badge, command;
        Preset(String n, String r, String b, String c) { name = n; note = r; badge = b; command = c; }
    }
    public static final class Category {
        public final String id, name;
        public final List<Preset> list = new ArrayList<>();
        Category(String id, String name) { this.id = id; this.name = name; }
    }

    public final List<Category> categories = new ArrayList<>();
    private static Presets inst = parse(DEFAULTS());

    public static Presets get() { return inst; }

    public static void load(Path dir) {
        try {
            Files.createDirectories(dir);
            Path f = dir.resolve("presets.txt");
            if (!Files.exists(f)) Files.writeString(f, DEFAULTS(), StandardCharsets.UTF_8);
            Presets p = parse(Files.readString(f, StandardCharsets.UTF_8));
            if (!p.categories.isEmpty()) inst = p;
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static Presets parse(String text) {
        Presets p = new Presets();
        Category cur = null;
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("[") && line.contains("]")) {
                int e = line.indexOf(']');
                cur = new Category(line.substring(1, e).strip(), line.substring(e + 1).strip());
                p.categories.add(cur);
            } else if (cur != null) {
                String[] a = line.split("\\|", 4);
                if (a.length < 4) continue;
                cur.list.add(new Preset(a[0].strip(), a[1].strip(), a[2].strip(), a[3].strip()));
            }
        }
        return p;
    }

    private static String DEFAULTS() {
        return String.join("\n",
"# LiteBans Menu: пресеты. Формат строки: Название | Примечание | Плашка | Команда",
"# {p} заменяется на ник игрока. Номера пунктов совпадают с правилами Neverland.",
"",
"[ban] Бан",
"Читы / запрещённое ПО | п. 4.1 | 15 дн | tempban {p} 15d Запрещённое ПО (п. 4.1)",
"Запрещённые моды | п. 4.2 | 15 дн | tempban {p} 15d Запрещённые модификации (п. 4.2)",
"Автокликер в PvP | п. 4.1 | 3 дн | tempban {p} 3d Автокликер (п. 4.1)",
"Обход бана за читы | п. 4.5 | 15 дн | tempban {p} 15d Обход бана за читы (п. 4.5)",
"Отказ от проверки | п. 5.2 | 15 дн | tempban {p} 15d Отказ от проверки (п. 5.2)",
"Очистка ПК на проверке | п. 5.3 | 15 дн | tempban {p} 15d Очистка ПК (п. 5.3)",
"Баги и дюпы | п. 3.5 | 3 дн | tempban {p} 3d Использование багов (п. 3.5)",
"Лаг-машина | п. 3.6 | 3 дн | tempban {p} 3d Лаг-машина (п. 3.6)",
"Фарм киллов / буст | п. 3.3 | 3 дн | tempban {p} 3d Фарм киллов (п. 3.3)",
"Спавнкилл | п. 3.2 | 1 дн | tempban {p} 1d Спавнкилл (п. 3.2)",
"Выход из боя | п. 3.4 | 1 дн | tempban {p} 1d Выход из боя (п. 3.4)",
"Кросс-тим / лимит команды | п. 3.7 | 3 дн | tempban {p} 3d Нарушение лимита команды (п. 3.7)",
"Тим с читером | п. 3.10 | 7 дн | tempban {p} 7d Тим с нарушителем (п. 3.10)",
"Гриф / ловушки | п. 3.8 | 1 дн | tempban {p} 1d Гриф (п. 3.8)",
"Подстрекательство | п. 3.9 | 1 дн | tempban {p} 1d Подстрекательство (п. 3.9)",
"Ник / скин | п. 3.1 | 1 дн | tempban {p} 1d Запрещённый ник или скин (п. 3.1)",
"Реклама | п. 2.6 | 7 дн | tempban {p} 7d Реклама (п. 2.6)",
"Торговля за реал | п. 6.4 | 7 дн | tempban {p} 7d Торговля за реальные деньги (п. 6.4)",
"Скам | п. 6.5 | 3 дн | tempban {p} 3d Скам (п. 6.5)",
"Продажа аккаунта | п. 6.2 | 30 дн | tempban {p} 30d Продажа аккаунта (п. 6.2)",
"Лишние аккаунты | п. 6.1 | навсегда | ban {p} Лишние аккаунты (п. 6.1)",
"Взлом аккаунтов | п. 6.3 | навсегда | ban {p} Взлом аккаунтов (п. 6.3)",
"Чарджбэк | п. 6.6 | навсегда | ban {p} Чарджбэк (п. 6.6)",
"",
"[mute] Мут",
"Флуд / капс / мат | п. 2.1 | 15 мин | tempmute {p} 15m Флуд (п. 2.1)",
"Оскорбление игрока | п. 2.2 | 2 ч | tempmute {p} 2h Оскорбление (п. 2.2)",
"Оскорбление персонала | п. 2.2 | 12 ч | tempmute {p} 12h Оскорбление персонала (п. 2.2)",
"Оскорбление администрации | п. 2.2 | 1 дн | tempmute {p} 1d Оскорбление администрации (п. 2.2)",
"Оскорбление проекта | п. 2.2 | 1 дн | tempmute {p} 1d Оскорбление проекта (п. 2.2)",
"Оскорбление в /bc | п. 2.2 | 1 дн | tempmute {p} 1d Оскорбление в /bc (п. 2.2)",
"Оскорбление родных | п. 2.3 | 1 дн | tempmute {p} 1d Оскорбление родных (п. 2.3)",
"Сексуальный характер | п. 2.4 | 1 ч | tempmute {p} 1h Сообщения сексуального характера (п. 2.4)",
"Неадекватное поведение | п. 2.5 | 1 ч | tempmute {p} 1h Неадекватное поведение (п. 2.5)",
"Реклама | п. 2.6 | 3 ч | tempmute {p} 3h Реклама (п. 2.6)",
"Ненависть / политика | п. 2.7 | 3 ч | tempmute {p} 3h Ненависть или политика (п. 2.7)",
"Сторонние ссылки | п. 2.8 | 2 ч | tempmute {p} 2h Сторонние ссылки (п. 2.8)",
"Выдача себя за персонал | п. 2.9 | 3 ч | tempmute {p} 3h Выдача себя за персонал (п. 2.9)",
"Угрозы / докс | п. 2.10 | 6 ч | tempmute {p} 6h Угрозы (п. 2.10)",
"Ложные угрозы наказанием | п. 2.11 | 1 ч | tempmute {p} 1h Ложные угрозы наказанием (п. 2.11)",
"Дезинформация | п. 2.12 | 1 ч | tempmute {p} 1h Введение в заблуждение (п. 2.12)",
"Попрошайничество | п. 2.13 | 1 ч | tempmute {p} 1h Попрошайничество у администрации (п. 2.13)",
"Голосовой чат | п. 2.14 | 1 ч | tempmute {p} 1h Помехи в голосовом чате (п. 2.14)",
"",
"[warn] Варн",
"Спавнкилл | п. 3.2 | варн | warn {p} Спавнкилл (п. 3.2)",
"Выход из боя | п. 3.4 | варн | warn {p} Выход из боя (п. 3.4)",
"Ник через /nick | п. 3.1 | варн | warn {p} Запрещённый ник (п. 3.1)",
"Скин / символика | п. 2.7 | варн | warn {p} Запрещённая символика (п. 2.7)",
"Реклама | п. 2.6 | варн | warn {p} Реклама (п. 2.6)",
"Мат / флуд | п. 2.1 | варн | warn {p} Нарушение правил чата (п. 2.1)",
"Общее нарушение | п. 1.5 | варн | warn {p} Нарушение правил сервера",
"",
"[kick] Кик",
"Нарушение правил | общее | кик | kick {p} Нарушение правил сервера",
"Зайди на проверку | п. 5.1 | кик | kick {p} Вызов на проверку, зайди в Discord (п. 5.1)",
"Баг / зависание | п. 3.5 | кик | kick {p} Использование бага (п. 3.5)",
"",
"[other] Другое",
"Разбанить | снять бан | unban | unban {p}",
"Размутить | снять мут | unmute | unmute {p}",
"Снять предупреждения | снять варны | unwarn | unwarn {p}",
"История наказаний | инфо | history | history {p}",
"Проверить бан | инфо | checkban | checkban {p}",
"Проверить мут | инфо | checkmute | checkmute {p}",
"Предупреждения | инфо | warnings | warnings {p}",
"История ников | инфо | namehistory | namehistory {p}",
"Альт-аккаунты | инфо | dupeip | dupeip {p}",
"");
    }
}
