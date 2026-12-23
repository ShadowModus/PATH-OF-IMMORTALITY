package ru.pathofimmortality;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import ru.pathofimmortality.registry.ModItems;
import ru.pathofimmortality.registry.ModEntities;
import ru.pathofimmortality.network.CultivationNetwork;
@Mod(PathOfImmortality.MOD_ID)
public class PathOfImmortality {
    public static final String MOD_ID = "pathofimmortality";
    public PathOfImmortality() { ModItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModEntities.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus()); CultivationNetwork.register(); }
}
