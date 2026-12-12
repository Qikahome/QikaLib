package qikahome.qikalib.lib.ingredient;

import java.util.ArrayList;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.crafting.IIngredientSerializer;

/**
 * 按「示例方块」筛选：物品必须真的能采集该方块（{@code isCorrectToolForDrops}）。
 *
 * <p>与 {@code qikalib:tier} 的区别：tier 只排除 {@code getIncorrectBlocksForDrops()} 里提到的方块，
 * 本类要求工具确实能挖下该方块并掉落。
 */
public class MayHarvestIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = new ResourceLocation("qikalib:may_harvest");

    private final Block block;

    public MayHarvestIngredient(Ingredient ingredient, Block block) {
        super(ingredient, false);
        this.block = block;
    }

    @Override
    public ItemStack[] getItems() {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : super.getItems()) {
            if (!stack.isEmpty() && stack.isCorrectToolForDrops(block.defaultBlockState()))
                items.add(stack);
        }
        return items.toArray(ItemStack[]::new);
    }

    @Override
    public boolean test(ItemStack stack) {
        return super.test(stack) && stack.isCorrectToolForDrops(block.defaultBlockState());
    }

    @Override
    public IIngredientSerializer<MayHarvestIngredient> getSerializer() {
        return Serializer.INSTANCE;
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.add("ingredient", ingredient.toJson());
        json.addProperty("block", BuiltInRegistries.BLOCK.getKey(block).toString());
        return json;
    }

    public static class Serializer implements IIngredientSerializer<MayHarvestIngredient> {
        public static final Serializer INSTANCE = new Serializer();

        @Override
        public MayHarvestIngredient parse(FriendlyByteBuf buffer) {
            Ingredient ingredient = Ingredient.fromNetwork(buffer);
            return new MayHarvestIngredient(ingredient, parseBlock(buffer.readResourceLocation()));
        }

        @Override
        public MayHarvestIngredient parse(JsonObject json) {
            if (!json.has("ingredient")) {
                throw new JsonParseException("May Harvest ingredient must have 'ingredient' field");
            }
            if (!json.has("block")) {
                throw new JsonParseException("May Harvest ingredient must have 'block' field");
            }
            Ingredient ingredient = Ingredient.fromJson(json.get("ingredient"));
            return new MayHarvestIngredient(ingredient,
                    parseBlock(new ResourceLocation(GsonHelper.getAsString(json, "block"))));
        }

        @Override
        public void write(FriendlyByteBuf buffer, MayHarvestIngredient ingredient) {
            ingredient.ingredient.toNetwork(buffer);
            buffer.writeResourceLocation(BuiltInRegistries.BLOCK.getKey(ingredient.block));
        }

        private static Block parseBlock(ResourceLocation id) {
            return BuiltInRegistries.BLOCK.getOptional(id)
                    .orElseThrow(() -> new JsonParseException("Unknown block '" + id + "'"));
        }
    }
}
