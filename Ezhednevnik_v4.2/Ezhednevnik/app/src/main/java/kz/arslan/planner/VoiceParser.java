package kz.arslan.planner;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Свой разборщик фраз — работает без интернета.
 * Понимает русский, казахский и английский:
 *   «напомни завтра в 7 вечера про тренировку»
 *   «ертең сағат 8-де ағылшын сабағы»  (завтра в 8 урок английского)
 *   «every monday at 18:00 football»
 *
 * Написан на Java (а не Kotlin) специально: так его можно проверить автотестами
 * без Android — см. папку tools/parser-tests. В Kotlin он вызывается как обычный класс.
 *
 * Принцип: находим в фразе куски «когда» (дата, время, повтор), вырезаем их,
 * а то, что осталось, и есть название задачи.
 */
public final class VoiceParser {

    private VoiceParser() {}

    /** Результат разбора. null в поле — «в фразе этого не было» */
    public static final class Result {
        public String intent = "unknown";   // create — создать, list — показать дела, unknown — не понял
        public String title = "";
        public LocalDate date;              // какой день
        public LocalTime time;              // во сколько
        public String repeat = "NONE";      // NONE, DAILY, WEEKLY
        public String category = "OTHER";   // STUDY, SPORT, HOME, PERSONAL, OTHER
        public String reply;                // готовый ответ (бывает только от Claude)

        @Override
        public String toString() {
            return intent + " | «" + title + "» | " + date + " " + time + " | " + repeat + " | " + category;
        }
    }

    // Границы слова, которые понимают и кириллицу (стандартный \b в Java — только латиница)
    private static final String B = "(?<![\\p{L}\\d])";
    private static final String E = "(?![\\p{L}\\d])";
    private static final int F = Pattern.UNICODE_CASE | Pattern.CASE_INSENSITIVE;

    private static Pattern p(String regex) {
        return Pattern.compile(regex, F);
    }

    /* ---------- Словари ---------- */

    private static final Map<String, Integer> NUMBERS = new LinkedHashMap<>();
    static {
        String[][] n = {
            {"1", "один", "одну", "одна", "одного", "one", "бір"},
            {"2", "два", "две", "двух", "two", "екі"},
            {"3", "три", "трех", "three", "үш"},
            {"4", "четыре", "четырех", "four", "төрт"},
            {"5", "пять", "пяти", "five", "бес"},
            {"6", "шесть", "шести", "six", "алты"},
            {"7", "семь", "семи", "seven", "жеті"},
            {"8", "восемь", "восьми", "eight", "сегіз"},
            {"9", "девять", "девяти", "nine", "тоғыз"},
            {"10", "десять", "десяти", "ten", "он"},
            {"11", "одиннадцать", "одиннадцати", "eleven", "он бір"},
            {"12", "двенадцать", "двенадцати", "twelve", "он екі"},
            {"15", "пятнадцать", "fifteen", "он бес"},
            {"20", "двадцать", "twenty", "жиырма"},
            {"30", "тридцать", "thirty", "отыз"},
            {"40", "сорок", "forty", "қырық"},
            {"45", "сорок пять", "forty five", "қырық бес"}
        };
        for (String[] row : n) {
            for (int i = 1; i < row.length; i++) NUMBERS.put(row[i], Integer.parseInt(row[0]));
        }
    }

    /** Казахские числа 1–12 для «сағат жетіде» (в семь часов) */
    private static final String[] KZ_NUMBERS = {
        "бір", "екі", "үш", "төрт", "бес", "алты", "жеті", "сегіз", "тоғыз", "он", "он бір", "он екі"
    };

    private static final String[][] MONTHS = {
        {"январ", "january", "қаңтар"},
        {"феврал", "february", "ақпан"},
        {"март", "march", "наурыз"},
        {"апрел", "april", "сәуір"},
        {"ма[яй]", "may", "мамыр"},
        {"июн", "june", "маусым"},
        {"июл", "july", "шілде"},
        {"август", "august", "тамыз"},
        {"сентябр", "september", "қыркүйек"},
        {"октябр", "october", "қазан"},
        {"ноябр", "november", "қараша"},
        {"декабр", "december", "желтоқсан"}
    };

