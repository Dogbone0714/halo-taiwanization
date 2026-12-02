package run.halo.taiwanization;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.taiwanization.converter.ChineseConverter;
import run.halo.taiwanization.converter.ConversionOptions;
import run.halo.taiwanization.converter.Dictionary;
import run.halo.taiwanization.converter.Typography;
import run.halo.taiwanization.html.HtmlTransformer;
import run.halo.taiwanization.setting.TaiwanSettings;

/**
 * 依目前設定提供轉換功能，並快取編譯後的詞典。
 */
@Component
public class TaiwanizationService {

    private static final Logger log = LoggerFactory.getLogger(TaiwanizationService.class);
    private static final Duration SETTINGS_TTL = Duration.ofSeconds(5);

    private final ReactiveSettingFetcher settingFetcher;
    private volatile Cached cached;

    public TaiwanizationService(ReactiveSettingFetcher settingFetcher) {
        this.settingFetcher = settingFetcher;
    }

    /**
     * 依照某一組設定編譯完成、可直接使用的轉換器。
     */
    public record Runtime(TaiwanSettings settings, HtmlTransformer html,
                          UnaryOperator<String> text) {

        public boolean convertEnabled() {
            return settings.mode() != TaiwanSettings.Mode.OFF;
        }
    }

    private record Cached(Runtime runtime, long expiresAt) {
    }

    public Mono<Runtime> runtime() {
        var c = cached;
        if (c != null && c.expiresAt() > System.currentTimeMillis()) {
            return Mono.just(c.runtime());
        }
        return Flux.fromIterable(TaiwanSettings.GROUPS)
            .flatMap(group -> settingFetcher.fetch(group, Map.class)
                .map(values -> Map.entry(group, (Map<?, ?>) values)))
            .collectMap(Map.Entry::getKey, Map.Entry::getValue)
            .map(TaiwanSettings::from)
            .onErrorResume(e -> {
                log.warn("讀取台灣在地化設定失敗，改用預設值：{}", e.getMessage());
                return Mono.just(TaiwanSettings.DEFAULT);
            })
            .defaultIfEmpty(TaiwanSettings.DEFAULT)
            // 第一次使用時需載入約 5 萬筆詞典，避免阻塞 Netty 事件迴圈
            .publishOn(Schedulers.boundedElastic())
            .map(settings -> {
                var previous = cached;
                Runtime runtime = previous != null && previous.runtime().settings().equals(settings)
                    ? previous.runtime()
                    : build(settings);
                cached = new Cached(runtime,
                    System.currentTimeMillis() + SETTINGS_TTL.toMillis());
                return runtime;
            });
    }

    public void invalidate() {
        cached = null;
    }

    public static Runtime build(TaiwanSettings settings) {
        var converter = ChineseConverter.getInstance();
        var protectedMap = new HashMap<String, String>();
        settings.protectedTerms().forEach(term -> protectedMap.put(term, term));
        var options = new ConversionOptions(
            settings.taiwanPhrases(),
            settings.phrasesOnTraditional(),
            converter.compileUserDictionary(settings.customTerms()),
            new Dictionary(protectedMap));

        UnaryOperator<String> convert = s -> converter.convert(s, options);
        UnaryOperator<String> text = s -> {
            String result = convert.apply(s);
            if (settings.taiwanQuotes()) {
                result = Typography.taiwanQuotes(result);
            }
            if (settings.panguSpacing()) {
                result = Typography.panguSpacing(result);
            }
            return result;
        };
        var html = new HtmlTransformer(text, convert,
            new HtmlTransformer.Options(settings.skipCode(), settings.localizeLocale()));
        return new Runtime(settings, html, text);
    }
}
