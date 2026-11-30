# The World's Blessing

面向 Minecraft **1.20.1 / Forge** 的模组。

> 当前状态：**初始化完成**——构建脚本、包结构与元数据已按同仓库其它项目的约定就位，尚无玩法内容。

## 环境

| 项 | 值 |
|---|---|
| Minecraft | 1.20.1 |
| Forge | 47.4.10 |
| Java | 17 |
| 映射 | Parchment `2023.08.20-1.20.1` |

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
| JEI `15.56.0.205` | 配方查看 | `compileOnly` API + `runtimeOnly` 完整 jar |
| 莱特兰-恶意（L2Hostility）`2.5.19` | 玩法联动 | `compileOnly` + `runtimeOnly` |

L2Hostility 的必需前置（L2Library、L2Complements、Curios、Patchouli）只在开发环境补齐运行期类路径，玩家装了 L2Hostility 即已具备。

## 开发

在项目根目录执行：

- `./gradlew genIntellijRuns`：生成 IDEA 运行配置（导入后执行一次）
- `./gradlew runClient` / `runServer`：启动开发客户端 / 服务端
- `./gradlew runData`：数据生成（当前尚无 DataProvider，接入后才会产出）
- `./gradlew build`：构建 mod jar

当前未启用 MixinGradle。将来需要改写原版或其它模组行为时，再接 `org.spongepowered.mixin` 插件与 `worlds_blessing.mixins.json`（可参考同仓库其它项目）。

## 目录结构

```text
src/main/java/com/frnc/worlds_blessing/WorldsBlessing.java   主类
src/main/resources/META-INF/mods.toml                        加载元数据
src/main/resources/pack.mcmeta                               资源包描述
src/main/resources/assets/worlds_blessing/lang/              语言文件（en_us / zh_cn）
```
