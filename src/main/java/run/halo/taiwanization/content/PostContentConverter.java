package run.halo.taiwanization.content;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.theme.ReactivePostContentHandler;
import run.halo.taiwanization.TaiwanizationService;
import run.halo.taiwanization.setting.TaiwanSettings;

/**
 * 「僅文章內容」模式：轉換文章內文。
 */
@Component
public class PostContentConverter implements ReactivePostContentHandler {

    private final TaiwanizationService service;

    public PostContentConverter(TaiwanizationService service) {
        this.service = service;
    }

    @Override
    public Mono<PostContentContext> handle(PostContentContext context) {
        return service.runtime().map(runtime -> {
            if (runtime.settings().mode() == TaiwanSettings.Mode.CONTENT_ONLY
                && context.getContent() != null) {
                context.setContent(runtime.html().transform(context.getContent()));
            }
            return context;
        }).defaultIfEmpty(context);
    }
}
