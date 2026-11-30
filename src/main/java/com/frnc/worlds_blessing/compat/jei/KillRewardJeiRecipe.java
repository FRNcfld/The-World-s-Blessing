package com.frnc.worlds_blessing.compat.jei;

import com.frnc.worlds_blessing.reward.KillRewardEntry;
import net.minecraft.world.item.ItemStack;

/**
 * JEI 分类中的一条「击杀宝物」配方：宝物物品作为输出，文字描述获取条件。
 *
 * @param entry       原始宝物配置
 * @param maliceMode  当前是否走恶意等级机制
 * @param stack       展示 / 输出用的物品堆栈
 */
public record KillRewardJeiRecipe(KillRewardEntry entry, boolean maliceMode, ItemStack stack) {
}
