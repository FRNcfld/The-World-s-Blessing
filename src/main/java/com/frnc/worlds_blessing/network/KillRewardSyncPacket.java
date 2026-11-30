package com.frnc.worlds_blessing.network;

import com.frnc.worlds_blessing.compat.jei.KillRewardJeiPlugin;
import com.frnc.worlds_blessing.reward.KillRewardConfig;
import com.frnc.worlds_blessing.reward.KillRewardEntry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 服务端 -> 客户端：同步两份宝物池。
 *
 * <p>数据包文件属于服务端数据包，多人服务器不会把它下发给客户端；本包在玩家加入与
 * 数据包重载时发送，使客户端 JEI 也能看到击杀宝物。
 *
 * <p>客户端处理后立即通知 JEI 刷新配方（未安装 JEI 时不会触碰任何 JEI 类）。
 */
public class KillRewardSyncPacket {
    private static final String JEI_MOD_ID = "jei";

    private final List<KillRewardEntry> health;
    private final List<KillRewardEntry> malice;

    public KillRewardSyncPacket(List<KillRewardEntry> health, List<KillRewardEntry> malice) {
        this.health = health;
        this.malice = malice;
    }

    public static void encode(KillRewardSyncPacket msg, FriendlyByteBuf buf) {
        writeEntries(buf, msg.health);
        writeEntries(buf, msg.malice);
    }

    public static KillRewardSyncPacket decode(FriendlyByteBuf buf) {
        return new KillRewardSyncPacket(readEntries(buf), readEntries(buf));
    }

    public static void handle(KillRewardSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            // 本包只发往客户端，用接收侧判断避免在服务端加载客户端逻辑
            if (!ctx.get().getDirection().getReceptionSide().isClient()) {
                return;
            }
            KillRewardConfig.acceptSync(msg.health, msg.malice);
            // 软依赖守卫：未安装 JEI 时绝不加载 JEI 插件类
            if (ModList.get().isLoaded(JEI_MOD_ID)) {
                KillRewardJeiPlugin.onRewardsSynced();
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private static void writeEntries(FriendlyByteBuf buf, List<KillRewardEntry> entries) {
        buf.writeVarInt(entries.size());
        for (KillRewardEntry entry : entries) {
            buf.writeUtf(entry.id());
            buf.writeResourceLocation(entry.itemId());
            buf.writeVarInt(entry.minAmount());
            buf.writeVarInt(entry.maxAmount());
            buf.writeDouble(entry.minBound());
            buf.writeDouble(entry.maxBound());
            buf.writeBoolean(entry.exclusive());
            buf.writeVarInt(entry.limit());
            buf.writeBoolean(entry.sharedLimit());
            buf.writeBoolean(entry.nbt() != null);
            if (entry.nbt() != null) {
                buf.writeNbt(entry.nbt());
            }
        }
    }

    private static List<KillRewardEntry> readEntries(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<KillRewardEntry> entries = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String id = buf.readUtf();
            ResourceLocation itemId = buf.readResourceLocation();
            int minAmount = buf.readVarInt();
            int maxAmount = buf.readVarInt();
            double minBound = buf.readDouble();
            double maxBound = buf.readDouble();
            boolean exclusive = buf.readBoolean();
            int limit = buf.readVarInt();
            boolean sharedLimit = buf.readBoolean();
            CompoundTag nbt = buf.readBoolean() ? buf.readNbt() : null;
            entries.add(new KillRewardEntry(id, itemId, minAmount, maxAmount, nbt,
                    minBound, maxBound, exclusive, limit, sharedLimit));
        }
        return entries;
    }
}
