package qikahome.qikalib.lib.ingredient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.Ingredient;
import qikahome.qikalib.QikaLib;

/**
 * 按工具等级筛选的原料：物品自身的 tier 不低于 {@code tier} 即通过。
 *
 * <p>Fabric 没有 Forge 的 {@code TierSortingRegistry}，这里用原版 {@link Tier#getLevel()}
 * 比较，因此只支持原版 {@link Tiers}（JSON 里写 {@code "tier": "iron"}）。
 */
public class TierIngredient extends SelfHandlingIngredient {
    public static final ResourceLocation ID = new ResourceLocation(QikaLib.MODID, "tier");

    private final Tier tier;

    public TierIngredient(Ingredient ingredient, Tier tier) {
        super(ingredient, false);
        this.tier = tier;
    }

    protected boolean testTier(@Nullable Tier testTier) {
        return testTier != null && testTier.getLevel() >= tier.getLevel();
    }

    @Override
    public ItemStack[] getItems() {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : super.getItems()) {
            if (!stack.isEmpty() && stack.getItem() instanceof TieredItem tiered && testTier(tiered.getTier()))
                items.add(stack);
        }
        return items.toArray(ItemStack[]::new);
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        return stack != null
                && super.test(stack)
                && stack.getItem() instanceof TieredItem tiered
                && testTier(tiered.getTier());
    }

    @Override
    public CustomIngredientSerializer<TierIngredient> getSerializer() {
        return Serializer.INSTANCE;
    }

    public static class Serializer implements CustomIngredientSerializer<TierIngredient> {
        public static final Serializer INSTANCE = new Serializer(ID);

        private final ResourceLocation id;

        public Serializer(ResourceLocation id) {
            this.id = id;
        }

        @Override
        public ResourceLocation getIdentifier() {
            return id;
        }

        @Override
        public TierIngredient read(FriendlyByteBuf buffer) {
            Ingredient ingredient = Ingredient.fromNetwork(buffer);
            Tier tier = parseTier(buffer.readUtf());
            return new TierIngredient(ingredient, tier);
        }

        @Override
        public TierIngredient read(JsonObject json) {
            if (!json.has("ingredient")) {
                throw new JsonParseException("Tier ingredient must have 'ingredient' field");
            }
            if (!json.has("tier")) {
                throw new JsonParseException("Tier ingredient must have 'tier' field");
            }

            Tier tier = parseTier(GsonHelper.getAsString(json, "tier"));
            Ingredient ingredient = json.has("remainder_override")
                    ? RemainderOverrideIngredient.Serializer.INSTANCE.read(json).toVanilla()
                    : Ingredient.fromJson(json.get("ingredient"));
            return new TierIngredient(ingredient, tier);
        }

        @Override
        public void write(FriendlyByteBuf buffer, TierIngredient ingredient) {
            ingredient.ingredient.toNetwork(buffer);
            buffer.writeUtf(tierName(ingredient.tier));
        }

        @Override
        public void write(JsonObject json, TierIngredient ingredient) {
            json.add("ingredient", ingredient.ingredient.toJson());
            json.addProperty("tier", tierName(ingredient.tier));
        }

        private static Tier parseTier(String name) {
            try {
                return Tiers.valueOf(name.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new JsonParseException("Unknown tier: " + name);
            }
        }

        private static String tierName(Tier tier) {
            return tier instanceof Tiers vanilla ? vanilla.name().toLowerCase(Locale.ROOT) : String.valueOf(tier);
        }
    }
}
