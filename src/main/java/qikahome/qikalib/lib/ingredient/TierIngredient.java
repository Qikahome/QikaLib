package qikahome.qikalib.lib.ingredient;

import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import qikahome.qikalib.QikaLib;

/**
 * 按工具等级筛选的原料（1.21.1+）。
 *
 * <p>1.21.1 没有 {@code TierSortingRegistry}，{@code Tier} 之间也不能比较高低，所以改用「示例方块」
 * 表达需求：物品的 tier 必须能掉落 {@code block}，即该方块不在 {@code tier.getIncorrectBlocksForDrops()} 里。
 * 需要钻石级就写只被高等级工具收录的方块（如 {@code minecraft:obsidian}）。
 *
 * <p>{@code block} 必须是已注册的方块，否则解析期直接报错。
 */
public class TierIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = ResourceLocation.parse("qikalib:tier");

    /** 方块 id：解析时校验存在性，序列化时写回注册名。 */
    private static final Codec<Block> BLOCK_CODEC = ResourceLocation.CODEC.flatXmap(
            id -> BuiltInRegistries.BLOCK.getOptional(id)
                    .<DataResult<Block>>map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown block '" + id + "'")),
            block -> DataResult.success(BuiltInRegistries.BLOCK.getKey(block)));

    public static final MapCodec<TierIngredient> CODEC = RecordCodecBuilder.mapCodec(
            v -> v.group(
                    getIngredientField(),
                    BLOCK_CODEC.fieldOf("block").forGetter(i -> i.block))
                    .apply(v, TierIngredient::new));
    public static final DeferredHolder<IngredientType<?>, IngredientType<TierIngredient>> TYPE = QikaLib.INGREDIENT_TYPES
            .register(ID.getPath(), () -> new IngredientType<>(CODEC));

    private final Block block;

    public TierIngredient(Ingredient ingredient, Block block) {
        super(ingredient, false);
        this.block = block;
    }

    /** 物品的 tier 不把该方块列为"掉落不正确"即通过。 */
    private static boolean testTier(ItemStack stack, BlockState state) {
        return stack.getItem() instanceof TieredItem tiered
                && !state.is(tiered.getTier().getIncorrectBlocksForDrops());
    }

    @Override
    public Stream<ItemStack> getItems() {
        BlockState state = block.defaultBlockState();
        return super.getItems().filter(stack -> testTier(stack, state));
    }

    @Override
    public boolean test(ItemStack stack) {
        return super.test(stack) && testTier(stack, block.defaultBlockState());
    }

    @Override
    public IngredientType<?> getType() {
        return TYPE.get();
    }

    public static void register() {
    }
}
