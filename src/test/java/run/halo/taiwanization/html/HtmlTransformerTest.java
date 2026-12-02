package run.halo.taiwanization.html;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import run.halo.taiwanization.TaiwanizationService;
import run.halo.taiwanization.setting.TaiwanSettings;

class HtmlTransformerTest {

    private final HtmlTransformer transformer =
        TaiwanizationService.build(TaiwanSettings.DEFAULT).html();

    @Test
    void convertsTextNodesAndKeepsMarkup() {
        String html = "<html lang=\"zh-CN\"><head><title>我的博客网站</title>"
            + "<meta name=\"description\" content=\"分享软件与视频\">"
            + "<meta property=\"og:locale\" content=\"zh_CN\">"
            + "<link href=\"/软件.css\" rel=\"stylesheet\"></head>"
            + "<body><a href=\"/tags/软件\" title=\"软件标签\">软件</a>"
            + "<img src=\"a.png\" alt=\"视频截图\"><!-- 注释 软件 --></body></html>";
        assertThat(transformer.transform(html)).isEqualTo(
            "<html lang=\"zh-Hant-TW\"><head><title>我的部落格網站</title>"
                + "<meta name=\"description\" content=\"分享軟體與影片\">"
                + "<meta property=\"og:locale\" content=\"zh_TW\">"
                + "<link href=\"/软件.css\" rel=\"stylesheet\"></head>"
                + "<body><a href=\"/tags/软件\" title=\"軟體標籤\">軟體</a>"
                + "<img src=\"a.png\" alt=\"影片截圖\"><!-- 注释 软件 --></body></html>");
    }

    @Test
    void addsLangWhenMissing() {
        assertThat(transformer.transform("<html><body>你好</body></html>"))
            .isEqualTo("<html lang=\"zh-Hant-TW\"><body>你好</body></html>");
    }

    @Test
    void overridesNonChineseLangAndLocale() {
        assertThat(transformer.transform(
            "<html\n  lang=\"en\"\n><meta property=\"og:locale\" content=\"en_US\">"))
            .isEqualTo("<html\n  lang=\"zh-Hant-TW\"\n><meta property=\"og:locale\" content=\"zh_TW\">");
    }

    @Test
    void skipsScriptsStylesAndCode() {
        String html = "<script>var s='软件';</script><style>.a:after{content:'软件'}</style>"
            + "<p>软件<code>软件</code></p><pre><code class=\"x\">软件<span>软件</span></code></pre>"
            + "<p>视频</p>";
        assertThat(transformer.transform(html)).isEqualTo(
            "<script>var s='软件';</script><style>.a:after{content:'软件'}</style>"
                + "<p>軟體<code>软件</code></p><pre><code class=\"x\">软件<span>软件</span></code></pre>"
                + "<p>影片</p>");
    }

    @Test
    void convertsJsonLd() {
        String html = "<script type=\"application/ld+json\">{\"headline\":\"软件推荐\"}</script>";
        assertThat(transformer.transform(html))
            .isEqualTo("<script type=\"application/ld+json\">{\"headline\":\"軟體推薦\"}</script>");
    }

    @Test
    void respectsNoConvertMarkers() {
        String html = "<div class=\"post no-convert\">软件<div>视频</div>软件</div>软件"
            + "<span translate=\"no\">软件</span>";
        assertThat(transformer.transform(html)).isEqualTo(
            "<div class=\"post no-convert\">软件<div>视频</div>软件</div>軟體"
                + "<span translate=\"no\">软件</span>");
    }

    @Test
    void handlesFeedsWithCdata() {
        String xml = "<?xml version=\"1.0\"?><rss><channel><title>博客网站</title>"
            + "<item><description><![CDATA[<p>软件</p><pre>软件</pre>]]></description></item>"
            + "</channel></rss>";
        assertThat(transformer.transform(xml)).isEqualTo(
            "<?xml version=\"1.0\"?><rss><channel><title>部落格網站</title>"
                + "<item><description><![CDATA[<p>軟體</p><pre>软件</pre>]]></description></item>"
                + "</channel></rss>");
    }

    @Test
    void toleratesStrayLessThanAndQuotedGreaterThan() {
        assertThat(transformer.transform("<p data-x=\"a>b\">1 < 2 软件</p>"))
            .isEqualTo("<p data-x=\"a>b\">1 < 2 軟體</p>");
    }

    @Test
    void appliesTypographyWhenEnabled() {
        var settings = new TaiwanSettings(TaiwanSettings.Mode.FULL_PAGE, true, false, true, true,
            true, true, TaiwanSettings.FontStyle.NONE, false, true, false,
            TaiwanSettings.RocDateFormat.FULL, java.util.Map.of(), java.util.Set.of());
        var html = TaiwanizationService.build(settings).html();
        assertThat(html.transform("<p>用Halo写“博客”</p><code>a“软件”b</code>"))
            .isEqualTo("<p>用 Halo 寫「部落格」</p><code>a“软件”b</code>");
    }
}
