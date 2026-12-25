package run.halo.taiwanization;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import run.halo.taiwanization.content.PostContentConverter;
import run.halo.taiwanization.content.SinglePageContentConverter;
import run.halo.taiwanization.head.TaiwanHeadProcessor;
import run.halo.taiwanization.mcp.McpToolConfiguration;
import run.halo.taiwanization.web.TaiwanizationWebFilter;

/**
 * Halo 只會註冊 META-INF/plugin-components.idx 中列出的類別；少了這個檔案，外掛雖能安裝卻完全不會作用。
 */
class PluginComponentsIndexTest {

    @Test
    void indexListsEveryComponent() throws IOException {
        List<String> lines;
        try (InputStream in = getClass().getClassLoader()
            .getResourceAsStream("META-INF/plugin-components.idx")) {
            assertThat(in).as("META-INF/plugin-components.idx 必須存在").isNotNull();
            lines = Arrays.stream(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R"))
                .map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#"))
                .toList();
        }
        var components = List.of(TaiwanizationPlugin.class, TaiwanizationService.class,
            TaiwanizationWebFilter.class, PostContentConverter.class,
            SinglePageContentConverter.class, TaiwanHeadProcessor.class,
            McpToolConfiguration.class);
        for (Class<?> c : components) {
            assertThat(AnnotatedElementUtils.hasAnnotation(c, Component.class)).isTrue();
        }
        assertThat(lines).containsExactlyInAnyOrderElementsOf(
            components.stream().map(Class::getName).toList());
    }
}
