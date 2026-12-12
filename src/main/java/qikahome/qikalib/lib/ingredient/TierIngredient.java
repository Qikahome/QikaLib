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
        return testTier != null && (testTier == tier || TierSortingRegistry.getTiersLowerThan(testTier).contains(tier));
    }

    @Override
    public ItemStack[] getItems() {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : super.getItems()) {
            ModList modList = ModList.get();
            if (stack.getItem() instanceof TieredItem tiered && testTier(tiered.getTier()))
                items.add(stack);
            else if (modList.isLoaded("tconstruct")) {
                var toolTier = TConstructCompat.getRealTier(stack);
                if (testTier(toolTier))
                    items.add(stack);
            }
        }
        return items.toArray(ItemStack[]::new);
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        if (super.test(stack)) {
            ModList modList = ModList.get();
            if (stack.getItem() instanceof TieredItem tiered && testTier(tiered.getTier()))
                return true;
            else if (modList.isLoaded("tconstruct")) {
                var toolTier = TConstructCompat.getRealTier(stack);
                if (testTier(toolTier))
                    return true;
            }
        }
        return false;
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
