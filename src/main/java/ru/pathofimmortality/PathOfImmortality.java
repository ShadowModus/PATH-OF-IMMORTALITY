package ru.pathofimmortality;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import ru.pathofimmortality.client.ClientSetup;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.registry.ModEntities;
import ru.pathofimmortality.registry.ModItems;

@Mod(PathOfImmortality.MOD_ID)
public class PathOfImmortality {
    public static final String MOD_ID = "pathofimmortality";

    public PathOfImmortality() {
        ModItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModEntities.ENTITIES.register(FMLJavaModLoadingContext.get().getModEventBus());
        CultivationNetwork.register();

        // Keep client-only classes off the dedicated-server classloading path.
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ClientSetup::register);
    }
}
