package run.halo.taiwanization;

import org.springframework.stereotype.Component;
import reactor.core.scheduler.Schedulers;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;
import run.halo.taiwanization.converter.ChineseConverter;

/**
 * Halo 台灣在地化外掛。
 */
@Component
public class TaiwanizationPlugin extends BasePlugin {

    public TaiwanizationPlugin(PluginContext pluginContext) {
        super(pluginContext);
    }

    @Override
    public void start() {
        // 預先在背景載入詞典，讓第一位訪客不需等待
        Schedulers.boundedElastic().schedule(ChineseConverter::getInstance);
    }
}
