package com.frnc.worlds_blessing.compat.jei;

import com.frnc.worlds_blessing.Config;
import com.frnc.worlds_blessing.WorldsBlessing;
import com.frnc.worlds_blessing.reward.KillRewardEntry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * JEI 分类：击杀宝物。宝物物品作为配方输出，因此在 JEI 中对它按 R 即可查看获取途径。
 *
 * <p>只使用 JEI 15.20 起就存在的接口，且不使用已标记 forRemoval 的 {@code draw}，
 * 与同仓库其它项目的 JEI 兼容策略一致。
 */
public class KillRewardCategory implements IRecipeCategory<KillRewardJeiRecipe> {
    /** 与 {@link KillRewardJeiPlugin} 注册配方时使用的类型一致。 */
    public static final RecipeType<KillRewardJeiRecipe> TYPE =
            new RecipeType<>(WorldsBlessing.id("kill_reward"), KillRewardJeiRecipe.class);

    private static final int WIDTH = 168;
    /** 6 行文字 + 行距，给分类底板留足空间 */
    private static final int HEIGHT = 78;
    private static final int SLOT_X = 5;
    private static final int SLOT_Y = 30;
    private static final int TEXT_X = 30;
    private static final int TEXT_Y = 5;
    private static final int LINE_SPACING = 2;
    private static final int TEXT_COLOR = 0xFF404040;

    private final IDrawable background;
    private final IDrawable icon;

    public KillRewardCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableItemLike(Items.IRON_SWORD);
    }

    @Override
    public RecipeType<KillRewardJeiRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.worlds_blessing.category");
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, KillRewardJeiRecipe recipe, IFocusGroup focuses) {
        builder.addOutputSlot(SLOT_X, SLOT_Y)
                .setStandardSlotBackground()
                .addItemStack(recipe.stack());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, KillRewardJeiRecipe recipe, IFocusGroup focuses) {
        builder.addText(lines(recipe), WIDTH - TEXT_X, HEIGHT)
                .setPosition(TEXT_X, TEXT_Y)
                .setColor(TEXT_COLOR)
                .setShadow(true)
                .setLineSpacing(LINE_SPACING);
    }

    private static List<FormattedText> lines(KillRewardJeiRecipe recipe) {
        KillRewardEntry entry = recipe.entry();
        boolean maliceMode = recipe.maliceMode();

        List<FormattedText> lines = new ArrayList<>(6);

        lines.add(Component.translatable("jei.worlds_blessing.mechanic",
                Component.translatable(maliceMode
                        ? "jei.worlds_blessing.mechanic.malice"
                        : "jei.worlds_blessing.mechanic.health")));

        lines.add(Component.translatable("jei.worlds_blessing.range",
                Component.literal(num(entry.minBound())), bound(entry.maxBound())));

        lines.add(maliceMode
                ? Component.translatable("jei.worlds_blessing.chance.malice",
                        Component.literal(num(entry.minBound())),
                        Component.literal(num(Config.malicePerStep())),
                        Component.literal(num(Config.maliceChancePercent())))
                : Component.translatable("jei.worlds_blessing.chance.health",
                        Component.literal(num(entry.minBound())),
                        Component.literal(num(Config.healthPerStep())),
                        Component.literal(num(Config.healthChancePercent()))));

        lines.add(entry.minAmount() == entry.maxAmount()
                ? Component.translatable("jei.worlds_blessing.amount", entry.minAmount())
                : Component.translatable("jei.worlds_blessing.amount_range",
                        entry.minAmount(), entry.maxAmount()));

        lines.add(Component.translatable("jei.worlds_blessing.exclusive",
                Component.translatable(entry.exclusive() ? "gui.yes" : "gui.no")));

        if (entry.hasLimit()) {
            lines.add(Component.translatable("jei.worlds_blessing.limit",
                    entry.limit(),
                    Component.translatable(entry.sharedLimit()
                            ? "jei.worlds_blessing.limit.shared"
                            : "jei.worlds_blessing.limit.per_player")));
        } else {
            lines.add(Component.translatable("jei.worlds_blessing.limit.none"));
        }

        return lines;
    }

    /** 区间上限：正无穷显示为 ∞ */
    private static Component bound(double value) {
        if (Double.isInfinite(value)) {
            return Component.translatable("jei.worlds_blessing.unbounded");
        }
        return Component.literal(num(value));
    }

    /** 展示用数字：整数不带小数点，其余保留两位小数 */
    private static String num(double value) {
        if (value == Math.rint(value) && Math.abs(value) <= 9.007199254740992E15D) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
