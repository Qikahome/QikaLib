package qikahome.qikalib.lib.ingredient;

import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import qikahome.qikalib.QikaLib;

/**
 * 按工具等级筛选的原料（26.x）。
 *
 * <p>26.x 已经没有 {@code Tier} / {@code TieredItem}，工具等级体现在 {@code minecraft:tool} 组件的
 * 规则里（{@code correct_for_drops}）。这里用「示例方块」表达需求：物品的工具规则必须不否认该方块
 * 掉落，也就是该方块不在原 tier 的 {@code getIncorrectBlocksForDrops()} 里。
 *
 * <p>{@code block} 必须是已注册的方块，否则解析期直接报错。
 */
public class TierIngredient extends SelfHandlingIngredient {
    public static final Identifier ID = Identifier.parse("qikalib:tier");

    /** 方块 id：解析时校验存在性，序列化时写回注册名。 */
    private static final Codec<Block> BLOCK_CODEC = Identifier.CODEC.flatXmap(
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

    /**
     * 工具规则里没有明确否认该方块掉落即通过。
     *
     * <p>与 {@code Tool#isCorrectForDrops} 的区别：这里"规则没提到"算通过（即只排除 incorrect 标签），
     * 而那方法对未收录的方块返回 false。
     */
    private static boolean testTier(ItemStack stack, BlockState state) {
        Tool tool = stack.get(DataComponents.TOOL);
        if (tool == null)
            return false;
        for (Tool.Rule rule : tool.rules()) {
            if (rule.correctForDrops().isEmpty())
                continue;
            if (state.is(rule.blocks()))
                return rule.correctForDrops().get();
        }
        return true;
    }

    @Override
    public Stream<Holder<Item>> items() {
        BlockState state = block.defaultBlockState();
        return ingredient.items().filter(holder -> testTier(new ItemStack(holder.value()), state));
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
