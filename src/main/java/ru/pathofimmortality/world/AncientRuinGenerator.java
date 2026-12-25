package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.gen.feature.template.PlacementSettings;
import net.minecraft.world.gen.feature.template.Template;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import ru.pathofimmortality.PathOfImmortality;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

/**
 * Генератор крупных древних владений. Постройка запускается вне ChunkEvent.Load,
 * только когда все чанки её габаритов уже загружены.
 */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientRuinGenerator {
    private AncientRuinGenerator() { }

    private static final Queue<PendingRuin> PENDING_RUINS = new ArrayDeque<>();
    private static final Set<String> PENDING_KEYS = new HashSet<>();

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.getWorld();
        if (!world.getDimensionKey().equals(World.OVERWORLD)) return;

        Chunk chunk = (Chunk) event.getChunk();
        AncientSectWorldData data = world.getSavedData().getOrCreate(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSpawnPoint()),
                AncientSectWorldData.DATA_NAME);
        if (data == null) return;

        for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
            BlockPos pos = sect.getPosition();
            if (sect.isGenerated()) continue;
            if (Math.floorDiv(pos.getX(), 16) != chunk.getPos().x
                    || Math.floorDiv(pos.getZ(), 16) != chunk.getPos().z) continue;
            enqueue(world, data, sect);
        }
    }

    /**
     * Резервный запуск от присутствия игрока. Не полагаемся только на ChunkEvent.Load:
     * в уже загруженных чанках событие повторно не приходит, а координаты руин могли
     * быть получены командой после загрузки мира.
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote) return;
        if (!(event.player.world instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.player.world;
        if (!world.getDimensionKey().equals(World.OVERWORLD)) return;
        BlockPos playerPos = event.player.getPosition();
        AncientSectWorldData data = world.getSavedData().getOrCreate(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSpawnPoint()),
                AncientSectWorldData.DATA_NAME);
        for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
            if (sect.isGenerated()) continue;
            BlockPos pos = sect.getPosition();
            long dx = (long) playerPos.getX() - pos.getX();
            long dz = (long) playerPos.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= 192L * 192L) enqueue(world, data, sect);
        }
    }

    private static void enqueue(ServerWorld world, AncientSectWorldData data,
                                AncientSectWorldData.AncientSectRecord sect) {
        if (sect.isGenerated()) return;
        String key = world.getDimensionKey().getLocation() + ":" + sect.id;
        if (PENDING_KEYS.add(key)) PENDING_RUINS.add(new PendingRuin(world, data, sect, key));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_RUINS.isEmpty()) return;
        PendingRuin pending = PENDING_RUINS.poll();
        if (pending == null) return;
        try {
            if (pending.sect.isGenerated()) return;
            BlockPos pos = pending.sect.getPosition();
            BlockPos center = findBuildSite(pending.world, pos);
            buildRuin(pending.world, center, pending.sect.id);
            AncientDungeonBuilder.build(pending.world, center, pending.sect.id);
            // Сохраняем фактический центр после выбора площадки:
            // команда /poi ruins должна вести именно к готовой постройке.
            pending.sect.setGeneratedPosition(center);
            pending.sect.markGenerated();
            pending.data.markDirty();
        } finally {
            if (!PENDING_RUINS.contains(pending)) PENDING_KEYS.remove(pending.key);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(FMLServerStoppedEvent event) {
        PENDING_RUINS.clear();
        PENDING_KEYS.clear();
    }

    /** Половина ширины площадки: шаблоны 77x77, см. tools/build_ruins.py. */
    private static final int RADIUS = 38;
    /** Нижний слой шаблона относительно пола владения. */
    private static final int TEMPLATE_BOTTOM = -4;
    /** Докуда расчищаются холмы и деревья над террасой. */
    private static final int CLEAR_HEIGHT = 40;

    private static void loadBuildChunks(ServerWorld world, BlockPos center) {
        for (int cx = (center.getX() - RADIUS - 2) >> 4; cx <= (center.getX() + RADIUS + 2) >> 4; cx++) {
            for (int cz = (center.getZ() - RADIUS - 2) >> 4; cz <= (center.getZ() + RADIUS + 2) >> 4; cz++) {
                world.getChunk(cx, cz);
            }
        }
    }

    /** Высота грунта без учёта деревьев, травы и снега. Для воды возвращает уровень поверхности. */
    private static int groundHeight(ServerWorld world, int x, int z) {
        BlockPos.Mutable pos = new BlockPos.Mutable(x,
                world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (pos.getY() > 1) {
            BlockState below = world.getBlockState(pos.down());
            if (!below.getFluidState().isEmpty()) break;
            if (below.getMaterial().blocksMovement()
                    && !below.isIn(BlockTags.LOGS) && !below.isIn(BlockTags.LEAVES)) break;
            pos.move(Direction.DOWN);
        }
        return pos.getY();
    }

    /**
     * Из нескольких точек рядом выбирает самую ровную и сухую. Высота пола - медиана
     * рельефа, чтобы терраса не зависала в воздухе и не тонула в склоне.
     */
    private static BlockPos findBuildSite(ServerWorld world, BlockPos origin) {
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int dx = -32; dx <= 32; dx += 32) {
            for (int dz = -32; dz <= 32; dz += 32) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                loadBuildChunks(world, new BlockPos(x, 0, z));
                int[] heights = new int[225];
                int wet = 0;
                int count = 0;
                for (int sx = -35; sx <= 35; sx += 5) {
                    for (int sz = -35; sz <= 35; sz += 5) {
                        int y = groundHeight(world, x + sx, z + sz);
                        if (!world.getBlockState(new BlockPos(x + sx, y - 1, z + sz)).getFluidState().isEmpty()) wet++;
                        heights[count++] = y;
                    }
                }
                Arrays.sort(heights);
                int spread = heights[202] - heights[22];
                int score = spread * 10 + wet * 4 + (Math.abs(dx) + Math.abs(dz)) / 16;
                if (score < bestScore) {
                    bestScore = score;
                    // Не ниже 53: под руиной должны поместиться три яруса подземелья.
                    int y = Math.max(53, Math.min(200, heights[112]));
                    best = new BlockPos(x, y, z);
                }
                if (dx == 0 && dz == 0 && spread <= 3 && wet == 0) return best;
            }
        }
        return best;
    }

    private static final class PendingRuin {
        private final ServerWorld world;
        private final AncientSectWorldData data;
        private final AncientSectWorldData.AncientSectRecord sect;
        private final String key;
        private PendingRuin(ServerWorld world, AncientSectWorldData data,
                            AncientSectWorldData.AncientSectRecord sect, String key) {
            this.world = world; this.data = data; this.sect = sect; this.key = key;
        }
    }

    private static void buildRuin(ServerWorld world, BlockPos center, String id) {
        ResourceLocation name = new ResourceLocation(PathOfImmortality.MOD_ID, "ruin_" + id);
        Template template = world.getStructureTemplateManager().getTemplate(name);
        if (template == null) throw new IllegalStateException("Missing ruin template " + name);
        BlockPos origin = center.add(-RADIUS, TEMPLATE_BOTTOM, -RADIUS);
        Random random = new Random(world.getSeed() ^ id.hashCode());
        clearSite(world, center);
        template.func_237152_b_(world, origin, new PlacementSettings(), random);
        buildFoundation(world, center, id, random);
    }

    /** Убирает только то, что мешает: пустые блоки не переписываются, поэтому это быстро. */
    private static void clearSite(ServerWorld world, BlockPos center) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (2 * RADIUS - Math.abs(dx) - Math.abs(dz) < 10) continue;
                for (int dy = CLEAR_HEIGHT; dy >= 0; dy--) {
                    pos.setPos(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!world.isAirBlock(pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2 | 16);
                }
            }
        }
    }

    /** Продолжает основание террасы вниз до грунта, расширяя его уступами к подножию. */
    private static void buildFoundation(ServerWorld world, BlockPos center, String id, Random random) {
        BlockState main = "heaven_thunder".equals(id) || "void_keepers".equals(id)
                ? Blocks.BLACKSTONE.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState();
        BlockState worn = "heaven_thunder".equals(id) || "void_keepers".equals(id)
                ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState()
                : Blocks.MOSSY_STONE_BRICKS.getDefaultState();
        int top = center.getY() + TEMPLATE_BOTTOM - 1;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (world.isAirBlock(center.add(dx, TEMPLATE_BOTTOM, dz))) continue; // срезанные углы шаблона
                for (int y = top; y > top - 40 && y > 1; y--) {
                    BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                    BlockState old = world.getBlockState(pos);
                    if (old.getMaterial().blocksMovement() && !old.isIn(BlockTags.LOGS)
                            && !old.isIn(BlockTags.LEAVES)) break;
                    world.setBlockState(pos, random.nextInt(5) == 0 ? worn : main, 2);
                }
            }
        }
    }
}
