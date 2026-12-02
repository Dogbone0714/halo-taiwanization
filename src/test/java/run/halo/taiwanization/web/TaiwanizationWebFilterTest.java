package run.halo.taiwanization.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.taiwanization.TaiwanizationService;

class TaiwanizationWebFilterTest {

    private final TaiwanizationWebFilter filter;

    TaiwanizationWebFilterTest() {
        var fetcher = mock(ReactiveSettingFetcher.class);
        when(fetcher.fetch(anyString(), any())).thenReturn(Mono.empty());
        filter = new TaiwanizationWebFilter(new TaiwanizationService(fetcher));
    }

    private static WebFilterChain respond(MediaType type, String body) {
        return exchange -> {
            var response = exchange.getResponse();
            response.getHeaders().setContentType(type);
            var buffer = DefaultDataBufferFactory.sharedInstance
                .wrap(body.getBytes(StandardCharsets.UTF_8));
            return response.writeWith(Mono.just(buffer));
        };
    }

    @Test
    void convertsHtmlPages() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/archives/hello"));
        StepVerifier.create(filter.filter(exchange,
            respond(MediaType.parseMediaType("text/html;charset=UTF-8"), "<p>软件视频</p>")))
            .verifyComplete();
        StepVerifier.create(exchange.getResponse().getBodyAsString())
            .expectNext("<p>軟體影片</p>")
            .verifyComplete();
        assertThat(exchange.getResponse().getHeaders().getContentLength())
            .isEqualTo("<p>軟體影片</p>".getBytes(StandardCharsets.UTF_8).length);
    }

    @Test
    void convertsHtmlWithoutCharsetLikeHaloThemes() {
        // 實際站台（Halo 2.27）回傳的 Content-Type 為不含 charset 的 text/html
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/archives/a"));
        StepVerifier.create(filter.filter(exchange, respond(MediaType.TEXT_HTML,
                "<html lang=\"en\"><span><em>11~14 分钟</em>\n閱讀</span></html>")))
            .verifyComplete();
        StepVerifier.create(exchange.getResponse().getBodyAsString())
            .expectNext("<html lang=\"zh-Hant-TW\"><span><em>11~14 分鐘</em>\n閱讀</span></html>")
            .verifyComplete();
    }

    @Test
    void leavesConsoleAndJsonAlone() {
        var console = MockServerWebExchange.from(MockServerHttpRequest.get("/console/posts"));
        StepVerifier.create(filter.filter(console,
            respond(MediaType.TEXT_HTML, "<p>软件</p>"))).verifyComplete();
        StepVerifier.create(console.getResponse().getBodyAsString())
            .expectNext("<p>软件</p>").verifyComplete();

        var json = MockServerWebExchange.from(MockServerHttpRequest.get("/archives/x"));
        StepVerifier.create(filter.filter(json,
            respond(MediaType.APPLICATION_JSON, "{\"a\":\"软件\"}"))).verifyComplete();
        StepVerifier.create(json.getResponse().getBodyAsString())
            .expectNext("{\"a\":\"软件\"}").verifyComplete();
    }

    @Test
    void bypassWithQueryParameter() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/?tw=off"));
        StepVerifier.create(filter.filter(exchange,
            respond(MediaType.TEXT_HTML, "<p>软件</p>"))).verifyComplete();
        StepVerifier.create(exchange.getResponse().getBodyAsString())
            .expectNext("<p>软件</p>").verifyComplete();
    }
}
