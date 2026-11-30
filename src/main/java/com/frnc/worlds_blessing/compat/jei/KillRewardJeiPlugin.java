package com.frnc.worlds_blessing.compat.jei;

import com.frnc.worlds_blessing.WorldsBlessing;
import com.frnc.worlds_blessing.reward.KillRewardConfig;
import com.frnc.worlds_blessing.reward.KillRewardEntry;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 联动入口：把当前生效的宝物池注册成「击杀宝物」配方分类。
 * 宝物物品是配方输出，因此在 JEI 中按 R 即可查看它的获取途径。
 *
 * <p>宝物池由服务端在玩家加入 / 数据包重载时同步给客户端（见 {@code KillRewardSyncPacket}），
 * 因此多人服务器下客户端 JEI 同样可见。若同步晚于 JEI 的配方注册，客户端收包后会调用
 * {@link #onRewardsSynced()} 就地替换配方。
 *
 * <p>软依赖的安全边界：本类只由 JEI 自己通过 {@code @JeiPlugin} 加载，未安装 JEI 时不会被类加载。
 * 其它任何类都不应 import 本包或 {@code mezz.jei} 的类，否则软依赖就破了。
 */
@JeiPlugin
public class KillRewardJeiPlugin implements IModPlugin {
    private static final String L2HOSTILITY_MOD_ID = "l2hostility";

    private static List<KillRewardJeiRecipe> registered = List.of();
    private static boolean recipesRegistered = false;
    private static IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return WorldsBlessing.id("jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new KillRewardCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<KillRewardJeiRecipe> recipes = buildRecipes();
        registration.addRecipes(KillRewardCategory.TYPE, recipes);
        registered = List.copyOf(recipes);
        recipesRegistered = true;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        recipesRegistered = false;
        registered = List.of();
    }

    /**
     * 客户端收到服务端宝物池同步后调用：若 JEI 已经注册过配方，就地隐藏旧配方并加入新配方，
     * 避免必须等到下一次配方重载。未初始化 / 尚未注册配方时无事可做（之后注册会读取新数据）。
     */
    public static void onRewardsSynced() {
        if (runtime == null || !recipesRegistered) {
            return;
        }
        List<KillRewardJeiRecipe> next = buildRecipes();
        if (next.equals(registered)) {
            return;
        }
        IRecipeManager manager = runtime.getRecipeManager();
        if (!registered.isEmpty()) {
            manager.hideRecipes(KillRewardCategory.TYPE, registered);
        }
        if (!next.isEmpty()) {
            manager.addRecipes(KillRewardCategory.TYPE, next);
        }
        registered = List.copyOf(next);
    }

    private static List<KillRewardJeiRecipe> buildRecipes() {
        boolean maliceMode = ModList.get().isLoaded(L2HOSTILITY_MOD_ID);
        List<KillRewardEntry> entries = maliceMode
                ? KillRewardConfig.getMaliceRewards()
                : KillRewardConfig.getHealthRewards();

        List<KillRewardJeiRecipe> recipes = new ArrayList<>(entries.size());
        for (KillRewardEntry entry : entries) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(entry.itemId()));
            if (stack.isEmpty()) {
                // 客户端未安装该物品所属的模组：跳过，避免展示空气
                continue;
            }
            if (entry.nbt() != null) {
                stack.setTag(entry.nbt().copy());
            }
            recipes.add(new KillRewardJeiRecipe(entry, maliceMode, stack));
        }
        return recipes;
    }
}
