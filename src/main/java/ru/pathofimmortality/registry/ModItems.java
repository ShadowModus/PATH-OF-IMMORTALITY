package ru.pathofimmortality.registry;
import net.minecraft.item.BlockItem; import net.minecraft.item.IItemTier; import net.minecraft.item.Item; import net.minecraft.item.ItemGroup; import net.minecraft.item.SwordItem; import net.minecraft.item.crafting.Ingredient;
import net.minecraftforge.fml.RegistryObject; import net.minecraftforge.registries.DeferredRegister; import net.minecraftforge.registries.ForgeRegistries; import ru.pathofimmortality.PathOfImmortality; import ru.pathofimmortality.item.MeridianRecoveryPillItem; import ru.pathofimmortality.item.QiConsumableItem;
public class ModItems {
 public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,PathOfImmortality.MOD_ID);
 public static final RegistryObject<Item> SPIRIT_STONE=ITEMS.register("spirit_stone",()->new QiConsumableItem(new Item.Properties().group(ItemGroup.MISC).maxStackSize(64),50));
 public static final RegistryObject<Item> QI_PILL=ITEMS.register("qi_pill",()->new QiConsumableItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(16),150));
 public static final RegistryObject<Item> MERIDIAN_PILL=ITEMS.register("meridian_pill",()->new MeridianRecoveryPillItem(new Item.Properties().group(ItemGroup.BREWING).maxStackSize(8)));
 public static final RegistryObject<Item> AZURE_WIND_SWORD=ITEMS.register("azure_wind_sword",()->new SwordItem(createTier(780,8.0F,3.0F,2,18),3,-2.4F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> JADE_CLOUD_SPEAR=ITEMS.register("jade_cloud_spear",()->new SwordItem(createTier(920,7.0F,3.5F,2,16),2,-2.8F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> JADE_SPIRIT_FAN=ITEMS.register("jade_spirit_fan",()->new SwordItem(createTier(620,6.0F,2.0F,1,22),1,-1.8F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> CELESTIAL_QI_STAFF=ITEMS.register("celestial_qi_staff",()->new SwordItem(createTier(700,7.0F,2.5F,1,20),1,-2.2F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

 // Expanded xianxia arsenal.
 public static final RegistryObject<Item> CRIMSON_LOTUS_DAGGER=ITEMS.register("crimson_lotus_dagger",()->new SwordItem(createTier(540,6.0F,2.0F,1,18),1,-1.6F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> THUNDER_HALBERD=ITEMS.register("thunder_halberd",()->new SwordItem(createTier(980,7.5F,4.0F,2,14),3,-3.1F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> VOID_CHAIN_BLADE=ITEMS.register("void_chain_blade",()->new SwordItem(createTier(760,6.5F,3.0F,2,20),2,-2.5F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> MOUNTAINBREAKER_AXE=ITEMS.register("mountainbreaker_axe",()->new SwordItem(createTier(1100,5.5F,5.0F,2,10),4,-3.2F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> STARFALL_HAMMER=ITEMS.register("starfall_hammer",()->new SwordItem(createTier(1250,5.0F,5.5F,3,12),5,-3.4F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> MOONLIGHT_UMBRELLA=ITEMS.register("moonlight_umbrella",()->new SwordItem(createTier(680,6.5F,2.5F,1,24),1,-2.0F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> TWIN_SERPENT_BLADES=ITEMS.register("twin_serpent_blades",()->new SwordItem(createTier(720,7.0F,2.8F,2,22),2,-2.0F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));
 public static final RegistryObject<Item> SPIRITUAL_RIBBON=ITEMS.register("spiritual_ribbon",()->new SwordItem(createTier(600,6.0F,2.2F,1,26),1,-1.9F,new Item.Properties().group(ItemGroup.COMBAT).maxStackSize(1)));

 public static final RegistryObject<Item> CELESTIAL_JADE_BRICKS=ITEMS.register("celestial_jade_bricks",()->new BlockItem(ModBlocks.CELESTIAL_JADE_BRICKS.get(),new Item.Properties().group(ItemGroup.BUILDING_BLOCKS)));
 public static final RegistryObject<Item> ANCIENT_RUNE_STONE=ITEMS.register("ancient_rune_stone",()->new BlockItem(ModBlocks.ANCIENT_RUNE_STONE.get(),new Item.Properties().group(ItemGroup.BUILDING_BLOCKS)));
 public static final RegistryObject<Item> SPIRIT_ALTAR=ITEMS.register("spirit_altar",()->new BlockItem(ModBlocks.SPIRIT_ALTAR.get(),new Item.Properties().group(ItemGroup.DECORATIONS)));
 public static final RegistryObject<Item> JADE_SLAB=ITEMS.register("jade_slab",()->new BlockItem(ModBlocks.JADE_SLAB.get(),new Item.Properties().group(ItemGroup.BUILDING_BLOCKS)));
 private static IItemTier createTier(final int durability,final float efficiency,final float damage,final int harvest,final int enchantability){return new IItemTier(){
  @Override public int getMaxUses(){return durability;} @Override public float getEfficiency(){return efficiency;} @Override public float getAttackDamage(){return damage;} @Override public int getHarvestLevel(){return harvest;} @Override public int getEnchantability(){return enchantability;}
  @Override public Ingredient getRepairMaterial(){return Ingredient.fromItems(SPIRIT_STONE.get());}
 };}
}