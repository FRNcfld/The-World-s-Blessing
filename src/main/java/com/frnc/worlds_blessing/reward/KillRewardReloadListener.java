package com.frnc.worlds_blessing.reward;

import com.frnc.worlds_blessing.WorldsBlessing;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 服务端数据包重载时读取击杀宝物配置：
 * data/worlds_blessing/kill_reward/rewards_health.json 与 rewards_malice.json。
 *
 * <p>通过 AddReloadListenerEvent 注册：服务端启动与世界 /reload 时都会执行。
 * prepare 阶段在后台线程解析，apply 阶段在主线程提交，保证静态数据的内存可见性。
 */
@Mod.EventBusSubscriber(modid = WorldsBlessing.MOD_ID)
public class KillRewardReloadListener {
    @SubscribeEvent
    public static void onAddReloadListener(final AddReloadListenerEvent event) {
        event.addListener(new SimplePreparableReloadListener<KillRewardConfig.LoadedRewards>() {
            @Override
            protected KillRewardConfig.LoadedRewards prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return KillRewardConfig.loadFrom(resourceManager);
            }

            @Override
            protected void apply(KillRewardConfig.LoadedRewards data, ResourceManager resourceManager,
                                 ProfilerFiller profiler) {
                KillRewardConfig.apply(data);
            }
        });
    }
}
