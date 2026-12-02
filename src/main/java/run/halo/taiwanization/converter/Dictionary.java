package run.halo.taiwanization.converter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 不可變的詞典：以「首字元索引 + 最長詞長」加速最長前綴比對。
 */
public final class Dictionary {

    public static final Dictionary EMPTY = new Dictionary(Collections.emptyMap());

    private final Map<String, String> entries;
    /** 以首字元（UTF-16 單元）為索引的最長詞長，0 表示沒有以該字開頭的詞。 */
    private final byte[] maxLengthByFirstChar = new byte[Character.MAX_VALUE + 1];

    public Dictionary(Map<String, String> entries) {
        this.entries = Map.copyOf(entries);
        for (String key : this.entries.keySet()) {
            int first = key.charAt(0);
            int len = Math.min(key.length(), Byte.MAX_VALUE);
            if (len > maxLengthByFirstChar[first]) {
                maxLengthByFirstChar[first] = (byte) len;
            }
        }
    }

    /**
     * 自 classpath 讀取 OpenCC 格式詞典（key\tvalue1 value2 ...），取第一個值。
     */
    public static Dictionary loadResource(String path) {
        return new Dictionary(readResource(path));
    }

    static Map<String, String> readResource(String path) {
        var map = new HashMap<String, String>();
        readAllValues(path).forEach((key, values) -> map.put(key, values.get(0)));
        return map;
    }

    /**
     * 讀取詞典所有候選值（OpenCC 格式：key<TAB>value1 value2 ...）。
     */
    static Map<String, List<String>> readAllValues(String path) {
        var map = new LinkedHashMap<String, List<String>>();
        try (InputStream in = Dictionary.class.getClassLoader().getResourceAsStream(path)) {
            Objects.requireNonNull(in, () -> "找不到詞典資源：" + path);
            var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                parseLine(line, map);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return map;
    }

    static void parseLine(String line, Map<String, List<String>> into) {
        if (line.isBlank() || line.startsWith("#")) {
            return;
        }
        int tab = line.indexOf('\t');
        if (tab <= 0) {
            return;
        }
        String key = line.substring(0, tab).strip();
        String rest = line.substring(tab + 1).strip();
        if (key.isEmpty() || rest.isEmpty()) {
            return;
        }
        into.put(key, List.of(rest.split("\\s+")));
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public Map<String, String> entries() {
        return entries;
    }

    public String get(String key) {
        return entries.get(key);
    }

    /**
     * 回傳在 {@code text} 的 {@code offset} 位置最長的符合長度；無符合時回傳 0。
     */
    public int longestMatch(CharSequence text, int offset) {
        int max = maxLengthByFirstChar[text.charAt(offset)];
        if (max == 0) {
            return 0;
        }
        int limit = Math.min(max, text.length() - offset);
        for (int len = limit; len > 1; len--) {
            if (entries.containsKey(text.subSequence(offset, offset + len).toString())) {
                return len;
            }
        }
        return entries.containsKey(String.valueOf(text.charAt(offset))) ? 1 : 0;
    }

    /**
     * 合併多部詞典，後者覆蓋前者。
     */
    public static Dictionary merge(Dictionary... dictionaries) {
        var map = new HashMap<String, String>();
        for (Dictionary d : dictionaries) {
            map.putAll(d.entries);
        }
        return new Dictionary(map);
    }
}
