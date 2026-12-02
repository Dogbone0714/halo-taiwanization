package run.halo.taiwanization.head;

import org.springframework.stereotype.Component;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.model.IModel;
import org.thymeleaf.processor.element.IElementModelStructureHandler;
import reactor.core.publisher.Mono;
import run.halo.app.theme.dialect.TemplateHeadProcessor;
import run.halo.taiwanization.TaiwanizationService;
import run.halo.taiwanization.setting.TaiwanSettings;

/**
 * 在前台頁面 &lt;head&gt; 注入台灣在地化資源：語系標記、繁體中文字型、民國紀年腳本。
 */
@Component
public class TaiwanHeadProcessor implements TemplateHeadProcessor {

    private final TaiwanizationService service;

    public TaiwanHeadProcessor(TaiwanizationService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> process(ITemplateContext context, IModel model,
        IElementModelStructureHandler structureHandler) {
        return service.runtime()
            .doOnNext(runtime -> {
                String html = HeadSnippets.render(runtime.settings());
                if (!html.isEmpty()) {
                    model.add(context.getModelFactory().createText(html));
                }
            })
            .then();
    }

    /**
     * 產生要注入的 HTML 片段（獨立出來方便測試）。
     */
    public static final class HeadSnippets {

        static final String SANS_STACK =
            "\"Noto Sans TC\",\"PingFang TC\",\"Microsoft JhengHei\",\"微軟正黑體\","
                + "\"Heiti TC\",system-ui,sans-serif";
        static final String SERIF_STACK =
            "\"Noto Serif TC\",\"Songti TC\",\"PMingLiU\",\"新細明體\",serif";

        private HeadSnippets() {
        }

        public static String render(TaiwanSettings s) {
            var sb = new StringBuilder();
            if (s.localizeLocale()) {
                sb.append("\n<meta http-equiv=\"content-language\" content=\"zh-TW\" />");
            }
            if (s.font() != TaiwanSettings.FontStyle.NONE) {
                boolean serif = s.font() == TaiwanSettings.FontStyle.SERIF;
                if (s.webFont()) {
                    String family = serif ? "Noto+Serif+TC:wght@400;700" : "Noto+Sans+TC:wght@400;700";
                    sb.append("\n<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\" />")
                        .append("\n<link rel=\"preconnect\" href=\"https://fonts.gstatic.com\" crossorigin />")
                        .append("\n<link rel=\"stylesheet\" href=\"https://fonts.googleapis.com/css2?family=")
                        .append(family).append("&display=swap\" />");
                }
                sb.append("\n<style id=\"tw-font\">:root{--tw-font-family:")
                    .append(serif ? SERIF_STACK : SANS_STACK)
                    .append("}body,h1,h2,h3,h4,h5,h6,p,li,dd,dt,blockquote,figcaption,td,th,")
                    .append("input,textarea,select,button{font-family:var(--tw-font-family)}")
                    .append("</style>");
            }
            if (s.rocDate()) {
                sb.append("\n<script id=\"tw-roc-date\">").append(rocDateScript(s.rocDateFormat()))
                    .append("</script>");
            }
            return sb.toString();
        }

        /**
         * 將 &lt;time&gt; 與 [data-roc-date] 元素中的西元日期改為民國紀年。
         * 支援 2026-12-02、2026/12/2、2026.12.02、2026年12月2日 等寫法，其餘文字（時間）保留。
         */
        static String rocDateScript(TaiwanSettings.RocDateFormat format) {
            return """
                (function(){
                var FULL=%s;
                var RE=/(\\d{4})\\s*[-\\/.年]\\s*(\\d{1,2})\\s*[-\\/.月]\\s*(\\d{1,2})(\\s*日)?/;
                function pad(n){return n<10?'0'+n:''+n;}
                function conv(el){
                if(el.getAttribute('data-roc-done'))return;
                var walker=document.createTreeWalker(el,NodeFilter.SHOW_TEXT,null);
                var node;
                while((node=walker.nextNode())){
                var m=node.nodeValue.match(RE);
                if(!m)continue;
                var y=+m[1]-1911,mo=+m[2],d=+m[3];
                if(y<1||mo<1||mo>12||d<1||d>31)continue;
                node.nodeValue=node.nodeValue.replace(RE,FULL?('民國'+y+'年'+mo+'月'+d+'日'):(y+'/'+pad(mo)+'/'+pad(d)));
                }
                el.setAttribute('data-roc-done','1');
                }
                function run(root){
                var list=(root||document).querySelectorAll('time,[data-roc-date]');
                for(var i=0;i<list.length;i++)conv(list[i]);
                }
                function start(){
                run();
                if(window.MutationObserver){
                var t;
                new MutationObserver(function(){clearTimeout(t);t=setTimeout(run,100);})
                .observe(document.body,{childList:true,subtree:true});
                }
                }
                if(document.readyState==='loading'){document.addEventListener('DOMContentLoaded',start);}else{start();}
                })();
                """.formatted(format == TaiwanSettings.RocDateFormat.FULL ? "true" : "false");
        }
    }
}
