package run.halo.taiwanization.converter;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 台灣中文排版調整。
 */
public final class Typography {

    private static final String HAN = "\\p{IsHan}";
    private static final String HALF = "A-Za-z0-9";

    private static final Pattern HAN_THEN_HALF =
        Pattern.compile("(" + HAN + ")([" + HALF + "@#$&(\\[])");
    private static final Pattern HALF_THEN_HAN =
        Pattern.compile("([" + HALF + "%)\\]])(" + HAN + ")");
    private static final Pattern DOUBLE_QUOTED = Pattern.compile("“([^“”]*)”");
    private static final Pattern SINGLE_QUOTED = Pattern.compile("‘([^‘’]*)’");
    private static final Pattern HAS_HAN = Pattern.compile(HAN);

    private Typography() {
    }

    /**
     * 盤古之白：在中文與半形英數字之間加入空白。
     */
    public static String panguSpacing(String text) {
        if (text.isEmpty() || !HAS_HAN.matcher(text).find()) {
            return text;
        }
        String result = HAN_THEN_HALF.matcher(text).replaceAll("$1 $2");
        return HALF_THEN_HAN.matcher(result).replaceAll("$1 $2");
    }

    /**
     * 將中文內容的彎引號改為台灣慣用的直角引號：“ ” → 「 」、‘ ’ → 『 』。
     * 引號內不含中文者（例如英文引文）維持原樣。
     */
    public static String taiwanQuotes(String text) {
        if (text.indexOf('“') < 0 && text.indexOf('‘') < 0) {
            return text;
        }
        String result = replaceQuoted(DOUBLE_QUOTED, text, "「", "」");
        return replaceQuoted(SINGLE_QUOTED, result, "『", "』");
    }

    private static String replaceQuoted(Pattern pattern, String text, String open, String close) {
        return pattern.matcher(text).replaceAll(mr -> {
            String inner = mr.group(1);
            if (HAS_HAN.matcher(inner).find()) {
                return Matcher.quoteReplacement(open + inner + close);
            }
            return Matcher.quoteReplacement(mr.group());
        });
    }
}
