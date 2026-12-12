package qikahome.qikalib.lib.ingredient;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import qikahome.qikalib.lib.handling.HandlingContext;

public class SameItemSameTagsIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = new ResourceLocation("qikalib:same_item_same_tags");
    private final HandlingContext.Key<ItemStack> key;
    protected final int group;
    protected final NBTCopyIngredient nbt;
    /** {@link #getItems()} 的缓存，内层原料解析后固定。 */
    private ItemStack[] items;

    public SameItemSameTagsIngredient(Ingredient ingredient, int group, NBTCopyIngredient nbt) {
        super(ingredient, true);
        this.group = group;
        this.key = new HandlingContext.Key<>(ItemStack.class, ID.withSuffix(String.valueOf(group)));
        this.nbt = nbt;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (super.test(stack)) {
            var context = getContext();
            if (!context.isValid())
                return true;
            ItemStack item = context.get(key);
            if (item != null && !ItemStack.isSameItem(item, stack))
                return false;
            ItemStack thisCutted = new ItemStack(stack.getItem());
            nbt.outputModify(stack, thisCutted);
            if (item == null) {
                context.set(key, thisCutted);
                return true;
            } else
                return ItemStack.isSameItemSameTags(item, thisCutted);
        }
        return false;
    }

    @Override
    public IIngredientSerializer<SameItemSameTagsIngredient> getSerializer() {
        return Serializer.INSTANCE;
    }

    /**
     * 在 JEI/配方书里给每个候选物品加两行说明（分组语义 + 分组号）。
     * 结果缓存：内层原料解析后不再变化，重复调用不重复造栈。
     */
    @Override
    public ItemStack[] getItems() {
        if (items == null) {
            ItemStack[] inner = ingredient.getItems();
            ItemStack[] decorated = new ItemStack[inner.length];
            for (int i = 0; i < inner.length; i++) {
                ItemStack stack = inner[i];
                if (!stack.isEmpty()) {
                    stack = stack.copy();
                    CompoundTag display = stack.getOrCreateTagElement("display");
                    ListTag lore = display.getList("Lore", Tag.TAG_STRING);
                    lore.add(StringTag.valueOf(Component.Serializer.toJson(
                            Component.translatable("ingredient.qikalib.same_item_same_tags.requires_same_group")
                                    .withStyle(ChatFormatting.GRAY))));
                    lore.add(StringTag.valueOf(Component.Serializer.toJson(
                            Component.translatable("ingredient.qikalib.same_item_same_tags.group", group)
                                    .withStyle(ChatFormatting.DARK_GRAY))));
                    display.put("Lore", lore);
                }
                decorated[i] = stack;
            }
            items = decorated;
        }
        return items;
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = (JsonObject) nbt.toJson();
        json.addProperty("type", ID.toString());
        json.addProperty("group", group);
        return json;
    }

    public static class Serializer implements IIngredientSerializer<SameItemSameTagsIngredient> {
        public static final Serializer INSTANCE = new Serializer();

        @Override
        public SameItemSameTagsIngredient parse(FriendlyByteBuf buffer) {
            NBTCopyIngredient nbt = NBTCopyIngredient.Serializer.INSTANCE.parse(buffer);
            int group = buffer.readVarInt();
            return new SameItemSameTagsIngredient(nbt.ingredient, group, nbt);
        }

        @Override
        public SameItemSameTagsIngredient parse(JsonObject json) {
            if (!json.has("ingredient")) {
                throw new JsonParseException("Same Item Same Tags ingredient must have 'ingredient' field");
            }
            if (!json.has("group")) {
                throw new JsonParseException("Same Item Same Tags ingredient must have 'group' field");
            }

            int group = json.get("group").getAsInt();
            NBTCopyIngredient nbt = NBTCopyIngredient.Serializer.INSTANCE.parse(json);
            return new SameItemSameTagsIngredient(nbt.ingredient, group, nbt);
        }

        @Override
        public void write(FriendlyByteBuf buffer, SameItemSameTagsIngredient ingredient) {
            // 必须和 parse 对称：直接写 NBTCopyIngredient 的 payload，
            // 不能用 nbt.toNetwork(buffer)——那会把 nbt_copy 的 serializer id 也写进去。
            NBTCopyIngredient.Serializer.INSTANCE.write(buffer, ingredient.nbt);
            buffer.writeVarInt(ingredient.group);
        }

    }
}
