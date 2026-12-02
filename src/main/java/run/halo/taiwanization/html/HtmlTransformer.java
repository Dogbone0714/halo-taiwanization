package run.halo.taiwanization.html;

import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 輕量 HTML/XML 掃描器：只轉換「文字節點」與少數可見屬性，標籤、網址、腳本保持原樣，
 * 也不重新序列化整份文件，確保主題輸出的 HTML 結構完全不變。
 */
public final class HtmlTransformer {

    /** 內容不應被轉換的元素（程式碼）。 */
    private static final Set<String> CODE_TAGS = Set.of("pre", "code", "kbd", "samp", "var");

    /** 原始文字元素：內容到結束標籤為止都不是 HTML。 */
    private static final Set<String> RAW_TEXT_TAGS = Set.of("script", "style");

    /** 可轉換的 RCDATA 元素。 */
    private static final Set<String> RCDATA_TAGS = Set.of("title", "textarea");

    private static final Set<String> VOID_TAGS = Set.of(
        "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta",
        "source", "track", "wbr");

    /** 會顯示給讀者看的屬性。 */
    private static final Set<String> TEXT_ATTRIBUTES = Set.of(
        "alt", "title", "placeholder", "aria-label", "aria-description", "label",
        "data-title", "data-caption");

    /** meta 標籤中，content 屬性需轉換的 name/property。 */
    private static final Set<String> META_TEXT_NAMES = Set.of(
        "description", "keywords", "author", "application-name", "apple-mobile-web-app-title",
        "og:title", "og:description", "og:site_name", "og:image:alt",
        "twitter:title", "twitter:description", "twitter:image:alt");

    private static final Pattern ATTRIBUTE = Pattern.compile(
        "([^\\s\"'>/=]+)(\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s\"'>]+))?");

    private static final Pattern NO_CONVERT_CLASS = Pattern.compile(
        "(^|\\s)(notranslate|no-convert|tw-no-convert)(\\s|$)");

    private static final Pattern LD_JSON = Pattern.compile(
        "type\\s*=\\s*[\"']?application/ld\\+json", Pattern.CASE_INSENSITIVE);

    /**
     * @param skipCode 不轉換程式碼區塊（pre、code 等）
     * @param localizeLocale 將 html lang 與 og:locale 改為台灣（zh-Hant-TW / zh_TW）
     */
    public record Options(boolean skipCode, boolean localizeLocale) {
        public static final Options DEFAULT = new Options(true, true);
    }

    private final UnaryOperator<String> textFunction;
    private final UnaryOperator<String> attributeFunction;
    private final Options options;

    public HtmlTransformer(UnaryOperator<String> textFunction,
        UnaryOperator<String> attributeFunction, Options options) {
        this.textFunction = textFunction;
        this.attributeFunction = attributeFunction;
        this.options = options;
    }

    public String transform(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        var out = new StringBuilder(html.length() + 64);
        int n = html.length();
        int i = 0;
        String skipTag = null;
        int skipDepth = 0;

        while (i < n) {
            char c = html.charAt(i);
            if (c != '<') {
                int next = html.indexOf('<', i);
                if (next < 0) {
                    next = n;
                }
                appendText(out, html.substring(i, next), skipTag != null);
                i = next;
                continue;
            }

            if (html.startsWith("<!--", i)) {
                i = copyUntil(html, out, i, "-->");
                continue;
            }
            if (html.startsWith("<![CDATA[", i)) {
                int end = html.indexOf("]]>", i + 9);
                end = end < 0 ? n : end;
                out.append("<![CDATA[");
                String inner = html.substring(i + 9, end);
                out.append(skipTag != null ? inner : transform(inner));
                if (end < n) {
                    out.append("]]>");
                }
                i = Math.min(n, end + 3);
                continue;
            }
            if (html.startsWith("<!", i) || html.startsWith("<?", i)) {
                i = copyUntil(html, out, i, ">");
                continue;
            }

            boolean closing = i + 1 < n && html.charAt(i + 1) == '/';
            int nameStart = closing ? i + 2 : i + 1;
            if (nameStart >= n || !Character.isLetter(html.charAt(nameStart))) {
                // 不是標籤，只是文字中的「<」
                appendText(out, "<", skipTag != null);
                i++;
                continue;
            }
            int tagEnd = findTagEnd(html, nameStart);
            String tag = html.substring(i, tagEnd);
            String name = tagName(html, nameStart);
            i = tagEnd;

            if (closing) {
                out.append(tag);
                if (skipTag != null && skipTag.equals(name) && --skipDepth == 0) {
                    skipTag = null;
                }
                continue;
            }

            boolean selfClosing = tag.endsWith("/>") || VOID_TAGS.contains(name);
            out.append(skipTag != null ? tag : transformTag(tag, name));

            if (RAW_TEXT_TAGS.contains(name) || RCDATA_TAGS.contains(name)) {
                int close = indexOfIgnoreCase(html, "</" + name, i);
                close = close < 0 ? n : close;
                String content = html.substring(i, close);
                boolean convertible = skipTag == null
                    && (RCDATA_TAGS.contains(name)
                    || ("script".equals(name) && LD_JSON.matcher(tag).find()));
                if (convertible && "script".equals(name)) {
                    out.append(attributeFunction.apply(content));
                } else if (convertible) {
                    out.append(textFunction.apply(content));
                } else {
                    out.append(content);
                }
                i = close;
                continue;
            }

            if (selfClosing) {
                continue;
            }
            if (skipTag != null) {
                if (skipTag.equals(name)) {
                    skipDepth++;
                }
            } else if (shouldSkip(tag, name)) {
                skipTag = name;
                skipDepth = 1;
            }
        }
        return out.toString();
    }

