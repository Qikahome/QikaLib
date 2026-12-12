package qikahome.qikalib.lib.ingredient;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import qikahome.qikalib.QikaLib;

/**
 * 按「示例方块」筛选：物品必须真的能采集该方块（{@code isCorrectToolForDrops}）。
 *
 * <p>与 {@code qikalib:tier} 的区别：tier 只排除 tier 的 incorrect 标签里提到的方块，
 * 本类要求工具确实能挖下该方块并掉落（例如镐子对泥土不通过）。
 *
 * <p>{@code block} 必须是已注册的方块，否则解析期直接报错。
 */
public class MayHarvestIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(QikaLib.MODID, "may_harvest");

    /** 方块 id：解析时校验存在性，序列化时写回注册名。 */
    private static final Codec<Block> BLOCK_CODEC = ResourceLocation.CODEC.flatXmap(
            id -> BuiltInRegistries.BLOCK.getOptional(id)
                    .<DataResult<Block>>map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown block '" + id + "'")),
            block -> DataResult.success(BuiltInRegistries.BLOCK.getKey(block)));

    public static final MapCodec<MayHarvestIngredient> CODEC = RecordCodecBuilder.mapCodec(
            v -> v.group(
                    getIngredientField(),
                    BLOCK_CODEC.fieldOf("block").forGetter(i -> i.block))
                    .apply(v, MayHarvestIngredient::new));
    public static final CustomIngredientSerializer<MayHarvestIngredient> SERIALIZER = new SimpleIngredientSerializer<>(
            ID, CODEC);

    private final Block block;

    public MayHarvestIngredient(Ingredient ingredient, Block block) {
        super(ingredient, false);
        this.block = block;
    }

    @Override
    public List<ItemStack> getMatchingStacks() {
        return super.getMatchingStacks().stream()
                .filter(stack -> stack.isCorrectToolForDrops(block.defaultBlockState()))
                .toList();
    }

    @Override
    public boolean test(ItemStack stack) {
        return super.test(stack) && stack.isCorrectToolForDrops(block.defaultBlockState());
    }

    @Override
    public CustomIngredientSerializer<MayHarvestIngredient> getSerializer() {
        return SERIALIZER;
    }
}
