package ru.pathofimmortality.world;

import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import ru.pathofimmortality.PathOfImmortality;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Очередь строительства древних владений. Стройка идёт вне ChunkEvent.Load,
 * по одной руине и небольшими порциями, см. RuinBuildJob.
 */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientRuinGenerator {
    private AncientRuinGenerator() { }

    private static final Queue<RuinBuildJob> PENDING_RUINS = new ArrayDeque<>();
    private static final Set<String> PENDING_KEYS = new HashSet<>();
    /** Ошибка шаблона не должна запускать бесконечные попытки каждый тик. */
    private static final Set<String> FAILED_KEYS = new HashSet<>();

    /**
     * Стройка начинается, когда игрок рядом. Проверки раз в две секунды достаточно,
     * а отдельная реакция на загрузку каждого чанка не нужна.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.ticksExisted % 40 != 0) return;
        if (!(event.player.world instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.player.world;
        if (!world.getDimensionKey().equals(World.OVERWORLD)) return;
        AncientSectWorldData data = AncientSectWorldData.get(world);
        double px = event.player.getPosX(), pz = event.player.getPosZ();
        for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
            if (sect.isGenerated()) continue;
            double dx = px - sect.x, dz = pz - sect.z;
            if (dx * dx + dz * dz <= 192.0D * 192.0D) enqueue(world, data, sect);
        }
    }

    static void enqueue(ServerWorld world, AncientSectWorldData data,
                        AncientSectWorldData.AncientSectRecord sect) {
        if (sect.isGenerated() || FAILED_KEYS.contains(sect.id)) return;
        if (PENDING_KEYS.add(sect.id)) PENDING_RUINS.add(new RuinBuildJob(world, data, sect));
    }

    static void markFailed(String sectId) {
        FAILED_KEYS.add(sectId);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_RUINS.isEmpty()) return;
        // Крутим очередь по кругу: если одна руина ждёт повторного поиска,
        // она не должна блокировать строительство остальных трёх.
        RuinBuildJob job = PENDING_RUINS.poll();
        if (job == null) return;
        if (job.sect.isGenerated() || job.tick()) {
            PENDING_KEYS.remove(job.sect.id);
        } else {
            PENDING_RUINS.add(job);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(FMLServerStoppedEvent event) {
        PENDING_RUINS.clear();
        PENDING_KEYS.clear();
        FAILED_KEYS.clear();
    }
}
