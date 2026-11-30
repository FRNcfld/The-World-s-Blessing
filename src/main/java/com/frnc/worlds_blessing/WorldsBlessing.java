package com.frnc.worlds_blessing;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * The World's Blessing 主入口。
 *
 * <p>本 mod 面向 Minecraft 1.20.1 / Forge，当前为初始化后的空骨架：
 * 包结构、主类、元数据与资源目录已按同仓库其它项目的约定就位，尚无玩法内容。
 *
 * <p>新增内容时，注册器（DeferredRegister 等）在构造函数里挂到 {@code modEventBus}；
 * 游戏事件监听可按需注册到 {@link MinecraftForge#EVENT_BUS}，或改用
 * {@code @Mod.EventBusSubscriber} 自动注册静态方法。
 *
 * <p>所有标识符都以 {@link #MOD_ID} 为命名空间，需与 {@code META-INF/mods.toml} 的 {@code modId} 一致。
 */
@Mod(WorldsBlessing.MOD_ID)
public class WorldsBlessing {

    /** 本 mod 的命名空间，需与 META-INF/mods.toml 中的 modId 一致。 */
    public static final String MOD_ID = "worlds_blessing";

    private static final Logger LOGGER = LogUtils.getLogger();

    /** 快捷创建本 mod 的 ResourceLocation。 */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public WorldsBlessing(FMLJavaModLoadingContext context) {
        IEventBus modEventBus = context.getModEventBus();

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);

        LOGGER.info("[The World's Blessing] initialized");
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("[The World's Blessing] common setup done");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("[The World's Blessing] server starting");
    }
}
