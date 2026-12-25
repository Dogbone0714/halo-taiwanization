package run.halo.taiwanization.web;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.reactivestreams.Publisher;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.security.AdditionalWebFilter;
import run.halo.taiwanization.TaiwanizationService;
import run.halo.taiwanization.setting.TaiwanSettings;

/**
 * 「整頁轉換」模式：攔截前台 HTML 與 RSS/Atom 回應，轉為台灣正體與台灣用語。
 *
 * <p>只處理文字節點與可見屬性，不影響後台（/console、/uc）與 API。
 * 加上查詢參數 {@code ?tw=off} 可檢視未轉換的原文，方便除錯。
 */
@Component
public class TaiwanizationWebFilter implements AdditionalWebFilter {

    private static final List<String> EXCLUDED_PREFIXES = List.of(
        "/console", "/uc", "/apis", "/api/", "/actuator", "/login", "/logout", "/signup",
        "/password-reset", "/challenges", "/upload", "/system/setup", "/.well-known");

    private static final List<MediaType> FEED_TYPES = List.of(
        MediaType.parseMediaType("application/rss+xml"),
        MediaType.APPLICATION_ATOM_XML,
        MediaType.APPLICATION_XML,
        MediaType.TEXT_XML);

    public static final String BYPASS_PARAM = "tw";

    private final TaiwanizationService service;

    public TaiwanizationWebFilter(TaiwanizationService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        if (request.getMethod() != HttpMethod.GET || isExcluded(request.getPath().value())
            || "off".equalsIgnoreCase(request.getQueryParams().getFirst(BYPASS_PARAM))) {
            return chain.filter(exchange);
        }
        return service.runtime().flatMap(runtime -> {
            if (runtime.settings().mode() != TaiwanSettings.Mode.FULL_PAGE) {
                return chain.filter(exchange);
            }
            var decorated = new ConvertingResponse(exchange.getResponse(), runtime);
            return chain.filter(exchange.mutate().response(decorated).build());
        });
    }

    static boolean isExcluded(String path) {
        for (String prefix : EXCLUDED_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        // MCP Server 外掛的端點；不用前綴比對，以免漏轉 /mcp-guide 這類頁面
        return path.equals("/mcp") || path.startsWith("/mcp/");
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 100;
    }

    static final class ConvertingResponse extends ServerHttpResponseDecorator {

        private final TaiwanizationService.Runtime runtime;

        ConvertingResponse(ServerHttpResponse delegate, TaiwanizationService.Runtime runtime) {
            super(delegate);
            this.runtime = runtime;
        }

        @Override
        public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
            HttpHeaders headers = getHeaders();
            MediaType contentType = headers.getContentType();
            if (!shouldConvert(contentType) || headers.getFirst(HttpHeaders.CONTENT_ENCODING) != null) {
                return super.writeWith(body);
            }
            Charset charset = contentType.getCharset() != null
                ? contentType.getCharset() : StandardCharsets.UTF_8;
            Mono<DataBuffer> converted = DataBufferUtils.join(Flux.from(body))
                .map(buffer -> {
                    String original;
                    try {
                        original = buffer.toString(charset);
                    } finally {
                        DataBufferUtils.release(buffer);
                    }
                    byte[] bytes = runtime.html().transform(original).getBytes(charset);
                    headers.setContentLength(bytes.length);
                    return bufferFactory().wrap(bytes);
                });
            return super.writeWith(converted);
        }

        @Override
        public Mono<Void> writeAndFlushWith(
            Publisher<? extends Publisher<? extends DataBuffer>> body) {
            // 串流回應（例如 SSE）必須保留逐段送出，只有要轉換的頁面才合併
            if (!shouldConvert(getHeaders().getContentType())) {
                return super.writeAndFlushWith(body);
            }
            return writeWith(Flux.from(body).concatMap(Flux::from));
        }

        private boolean shouldConvert(MediaType contentType) {
            if (contentType == null) {
                return false;
            }
            if (MediaType.TEXT_HTML.isCompatibleWith(contentType)) {
                return true;
            }
            if (!runtime.settings().convertFeeds()) {
                return false;
            }
            for (MediaType feed : FEED_TYPES) {
                if (feed.isCompatibleWith(contentType)) {
                    return true;
                }
            }
            return false;
        }
    }
}
