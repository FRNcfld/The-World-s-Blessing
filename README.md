# The World's Blessing

面向 Minecraft **1.20.1 / Forge** 的模组。

> 当前状态：已实现**击杀宝物**机制（血量 / 恶意等级两套数据包，规则见下），其余内容尚在起步阶段。

## 环境

| 项 | 值 |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.10 |
| Java | 17 |
| 映射 | Parchment `2023.08.20-1.20.1` |

## 击杀宝物

两套机制各用一份数据包文件，按运行期是否安装 L2Hostility 二选一，不会同时生效：

| 条件 | 判定对象 | 数据目录 | 判定指标 | 概率 |
|---|---|---|---|---|
| 未安装 L2Hostility | 敌对生物（原版 `Enemy`） | `health/**.json` | 最大生命值 | `P = (生命值 - minHealth) / X × Y%` |
| 已安装 L2Hostility | 恶意等级 > 0 的生物 | `malice/**.json` | 恶意等级 | `P = (恶意等级 - minLevel) / M × N%` |

两种机制共用同一套宝物规则：

- 先在各自的**判定区间**（闭区间）内才进行概率判定；概率取「超出区间下限的部分」，封顶 100%。
- **数量区间**：掉落时在区间内均匀取一个整数。
- **独占**：本次击杀若任一独占宝物命中，则只随机保留一个独占宝物，其余（含普通宝物）全部作废。
- **上限**：掉落物生成时按物品个数计数，保存在存档内（跨维度共享）。`sharedLimit=true` 为全体玩家共享，`false` 为每玩家独立。
- 已安装 L2Hostility 时沿用其 `no_drop` 抑制（分裂体、爆发刷怪笼召唤物等不计数）；击杀归属取 `getKillCredit()`，详见下一条。
- **击杀归属**：玩家直接击杀有效；原版驯服宠物（`TamableAnimal`，如狼/猫/鹦鹉）的击杀会记到主人。铁傀儡、雪傀儡、唤魔者召唤物等没有玩家归属的实体击杀**不计数**；模组女仆/召唤物是否计数取决于该模组是否把击杀记到玩家（`setLastHurtByPlayer` 或作为 `TamableAnimal`）。
- 安装 JEI 时，宝物会作为「击杀宝物」分类的配方输出：在 JEI 中对物品按 **R** 即可查看获取途径（机制、区间、概率、数量、独占、上限）。

概率参数在 `config/worlds_blessing-common.toml`：

| 键 | 默认 | 含义 |
|---|---|---|
| `healthPerStep` | 1 | X：每多少点生命值算一个概率单位 |
| `healthChancePercent` | 1 | Y（%）：每个单位对应的概率 |
| `malicePerStep` | 100 | M：每多少点恶意等级算一个概率单位 |
| `maliceChancePercent` | 1 | N（%）：每个单位对应的概率 |
| `applyHostilityDropRate` | false | 是否把 L2Hostility 的 `MobTraitCap.dropRate`（刷怪笼产物的 `dropRateFromSpawner` 等）乘到宝物概率上 |

`applyHostilityDropRate` 只读取 L2Hostility 已经写入 `MobTraitCap.dropRate` 的值，不自行判断刷怪来源；普通生物该值为 1.0，因此开启后只影响 L2 实际打过折的生物。

### 数据格式

键名说明、默认值与示例见 [`docs/kill_reward.md`](src/main/resources/docs/kill_reward.md)（随模组分发，位于 jar 内 `docs/kill_reward.md`）。

**目录读取**：`data/worlds_blessing/kill_reward/health/*.json` 与 `.../malice/*.json` 下的**所有 `.json` 都会被读取，文件名任意**（可放在子目录里，便于分类）。每个文件独立提供 `{"rewards": [...]}`；单文件/单条写错只跳过它自己。

血量机制 `data/worlds_blessing/kill_reward/health/`：

```json
{
  "rewards": [
    {
      "id": "diamond_treasure",
      "item": "minecraft:diamond",
      "amountRange": [1, 3],
      "minHealth": 20,
      "maxHealth": 100,
      "exclusive": false,
      "limit": 6,
      "sharedLimit": true
    }
  ]
}
```

恶意等级机制 `data/worlds_blessing/kill_reward/malice/`：

```json
{
  "rewards": [
    {
      "item": "minecraft:nether_star",
      "amount": 1,
      "minLevel": 100,
      "maxLevel": 500,
      "exclusive": true,
      "limit": 1,
      "sharedLimit": true
    }
  ]
}
```