    private void appendText(StringBuilder out, String text, boolean skipping) {
        out.append(skipping ? text : textFunction.apply(text));
    }

    private boolean shouldSkip(String tag, String name) {
        if (options.skipCode() && CODE_TAGS.contains(name)) {
            return true;
        }
        String lower = tag.toLowerCase(Locale.ROOT);
        if (lower.contains("translate") && lower.matches("(?s).*\\stranslate\\s*=\\s*[\"']?no.*")) {
            return true;
        }
        String cls = attributeValue(tag, "class");
        return cls != null && NO_CONVERT_CLASS.matcher(cls).find();
    }

    /**
     * 轉換標籤中的可見屬性；並視需要將語系改為台灣。
     */
    String transformTag(String tag, String name) {
        boolean isMeta = "meta".equals(name);
        boolean isHtml = "html".equals(name);
        String metaName = null;
        if (isMeta) {
            metaName = attributeValue(tag, "property");
            if (metaName == null) {
                metaName = attributeValue(tag, "name");
            }
            metaName = metaName == null ? null : metaName.toLowerCase(Locale.ROOT);
        }
        final String metaKey = metaName;

        int attrStart = 1 + name.length();
        Matcher m = ATTRIBUTE.matcher(tag);
        var sb = new StringBuilder(tag.length() + 16);
        sb.append(tag, 0, attrStart);
        int last = attrStart;
        while (m.find(last) && m.start() < tag.length()) {
            String attr = m.group(1).toLowerCase(Locale.ROOT);
            String rawValue = m.group(3);
            sb.append(tag, last, m.start());
            if (rawValue == null) {
                sb.append(m.group());
                last = m.end();
                continue;
            }
            String newValue = null;
            if (TEXT_ATTRIBUTES.contains(attr)) {
                newValue = mapValue(rawValue, attributeFunction);
            } else if (isMeta && "content".equals(attr) && metaKey != null) {
                if (META_TEXT_NAMES.contains(metaKey)) {
                    newValue = mapValue(rawValue, attributeFunction);
                } else if (options.localizeLocale() && "og:locale".equals(metaKey)) {
                    newValue = mapValue(rawValue, v -> v.toLowerCase(Locale.ROOT).startsWith("zh")
                        ? "zh_TW" : v);
                }
            } else if (isHtml && options.localizeLocale() && "lang".equals(attr)) {
                newValue = mapValue(rawValue, v -> v.isBlank()
                    || v.toLowerCase(Locale.ROOT).startsWith("zh") ? "zh-Hant-TW" : v);
            }
            if (newValue == null) {
                sb.append(m.group());
            } else {
                sb.append(tag, m.start(), m.start(3)).append(newValue);
            }
            last = m.end();
        }
        sb.append(tag, last, tag.length());
        String result = sb.toString();
        if (isHtml && options.localizeLocale() && attributeValue(tag, "lang") == null) {
            int insertAt = result.endsWith("/>") ? result.length() - 2 : result.length() - 1;
            result = result.substring(0, insertAt) + " lang=\"zh-Hant-TW\"" + result.substring(insertAt);
        }
        return result;
    }

    private static String mapValue(String raw, UnaryOperator<String> fn) {
        if (raw.length() >= 2 && (raw.charAt(0) == '"' || raw.charAt(0) == '\'')) {
            char q = raw.charAt(0);
            return q + fn.apply(raw.substring(1, raw.length() - 1)) + q;
        }
        return fn.apply(raw);
    }

    static String attributeValue(String tag, String attribute) {
        Matcher m = ATTRIBUTE.matcher(tag);
        int from = 1;
        while (from < tag.length() && !Character.isWhitespace(tag.charAt(from))) {
            from++;
        }
        if (from >= tag.length()) {
            return null;
        }
        while (m.find(from)) {
            if (m.group(1).equalsIgnoreCase(attribute)) {
                String v = m.group(3);
                if (v == null) {
                    return "";
                }
                if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'')) {
                    return v.substring(1, v.length() - 1);
                }
                return v;
            }
            from = m.end();
        }
        return null;
    }

    private static String tagName(String html, int start) {
        int end = start;
        while (end < html.length()) {
            char ch = html.charAt(end);
            if (Character.isWhitespace(ch) || ch == '>' || ch == '/') {
                break;
            }
            end++;
        }
        return html.substring(start, end).toLowerCase(Locale.ROOT);
    }

    /** 找到標籤結尾的「>」，略過引號中的內容。 */
    private static int findTagEnd(String html, int from) {
        char quote = 0;
        for (int j = from; j < html.length(); j++) {
            char ch = html.charAt(j);
            if (quote != 0) {
                if (ch == quote) {
                    quote = 0;
                }
            } else if (ch == '"' || ch == '\'') {
                quote = ch;
            } else if (ch == '>') {
                return j + 1;
            }
        }
        return html.length();
    }

    private static int copyUntil(String html, StringBuilder out, int from, String terminator) {
        int end = html.indexOf(terminator, from);
        int stop = end < 0 ? html.length() : end + terminator.length();
        out.append(html, from, stop);
        return stop;
    }

    private static int indexOfIgnoreCase(String haystack, String needle, int from) {
        int max = haystack.length() - needle.length();
        for (int j = from; j <= max; j++) {
            if (haystack.regionMatches(true, j, needle, 0, needle.length())) {
                return j;
            }
        }
        return -1;
    }
}
