package ru.pathofimmortality.world;

import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import ru.pathofimmortality.PathOfImmortality;

/** Создаёт исторические записи один раз и сохраняет их между запусками мира. */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientSectEvents {
    private AncientSectEvents() { }

    /** Проверяем места руин сразу при запуске, чтобы /poi ruins не показывала океан. */
    @SubscribeEvent
    public static void onServerStarted(FMLServerStartedEvent event) {
        ServerWorld overworld = event.getServer().getWorld(World.OVERWORLD);
        if (overworld != null) AncientSectWorldData.get(overworld);
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.getWorld();
        if (world.getDimensionKey() != World.OVERWORLD) return;
        world.getSavedData().getOrCreate(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSpawnPoint()),
                AncientSectWorldData.DATA_NAME);
    }
}
