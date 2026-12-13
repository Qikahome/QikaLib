package qikahome.qikalib.lib.ingredient;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.fml.ModList;
import qikahome.qikalib.compat.tconstruct.TConstructCompat;

public class TierIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = new ResourceLocation("qikalib:tier");
    private final Tier tier;

    public TierIngredient(Ingredient ingredient, Tier tier) {
        super(ingredient, false);
        this.tier = tier;
    }

    /** 物品的 tier 不低于配方要求的 tier 即通过（含相等）。 */
    protected boolean testTier(Tier testTier) {
        if (testTier == null)
            return false;
        if (testTier == tier)
            return true;
        // 未注册进排序表的 tier 无法比较（getTiersLowerThan 会抛异常），直接判否
        return TierSortingRegistry.isTierSorted(testTier)
                && TierSortingRegistry.getTiersLowerThan(testTier).contains(tier);
    }

    /**
     * 判断单个物品是否符合等级要求。
     *
     * <p>TCon 的 {@code ModifiableItem} 也是 {@link TieredItem}，但 {@code getTier()} 返回的是
     * 未注册进排序表的 {@code TinkerTier.INSTANCE}，所以必须先取 TCon 的真实等级；
     * 命中后不再走原版分支。
     */
    private boolean testItem(ItemStack stack) {
        if (ModList.get().isLoaded("tconstruct")) {
            Tier toolTier = TConstructCompat.getRealTier(stack);
            if (toolTier != null)
                return testTier(toolTier);
        }
        return stack.getItem() instanceof TieredItem tiered && testTier(tiered.getTier());
    }

    @Override
    public ItemStack[] getItems() {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : super.getItems()) {
            if (!stack.isEmpty() && testItem(stack))
                items.add(stack);
        }
        return items.toArray(ItemStack[]::new);
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        return super.test(stack) && testItem(stack);
    }

    @Override
    public IIngredientSerializer<TierIngredient> getSerializer() {
        return Serializer.INSTANCE;
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.add("ingredient", ingredient.toJson());
        json.addProperty("tier", TierSortingRegistry.getName(tier).toString());
        return json;
    }

    public static class Serializer implements IIngredientSerializer<TierIngredient> {
        public static final Serializer INSTANCE = new Serializer();

        @Override
        public TierIngredient parse(FriendlyByteBuf buffer) {
            Ingredient ingredient = Ingredient.fromNetwork(buffer);
            var tier = TierSortingRegistry.byName(buffer.readResourceLocation());
            return new TierIngredient(ingredient, tier);
        }

        @Override
        public TierIngredient parse(JsonObject json) {
            if (!json.has("ingredient")) {
                throw new JsonParseException("Tier ingredient must have 'ingredient' field");
            }
            if (!json.has("tier")) {
                throw new JsonParseException("Tier ingredient must have 'tier' field");
            }
            var tier = TierSortingRegistry.byName(new ResourceLocation(GsonHelper.getAsString(json, "tier")));
            if (tier == null)
                throw new JsonParseException("Unknown tier " + GsonHelper.getAsString(json, "tier"));
            Ingredient ingredient = Ingredient.fromJson(json.get("ingredient"));
            return new TierIngredient(ingredient, tier);
        }

        @Override
        public void write(FriendlyByteBuf buffer, TierIngredient ingredient) {
            ingredient.ingredient.toNetwork(buffer);
            buffer.writeResourceLocation(TierSortingRegistry.getName(ingredient.tier));
        }
    }
}
