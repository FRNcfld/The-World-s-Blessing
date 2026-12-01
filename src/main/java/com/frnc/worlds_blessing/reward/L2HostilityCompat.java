package com.frnc.worlds_blessing.reward;

import dev.xkmc.l2hostility.content.capability.mob.MobTraitCap;
import dev.xkmc.l2hostility.content.logic.DifficultyLevel;
import dev.xkmc.l2hostility.init.data.LHTagGen;
import net.minecraft.world.entity.LivingEntity;

/**
 * L2Hostility 软依赖入口。
 *
 * <p>本 mod 对 L2Hostility 是可选依赖（mods.toml 中 mandatory=false），所有对 L2Hostility
 * 类型的引用都集中在本类。调用方先通过 {@code ModList.get().isLoaded("l2hostility")} 判断，
 * 未安装时不会执行到本类的任何方法，本类也就不会被解析/加载。
 */
final class L2HostilityCompat {
    private L2HostilityCompat() {
    }

    /** 怪物恶意等级 X（非 L2Hostility 目标或未初始化的生物为 0） */
    static int levelOf(LivingEntity entity) {
        return DifficultyLevel.ofAny(entity);
    }

    /**
     * 与 L2Hostility 自身的掉落抑制保持一致：
     * 实体类型在 no_drop tag 中，或 MobTraitCap.noDrop 为 true（分裂体、爆发刷怪笼召唤物等）时返回 true。
     */
    static boolean suppressesDrops(LivingEntity entity) {
        if (entity.getType().is(LHTagGen.NO_DROP)) return true;
        if (!MobTraitCap.HOLDER.isProper(entity)) return false;
        return ((MobTraitCap) MobTraitCap.HOLDER.get(entity)).noDrop;
    }

    /**
     * L2Hostility 的掉落率倍率：普通生物为 1.0，刷怪笼产物在 initMob 时被设为
     * {@code dropRateFromSpawner}，分裂体还会按 {@code splitDropRateFactor} 继续折扣。
     * 非 L2 目标或非法值按 1.0 处理。
     */
    static double dropRateOf(LivingEntity entity) {
        if (!MobTraitCap.HOLDER.isProper(entity)) return 1.0D;
        double rate = ((MobTraitCap) MobTraitCap.HOLDER.get(entity)).dropRate;
        return Double.isFinite(rate) && rate >= 0 ? rate : 1.0D;
    }
}
