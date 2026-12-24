package ru.pathofimmortality.registry;

import net.minecraft.item.IItemTier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.SwordItem;
import net.minecraft.item.crafting.Ingredient;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.item.MeridianRecoveryPillItem;
import ru.pathofimmortality.item.QiConsumableItem;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PathOfImmortality.MOD_ID);

    public static final RegistryObject<Item> SPIRIT_STONE = ITEMS.register("spirit_stone",
            () -> new QiConsumableItem(new Item.Properties().group(ItemGroup.MISC).maxStackSize(64), 50));
    public static final RegistryObject<Item> QI_PILL = ITEMS.register("qi_pill",
            () -> new QiConsumableItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(16), 150));
    public static final RegistryObject<Item> MERIDIAN_PILL = ITEMS.register("meridian_pill",
            () -> new MeridianRecoveryPillItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(8)));

    /** Первый образец полноценного оружия Пути Бессмертного. */
    public static final RegistryObject<Item> AZURE_WIND_SWORD = ITEMS.register("azure_wind_sword",
            () -> new SwordItem(new IItemTier() {
                @Override public int getMaxUses() { return 780; }
                @Override public float getEfficiency() { return 8.0F; }
                @Override public float getAttackDamage() { return 3.0F; }
                @Override public int getHarvestLevel() { return 2; }
                @Override public int getEnchantability() { return 18; }
                @Override public Ingredient getRepairMaterial() {
                    return Ingredient.fromItems(SPIRIT_STONE.get());
                }
            }, 3, -2.4F, new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
}
