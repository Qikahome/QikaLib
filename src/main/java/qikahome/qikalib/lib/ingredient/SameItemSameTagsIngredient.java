package qikahome.qikalib.lib.ingredient;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import qikahome.qikalib.QikaLib;
import qikahome.qikalib.Utils;
import qikahome.qikalib.lib.handling.HandlingContext;

/**
 * 同一分组内必须放「同一种物品 + 同（过滤后）组件」的原料。
 *
 * <p>比较范围复用 {@link NBTCopyIngredient} 的 {@code tags} / {@code copies} 配置：
 * 把源栈的相关组件过滤进一个空栈，再与其他同组物品比对。
 */
public class SameItemSameTagsIngredient extends SelfHandlingIngredient {
    public static final Identifier ID = Identifier.parse("qikalib:same_item_same_tags");
    public static final MapCodec<SameItemSameTagsIngredient> CODEC = RecordCodecBuilder.mapCodec(
            v -> v.group(
                    NBTCopyIngredient.CODEC.fieldOf("nbt").forGetter(i -> i.nbt),
                    Codec.INT.fieldOf("group").forGetter(i -> i.group))
                    .apply(v, (nbt, group) -> new SameItemSameTagsIngredient(nbt.ingredient, group, nbt)));
    public static final DeferredHolder<IngredientType<?>, IngredientType<SameItemSameTagsIngredient>> TYPE = QikaLib.INGREDIENT_TYPES
            .register(ID.getPath(), () -> new IngredientType<>(CODEC));

    private final HandlingContext.Key<ItemStack> key;
    protected final int group;
    protected final NBTCopyIngredient nbt;
    /** {@link #display()} 的缓存，内层原料解析后固定。 */
    @Nullable
    private SlotDisplay cachedDisplay;

    public SameItemSameTagsIngredient(Ingredient ingredient, int group, NBTCopyIngredient nbt) {
        super(ingredient, true);
        this.group = group;
        this.key = new HandlingContext.Key<>(ItemStack.class, Identifier.parse(ID + "_" + group));
        this.nbt = nbt;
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

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }

    @Override
    public Stream<Holder<Item>> items() {
        return ingredient.items();
    }

    /**
     * 在 JEI/配方书里给每个候选物品加两行说明（分组语义 + 分组号）。
     * 结果缓存：内层原料解析后不再变化，重复调用不重复造栈。
     */
    @Override
    public SlotDisplay display() {
        if (cachedDisplay == null) {
            List<ItemStack> decorated = new ArrayList<>();
            for (ItemStack inner : ingredient.display().resolveForStacks(Utils.displayContext())) {
                if (inner.isEmpty())
                    continue;
                ItemStack stack = inner.copy();
                List<Component> lines = new ArrayList<>();
                ItemLore existing = stack.get(DataComponents.LORE);
                if (existing != null)
                    lines.addAll(existing.lines());
                lines.add(Component.translatable("ingredient.qikalib.same_item_same_tags.requires_same_group")
                        .withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("ingredient.qikalib.same_item_same_tags.group", group)
                        .withStyle(ChatFormatting.DARK_GRAY));
                stack.set(DataComponents.LORE, new ItemLore(lines));
                decorated.add(stack);
            }
            cachedDisplay = new SlotDisplay.Composite(decorated.stream()
                    .map(ItemStackTemplate::fromNonEmptyStack)
                    .map(SlotDisplay.ItemStackSlotDisplay::new)
                    .map(t -> (SlotDisplay) t)
                    .toList());
        }
        return cachedDisplay;
    }

    public static void register() {
    }
}
