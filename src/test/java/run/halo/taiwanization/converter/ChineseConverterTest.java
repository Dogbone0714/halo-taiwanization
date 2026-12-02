package run.halo.taiwanization.converter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ChineseConverterTest {

    private final ChineseConverter converter = ChineseConverter.getInstance();

    @Test
    void convertsSimplifiedToTaiwanPhrases() {
        assertThat(converter.convert("这个软件的视频质量很好，请用鼠标点击下载。"))
            .isEqualTo("這個軟體的影片品質很好，請用滑鼠點選下載。");
        assertThat(converter.convert("博主的帖子在网络上很受欢迎")).isEqualTo("部落客的貼文在網路上很受歡迎");
        assertThat(converter.convert("服务器的默认设置")).isEqualTo("伺服器的預設設定");
        assertThat(converter.convert("我喜欢吃土豆和菠萝")).isEqualTo("我喜歡吃馬鈴薯和鳳梨");
    }

    @Test
    void convertsWithoutTaiwanPhrasesWhenDisabled() {
        var options = new ConversionOptions(false, false, null, null);
        assertThat(converter.convert("这个软件", options)).isEqualTo("這個軟件");
    }

    @Test
    void leavesTraditionalTextUntouchedByDefault() {
        // 繁體原文不應被二次轉換（例如「干擾」不可變成「幹擾」、台灣用語也不應被改動）
        String taiwanese = "我們的數據分析顯示，干擾因素很少，交往對象也很好。";
        assertThat(converter.convert(taiwanese)).isEqualTo(taiwanese);
        assertThat(converter.containsSimplified(taiwanese)).isFalse();
    }

    @Test
    void ambiguousTextWithoutSimplifiedOnlyCharactersIsTreatedAsTraditional() {
        // 「博客」兩字簡繁同形，無法判定是簡體，預設不改；開啟 phrasesOnTraditional 後才會改
        assertThat(converter.convert("我的博客")).isEqualTo("我的博客");
        assertThat(converter.convert("我的博客", new ConversionOptions(true, true, null, null)))
            .isEqualTo("我的部落格");
    }

    @Test
    void appliesPhrasesToTraditionalWhenEnabled() {
        var options = new ConversionOptions(true, true, null, null);
        assertThat(converter.convert("這個軟件的視頻", options)).isEqualTo("這個軟體的影片");
    }

    @Test
    void customTermsHaveHighestPriorityAndAcceptSimplifiedKeys() {
        var custom = converter.compileUserDictionary(Map.of("地铁", "捷運", "軟件", "應用程式"));
        var options = new ConversionOptions(true, false, custom, null);
        assertThat(converter.convert("坐地铁打开软件", options)).isEqualTo("坐捷運開啟應用程式");
    }

    @Test
    void customTermsApplyToTraditionalText() {
        var custom = converter.compileUserDictionary(Map.of("臉書", "Facebook"));
        var options = new ConversionOptions(true, false, custom, null);
        assertThat(converter.convert("歡迎追蹤我們的臉書", options)).isEqualTo("歡迎追蹤我們的Facebook");
    }

    @Test
    void protectedTermsAreKept() {
        var protect = new Dictionary(Map.of("數據", "數據"));
        var options = new ConversionOptions(true, false, null, protect);
        assertThat(converter.convert("大数据与数据", options)).isEqualTo("大數據與數據");
    }

    @Test
    void handlesEmptyAndAsciiText() {
        assertThat(converter.convert("")).isEmpty();
        assertThat(converter.convert(null)).isNull();
        assertThat(converter.convert("Hello, Halo 2.20!")).isEqualTo("Hello, Halo 2.20!");
    }
}