    /** Дни недели: [единичная форма, «по …-ам», английский, казахский] */
    private static final String[][] WEEKDAYS = {
        {"понедельник", "понедельникам", "monday", "дүйсенбі"},
        {"вторник", "вторникам", "tuesday", "сейсенбі"},
        {"сред[уаы]", "средам", "wednesday", "сәрсенбі"},
        {"четверг", "четвергам", "thursday", "бейсенбі"},
        {"пятниц[уаы]", "пятницам", "friday", "жұма"},
        {"суббот[уаы]", "субботам", "saturday", "сенбі"},
        {"воскресень[ея]", "воскресеньям", "sunday", "жексенбі"}
    };

    /** Ключевые слова категорий (начала слов) */
    private static final String[][] CATEGORY_WORDS = {
        {"STUDY", "урок", "учеб", "учёб", "учит", "выучит", "домашк", "дз", "экзамен", "тест", "sat", "ielts",
            "toefl", "контрольн", "репетитор", "школ", "англ", "математ", "алгебр", "геометр", "физик",
            "хими", "биолог", "истори", "курс", "лекци", "реферат", "доклад", "эссе", "прочитат", "книг",
            "study", "homework", "lesson", "exam", "school", "essay", "read", "class",
            "сабақ", "үй жұмыс", "емтихан", "мектеп", "ағылшын", "оқу", "кітап"},
        {"SPORT", "трениров", "спорт", "зал", "бег", "пробежк", "футбол", "баскетбол", "волейбол", "плаван",
            "бассейн", "качалк", "зарядк", "отжим", "подтяг", "пресс", "растяжк", "йог", "бокс", "борьб", "секци",
            "workout", "gym", "run", "football", "soccer", "basketball", "swim", "training", "practice",
            "жаттығу", "спортзал", "жүгіру"},
        {"HOME", "убрат", "уборк", "помыт", "посуд", "мусор", "магазин", "купит", "продукт", "стирк",
            "погладит", "пропылесос", "приготов", "дом", "комнат", "clean", "buy", "dishes", "laundry",
            "groceries", "cook", "үй", "жинау", "сатып", "тамақ"},
        {"PERSONAL", "позвонит", "мам", "пап", "сестр", "брат", "бабушк", "дедушк", "друг", "подруг",
            "день рождения", "днюх", "подар", "врач", "стоматолог", "встреч", "кино", "прогулк",
            "call", "mom", "dad", "birthday", "friend", "doctor", "dentist", "meet",
            "туған күн", "анам", "әкем", "апам", "досым", "қоңырау"}
    };

    /* ---------- Главный метод ---------- */