公共字段：

| 字段 | 默认 | 说明 |
|---|---|---|
| `item` | 必填 | 物品 ID，加载时校验是否已注册 |
| `id` | `health:<物品ID>` / `malice:<物品ID>` | 上限统计键；共用同一 id 的条目共用上限计数器 |
| `amount` | 1 | 固定掉落数量 |
| `amountRange` | — | `[min, max]`，存在时覆盖 `amount` |
| `exclusive` | false | 为 true 时只能单独掉落 |
| `limit` | -1 | 掉落上限（物品总数）；-1 不限，0 永不掉落 |
| `sharedLimit` | true | `true` 全体共享，`false` 每玩家独立（仅 `limit` 生效时有效） |
| `nbt` | — | 物品附加 NBT（SNBT 字符串） |

区间字段：

| 目录 | 字段 | 默认 |
|---|---|---|
| `health/` | `minHealth` / `maxHealth` | 0 / 无上限 |
| `malice/` | `minLevel` / `maxLevel` | 0 / 无上限 |

- 数量先随机，再按上限剩余额度截断（例如剩 2、抽到 3，则只掉 2）。
- `rewards` 为空时不掉落任何东西。
- 把 JSON 文件放入对应目录即可；目录为空或不存在时，对应机制不掉落任何东西。

## 约定

- mod id / 资源命名空间：`worlds_blessing`
- Java 包：`com.frnc.worlds_blessing`
- 主类：`src/main/java/com/frnc/worlds_blessing/WorldsBlessing.java`
- 资源目录：`src/main/resources/assets/worlds_blessing/`、`src/main/resources/data/worlds_blessing/`
- 说明文本直接写在 `src/main/resources/META-INF/mods.toml`；`gradle.properties` 会被 Gradle 以 ISO-8859-1 读取，**不要在里面写中文**。
- 编码 / 换行统一 UTF-8 + LF，见 `.editorconfig`。

## 可选联动

以下依赖均为**软依赖**（`mods.toml` 中 `mandatory=false`），只用于编译与开发环境联调，不打包、不影响启动：

| 模组 | 用途 | 接入方式 |
|---|---|---|
| JEI `15.56.0.205` | 按 R 查看击杀宝物获取途径（自定义分类） | `compileOnly` API + `runtimeOnly` 完整 jar |
| 莱特兰-恶意（L2Hostility）`2.5.19` | 击杀宝物的恶意等级机制 | `compileOnly` + `runtimeOnly` |

L2Hostility 的必需前置（L2Library、L2Complements、Curios、Patchouli）只在开发环境补齐运行期类路径，玩家装了 L2Hostility 即已具备。

宝物池会在玩家加入与数据包重载时由服务端同步到客户端，因此多人服务器下 JEI 同样可见。

## 开发

在项目根目录执行：

- `./gradlew genIntellijRuns`：生成 IDEA 运行配置（导入后执行一次）
- `./gradlew runClient` / `runServer`：启动开发客户端 / 服务端
- `./gradlew runData`：数据生成（当前尚无 DataProvider，接入后才会产出）
- `./gradlew build`：构建 mod jar

当前未启用 MixinGradle。将来需要改写原版或其它模组行为时，再接 `org.spongepowered.mixin` 插件与 `worlds_blessing.mixins.json`（可参考同仓库其它项目）。

## 目录结构

```text
src/main/java/com/frnc/worlds_blessing/WorldsBlessing.java       主类（注册配置与网络）
src/main/java/com/frnc/worlds_blessing/Config.java                击杀宝物概率规则
src/main/java/com/frnc/worlds_blessing/reward/                    击杀宝物实现（两份数据 / 结算 / 上限存档）
src/main/java/com/frnc/worlds_blessing/network/                   宝物池的客户端同步
src/main/java/com/frnc/worlds_blessing/compat/jei/                JEI 分类（R 键查看获取途径）
src/main/resources/data/worlds_blessing/kill_reward/
    health/                                                       血量机制宝物池（放入任意 .json；空目录以 .gitkeep 保留）
    malice/                                                       恶意等级机制宝物池（放入任意 .json；空目录以 .gitkeep 保留）
src/main/resources/docs/kill_reward.md                            随 jar 分发的数据格式说明
src/main/resources/META-INF/mods.toml                             加载元数据
src/main/resources/assets/worlds_blessing/lang/                   语言文件（en_us / zh_cn）
```
