package com.frnc.worlds_blessing.reward;

import com.frnc.worlds_blessing.WorldsBlessing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 击杀宝物配置，由数据包提供。两套机制各用一个目录，目录内所有 {@code .json} 都会被读取，
 * **文件名任意**，便于按用途分类：
 * <ul>
 *   <li>血量机制：{@code data/worlds_blessing/kill_reward/health/**.json}，
 *       用 {@code minHealth} / {@code maxHealth}；</li>
 *   <li>恶意等级机制：{@code data/worlds_blessing/kill_reward/malice/**.json}，
 *       用 {@code minLevel} / {@code maxLevel}。</li>
 * </ul>
 * 每个文件格式为 {@code {"rewards": [...]}}，条目结构与字段见 README。
 *
 * <p>掉落概率统一由 {@link com.frnc.worlds_blessing.Config} 的对应规则决定。
 * 数据由 {@link KillRewardReloadListener} 在服务端数据包重载时（含 /reload）读取：
 * prepare 阶段解析（{@link #loadFrom}），apply 阶段在主线程写入内存（{@link #apply}）。
 *
 * <p>逐文件、逐条解析校验：单个文件 / 单条配置写错只跳过它自己，不影响其余内容。
 */
public class KillRewardConfig {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String HEALTH_DIR = "kill_reward/health";
    private static final String MALICE_DIR = "kill_reward/malice";

    /** 单次掉落数量上限，避免恶意配置造成极端卡顿 */
    private static final int MAX_AMOUNT = 100000;

    /** 不可变清单；服务端重载与客户端同步会整体替换引用，因此用 volatile 保证可见性 */
    private static volatile List<KillRewardEntry> healthRewards = List.of();
    private static volatile List<KillRewardEntry> maliceRewards = List.of();

    /** 读取两个目录下的全部 JSON；任一目录缺失 / 单文件失败只影响它自己 */
    public static LoadedRewards loadFrom(ResourceManager manager) {
        return new LoadedRewards(
                loadFolder(manager, HEALTH_DIR, "minHealth", "maxHealth", "health:"),
                loadFolder(manager, MALICE_DIR, "minLevel", "maxLevel", "malice:"));
    }

    private static List<KillRewardEntry> loadFolder(ResourceManager manager, String dir,
                                                    String minKey, String maxKey, String idPrefix) {
        List<KillRewardEntry> result = new ArrayList<>();

        Map<ResourceLocation, Resource> files = manager.listResources(dir,
                id -> id.getNamespace().equals(WorldsBlessing.MOD_ID)
                        && id.getPath().startsWith(dir + "/")
                        && id.getPath().endsWith(".json"));
        if (files.isEmpty()) {
            // 空目录是合法配置（本模组默认不带任何掉落），用 info 而不是 warn，避免正常启动刷警告
            LOGGER.info("[worlds_blessing] 数据包目录 {} 下没有 JSON，对应机制的击杀掉落为空", dir);
            return result;
        }

        // 按路径排序，保证加载顺序稳定、日志可读；同名 id 的条目仍共用同一个上限计数器
        List<Map.Entry<ResourceLocation, Resource>> sorted = new ArrayList<>(files.entrySet());
        sorted.sort(Comparator.comparing(entry -> entry.getKey().getPath()));

        for (Map.Entry<ResourceLocation, Resource> file : sorted) {
            result.addAll(loadFile(file.getKey(), file.getValue(), minKey, maxKey, idPrefix));
        }
        return result;
    }

    private static List<KillRewardEntry> loadFile(ResourceLocation fileId, Resource resource,
                                                  String minKey, String maxKey, String idPrefix) {
        List<KillRewardEntry> result = new ArrayList<>();
        try (var in = resource.open()) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonElement elem = root.get("rewards");
            if (elem == null || !elem.isJsonArray()) {
                LOGGER.error("[worlds_blessing] {} 缺少 rewards 数组，跳过该文件", fileId);
                return result;
            }
            JsonArray array = elem.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                int index = i + 1;
                try {
                    result.add(parseEntry(array.get(i).getAsJsonObject(), minKey, maxKey, idPrefix));
                } catch (RuntimeException | CommandSyntaxException ex) {
                    LOGGER.error("[worlds_blessing] {} 第 {} 条配置无效，已跳过：{}", fileId, index, ex.getMessage());
                }
            }
        } catch (IOException | RuntimeException ex) {
            // 读取失败时跳过该文件，不阻断其它文件
            LOGGER.error("[worlds_blessing] 读取 {} 失败：{}", fileId, ex.getMessage());
        }
        return result;
    }

    /** 解析并校验单条配置；任何字段非法都抛异常，由调用方跳过该条 */
    private static KillRewardEntry parseEntry(JsonObject obj, String minKey, String maxKey, String idPrefix)
            throws CommandSyntaxException {
        if (!obj.has("item")) throw new IllegalArgumentException("缺少 item 字段");
        ResourceLocation itemId = ResourceLocation.tryParse(obj.get("item").getAsString());
        if (itemId == null) throw new IllegalArgumentException("item 不是合法的资源 ID");
        if (!BuiltInRegistries.ITEM.containsKey(itemId)) throw new IllegalArgumentException("物品 " + itemId + " 未注册");

        String id = obj.has("id") ? obj.get("id").getAsString().trim() : idPrefix + itemId;
        if (id.isEmpty()) throw new IllegalArgumentException("id 不能为空");

        // 数量：优先 amountRange，其次固定 amount，默认 1
        int minAmount = 1;
        int maxAmount = 1;
        if (obj.has("amountRange")) {
            JsonElement range = obj.get("amountRange");
            if (!range.isJsonArray() || range.getAsJsonArray().size() != 2) {
                throw new IllegalArgumentException("amountRange 必须是 [min, max] 两元素数组");
            }
            minAmount = range.getAsJsonArray().get(0).getAsInt();
            maxAmount = range.getAsJsonArray().get(1).getAsInt();
        } else if (obj.has("amount")) {
            minAmount = maxAmount = obj.get("amount").getAsInt();
        }
        if (minAmount < 1 || maxAmount < minAmount || maxAmount > MAX_AMOUNT) {
            throw new IllegalArgumentException("掉落数量需满足 1 <= min <= max <= " + MAX_AMOUNT);
        }

        // 判定区间：血量目录读 minHealth/maxHealth，恶意目录读 minLevel/maxLevel；闭区间，缺省 0 ~ 无上限
        double minBound = obj.has(minKey) ? obj.get(minKey).getAsDouble() : 0.0D;
        if (!Double.isFinite(minBound) || minBound < 0) {
            throw new IllegalArgumentException(minKey + " 必须是有限的非负数");
        }
        double maxBound = obj.has(maxKey) ? obj.get(maxKey).getAsDouble() : Double.POSITIVE_INFINITY;
        if (Double.isNaN(maxBound) || maxBound < minBound) {
            throw new IllegalArgumentException(maxKey + " 必须 >= " + minKey);
        }

        boolean exclusive = obj.has("exclusive") && obj.get("exclusive").getAsBoolean();

        // 上限：缺省 -1 表示不限；0 表示永不掉落
        int limit = obj.has("limit") ? obj.get("limit").getAsInt() : -1;
        if (limit < -1) throw new IllegalArgumentException("limit 必须 >= -1（-1 表示不限）");
        // 缺省为全体玩家共享上限；仅当配置了 limit 时有意义
        boolean sharedLimit = !obj.has("sharedLimit") || obj.get("sharedLimit").getAsBoolean();

        CompoundTag nbt = obj.has("nbt") ? TagParser.parseTag(obj.get("nbt").getAsString()) : null;
        return new KillRewardEntry(id, itemId, minAmount, maxAmount, nbt,
                minBound, maxBound, exclusive, limit, sharedLimit);
    }

    /** 将读取结果写入内存（apply 阶段，主线程） */
    public static void apply(LoadedRewards data) {
        healthRewards = List.copyOf(data.health());
        maliceRewards = List.copyOf(data.malice());
        LOGGER.info("[worlds_blessing] 击杀宝物配置已加载：血量 {} 条，恶意等级 {} 条",
                healthRewards.size(), maliceRewards.size());
    }

    /** 客户端收到服务端同步后写入（只替换引用，不改动已有不可变清单） */
    public static void acceptSync(List<KillRewardEntry> health, List<KillRewardEntry> malice) {
        healthRewards = List.copyOf(health);
        maliceRewards = List.copyOf(malice);
        LOGGER.info("[worlds_blessing] 已同步服务端宝物池：血量 {} 条，恶意等级 {} 条",
                healthRewards.size(), maliceRewards.size());
    }

    public static List<KillRewardEntry> getHealthRewards() {
        return healthRewards;
    }

    public static List<KillRewardEntry> getMaliceRewards() {
        return maliceRewards;
    }

    /** 两套机制各自的数据文件解析结果 */
    public record LoadedRewards(List<KillRewardEntry> health, List<KillRewardEntry> malice) {
    }
}