    public static Result parse(String input, LocalDateTime now) {
        Result r = new Result();
        LocalDate today = now.toLocalDate();
        String s = normalize(input);

        // 0. Просто приветствие
        if (find(s, p("^\\s*(привет|здравствуй\\p{L}*|салам|hi|hello|hey|сәлем\\p{L}*|сәлеметсіз бе)\\s*$"))) {
            r.intent = "hello";
            return r;
        }

        // 1. Что спрашивают: «что у меня завтра?» — это просмотр, а не новая задача
        boolean listQuery = find(s, p(B + "(что у меня|что есть|что запланирован\\p{L}*|что по плану|какие у меня|"
            + "какие (задачи|дела|планы)|покажи|мои (задачи|дела|планы)|расписание|"
            + "what do i have|what'?s on|what is on|show (me )?(my )?(tasks|plan|schedule)|my (tasks|plans|schedule)|"
            + "не бар|не істеймін|жоспар\\p{L}*|тапсырмалар\\p{L}*)" + E));

        // 2. Повтор
        Matcher m;
        DayOfWeek repeatDay = null;
        m = p(B + "(каждый день|каждое утро|каждый вечер|каждую ночь|ежедневно|every day|everyday|daily|"
            + "every morning|every evening|every night|күн сайын|күнде|әр күні)" + E).matcher(s);
        if (m.find()) {
            r.repeat = "DAILY";
            String w = m.group(1);
            if (w.contains("утро") || w.contains("morning")) r.time = LocalTime.of(8, 0);
            if (w.contains("вечер") || w.contains("evening")) r.time = LocalTime.of(19, 0);
            if (w.contains("ночь") || w.contains("night")) r.time = LocalTime.of(22, 0);
            s = cut(s, m);
        }
        m = p(B + "(каждую неделю|еженедельно|every week|weekly|апта сайын|әр апта)" + E).matcher(s);
        if (m.find()) {
            r.repeat = "WEEKLY";
            s = cut(s, m);
        }
        for (int i = 0; i < 7 && repeatDay == null; i++) {
            String[] w = WEEKDAYS[i];
            m = p(B + "(?:(?:каждый|каждую|каждое)\\s+" + w[0] + "|по\\s+" + w[1] + "|every\\s+" + w[2]
                + "|" + w[2] + "s|әр\\s+" + w[3] + "\\p{L}*|" + w[3] + "\\p{L}*\\s+сайын)" + E).matcher(s);
            if (m.find()) {
                repeatDay = DayOfWeek.of(i + 1);
                r.repeat = "WEEKLY";
                r.date = today.with(TemporalAdjusters.nextOrSame(repeatDay));
                s = cut(s, m);
            }
        }

        // 3. «Через N минут/часов/дней»
        m = p(B + "(?:через|in)\\s+(?:(\\d+|an?)\\s+)?(полчаса|half an hour|минут\\p{L}*|minutes?|час\\p{L}*|hours?|"
            + "дн\\p{L}*|день|days?|недел\\p{L}*|weeks?)" + E).matcher(s);
        if (!m.find()) {
            // казахский порядок: «30 минуттан кейін», «2 сағаттан кейін», «жарты сағаттан кейін»
            m = p(B + "(?:(\\d+|жарты)\\s+)?(минут\\p{L}*|сағат\\p{L}*|күн\\p{L}*|апта\\p{L}*)\\s+кейін" + E).matcher(s);
            if (!m.find()) m = null;
        }
        if (m != null) {
            String numText = m.group(1);
            String unit = m.group(2);
            int n = 1;
            if (numText != null && numText.matches("\\d+")) n = Integer.parseInt(numText);
            if ("жарты".equals(numText)) n = -1;
            LocalDateTime t = null;
            if (unit.startsWith("пол") || unit.startsWith("half") || n == -1) t = now.plusMinutes(30);
            else if (unit.startsWith("мин") || unit.startsWith("min")) t = now.plusMinutes(n);
            else if (unit.startsWith("час") || unit.startsWith("hour") || unit.startsWith("сағат")) t = now.plusHours(n);
            else if (unit.startsWith("д") || unit.startsWith("day") || unit.startsWith("күн")) r.date = today.plusDays(n);
            else r.date = today.plusWeeks(n);
            if (t != null) {
                r.date = t.toLocalDate();
                r.time = t.toLocalTime().withSecond(0).withNano(0);
            }
            s = cut(s, m);
        }

        // 4. Число и месяц: «5 декабря», «december 5th», «5 желтоқсан»
        for (int i = 0; i < 12 && r.date == null; i++) {
            String month = "(?:" + String.join("|", MONTHS[i]) + ")\\p{L}*";
            m = p(B + "(?:на\\s+|к\\s+|on\\s+|by\\s+)?(?:(\\d{1,2})(?:-?го|-?е|-?ші|-?шы|-?інші|-?ыншы|st|nd|rd|th)?"
                + "\\s+(?:of\\s+)?" + month + "|" + month + "\\s+(\\d{1,2})(?:st|nd|rd|th)?)" + E).matcher(s);
            if (m.find()) {
                String d = m.group(1) != null ? m.group(1) : m.group(2);
                int day = Integer.parseInt(d);
                LocalDate candidate = safeDate(today.getYear(), i + 1, day);
                if (candidate != null) {
                    if (candidate.isBefore(today)) candidate = safeDate(today.getYear() + 1, i + 1, day);
                    r.date = candidate;
                    s = cut(s, m);
                }
            }
        }

        // 5. День недели: «в пятницу», «on friday», «жұмада»
        for (int i = 0; i < 7 && r.date == null; i++) {
            String[] w = WEEKDAYS[i];
            m = p(B + "(?:(?:в|во|на|к|до)\\s+" + w[0] + "|" + w[0] + "|(?:on\\s+|next\\s+|this\\s+)?" + w[2]
                + "|" + w[3] + "(?:де|да|те|та|ге|ғе|ке|қа|ға)?)" + E).matcher(s);
            if (m.find()) {
                // тот же день недели, что сегодня, — значит следующая неделя
                r.date = today.with(TemporalAdjusters.next(DayOfWeek.of(i + 1)));
                s = cut(s, m);
            }
        }

        // 6. Сегодня / завтра / послезавтра
        String partOfDay = null;
        if (r.date == null) {
            m = p(B + "(?:на\\s+)?(послезавтра|day after tomorrow|бүрсігүні)" + E).matcher(s);
            if (m.find()) { r.date = today.plusDays(2); s = cut(s, m); }
        }
        if (r.date == null) {
            m = p(B + "(?:на\\s+)?(завтра|tomorrow|ертең\\p{L}*)" + E).matcher(s);
            if (m.find()) { r.date = today.plusDays(1); s = cut(s, m); }
        }
        if (r.date == null) {
            m = p(B + "(?:на\\s+)?(сегодня|today|tonight|бүгін\\p{L}*)" + E).matcher(s);
            if (m.find()) {
                r.date = today;
                if (m.group(1).equals("tonight")) partOfDay = "evening";
                s = cut(s, m);
            }
        }

        // 7. Часть дня: «вечером», «утром», «кешке»
        m = p(B + "(утром|с утра|днем|днём|вечером|ночью|в обед|morning|in the morning|afternoon|in the afternoon|"
            + "evening|in the evening|at night|tonight|таңертең|күндіз|түсте|кешке|түнде)" + E).matcher(s);
        if (m.find()) {
            String w = m.group(1);
            if (w.contains("утр") || w.contains("morning") || w.equals("таңертең")) partOfDay = "morning";
            else if (w.contains("дн") || w.contains("обед") || w.contains("afternoon") || w.equals("күндіз") || w.equals("түсте")) partOfDay = "day";
            else if (w.contains("ноч") || w.contains("night") || w.equals("түнде")) partOfDay = "night";
            else partOfDay = "evening";
            s = cut(s, m);
        }

        // 8. Точное время
        if (r.time == null) {
            TimeHit hit = findTime(s, partOfDay);
            if (hit != null) {
                r.time = hit.time;
                s = hit.rest;
            }
        }
        if (r.time == null && partOfDay != null) {
            switch (partOfDay) {
                case "morning": r.time = LocalTime.of(9, 0); break;
                case "day": r.time = LocalTime.of(14, 0); break;
                case "night": r.time = LocalTime.of(22, 0); break;
                default: r.time = LocalTime.of(19, 0);
            }
        }

        // 9. Название — то, что осталось
        r.title = cleanTitle(s);
        r.category = guessCategory(r.title);

        if (listQuery) {
            String left = LIST_WORDS.matcher(" " + r.title.toLowerCase() + " ").replaceAll(" ").trim();
            if (left.length() < 3) r.title = "";
        }
        if (listQuery && r.title.isEmpty()) {
            r.intent = "list";
            r.title = "";
        } else if (!r.title.isEmpty() || r.date != null || r.time != null || !r.repeat.equals("NONE")) {
            r.intent = "create";
        }
        return r;
    }

