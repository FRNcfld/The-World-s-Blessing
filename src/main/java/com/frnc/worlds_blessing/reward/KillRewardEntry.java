package com.frnc.worlds_blessing.reward;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;

/**
 * 宝物池中的一条配置。血量机制与恶意等级机制各有一份数据文件，共用本结构：
 * <ul>
 *   <li>血量目录（{@code kill_reward/health/**.json}）用 {@code minHealth} / {@code maxHealth}；</li>
 *   <li>恶意目录（{@code kill_reward/malice/**.json}）用 {@code minLevel} / {@code maxLevel}；</li>
 * </ul>
 * 两者都映射到 {@link #minBound()} / {@link #maxBound()}，结算逻辑完全一致。
 *
 * <p>掉落概率由 {@link com.frnc.worlds_blessing.Config} 的对应规则决定；宝物池中每条配置独立掷骰。
 *
 * @param id          上限统计键；未配置时为「机制前缀:物品 ID」。共用同一 id 的条目共用上限计数器
 * @param itemId      物品 ID，如 "minecraft:diamond"
 * @param minAmount   掉落数量下限（含）
 * @param maxAmount   掉落数量上限（含）
 * @param nbt         物品附加 NBT（SNBT 解析结果，可为 null），用于附魔书等需要附加数据的物品
 * @param minBound    判定区间下限（含），血量机制为生命值，恶意机制为恶意等级
 * @param maxBound    判定区间上限（含）；无上限时为正无穷
 * @param exclusive   独占：为 true 时本次击杀只掉它，不与其他宝物同时出现
 * @param limit       掉落上限（物品个数）；负数表示不限
 * @param sharedLimit true = 全体玩家共享上限；false = 每名玩家独立上限
 */
public record KillRewardEntry(
        String id,
        ResourceLocation itemId,
        int minAmount,
        int maxAmount,
        @Nullable CompoundTag nbt,
        double minBound,
        double maxBound,
        boolean exclusive,
        int limit,
        boolean sharedLimit) {

    /** 当前机制的指标值（生命值或恶意等级）是否落在本宝物的判定区间内（闭区间） */
    public boolean matchesBound(double value) {
        return value >= minBound && value <= maxBound;
    }

    /** 在 [minAmount, maxAmount] 内均匀随机取一个整数 */
    public int rollAmount(RandomSource random) {
        if (maxAmount <= minAmount) {
            return minAmount;
        }
        return minAmount + random.nextInt(maxAmount - minAmount + 1);
    }

    /** 是否配置了掉落上限（负数表示不限） */
    public boolean hasLimit() {
        return limit >= 0;
    }
}
