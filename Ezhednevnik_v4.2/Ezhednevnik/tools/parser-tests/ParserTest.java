import kz.arslan.planner.VoiceParser;

import java.time.LocalDateTime;

/**
 * Автотесты разборщика фраз. Запуск (нужна только Java 17+):
 *   javac -d out ../../app/src/main/java/kz/arslan/planner/VoiceParser.java ParserTest.java
 *   java -cp out ParserTest
 * «Сейчас» в тестах — среда, 2 декабря 2026, 17:00.
 */
public class ParserTest {
    static int ok = 0, fail = 0;
    static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 2, 17, 0);

    static void check(String phrase, String expected) {
        String got = VoiceParser.parse(phrase, NOW).toString();
        if (got.equals(expected)) {
            ok++;
        } else {
            fail++;
            System.out.println("ОШИБКА: " + phrase + "\n   ждали:   " + expected + "\n   получили: " + got);
        }
    }

    static void time(String phrase, String expected) {
        String got = String.valueOf(VoiceParser.parseTimeOnly(phrase));
        if (got.equals(expected)) ok++;
        else { fail++; System.out.println("ОШИБКА (время): " + phrase + " → " + got + ", ждали " + expected); }
    }

    public static void main(String[] args) {
        // Русский
        check("Напомни завтра в 7 вечера про тренировку", "create | «Тренировку» | 2026-12-03 19:00 | NONE | SPORT");
        check("завтра в 19:30 SAT 2 теста", "create | «Sat 2 теста» | 2026-12-03 19:30 | NONE | STUDY");
        check("поставь напоминание на 5 декабря в 10 утра сходить к стоматологу", "create | «Сходить к стоматологу» | 2026-12-05 10:00 | NONE | PERSONAL");
        check("каждый день в 21:00 английский", "create | «Английский» | null 21:00 | DAILY | STUDY");
        check("по понедельникам в 18:00 футбол", "create | «Футбол» | 2026-12-07 18:00 | WEEKLY | SPORT");
        check("каждую пятницу убраться в комнате", "create | «Убраться в комнате» | 2026-12-04 null | WEEKLY | HOME");
        check("через 2 часа позвонить маме", "create | «Позвонить маме» | 2026-12-02 19:00 | NONE | PERSONAL");
        check("через полчаса выключить духовку", "create | «Выключить духовку» | 2026-12-02 17:30 | NONE | OTHER");
        check("в пятницу вечером кино с друзьями", "create | «Кино с друзьями» | 2026-12-04 19:00 | NONE | PERSONAL");
        check("сделать домашку по алгебре", "create | «Сделать домашку по алгебре» | null null | NONE | STUDY");
        check("послезавтра в семь утра пробежка", "create | «Пробежка» | 2026-12-04 07:00 | NONE | SPORT");
        check("в 5 купить продукты", "create | «Купить продукты» | null 17:00 | NONE | HOME");
        check("сегодня в час дня обед", "create | «Обед» | 2026-12-02 13:00 | NONE | OTHER");
        check("Что у меня завтра?", "list | «» | 2026-12-03 null | NONE | OTHER");
        check("какие у меня планы на завтра", "list | «» | 2026-12-03 null | NONE | OTHER");
        check("покажи задачи", "list | «» | null null | NONE | OTHER");
        check("завтра в 8", "create | «» | 2026-12-03 08:00 | NONE | OTHER");
        check("привет", "hello | «» | null null | NONE | OTHER");
        check("сағат он екіде түскі ас", "create | «Түскі ас» | null 12:00 | NONE | OTHER");
        // English
        check("remind me tomorrow at 7 pm to call mom", "create | «Call mom» | 2026-12-03 19:00 | NONE | PERSONAL");
        check("every monday at 18:00 football", "create | «Football» | 2026-12-07 18:00 | WEEKLY | SPORT");
        check("in 30 minutes take out the trash", "create | «Take out the trash» | 2026-12-02 17:30 | NONE | OTHER");
        check("December 10th exam", "create | «Exam» | 2026-12-10 null | NONE | STUDY");
        check("what do I have tomorrow", "list | «» | 2026-12-03 null | NONE | OTHER");
        // Қазақша
        check("ертең сағат 8-де ағылшын сабағы", "create | «Ағылшын сабағы» | 2026-12-03 08:00 | NONE | STUDY");
        check("бүгін кешке жаттығу", "create | «Жаттығу» | 2026-12-02 19:00 | NONE | SPORT");
        check("күн сайын сағат 9-да кітап оқу", "create | «Кітап оқу» | null 09:00 | DAILY | STUDY");
        check("ертең сағат жетіде жүгіру керек", "create | «Жүгіру» | 2026-12-03 07:00 | NONE | SPORT");
        check("ертеңге не бар", "list | «» | 2026-12-03 null | NONE | OTHER");
        check("30 минуттан кейін анама қоңырау шалу", "create | «Анама қоңырау шалу» | 2026-12-02 17:30 | NONE | PERSONAL");

        // Ответы на «Во сколько?»
        time("в 7", "07:00");
        time("19:30", "19:30");
        time("вечером", "19:00");
        time("в 8 вечера", "20:00");
        time("at 6 pm", "18:00");
        time("сағат 9-да", "09:00");
        time("кешке", "19:00");
        time("не знаю", "null");

        System.out.println("\nПройдено: " + ok + ", ошибок: " + fail);
        if (fail > 0) System.exit(1);
    }
}