    /** Разобрать только время — для ответа на вопрос «Во сколько?» */
    public static LocalTime parseTimeOnly(String input) {
        String s = normalize(input);
        String partOfDay = null;
        Matcher m = p(B + "(утр\\p{L}*|morning|am|таңертең|вечер\\p{L}*|evening|pm|кешке|дн\\p{L}*|afternoon|күндіз|ноч\\p{L}*|night|түнде)" + E).matcher(s);
        if (m.find()) {
            String w = m.group(1);
            if (w.startsWith("утр") || w.equals("morning") || w.equals("am") || w.equals("таңертең")) partOfDay = "morning";
            else if (w.startsWith("вечер") || w.equals("evening") || w.equals("pm") || w.equals("кешке")) partOfDay = "evening";
            else if (w.startsWith("ноч") || w.equals("night") || w.equals("түнде")) partOfDay = "night";
            else partOfDay = "day";
        }
        TimeHit hit = findTime(s, partOfDay);
        if (hit == null) {
            // ответ просто числом: «7», «19:30», «в 8»
            Matcher bare = p("^\\s*(?:в|к|at|сағат)?\\s*(\\d{1,2})(?:[:.\\s](\\d{2}))?\\s*(?:час\\p{L}*)?\\s*$").matcher(s);
            if (bare.find()) {
                LocalTime t = makeTime(bare.group(1), bare.group(2), null, partOfDay);
                if (t != null) return t;
            }
            if (partOfDay == null) return null;
            switch (partOfDay) {
                case "morning": return LocalTime.of(9, 0);
                case "day": return LocalTime.of(14, 0);
                case "night": return LocalTime.of(22, 0);
                default: return LocalTime.of(19, 0);
            }
        }
        return hit.time;
    }

