package ru.pathofimmortality.registry;

import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.item.MeridianRecoveryPillItem;
import ru.pathofimmortality.item.QiConsumableItem;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, PathOfImmortality.MOD_ID);
    public static final RegistryObject<Item> SPIRIT_STONE = ITEMS.register("spirit_stone", () -> new QiConsumableItem(new Item.Properties().group(ItemGroup.MISC).maxStackSize(64), 50));
    public static final RegistryObject<Item> QI_PILL = ITEMS.register("qi_pill", () -> new QiConsumableItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(16), 150));
    public static final RegistryObject<Item> MERIDIAN_PILL = ITEMS.register("meridian_pill", () -> new MeridianRecoveryPillItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(8)));
}
