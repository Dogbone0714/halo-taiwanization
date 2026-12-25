package run.halo.taiwanization.setting;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * 外掛設定（對應 extensions/settings.yaml 的各個群組）。
 */
public record TaiwanSettings(
    Mode mode,
    boolean taiwanPhrases,
    boolean phrasesOnTraditional,
    boolean skipCode,
    boolean convertFeeds,
    boolean taiwanQuotes,
    boolean panguSpacing,
    FontStyle font,
    boolean webFont,
    boolean localizeLocale,
    boolean rocDate,
    RocDateFormat rocDateFormat,
    Map<String, String> customTerms,
    Set<String> protectedTerms
) {

    public enum Mode {
        /** 整個網頁（標題、選單、側邊欄、文章、RSS）。 */
        FULL_PAGE,
        /** 只轉換文章與獨立頁面內文。 */
        CONTENT_ONLY,
        /** 停用轉換，只保留在地化功能（字型、民國紀年等）。 */
        OFF
    }

    public enum FontStyle { NONE, SANS, SERIF }

    public enum RocDateFormat {
        /** 民國115年12月2日 */
        FULL,
        /** 115/12/02 */
        SHORT
    }

    /** 設定表單中的群組名稱。 */
    public static final java.util.List<String> GROUPS =
        java.util.List.of("basic", "typography", "locale", "dictionary");

    public static final TaiwanSettings DEFAULT = new TaiwanSettings(
        Mode.FULL_PAGE, true, false, true, true,
        false, false, FontStyle.NONE, false,
        true, false, RocDateFormat.FULL,
        Collections.emptyMap(), Collections.emptySet());

    public TaiwanSettings withPhrasesOnTraditional(boolean value) {
        return new TaiwanSettings(mode, taiwanPhrases, value, skipCode, convertFeeds, taiwanQuotes,
            panguSpacing, font, webFont, localizeLocale, rocDate, rocDateFormat, customTerms,
            protectedTerms);
    }

    public static TaiwanSettings from(Map<String, ? extends Map<?, ?>> groups) {
        if (groups == null || groups.isEmpty()) {
            return DEFAULT;
        }
        Map<?, ?> basic = groups.get("basic");
        Map<?, ?> typography = groups.get("typography");
        Map<?, ?> locale = groups.get("locale");
        Map<?, ?> dictionary = groups.get("dictionary");
        var d = DEFAULT;
        return new TaiwanSettings(
            enumValue(basic, "mode", Mode.class, d.mode()),
            bool(basic, "taiwanPhrases", d.taiwanPhrases()),
            bool(basic, "phrasesOnTraditional", d.phrasesOnTraditional()),
            bool(basic, "skipCode", d.skipCode()),
            bool(basic, "convertFeeds", d.convertFeeds()),
            bool(typography, "taiwanQuotes", d.taiwanQuotes()),
            bool(typography, "panguSpacing", d.panguSpacing()),
            enumValue(typography, "font", FontStyle.class, d.font()),
            bool(typography, "webFont", d.webFont()),
            bool(locale, "localizeLocale", d.localizeLocale()),
            bool(locale, "rocDate", d.rocDate()),
            enumValue(locale, "rocDateFormat", RocDateFormat.class, d.rocDateFormat()),
            parseTermPairs(text(dictionary, "customTerms")),
            parseTermList(text(dictionary, "protectedTerms"))
        );
    }

    /**
     * 解析自訂詞彙，每行一組，格式「原詞=替換詞」（也接受全形＝、Tab 或 →）。
     */
    static Map<String, String> parseTermPairs(String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptyMap();
        }
        var map = new LinkedHashMap<String, String>();
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s*(=|＝|→|\\t)\\s*", 2);
            if (parts.length == 2 && !parts[0].isEmpty()) {
                map.put(parts[0], parts[1]);
            }
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * 解析保護詞，每行一個（也接受逗號、頓號分隔）。
     */
    static Set<String> parseTermList(String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptySet();
        }
        var set = new LinkedHashSet<String>();
        for (String raw : text.split("[\\r\\n,，、]+")) {
            String term = raw.strip();
            if (!term.isEmpty() && !term.startsWith("#")) {
                set.add(term);
            }
        }
        return Collections.unmodifiableSet(set);
    }

    private static boolean bool(Map<?, ?> group, String field, boolean fallback) {
        Object v = group == null ? null : group.get(field);
        if (v == null) {
            return fallback;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Collection<?> c) {
            // FormKit 多選 checkbox 會回傳陣列
            return !c.isEmpty();
        }
        String s = v.toString().strip();
        if (s.isEmpty()) {
            return fallback;
        }
        return "true".equalsIgnoreCase(s) || "on".equalsIgnoreCase(s) || "1".equals(s);
    }

    private static String text(Map<?, ?> group, String field) {
        Object v = group == null ? null : group.get(field);
        return v == null ? null : v.toString();
    }

    private static <E extends Enum<E>> E enumValue(Map<?, ?> group, String field, Class<E> type,
        E fallback) {
        String s = text(group, field);
        if (s == null || s.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, s.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
