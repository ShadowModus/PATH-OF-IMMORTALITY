package ru.pathofimmortality.world;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityClassification;
import net.minecraft.util.registry.Registry;
import net.minecraft.world.biome.Biome;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.entity.AncientGuardianEntity;
import ru.pathofimmortality.registry.ModBlocks;

import java.util.Arrays;
import java.util.List;

/**
 * Проверка для CI: запускается только с -Dpoi.selftest=true. Строит все руины
 * на выделенном сервере, проверяет их и останавливает сервер.
 */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class RuinSelfTest {
    private static final Logger LOGGER = LogManager.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("poi.selftest");
    private static int ticks, failures, doneAt;
    private static long lastEnd, slowest;

    private RuinSelfTest() { }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (!ENABLED) return;
        if (event.phase != TickEvent.Phase.END) return;
        // Интервал между концами тиков: в норме 50 мс, всё сверх этого - задержка.
        long now = System.nanoTime();
        long interval = lastEnd == 0 ? 0 : now - lastEnd;
        lastEnd = now;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ServerWorld world = server.getWorld(World.OVERWORLD);
        AncientSectWorldData data = world.getSavedData().getOrCreate(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSpawnPoint()),
                AncientSectWorldData.DATA_NAME);
        ticks++;
        if (ticks == 20) {
            checkSpawns(world);
            moveIntoOcean(world, data);
        }
        // Перенесённая руина заканчивает задание, поэтому ставим в очередь повторно.
        if (ticks >= 20 && ticks % 20 == 0) {
            for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
                AncientRuinGenerator.enqueue(world, data, sect);
            }
        }
        if (ticks > 20 && doneAt == 0) slowest = Math.max(slowest, interval);
        boolean all = data.getSects().stream().allMatch(AncientSectWorldData.AncientSectRecord::isGenerated);
        if (ticks > 20 && all && doneAt == 0) doneAt = ticks;
        boolean timeout = ticks > 24000;
        if ((doneAt > 0 && ticks == doneAt + 40) || (timeout && doneAt == 0)) {
            check("all four ruins generated", all);
            for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
                if (sect.isGenerated()) verify(world, sect);
            }
            LOGGER.info("POI-SELFTEST ticks={} slowestTickMs={}", doneAt - 20, slowest / 1_000_000L);
            LOGGER.info("POI-SELFTEST {}", failures == 0 ? "PASS" : "FAIL (" + failures + ")");
            server.initiateShutdown(false);
        }
    }

    /** Повторяет жалобу игрока: координаты секты оказались в океане. */
    private static void moveIntoOcean(ServerWorld world, AncientSectWorldData data) {
        // Первая секта: координаты ещё не проверялись (старый мир).
        // Вторая: уже проверены, но площадку не удалось найти при стройке.
        for (int i = 0; i < 2; i++) {
            AncientSectWorldData.AncientSectRecord sect = data.getSects().get(i);
            BlockPos ocean = findOcean(world, sect.x, sect.z);
            check(sect.id + " test ocean found", ocean != null);
            if (ocean == null) continue;
            LOGGER.info("POI-SELFTEST {} moved into ocean at {}", sect.id, ocean);
            data.forcePosition(sect, ocean, i == 1);
            if (i == 0) {
                long start = System.nanoTime();
                data.ensureLandSites(world);
                LOGGER.info("POI-SELFTEST land search took {} ms", (System.nanoTime() - start) / 1_000_000L);
                check(sect.id + " moved to land at once", RuinSiteFinder.isGoodSite(world, sect.x, sect.z));
                LOGGER.info("POI-SELFTEST {} now at {}", sect.id, sect.getPosition());
            }
        }
    }

    private static BlockPos findOcean(ServerWorld world, int originX, int originZ) {
        for (int ring = 0; ring < 200; ring++) {
            for (int i = -ring; i <= ring; i++) {
                int[][] points = {{i, -ring}, {i, ring}, {-ring, i}, {ring, i}};
                for (int[] p : points) {
                    int x = originX + p[0] * 128, z = originZ + p[1] * 128;
                    boolean ocean = true;
                    for (int dx = -160; dx <= 160 && ocean; dx += 80) {
                        for (int dz = -160; dz <= 160 && ocean; dz += 80) {
                            ocean = RuinSiteFinder.category(world, x + dx, z + dz) == Biome.Category.OCEAN;
                        }
                    }
                    if (ocean) return new BlockPos(x, 64, z);
                }
            }
        }
        return null;
    }

    private static void checkSpawns(ServerWorld world) {
        long vanilla = world.func_241828_r().getRegistry(Registry.BIOME_KEY).stream()
                .flatMap(biome -> biome.getMobSpawnInfo().getSpawners(EntityClassification.MONSTER).stream())
                .filter(spawner -> "minecraft".equals(spawner.type.getRegistryName().getNamespace()))
                .count();
        check("no vanilla monsters in biome spawn lists (" + vanilla + ")", vanilla == 0);
    }

    private static void verify(ServerWorld world, AncientSectWorldData.AncientSectRecord sect) {
        String id = sect.id;
        BlockPos c = sect.getPosition();
        for (int x = (c.getX() - 55) >> 4; x <= (c.getX() + 55) >> 4; x++) {
            for (int z = (c.getZ() - 55) >> 4; z <= (c.getZ() + 55) >> 4; z++) world.getChunk(x, z);
        }
        // Пол должен соответствовать местности вокруг, а не уходить под землю.
        int[] around = new int[16];
        for (int i = 0; i < around.length; i++) {
            double angle = i * Math.PI / 8;
            int x = c.getX() + (int) (Math.cos(angle) * 48);
            int z = c.getZ() + (int) (Math.sin(angle) * 48);
            world.getChunk(x >> 4, z >> 4);
            around[i] = world.getHeight(Heightmap.Type.OCEAN_FLOOR, x, z);
        }
        Arrays.sort(around);
        LOGGER.info("POI-SELFTEST {} floor y={}, ground around: min={} median={} max={}",
                id, c.getY(), around[0], around[8], around[15]);
        check(id + " floor matches terrain", c.getY() >= around[0] - 8 && c.getY() <= around[15] + 8);
        check(id + " is not in the ocean", RuinSiteFinder.category(world, c.getX(), c.getZ()) != Biome.Category.OCEAN);
        List<RuinTemplate.Entry> blocks = RuinTemplate.load(id);
        int same = 0;
        for (RuinTemplate.Entry e : blocks) {
            BlockPos pos = c.add(e.x - RuinBuildJob.RADIUS, e.y + RuinBuildJob.TEMPLATE_BOTTOM,
                    e.z - RuinBuildJob.RADIUS);
            if (world.getBlockState(pos).getBlock() == e.state.getBlock()) same++;
        }
        LOGGER.info("POI-SELFTEST {} at {}: {}/{} template blocks in place", id, c, same, blocks.size());
        check(id + " template >= 99%", same >= blocks.size() * 0.99);
        check(id + " surface chest", hasLoot(world, c.add("void_keepers".equals(id) ? 16 : -16, 0, 0)));
        check(id + " hidden chest", hasLoot(world, c.add(2, -2, 2)));
        check(id + " entrance ladder", world.getBlockState(c.add(-10, -1, 0)).getBlock() == Blocks.LADDER);
        BlockPos vault = c.add(0, -54, 0);
        check(id + " altar", world.getBlockState(vault).getBlock() == ModBlocks.SPIRIT_ALTAR.get());
        for (BlockPos rune : new BlockPos[]{vault.add(0, 8, -9), vault.add(9, 8, 0),
                vault.add(0, 8, 9), vault.add(-9, 8, 0)}) {
            check(id + " rune " + rune, world.getBlockState(rune).getBlock() == ModBlocks.ANCIENT_RUNE_STONE.get());
        }
        int dungeonChests = 0;
        for (TileEntity tile : world.loadedTileEntityList) {
            BlockPos p = tile.getPos();
            if (tile instanceof ChestTileEntity && p.getY() < c.getY() - 8
                    && Math.abs(p.getX() - c.getX()) <= 14 && Math.abs(p.getZ() - c.getZ()) <= 14
                    && !((ChestTileEntity) tile).isEmpty()) dungeonChests++;
        }
        LOGGER.info("POI-SELFTEST {} dungeon chests with loot: {}", id, dungeonChests);
        check(id + " dungeon loot", dungeonChests > 0);
        int guardians = world.getEntitiesWithinAABB(AncientGuardianEntity.class,
                new AxisAlignedBB(c.add(-16, -57, -16), c.add(17, 18, 17)), g -> g.isAlive()).size();
        LOGGER.info("POI-SELFTEST {} guardians: {}", id, guardians);
        check(id + " exactly one guardian", guardians == 1);
    }

    private static boolean hasLoot(ServerWorld world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof ChestTileEntity && !((ChestTileEntity) tile).isEmpty();
    }

    private static void check(String name, boolean ok) {
        if (!ok) {
            failures++;
            LOGGER.error("POI-SELFTEST check failed: {}", name);
        }
    }
}
