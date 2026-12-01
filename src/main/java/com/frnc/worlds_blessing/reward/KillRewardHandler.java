package com.frnc.worlds_blessing.reward;

import com.frnc.worlds_blessing.Config;
import com.frnc.worlds_blessing.WorldsBlessing;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 击杀宝物机制：玩家击杀生物时，按概率从对应的数据包宝物池掉落物品。
 * 两套机制各用一份数据文件，由运行期是否安装 L2Hostility 二选一，不会同时生效：
 * <ul>
 *   <li><b>未安装 L2Hostility</b>：读取 {@code kill_reward/health/} 目录，仅敌对生物（{@link Enemy}）触发，
 *       判定指标为最大生命值，{@code P = (最大生命值 - minHealth) / X × Y%}。</li>
 *   <li><b>已安装 L2Hostility</b>：读取 {@code kill_reward/malice/} 目录，仅恶意等级 &gt; 0 的生物触发，
 *       判定指标为恶意等级，{@code P = (恶意等级 - minLevel) / M × N%}；并沿用 L2Hostility 的
 *       no_drop 抑制（分裂体、刷怪笼召唤物等不掉落）。</li>
 * </ul>
 *
 * <p>两套机制共用同一套宝物结算规则：区间外不掷骰；数量区间随机；独占宝物只能单独掉落；
 * 上限计数写入 {@link KillRewardLimits}。概率参数见 {@link Config}，结果均封顶 100%。
 *
 * <p>单次击杀的掉落结算：
 * <ol>
 *   <li>逐条判定区间与概率；命中后在上限余量内随机取出掉落数量。</li>
 *   <li>若命中的宝物里有独占条目（{@code exclusive=true}），本次只随机保留其中一个独占宝物，
 *       其余（含普通宝物）全部作废。</li>
 *   <li>按上限发放并生成掉落物。</li>
 * </ol>
 *
 * <p>L2Hostility 是软依赖：未安装时走血量机制，不会加载任何 L2Hostility 类型。
 */
@Mod.EventBusSubscriber(modid = WorldsBlessing.MOD_ID)
public class KillRewardHandler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String L2HOSTILITY_MOD_ID = "l2hostility";

    @SubscribeEvent
    public static void onLivingDeath(final LivingDeathEvent event) {
        // 仅服务器端处理
        if (event.getEntity().level().isClientSide) return;
        // 只处理生物（玩家不是 Mob，天然被排除）
        if (!(event.getEntity() instanceof Mob mob)) return;
        // 击杀归属与原版战利品一致：最后伤害来源的玩家
        if (!(mob.getKillCredit() instanceof Player player)) return;

        boolean l2Loaded = ModList.get().isLoaded(L2HOSTILITY_MOD_ID);
        final List<KillRewardEntry> rewards;
        final double metric;
        if (l2Loaded) {
            // 恶意等级机制
            int level = L2HostilityCompat.levelOf(mob);
            if (level <= 0) return;
            // 与 L2Hostility 的掉落抑制一致：分裂体、召唤物等不掉落
            if (L2HostilityCompat.suppressesDrops(mob)) return;
            rewards = KillRewardConfig.getMaliceRewards();
            metric = level;
        } else {
            // 血量机制：仅敌对生物
            if (!(mob instanceof Enemy)) return;
            rewards = KillRewardConfig.getHealthRewards();
            metric = mob.getMaxHealth();
        }
        if (rewards.isEmpty()) return;

        MinecraftServer server = mob.level().getServer();
        if (server == null) return;

        RandomSource random = mob.getRandom();
        UUID playerId = player.getUUID();
        KillRewardLimits limits = KillRewardLimits.get(server);

        // 第一轮：区间、概率、上限预检，收集命中条目
        List<PendingDrop> candidates = new ArrayList<>();
        for (KillRewardEntry entry : rewards) {
            // 判定区间：不在区间内则不进行概率判定
            if (!entry.matchesBound(metric)) continue;

            // 两种机制都取「超出区间下限的部分」
            double probability = l2Loaded
                    ? Config.maliceChance(metric - entry.minBound())
                    : Config.healthChance(metric - entry.minBound());
            // 可选：继承 L2Hostility 的掉落率倍率（刷怪笼产物等），默认关闭
            if (l2Loaded && Config.applyHostilityDropRate()) {
                probability = Math.min(1.0D, probability * L2HostilityCompat.dropRateOf(mob));
            }
            if (probability <= 0) continue;
            if (random.nextDouble() >= probability) continue;

            // 已达上限的宝物不参与本次掉落，避免独占宝物因满额挡住其它宝物
            if (entry.hasLimit() && limits.count(entry.id(), playerId, entry.sharedLimit()) >= entry.limit()) {
                continue;
            }

            int amount = entry.rollAmount(random);
            if (amount <= 0) continue;
            candidates.add(new PendingDrop(entry, amount));
        }
        if (candidates.isEmpty()) return;

        // 第二轮：互斥。有独占宝物命中时，本次只随机保留一个独占宝物。
        List<PendingDrop> exclusives = new ArrayList<>();
        for (PendingDrop drop : candidates) {
            if (drop.entry().exclusive()) {
                exclusives.add(drop);
            }
        }
        if (!exclusives.isEmpty()) {
            candidates = List.of(exclusives.get(random.nextInt(exclusives.size())));
        }

        // 第三轮：按上限实际发放（可能被剩余额度截断），再生成掉落物
        for (PendingDrop drop : candidates) {
            KillRewardEntry entry = drop.entry();
            int amount = drop.amount();
            if (entry.hasLimit()) {
                amount = limits.grant(entry.id(), playerId, entry.sharedLimit(), amount, entry.limit());
                if (amount <= 0) continue;
            }

            ItemStack stack = resolveItem(entry, amount);
            if (stack.isEmpty()) continue;

            spawnDrop(mob, stack);
            LOGGER.info("[worlds_blessing] {} 击杀怪物，掉落 {}（宝物 {}）",
                    player.getName().getString(), stack, entry.id());
        }
    }

    /** 一次击杀中命中、尚未发放的掉落 */
    private record PendingDrop(KillRewardEntry entry, int amount) {
    }

    /** 在怪物死亡位置生成掉落物 */
    private static void spawnDrop(Mob mob, ItemStack stack) {
        ItemEntity drop = new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), stack);
        drop.setPickUpDelay(10);
        mob.level().addFreshEntity(drop);
    }

    /** 构造掉落物；物品已在配置加载期校验过注册状态 */
    private static ItemStack resolveItem(KillRewardEntry entry, int amount) {
        Item item = BuiltInRegistries.ITEM.get(entry.itemId());
        ItemStack stack = new ItemStack(item, Math.max(1, amount));
        if (entry.nbt() != null) {
            stack.setTag(entry.nbt().copy());
        }
        return stack;
    }
}
