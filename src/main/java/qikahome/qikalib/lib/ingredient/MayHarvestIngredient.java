package qikahome.qikalib.lib.ingredient;

import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import qikahome.qikalib.QikaLib;

/**
 * 按「示例方块」筛选：物品必须真的能采集该方块（{@code isCorrectToolForDrops}）。
 *
 * <p>与 {@code qikalib:tier} 的区别：tier 只排除工具规则里明确否认掉落的方块，
 * 本类要求工具确实能挖下该方块并掉落（例如镐子对泥土不通过）。
 *
 * <p>{@code block} 必须是已注册的方块，否则解析期直接报错。
 */
public class MayHarvestIngredient extends SelfHandlingIngredient {
    public static final Identifier ID = Identifier.parse("qikalib:may_harvest");

    /** 方块 id：解析时校验存在性，序列化时写回注册名。 */
    private static final Codec<Block> BLOCK_CODEC = Identifier.CODEC.flatXmap(
            id -> BuiltInRegistries.BLOCK.getOptional(id)
                    .<DataResult<Block>>map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown block '" + id + "'")),
            block -> DataResult.success(BuiltInRegistries.BLOCK.getKey(block)));

    public static final MapCodec<MayHarvestIngredient> CODEC = RecordCodecBuilder.mapCodec(
            v -> v.group(
                    getIngredientField(),
                    BLOCK_CODEC.fieldOf("block").forGetter(i -> i.block))
                    .apply(v, MayHarvestIngredient::new));
    public static final DeferredHolder<IngredientType<?>, IngredientType<MayHarvestIngredient>> TYPE = QikaLib.INGREDIENT_TYPES
            .register(ID.getPath(), () -> new IngredientType<>(CODEC));

    private final Block block;

    public MayHarvestIngredient(Ingredient ingredient, Block block) {
        super(ingredient, false);
        this.block = block;
    }

    @Override
    public Stream<Holder<Item>> items() {
        return ingredient.items()
                .filter(holder -> new ItemStack(holder.value()).isCorrectToolForDrops(block.defaultBlockState()));
    }

    @Override
    public boolean test(ItemStack stack) {
        return super.test(stack) && stack.isCorrectToolForDrops(block.defaultBlockState());
    }

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }

    public static void register() {
    }
}
