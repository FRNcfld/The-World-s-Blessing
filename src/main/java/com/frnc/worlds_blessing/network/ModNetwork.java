package com.frnc.worlds_blessing.network;

import com.frnc.worlds_blessing.WorldsBlessing;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** 网络通道注册。目前只有一个服务端 -> 客户端的宝物池同步包。 */
public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(WorldsBlessing.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private ModNetwork() {
    }

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, KillRewardSyncPacket.class,
                KillRewardSyncPacket::encode,
                KillRewardSyncPacket::decode,
                KillRewardSyncPacket::handle);
    }
}
