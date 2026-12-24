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

    public static final RegistryObject<Item> AZURE_WIND_SWORD = ITEMS.register("azure_wind_sword",
            () -> new SwordItem(createTier(780, 8.0F, 3.0F, 2, 18),
                    3, -2.4F, new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

    /** Длинное оружие для культиваторов, предпочитающих держать противника на расстоянии. */
    public static final RegistryObject<Item> JADE_CLOUD_SPEAR = ITEMS.register("jade_cloud_spear",
            () -> new SwordItem(createTier(920, 7.0F, 3.5F, 2, 16),
                    1.5F, -2.8F, new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

    /** Лёгкое оружие Пути Духа: веер с нефритовыми рёбрами. */
    public static final RegistryObject<Item> JADE_SPIRIT_FAN = ITEMS.register("jade_spirit_fan",
            () -> new SwordItem(createTier(620, 6.0F, 2.0F, 1, 22),
                    0.5F, -1.8F, new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

    /** Посох для практиков духовных искусств и поддерживающих техник. */
    public static final RegistryObject<Item> CELESTIAL_QI_STAFF = ITEMS.register("celestial_qi_staff",
            () -> new SwordItem(createTier(700, 7.0F, 2.5F, 1, 20),
                    0.5F, -2.2F, new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

    private static IItemTier createTier(final int durability, final float efficiency,
                                        final float damage, final int harvest, final int enchantability) {
        return new IItemTier() {
            @Override public int getMaxUses() { return durability; }
            @Override public float getEfficiency() { return efficiency; }
            @Override public float getAttackDamage() { return damage; }
            @Override public int getHarvestLevel() { return harvest; }
            @Override public int getEnchantability() { return enchantability; }
            @Override public Ingredient getRepairMaterial() {
                return Ingredient.fromItems(SPIRIT_STONE.get());
            }
        };
    }
}