    /** «отмена», «не надо», «cancel», «жоқ» — человек передумал */
    public static boolean isCancel(String input) {
        return find(normalize(input), p(B + "(отмена|отмени|не надо|стоп|забудь|cancel|stop|never ?mind|жоқ|керек емес|тоқта)" + E));
    }

    /* ---------- Время ---------- */

    private static final class TimeHit {
        final LocalTime time;
        final String rest;
        TimeHit(LocalTime time, String rest) { this.time = time; this.rest = rest; }
    }

    private static final String SUFFIX = "(?:\\s*(утра|дня|вечера|ночи|am|pm|a\\.m\\.|p\\.m\\.))?";

    private static TimeHit findTime(String s, String partOfDay) {
        Pattern[] patterns = {
            // казахский: «сағат 7-де», «7-де», «19:00-де»
            p(B + "(?:сағат\\s+)?(\\d{1,2})(?:[:.](\\d{2}))?\\s*-?\\s*(?:де|да|те|та)()" + E),
            // «в 7:30», «в 7 30», «к 8», «at 7 pm», «в 7 часов вечера», «до 9»
            p(B + "(?:в|к|до|at|by|сағат)\\s+(\\d{1,2})(?:[:.\\s](\\d{2}))?(?:\\s*(?:час\\p{L}*|o'?clock))?" + SUFFIX + E),
            // «19:30» без предлога
            p(B + "(\\d{1,2})[:.](\\d{2})()" + SUFFIX + E),
            // «7 вечера», «7pm»
            p(B + "(\\d{1,2})()()\\s*(утра|дня|вечера|ночи|am|pm)" + E)
        };
        for (Pattern pattern : patterns) {
            Matcher m = pattern.matcher(s);
            if (m.find()) {
                String suffix = m.groupCount() >= 3 ? m.group(3) : null;
                if (m.groupCount() >= 4 && m.group(4) != null && !m.group(4).isEmpty()) suffix = m.group(4);
                if (suffix != null && suffix.isEmpty()) suffix = null;
                LocalTime t = makeTime(m.group(1), m.group(2), suffix, partOfDay);
                if (t != null) return new TimeHit(t, cut(s, m));
            }
        }
        return null;
    }

    private static LocalTime makeTime(String hText, String minText, String suffix, String partOfDay) {
        int h = Integer.parseInt(hText);
        int min = (minText == null || minText.isEmpty()) ? 0 : Integer.parseInt(minText);
        if (h > 23 || min > 59) return null;
        if (suffix != null) {
            suffix = suffix.replace(".", "");
            if (suffix.equals("утра") || suffix.equals("am")) { if (h == 12) h = 0; }
            else if (suffix.equals("ночи")) { if (h >= 9 && h <= 11) h += 12; else if (h == 12) h = 0; }
            else { if (h < 12) h += 12; }   // дня, вечера, pm
        } else if (partOfDay != null && h <= 12) {
            if (partOfDay.equals("evening") || partOfDay.equals("day")) { if (h < 12 && !(partOfDay.equals("day") && h >= 10)) h += 12; }
            else if (partOfDay.equals("night")) { if (h >= 9 && h <= 11) h += 12; else if (h == 12) h = 0; }
            else if (partOfDay.equals("morning") && h == 12) h = 0;
        } else if (h >= 1 && h <= 6 && minText == null) {
            // «в 5» без уточнения — почти всегда это 17:00, а не 5 утра
            h += 12;
        }
        if (h > 23) return null;
        return LocalTime.of(h, min);
    }

    /* ---------- Название и категория ---------- */

    /** Слова, которые остаются от вопроса «какие у меня планы на завтра» */
    private static final Pattern LIST_WORDS = p(B + "(что|у|меня|какие|какой|мои|мой|задачи|задач|дела|планы|план|есть|будет|"
        + "запланировано|по|плану|на|покажи|расписание|what|do|i|have|is|on|show|me|my|tasks|plans|plan|schedule|for|"
        + "не|бар|қандай|жоспар\\p{L}*|тапсырма\\p{L}*|істеймін|маған)" + E);

