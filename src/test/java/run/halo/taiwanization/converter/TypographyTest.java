package run.halo.taiwanization.converter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TypographyTest {

    @Test
    void panguSpacing() {
        assertThat(Typography.panguSpacing("使用Halo架設部落格，已有100篇文章"))
            .isEqualTo("使用 Halo 架設部落格，已有 100 篇文章");
        assertThat(Typography.panguSpacing("Hello world")).isEqualTo("Hello world");
        assertThat(Typography.panguSpacing("已經 Halo 了")).isEqualTo("已經 Halo 了");
    }

    @Test
    void taiwanQuotes() {
        assertThat(Typography.taiwanQuotes("他說：“今天‘天氣’真好”"))
            .isEqualTo("他說：「今天『天氣』真好」");
        assertThat(Typography.taiwanQuotes("He said “hello”"))
            .isEqualTo("He said “hello”");
    }
}
