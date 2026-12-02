package run.halo.taiwanization.setting;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaiwanSettingsTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void defaultsWhenEmpty() {
        assertThat(TaiwanSettings.from(Map.of())).isEqualTo(TaiwanSettings.DEFAULT);
        assertThat(TaiwanSettings.from(null)).isEqualTo(TaiwanSettings.DEFAULT);
    }

    @Test
    void parsesGroups() throws Exception {
        Map<String, JsonNode> groups = Map.of(
            "basic", mapper.readTree("{\"mode\":\"CONTENT_ONLY\",\"taiwanPhrases\":\"false\"}"),
            "typography", mapper.readTree("{\"panguSpacing\":true,\"font\":\"serif\"}"),
            "locale", mapper.readTree("{\"rocDate\":true,\"rocDateFormat\":\"SHORT\"}"),
            "dictionary", mapper.readTree(
                "{\"customTerms\":\"# 註解\\n臉書=Facebook\\n地铁 ＝ 捷運\\n壞行\",\"protectedTerms\":\"數據，對象\\n\\n張三\"}"));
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
    void invalidEnumFallsBack() throws Exception {
        var s = TaiwanSettings.from(Map.of("basic", mapper.readTree("{\"mode\":\"WHATEVER\"}")));
        assertThat(s.mode()).isEqualTo(TaiwanSettings.Mode.FULL_PAGE);
    }
}
