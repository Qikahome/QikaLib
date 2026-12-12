package qikahome.qikalib.lib.ingredient;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import qikahome.qikalib.QikaLib;
import qikahome.qikalib.lib.handling.HandlingContext;

/**
 * 同一分组内必须放「同一种物品 + 同（过滤后）组件」的原料。
 *
 * <p>比较范围复用 {@link NBTCopyIngredient} 的 {@code tags} / {@code copies} 配置：
 * 把源栈的相关组件过滤进一个空栈，再与其他同组物品比对。
 */
public class SameItemSameTagsIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = ResourceLocation.parse("qikalib:same_item_same_tags");
    public static final MapCodec<SameItemSameTagsIngredient> CODEC = RecordCodecBuilder.mapCodec(
            v -> v.group(
                    NBTCopyIngredient.CODEC.fieldOf("nbt").forGetter(i -> i.nbt),
                    Codec.INT.fieldOf("group").forGetter(i -> i.group))
                    .apply(v, (nbt, group) -> new SameItemSameTagsIngredient(nbt.ingredient, group, nbt)));
    public static final DeferredHolder<IngredientType<?>, IngredientType<SameItemSameTagsIngredient>> TYPE = QikaLib.INGREDIENT_TYPES
            .register(ID.getPath(), SameItemSameTagsIngredient::createType);

    private final HandlingContext.Key<ItemStack> key;
    protected final int group;
    protected final NBTCopyIngredient nbt;
    /** {@link #getItems()} 的缓存，内层原料解析后固定。 */
    @Nullable
    private List<ItemStack> items;

    public SameItemSameTagsIngredient(Ingredient ingredient, int group, NBTCopyIngredient nbt) {
        super(ingredient, true);
        this.group = group;
        this.key = new HandlingContext.Key<>(ItemStack.class, ID.withSuffix(String.valueOf(group)));
        this.nbt = nbt;
    }

    public static IngredientType<SameItemSameTagsIngredient> createType() {
        return new IngredientType<>(CODEC);
    }

    @Override
    public boolean test(ItemStack stack) {
        if (super.test(stack)) {
            var context = getContext();
            if (!context.isValid())
                return true;
            ItemStack item = context.get(key);
            if (item != null && item.getItem() != stack.getItem())
                return false;
            ItemStack thisCutted = new ItemStack(stack.getItem());
            nbt.outputModify(stack, thisCutted);
            if (item == null) {
                context.set(key, thisCutted);
                return true;
            } else
                return ItemStack.isSameItemSameComponents(item, thisCutted);
        }
        return false;
    }

    /**
     * 在 JEI/配方书里给每个候选物品加两行说明（分组语义 + 分组号）。
     * 结果缓存：内层原料解析后不再变化，重复调用不重复造栈。
     */
    @Override
    public Stream<ItemStack> getItems() {
        if (items == null) {
            ItemStack[] inner = ingredient.getItems();
            List<ItemStack> decorated = new ArrayList<>(inner.length);
            for (ItemStack stack : inner) {
                if (!stack.isEmpty()) {
                    stack = stack.copy();
                    List<Component> lines = new ArrayList<>();
                    ItemLore existing = stack.get(DataComponents.LORE);
                    if (existing != null)
                        lines.addAll(existing.lines());
                    lines.add(Component.translatable("ingredient.qikalib.same_item_same_tags.requires_same_group")
                            .withStyle(ChatFormatting.GRAY));
                    lines.add(Component.translatable("ingredient.qikalib.same_item_same_tags.group", group)
                            .withStyle(ChatFormatting.DARK_GRAY));
                    stack.set(DataComponents.LORE, new ItemLore(lines));
                }
                decorated.add(stack);
            }
            items = decorated;
        }
        return items.stream().map(ItemStack::copy);
    }

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }

    public static void register() {
    }
}
