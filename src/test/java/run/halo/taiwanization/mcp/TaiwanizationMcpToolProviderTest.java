package run.halo.taiwanization.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.mcpserver.api.McpToolDefinition;
import run.halo.mcpserver.api.McpToolException;
import run.halo.mcpserver.api.McpToolInvocation;
import run.halo.taiwanization.TaiwanizationService;

class TaiwanizationMcpToolProviderTest {

    private final TaiwanizationMcpToolProvider provider;

    TaiwanizationMcpToolProviderTest() {
        var fetcher = mock(ReactiveSettingFetcher.class);
        when(fetcher.fetch(anyString(), any())).thenReturn(Mono.empty());
        when(fetcher.fetch("dictionary", Map.class)).thenReturn(Mono.just(
            Map.of("customTerms", "地鐵=捷運", "protectedTerms", "软件园")));
        provider = new TaiwanizationMcpToolProvider(new TaiwanizationService(fetcher));
    }

    private Map<String, Object> call(String name, Map<String, Object> args) {
        McpToolDefinition tool = provider.tools().filter(t -> t.name().equals(name)).blockFirst();
        var result = tool.handler().execute(new McpToolInvocation(name, args)).block();
        assertThat(result.error()).isFalse();
        return result.structuredContent();
    }

    @Test
    void convertsTextWithSiteDictionary() {
        assertThat(call("convert_text", Map.of("content", "软件视频，软件园，地鐵")))
            .containsEntry("content", "軟體影片，软件园，捷運")
            .containsEntry("changed", true)
            .containsEntry("containedSimplified", true);
    }

    @Test
    void htmlKeepsCodeAndUrls() {
        assertThat(call("convert_text", Map.of("format", "HTML",
            "content", "<a href=\"/软件\">软件</a><code>软件</code>")))
            .containsEntry("content", "<a href=\"/软件\">軟體</a><code>软件</code>");
    }

    @Test
    void phrasesOnTraditionalCanBeOverridden() {
        assertThat(call("convert_text", Map.of("content", "博客"))).containsEntry("changed", false);
        assertThat(call("convert_text", Map.of("content", "博客", "phrasesOnTraditional", true)))
            .containsEntry("content", "部落格");
    }

    @Test
    void exposesSettings() {
        assertThat(call("get_settings", Map.of()))
            .containsEntry("mode", "FULL_PAGE")
            .containsEntry("customTerms", Map.of("地鐵", "捷運"))
            .containsEntry("protectedTerms", List.of("软件园"));
    }

    @Test
    void rejectsInvalidArguments() {
        for (Map<String, Object> args : List.<Map<String, Object>>of(
            Map.of(), Map.of("content", ""), Map.of("content", 1),
            Map.of("content", "a", "format", "MARKDOWN"),
            Map.of("content", "a", "phrasesOnTraditional", "yes"),
            Map.of("content", "a".repeat(TaiwanizationMcpToolProvider.MAX_CONTENT_LENGTH + 1)))) {
            assertThatThrownBy(() -> call("convert_text", args))
                .isInstanceOf(McpToolException.class);
        }
    }

    @Test
    void everyToolRequiresAuthentication() {
        var user = new TestingAuthenticationToken("mcp", "n/a", "ROLE_x");
        provider.tools().toIterable().forEach(t -> {
            var check = t.permission().check(new McpToolInvocation(t.name(), Map.of()));
            assertThat(check.block()).isFalse();
            assertThat(check.contextWrite(ReactiveSecurityContextHolder.withAuthentication(user))
                .block()).isTrue();
        });
    }
}
