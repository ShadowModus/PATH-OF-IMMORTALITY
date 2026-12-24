package ru.pathofimmortality;
import net.minecraftforge.fml.common.Mod; import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext; import ru.pathofimmortality.network.CultivationNetwork; import ru.pathofimmortality.registry.ModBlocks; import ru.pathofimmortality.registry.ModEntities; import ru.pathofimmortality.registry.ModItems;
@Mod(PathOfImmortality.MOD_ID)
public class PathOfImmortality {
 public static final String MOD_ID="pathofimmortality";
 public PathOfImmortality(){ ModBlocks.BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus()); ModItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus()); ModEntities.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus()); CultivationNetwork.register(); }
}