package com.frnc.worlds_blessing;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * 通用配置（config/worlds_blessing-common.toml）：击杀宝物的两条互斥概率规则。
 *
 * <ul>
 *   <li><b>机制 1</b>（未安装 L2Hostility）：对敌对生物，每 X 点生命值提供 Y% 的掉落概率，
 *       即 {@code P = 生命值 / X × Y%}，封顶 100%；这里的生命值是最大生命值减去宝物的
 *       {@code minHealth}（即超出血量区间下限的部分）。</li>
 *   <li><b>机制 2</b>（已安装 L2Hostility）：对恶意等级大于 0 的生物，每 M 点恶意等级提供 N% 的
 *       掉落概率，即 {@code P = 恶意等级 / M × N%}，封顶 100%；这里的恶意等级是实际等级减去
 *       宝物的 {@code minLevel}（即超出区间下限的部分）。</li>
 * </ul>
 *
 * <p>两条规则由运行期是否安装 L2Hostility 二选一，不会同时生效。
 */
@Mod.EventBusSubscriber(modid = WorldsBlessing.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** 机制 1 的 X：每多少点最大生命值算一个概率单位 */
    private static final ForgeConfigSpec.DoubleValue HEALTH_PER_STEP = BUILDER
            .comment("机制 1（未安装 L2Hostility）：每 X 点最大生命值提供一份掉落概率。默认 1。")
            .defineInRange("healthPerStep", 1.0D, 1.0E-4D, 1.0E9D);

    /** 机制 1 的 Y：每个生命值单位对应的掉落概率（百分比） */
    private static final ForgeConfigSpec.DoubleValue HEALTH_CHANCE_PERCENT = BUILDER
            .comment("机制 1（未安装 L2Hostility）：每个 X 点最大生命值对应的掉落概率（百分比）。默认 1。")
            .defineInRange("healthChancePercent", 1.0D, 0.0D, 100.0D);

    /** 机制 2 的 M：每多少点恶意等级算一个概率单位 */
    private static final ForgeConfigSpec.DoubleValue MALICE_PER_STEP = BUILDER
            .comment("机制 2（已安装 L2Hostility）：每 M 点恶意等级提供一份掉落概率。默认 100。")
            .defineInRange("malicePerStep", 100.0D, 1.0E-4D, 1.0E9D);

    /** 机制 2 的 N：每个恶意等级单位对应的掉落概率（百分比） */
    private static final ForgeConfigSpec.DoubleValue MALICE_CHANCE_PERCENT = BUILDER
            .comment("机制 2（已安装 L2Hostility）：每 M 点恶意等级对应的掉落概率（百分比）。默认 1。")
            .defineInRange("maliceChancePercent", 1.0D, 0.0D, 100.0D);

    /** 是否把 L2Hostility 的掉落率倍率乘到宝物概率上（默认关闭） */
    private static final ForgeConfigSpec.BooleanValue APPLY_HOSTILITY_DROP_RATE = BUILDER
            .comment("是否读取 L2Hostility 的掉落率倍率（MobTraitCap.dropRate，例如刷怪笼产物的 dropRateFromSpawner）并乘到宝物概率上。默认关闭。")
            .define("applyHostilityDropRate", false);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private static double healthPerStep = 1.0D;
    private static double healthChancePercent = 1.0D;
    private static double malicePerStep = 100.0D;
    private static double maliceChancePercent = 1.0D;
    private static boolean applyHostilityDropRate = false;

    private Config() {
    }

    @SubscribeEvent
    public static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) return;
        healthPerStep = HEALTH_PER_STEP.get();
        healthChancePercent = HEALTH_CHANCE_PERCENT.get();
        malicePerStep = MALICE_PER_STEP.get();
        maliceChancePercent = MALICE_CHANCE_PERCENT.get();
        applyHostilityDropRate = APPLY_HOSTILITY_DROP_RATE.get();
    }

    /**
     * 机制 1：{@code P = 参与计算的生命值 / X × Y%}，封顶 100%。
     * 调用方传入的是「最大生命值 - 宝物 minHealth」，即超出血量区间下限的部分。
     */
    public static double healthChance(double effectiveHealth) {
        if (effectiveHealth <= 0 || healthPerStep <= 0 || healthChancePercent <= 0) return 0;
        return Math.min(1.0D, effectiveHealth / healthPerStep * healthChancePercent / 100.0D);
    }

    /**
     * 机制 2：{@code P = 参与计算的恶意等级 / M × N%}，封顶 100%。
     * 调用方传入的是「实际恶意等级 - 宝物 minLevel」，即超出区间下限的部分。
     */
    public static double maliceChance(double effectiveLevel) {
        if (effectiveLevel <= 0 || malicePerStep <= 0 || maliceChancePercent <= 0) return 0;
        return Math.min(1.0D, effectiveLevel / malicePerStep * maliceChancePercent / 100.0D);
    }

    // 只读访问器，供 JEI 等信息展示读取当前生效的参数
    public static double healthPerStep() {
        return healthPerStep;
    }

    public static double healthChancePercent() {
        return healthChancePercent;
    }

    public static double malicePerStep() {
        return malicePerStep;
    }

    public static double maliceChancePercent() {
        return maliceChancePercent;
    }

    /** 是否启用 L2Hostility 掉落率倍率惩罚（默认关闭） */
    public static boolean applyHostilityDropRate() {
        return applyHostilityDropRate;
    }
}