    private static final Pattern LEAD = p("^(?:напомни(?:ть)?|напоминание|поставь|создай|добавь|запиши|запланируй|"
        + "задач[ау]|мне|пожалуйста|плиз|надо|нужно|не забыть|чтобы|чтоб|что|про|о том что|о|об|"
        + "remind(?: me)?|me|to|add|create|set|a|task|reminder|please|i need to|i have to|need to|"
        + "еске сал\\p{L}*|ескерт\\p{L}*|маған|қос|жаз)" + E + "\\s*");
    private static final Pattern TRAIL = p("\\s*" + B + "(?:в|во|на|к|до|и|at|on|by|for|and|керек|қажет|пожалуйста|please)$");

    private static String cleanTitle(String s) {
        String t = s.replaceAll("\\s+", " ").trim();
        String prev;
        do {
            prev = t;
            t = LEAD.matcher(t).replaceFirst("").trim();
            t = TRAIL.matcher(t).replaceFirst("").trim();
            t = t.replaceAll("^[,.;:!?-]+|[,.;:!?-]+$", "").trim();
        } while (!t.equals(prev));
        if (t.isEmpty()) return "";
        return t.substring(0, 1).toUpperCase() + t.substring(1);
    }

    public static String guessCategory(String title) {
        String t = " " + title.toLowerCase().replace('ё', 'е') + " ";
        for (String[] cat : CATEGORY_WORDS) {
            for (int i = 1; i < cat.length; i++) {
                String w = cat[i].replace('ё', 'е');
                // слово должно начинаться с ключа: «тренировку» ← «трениров», но «бег» не найдётся в «победа»
                if (Pattern.compile("(?<![\\p{L}])" + Pattern.quote(w), F).matcher(t).find()) return cat[0];
            }
        }
        return "OTHER";
    }

    /* ---------- Вспомогательное ---------- */

    private static String normalize(String input) {
        String s = " " + input.toLowerCase().replace('ё', 'е').replace('’', '\'') + " ";
        s = s.replaceAll("[«»\"!?]", " ");
        // «в час дня» → «в 1 час дня»
        s = s.replaceAll("(?<![\\p{L}\\d])(в|к)\\s+час(?=\\s+(дня|ночи)|\\s*$)", "$1 1 час");
        // казахский: «сағат жетіде» (в семь) → «сағат 7-де»
        for (int i = KZ_NUMBERS.length - 1; i >= 0; i--) {   // с конца: «он екі» раньше «он»
            String head = "(?<![\\p{L}\\d])сағат\\s+" + KZ_NUMBERS[i];
            s = s.replaceAll(head + "(де|да|те|та)(?![\\p{L}\\d])", "сағат " + (i + 1) + "-$1");
            s = s.replaceAll(head + "(?![\\p{L}\\d])", "сағат " + (i + 1));
        }
        // числа словами после предлогов: «в семь» → «в 7», «через два часа» → «через 2 часа»
        for (Map.Entry<String, Integer> e : orderedNumbers()) {
            s = s.replaceAll("(?<![\\p{L}\\d])(в|к|до|через|at|in|by|сағат)\\s+" + Pattern.quote(e.getKey()) + "(?![\\p{L}\\d])",
                "$1 " + e.getValue());
            // «7 тридцать» → «7 30» (минуты словами после часа-цифры)
            if (e.getValue() >= 15) {
                s = s.replaceAll("(?<=\\d)\\s+" + Pattern.quote(e.getKey()) + "(?![\\p{L}\\d])", " " + e.getValue());
            }
        }
        return s.replaceAll("\\s+", " ");
    }

    /** Длинные числа первыми, чтобы «сорок пять» не превратилось в «40 пять» */
    private static Iterable<Map.Entry<String, Integer>> orderedNumbers() {
        java.util.List<Map.Entry<String, Integer>> list = new java.util.ArrayList<>(NUMBERS.entrySet());
        list.sort((a, b) -> b.getKey().length() - a.getKey().length());
        return list;
    }

    private static boolean find(String s, Pattern pattern) {
        return pattern.matcher(s).find();
    }

    /** Вырезать найденный кусок из фразы (заменить пробелом) */
    private static String cut(String s, Matcher m) {
        return s.substring(0, m.start()) + " " + s.substring(m.end());
    }

    private static LocalDate safeDate(int y, int month, int d) {
        try {
            return LocalDate.of(y, month, d);
        } catch (Exception e) {
            return null;
        }
    }
}
