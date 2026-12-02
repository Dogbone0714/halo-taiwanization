package run.halo.taiwanization.converter;

import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

/**
 * 簡體轉台灣正體（含台灣用語）轉換器。
 *
 * <p>演算法參考 OpenCC 的 s2twp 設定，分兩個階段做「最長詞優先」比對：
 * <ol>
 *   <li>簡轉繁：STPhrases（詞彙）＋ STCharacters（單字）</li>
 *   <li>台灣化：自訂詞彙 ＞ TWPhrases（台灣用語）＞ TWVariants（台灣字形）</li>
 * </ol>
 *
 * <p>為避免「繁體原文被二次轉換」（例如「干擾」被誤轉為「幹擾」），
 * 只有偵測到「僅簡體才使用的字」時才會執行第一階段；
 * 第二階段預設也只套用於原本是簡體的文字，可由選項放寬。
 */
public final class ChineseConverter {

    private final Dictionary stPhrases;
    private final Dictionary stCharacters;
    private final Dictionary twPhrases;
    private final Dictionary twVariantsPhrases;
    private final Dictionary twVariants;
    private final BitSet simplifiedOnly;

    private ChineseConverter() {
        this.stPhrases = Dictionary.loadResource("dict/STPhrases.txt");
        this.stCharacters = Dictionary.loadResource("dict/STCharacters.txt");
        this.twPhrases = Dictionary.merge(
            Dictionary.loadResource("dict/TWPhrases.txt"),
            Dictionary.loadResource("dict/TWPhrasesExtra.txt"));
        this.twVariantsPhrases = Dictionary.loadResource("dict/TWVariantsPhrases.txt");
        this.twVariants = Dictionary.loadResource("dict/TWVariants.txt");
        this.simplifiedOnly = buildSimplifiedOnlySet();
    }

    private static final class Holder {
        private static final ChineseConverter INSTANCE = new ChineseConverter();
    }

    public static ChineseConverter getInstance() {
        return Holder.INSTANCE;
    }

    /**
     * 只出現在簡體中文的字（其繁體對應值不含自身）。
     */
    private static BitSet buildSimplifiedOnlySet() {
        var set = new BitSet(Character.MAX_VALUE + 1);
        Dictionary.readAllValues("dict/STCharacters.txt").forEach((key, values) -> {
            if (key.length() == 1 && !values.contains(key)) {
                set.set(key.charAt(0));
            }
        });
        return set;
    }

    /**
     * 文字中是否含有「僅簡體使用」的字。
     */
    public boolean containsSimplified(CharSequence text) {
        for (int i = 0, n = text.length(); i < n; i++) {
            if (simplifiedOnly.get(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 編譯使用者自訂詞典：同時收錄原始寫法與其繁體寫法，
     * 讓使用者無論輸入簡體或繁體的原詞都能生效。
     */
    public Dictionary compileUserDictionary(Map<String, String> userEntries) {
        if (userEntries == null || userEntries.isEmpty()) {
            return Dictionary.EMPTY;
        }
        var map = new HashMap<String, String>();
        userEntries.forEach((from, to) -> {
            if (from == null || from.isBlank() || to == null) {
                return;
            }
            map.put(from, to);
            if (containsSimplified(from)) {
                map.putIfAbsent(toTraditional(from, Dictionary.EMPTY), to);
            }
        });
        return new Dictionary(map);
    }

    /**
     * 僅做簡轉繁（不套用台灣用語）。
     */
    public String toTraditional(String text, Dictionary protectedTerms) {
        return applyStage(text, protectedTerms, stPhrases, stCharacters);
    }

    public String convert(String text) {
        return convert(text, ConversionOptions.DEFAULT);
    }

    public String convert(String text, ConversionOptions options) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        boolean simplified = containsSimplified(text);
        String result = text;
        if (simplified) {
            result = applyStage(result, options.protectedTerms(), stPhrases, stCharacters);
        }
        if (simplified || options.phrasesOnTraditional()) {
            if (options.taiwanPhrases()) {
                result = applyStage(result, options.protectedTerms(),
                    options.customTerms(), twPhrases, twVariantsPhrases, twVariants);
            } else {
                result = applyStage(result, options.protectedTerms(),
                    options.customTerms(), twVariantsPhrases, twVariants);
            }
        } else if (!options.customTerms().isEmpty()) {
            result = applyStage(result, options.protectedTerms(), options.customTerms());
        }
        return result;
    }

    /**
     * 一個轉換階段：在每個位置取所有詞典中最長的符合；長度相同時以排在前面的詞典為準。
     * 命中保護詞時原樣保留。
     */
    static String applyStage(String text, Dictionary protectedTerms, Dictionary... dicts) {
        StringBuilder out = null;
        int i = 0;
        int n = text.length();
        int copiedUntil = 0;
        while (i < n) {
            int keep = protectedTerms.longestMatch(text, i);
            if (keep > 0) {
                i += keep;
                continue;
            }
            int bestLen = 0;
            Dictionary best = null;
            for (Dictionary d : dicts) {
                int len = d.longestMatch(text, i);
                if (len > bestLen) {
                    bestLen = len;
                    best = d;
                }
            }
            if (best == null) {
                i++;
                continue;
            }
            String key = text.substring(i, i + bestLen);
            String value = best.get(key);
            if (!value.equals(key)) {
                if (out == null) {
                    out = new StringBuilder(n + 16);
                }
                out.append(text, copiedUntil, i).append(value);
                copiedUntil = i + bestLen;
            }
            i += bestLen;
        }
        if (out == null) {
            return text;
        }
        return out.append(text, copiedUntil, n).toString();
    }
}
