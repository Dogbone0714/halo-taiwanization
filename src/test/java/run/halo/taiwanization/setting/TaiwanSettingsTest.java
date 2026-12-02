package run.halo.taiwanization.setting;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TaiwanSettingsTest {

    @Test
    void defaultsWhenEmpty() {
        assertThat(TaiwanSettings.from(Map.of())).isEqualTo(TaiwanSettings.DEFAULT);
        assertThat(TaiwanSettings.from(null)).isEqualTo(TaiwanSettings.DEFAULT);
    }

    @Test
    void parsesGroups() {
        Map<String, Map<String, Object>> groups = Map.of(
            "basic", Map.of("mode", "CONTENT_ONLY", "taiwanPhrases", "false"),
            "typography", Map.of("panguSpacing", true, "font", "serif"),
            "locale", Map.of("rocDate", true, "rocDateFormat", "SHORT"),
            "dictionary", Map.of(
                "customTerms", "# 註解\n臉書=Facebook\n地铁 ＝ 捷運\n壞行",
                "protectedTerms", "數據，對象\n\n張三"));
        var s = TaiwanSettings.from(groups);
        assertThat(s.mode()).isEqualTo(TaiwanSettings.Mode.CONTENT_ONLY);
        assertThat(s.taiwanPhrases()).isFalse();
        assertThat(s.skipCode()).isTrue();
        assertThat(s.panguSpacing()).isTrue();
        assertThat(s.font()).isEqualTo(TaiwanSettings.FontStyle.SERIF);
        assertThat(s.rocDate()).isTrue();
        assertThat(s.rocDateFormat()).isEqualTo(TaiwanSettings.RocDateFormat.SHORT);
        assertThat(s.customTerms()).containsExactly(
            Map.entry("臉書", "Facebook"), Map.entry("地铁", "捷運"));
        assertThat(s.protectedTerms()).containsExactly("數據", "對象", "張三");
    }

    @Test
    void invalidEnumFallsBack() {
        var s = TaiwanSettings.from(Map.of("basic", Map.of("mode", "WHATEVER")));
        assertThat(s.mode()).isEqualTo(TaiwanSettings.Mode.FULL_PAGE);
    }
}
