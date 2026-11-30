package com.frnc.worlds_blessing.network;

import com.frnc.worlds_blessing.WorldsBlessing;
import com.frnc.worlds_blessing.reward.KillRewardConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

/**
 * 玩家加入 / 数据包重载时，把服务端解析好的宝物池同步给客户端。
 *
 * <p>{@link OnDatapackSyncEvent} 在数据包重载完成后、原版配方同步之前触发，
 * 因此客户端 JEI 注册配方时通常已经拿到数据；若顺序相反，客户端收包后会就地刷新 JEI（见同步包）。
 */
@Mod.EventBusSubscriber(modid = WorldsBlessing.MOD_ID)
public final class RewardSyncEvents {
    private RewardSyncEvents() {
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        KillRewardSyncPacket packet = new KillRewardSyncPacket(
                KillRewardConfig.getHealthRewards(), KillRewardConfig.getMaliceRewards());

        ServerPlayer single = event.getPlayer();
        if (single != null) {
            send(single, packet);
            return;
        }
        for (ServerPlayer player : event.getPlayers()) {
            send(player, packet);
        }
    }

    private static void send(ServerPlayer player, KillRewardSyncPacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
