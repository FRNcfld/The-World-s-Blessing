package com.frnc.worlds_blessing.reward;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 击杀宝物的掉落计数，用于「掉落上限」。
 *
 * <p>数据挂在主世界的数据存储上，因此跟随存档、跨维度共享，符合「这个世界内」的口径。
 * 全体共享上限与每玩家上限分开记录；计数在掉落物生成时增加（不是拾取时）。
 *
 * <p>所有访问都应在服务端主线程进行。
 */
public final class KillRewardLimits extends SavedData {
    private static final String DATA_NAME = "worlds_blessing_kill_reward_limits";
    private static final String GLOBAL_TAG = "Global";
    private static final String PLAYERS_TAG = "Players";

    /** 全体玩家共享的计数：宝物 id -> 已掉出数量 */
    private final Map<String, Integer> globalCounts = new HashMap<>();
    /** 每玩家计数：玩家 UUID -> (宝物 id -> 已掉出数量) */
    private final Map<UUID, Map<String, Integer>> playerCounts = new HashMap<>();

    private KillRewardLimits() {
    }

    public static KillRewardLimits get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(KillRewardLimits::load, KillRewardLimits::new, DATA_NAME);
    }

    public static KillRewardLimits load(CompoundTag tag) {
        KillRewardLimits data = new KillRewardLimits();

        CompoundTag global = tag.getCompound(GLOBAL_TAG);
        for (String key : global.getAllKeys()) {
            data.globalCounts.put(key, global.getInt(key));
        }

        CompoundTag players = tag.getCompound(PLAYERS_TAG);
        for (String uuid : players.getAllKeys()) {
            CompoundTag counts = players.getCompound(uuid);
            Map<String, Integer> map = new HashMap<>();
            for (String key : counts.getAllKeys()) {
                map.put(key, counts.getInt(key));
            }
            try {
                data.playerCounts.put(UUID.fromString(uuid), map);
            } catch (IllegalArgumentException ignored) {
                // 损坏的 UUID 条目直接丢弃
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag global = new CompoundTag();
        globalCounts.forEach(global::putInt);
        tag.put(GLOBAL_TAG, global);

        CompoundTag players = new CompoundTag();
        playerCounts.forEach((uuid, counts) -> {
            CompoundTag playerTag = new CompoundTag();
            counts.forEach(playerTag::putInt);
            players.put(uuid.toString(), playerTag);
        });
        tag.put(PLAYERS_TAG, players);
        return tag;
    }

    /** 当前已记录的掉落数量 */
    public int count(String id, @Nullable UUID player, boolean shared) {
        if (shared) {
            return globalCounts.getOrDefault(id, 0);
        }
        if (player == null) {
            return 0;
        }
        Map<String, Integer> counts = playerCounts.get(player);
        return counts == null ? 0 : counts.getOrDefault(id, 0);
    }

    /**
     * 按上限发放：返回实际允许增加的掉落数量（可能小于 requested）。
     * 上限为负数表示不限。
     */
    public int grant(String id, @Nullable UUID player, boolean shared, int requested, int limit) {
        if (requested <= 0) {
            return 0;
        }
        int current = count(id, player, shared);
        int granted = limit >= 0 ? Math.min(requested, limit - current) : requested;
        if (granted <= 0) {
            return 0;
        }

        if (shared) {
            globalCounts.merge(id, granted, Integer::sum);
        } else {
            if (player == null) {
                return 0;
            }
            playerCounts.computeIfAbsent(player, key -> new HashMap<>()).merge(id, granted, Integer::sum);
        }
        setDirty();
        return granted;
    }
}
