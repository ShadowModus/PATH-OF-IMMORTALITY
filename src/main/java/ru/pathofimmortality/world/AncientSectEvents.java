package ru.pathofimmortality.world;

import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;

/** Создаёт исторические записи один раз и сохраняет их между запусками мира. */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientSectEvents {
    private AncientSectEvents() { }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.getWorld();
        if (world.dimension() != World.OVERWORLD) return;
        world.getDataStorage().computeIfAbsent(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSharedSpawnPos()),
                AncientSectWorldData.DATA_NAME);
    }
}
