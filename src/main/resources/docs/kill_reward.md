# 击杀宝物教程

## 1. 放置目录

```text
data/worlds_blessing/kill_reward/
├── health/     未安装 L2Hostility 时生效
└── malice/     已安装 L2Hostility 时生效
```

- 两个目录下**任意 `.json`** 都会被读取（文件名、子目录不限）。
- 每个文件格式：`{"rewards": [ ... ]}`。
- 单条写错只跳过该条；目录为空时对应机制不掉落。

## 2. 字段

公共字段：

| 键 | 默认 | 说明 |
|---|---|---|
| `item` | 必填 | 物品 ID，如 `minecraft:diamond` |
| `id` | `health:<物品ID>` / `malice:<物品ID>` | 上限统计键；相同 `id` 共用计数 |
| `amount` | 1 | 固定掉落数量 |
| `amountRange` | — | `[min, max]`，掉落时随机取整数；存在时覆盖 `amount` |
| `nbt` | — | 物品 NBT（SNBT），如附魔书 |
| `exclusive` | false | 为 true 时本次击杀只掉它，不与其他宝物同掉 |
| `limit` | -1 | 掉落总上限（物品个数）；-1 不限，0 永不掉落 |
| `sharedLimit` | true | true 全服共享上限；false 每玩家独立 |

区间字段（按目录使用）：

| 目录 | 键 | 默认 |
|---|---|---|
| `health/` | `minHealth` / `maxHealth` | 0 / 无上限 |
| `malice/` | `minLevel` / `maxLevel` | 0 / 无上限 |

## 3. 概率

- 血量：`P = (最大生命值 - minHealth) / X × Y%`
- 恶意等级：`P = (恶意等级 - minLevel) / M × N%`
- 先检查区间（闭区间），区间外不判定；结果封顶 100%。
- 每条配置独立掷骰；数量受上限剩余额度截断。

参数在 `config/worlds_blessing-common.toml`：`healthPerStep`(X)=1、`healthChancePercent`(Y)=1、`malicePerStep`(M)=100、`maliceChancePercent`(N)=1；`applyHostilityDropRate` 默认 false。

## 4. 示例

`health/example.json`：

```json
{
  "rewards": [
    { "item": "minecraft:iron_ingot", "amount": 3 },
    {
      "id": "diamond_range",
      "item": "minecraft:diamond",
      "amountRange": [1, 3],
      "minHealth": 10,
      "maxHealth": 50,
      "limit": 64,
      "sharedLimit": true
    },
    {
      "item": "minecraft:enchanted_book",
      "nbt": "{StoredEnchantments:[{id:\"minecraft:sharpness\",lvl:3s}]}",
      "exclusive": true,
      "limit": 1,
      "sharedLimit": false
    }
  ]
}
```

`malice/example.json`：

```json
{
  "rewards": [
    {
      "item": "minecraft:nether_star",
      "amount": 1,
      "minLevel": 100,
      "maxLevel": 500,
      "exclusive": true,
      "limit": 1
    }
  ]
}
```
