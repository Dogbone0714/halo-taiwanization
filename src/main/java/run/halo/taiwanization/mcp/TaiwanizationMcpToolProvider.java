package run.halo.taiwanization.mcp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.mcpserver.api.McpToolAnnotations;
import run.halo.mcpserver.api.McpToolDefinition;
import run.halo.mcpserver.api.McpToolException;
import run.halo.mcpserver.api.McpToolInvocation;
import run.halo.mcpserver.api.McpToolProvider;
import run.halo.mcpserver.api.McpToolResult;
import run.halo.taiwanization.TaiwanizationService;
import run.halo.taiwanization.converter.ChineseConverter;

/**
 * 提供給官方 MCP Server 外掛的轉換工具，對外名稱為 {@code taiwanization__<name>}。
 *
 * <p>不可加上 {@code @Component}：必須由 {@link McpToolConfiguration} 依條件註冊，
 * 否則未安裝 MCP Server 時會因找不到 API 類別而無法啟動。
 */
public class TaiwanizationMcpToolProvider implements McpToolProvider {

    static final String CATEGORY = "台灣在地化";
    static final int MAX_CONTENT_LENGTH = 200_000;

    private final TaiwanizationService service;
    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    public TaiwanizationMcpToolProvider(TaiwanizationService service) {
        this.service = service;
    }

    @Override
    public Flux<McpToolDefinition> tools() {
        return Flux.just(
            tool("convert_text", "Convert to Taiwan Traditional Chinese",
                "Convert Simplified Chinese to Taiwan Traditional Chinese with Taiwan wording "
                    + "(软件 -> 軟體, 视频 -> 影片), using this site's custom terms, protected terms "
                    + "and typography settings. Nothing is saved: to fix a post, read it with "
                    + "halo_get_post, convert it here, then write it with halo_update_post. "
                    + "Use format=HTML for HTML so that tags, URLs, scripts and code blocks are "
                    + "left alone; format=TEXT converts every character, including code. "
                    + "Text without any simplified-only character is normally kept as is.",
                "轉換為台灣正體",
                "依外掛設定（自訂詞彙、保護詞、排版）將文字或 HTML 轉為台灣正體與台灣用語，不會儲存任何內容。",
                schema(props(
                    "content", Map.of("type", "string", "minLength", 1,
                        "maxLength", MAX_CONTENT_LENGTH),
                    "format", Map.of("type", "string", "enum", List.of("TEXT", "HTML"),
                        "default", "TEXT"),
                    "phrasesOnTraditional", Map.of("type", "boolean",
                        "description", "Also apply Taiwan wording to text that is already "
                            + "Traditional (e.g. 博客 -> 部落格). Omit to follow the site setting.")
                ), "content"),
                this::convertText),
            tool("get_settings", "Get Taiwan localization settings",
                "Get the current conversion scope, wording, typography and locale settings, plus "
                    + "the site's custom terms and protected terms (never converted).",
                "查詢在地化設定",
                "查詢目前的轉換範圍、排版與語系設定，以及自訂詞彙與保護詞。",
                schema(props()),
                invocation -> getSettings()));
    }

    private Mono<McpToolResult> convertText(McpToolInvocation invocation) {
        var args = invocation.arguments();
        if (!(args.get("content") instanceof String content) || content.isEmpty()) {
            throw invalid("content must be a non-empty string");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw invalid("content must be at most " + MAX_CONTENT_LENGTH + " characters");
        }
        var format = args.getOrDefault("format", "TEXT");
        if (!"TEXT".equals(format) && !"HTML".equals(format)) {
            throw invalid("format must be TEXT or HTML");
        }
        var override = args.get("phrasesOnTraditional");
        if (override != null && !(override instanceof Boolean)) {
            throw invalid("phrasesOnTraditional must be a boolean");
        }
        return service.runtime().map(current -> {
            var runtime = override == null
                || current.settings().phrasesOnTraditional() == (Boolean) override
                ? current
                : TaiwanizationService.build(
                    current.settings().withPhrasesOnTraditional((Boolean) override));
            var converted = "HTML".equals(format)
                ? runtime.html().transform(content)
                : runtime.text().apply(content);
            return McpToolResult.success(props(
                "content", converted,
                "changed", !converted.equals(content),
                "containedSimplified",
                ChineseConverter.getInstance().containsSimplified(content)));
        });
    }

    private Mono<McpToolResult> getSettings() {
        return service.runtime().map(runtime -> {
            var s = runtime.settings();
            return McpToolResult.success(props(
                "mode", s.mode().name(),
                "taiwanPhrases", s.taiwanPhrases(),
                "phrasesOnTraditional", s.phrasesOnTraditional(),
                "skipCode", s.skipCode(),
                "convertFeeds", s.convertFeeds(),
                "taiwanQuotes", s.taiwanQuotes(),
                "panguSpacing", s.panguSpacing(),
                "font", s.font().name(),
                "webFont", s.webFont(),
                "localizeLocale", s.localizeLocale(),
                "rocDate", s.rocDate(),
                "rocDateFormat", s.rocDateFormat().name(),
                "customTerms", s.customTerms(),
                "protectedTerms", List.copyOf(s.protectedTerms())));
        });
    }

    private McpToolDefinition tool(String name, String title, String description,
        String displayTitle, String displayDescription, Map<String, Object> inputSchema,
        Function<McpToolInvocation, Mono<McpToolResult>> handler) {
        return McpToolDefinition.builder()
            .name(name)
            .title(title)
            .description(description)
            .displayTitle(displayTitle)
            .displayDescription(displayDescription)
            .category(CATEGORY)
            .inputSchema(inputSchema)
            .annotations(McpToolAnnotations.readOnly(title))
            .permission(this::authenticated)
            // defer：讓同步拋出的參數錯誤也以 Mono error 回傳
            .handler(invocation -> Mono.defer(() -> handler.apply(invocation)))
            .build();
    }

    private Mono<Boolean> authenticated(McpToolInvocation invocation) {
        return ReactiveSecurityContextHolder.getContext()
            .map(SecurityContext::getAuthentication)
            .map(trustResolver::isAuthenticated)
            .defaultIfEmpty(false);
    }

    private static McpToolException invalid(String message) {
        return new McpToolException("INVALID_ARGUMENT", message);
    }

    private static Map<String, Object> schema(Map<String, Object> properties, String... required) {
        return props(
            "type", "object",
            "properties", properties,
            "required", List.of(required),
            "additionalProperties", false);
    }

    private static Map<String, Object> props(Object... keyValues) {
        var map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
