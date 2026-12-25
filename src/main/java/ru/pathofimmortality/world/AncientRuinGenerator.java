package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.registry.ModBlocks;

import java.util.ArrayDeque;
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
            if (pending.retryCooldown-- > 0) {
                PENDING_RUINS.add(pending);
                return;
            }
            BlockPos pos = pending.sect.getPosition();
            // Надёжно подгружаем ограниченную область 3x3 чанка вокруг центра.
            // Раньше генератор только ждал, пока все соседние чанки случайно окажутся
            // загружены одновременно; из-за этого очередь могла бесконечно ждать.
            loadBuildChunks(pending.world, pos);
            BlockPos center = findDryBuildSite(pending.world, pos);
            if (center == null) {
                // Не строим владение в океане/озере или на непригодном склоне.
                // Запрос останется в очереди и будет проверен снова, когда соседние чанки загрузятся.
                pending.retryCooldown = 100;
                PENDING_RUINS.add(pending);
                return;
            }
            buildRuin(pending.world, center, pending.sect.id);
            if (center.getY() >= 52) AncientDungeonBuilder.build(pending.world, center, pending.sect.id);
            // Сохраняем фактический центр после поиска сухой площадки:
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

    /**
     * Ищет ровную сухую площадку под комплекс 45x45. Проверяется не только
     * центральный блок, но и вся площадь с шагом 4 блока, чтобы дворец не
     * оказался наполовину в воде или на резком перепаде высот.
     */
    private static void loadBuildChunks(ServerWorld world, BlockPos center) {
        // Габарит комплекса 45x45 может пересекать 3 или 4 чанка по каждой оси,
        // особенно если найденная площадка смещена от центра исходного чанка.
        int minChunkX = Math.floorDiv(center.getX() - 23, 16);
        int maxChunkX = Math.floorDiv(center.getX() + 23, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - 23, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + 23, 16);
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                world.getChunk(cx, cz);
            }
        }
    }

    private static BlockPos findDryBuildSite(ServerWorld world, BlockPos origin) {
        for (int radius = 0; radius <= 24; radius += 8) {
            for (int dx = -radius; dx <= radius; dx += 8) {
                for (int dz = -radius; dz <= radius; dz += 8) {
                    if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = origin.getX() + dx;
                    int z = origin.getZ() + dz;
                    BlockPos candidate = new BlockPos(x, 0, z);
                    loadBuildChunks(world, candidate);
                    BlockPos min = new BlockPos(x - 23, 0, z - 23);
                    BlockPos max = new BlockPos(x + 23, 255, z + 23);
                    if (!world.isAreaLoaded(min, max)) continue;

                    int centerY = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                    int minY = centerY;
                    int maxY = centerY;
                    boolean suitable = true;
                    for (int sx = -22; sx <= 22 && suitable; sx += 4) {
                        for (int sz = -22; sz <= 22; sz += 4) {
                            int y = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,
                                    x + sx, z + sz);
                            BlockPos surface = new BlockPos(x + sx, y - 1, z + sz);
                            BlockState state = world.getBlockState(surface);
                            if (!state.getFluidState().isEmpty() || !state.isSolid()
                                    || Math.abs(y - centerY) > 5) {
                                suitable = false;
                                break;
                            }
                            minY = Math.min(minY, y);
                            maxY = Math.max(maxY, y);
                        }
                    }
                    if (suitable && maxY - minY <= 7 && centerY > 50 && centerY < 220) {
                        return new BlockPos(x, centerY, z);
                    }
                }
            }
        }
        // Резервный поиск: не требуем идеально ровную площадку 45x45.
        // Комплекс сам создаёт каменную террасу и может выровнять умеренный рельеф.
        for (int radius = 0; radius <= 256; radius += 16) {
            for (int dx = -radius; dx <= radius; dx += 16) {
                for (int dz = -radius; dz <= radius; dz += 16) {
                    if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = origin.getX() + dx;
                    int z = origin.getZ() + dz;
                    loadBuildChunks(world, new BlockPos(x, 0, z));
                    int y = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (y <= 50 || y >= 220) continue;
                    BlockState surface = world.getBlockState(new BlockPos(x, y - 1, z));
                    if (surface.isSolid() && surface.getFluidState().isEmpty()) {
                        return new BlockPos(x, y, z);
                    }
                }
            }
        }
        return null;
    }

    private static final class PendingRuin {
        private final ServerWorld world;
        private final AncientSectWorldData data;
        private final AncientSectWorldData.AncientSectRecord sect;
        private final String key;
        private int retryCooldown = 0;
        private PendingRuin(ServerWorld world, AncientSectWorldData data,
                            AncientSectWorldData.AncientSectRecord sect, String key) {
            this.world = world; this.data = data; this.sect = sect; this.key = key;
        }
    }

    private static void buildRuin(ServerWorld world, BlockPos c, String id) {
        Random random = new Random(world.getSeed() ^ ((long) id.hashCode() * 341873128712L));
        Palette p = Palette.forSect(id);
        clearAndFoundation(world, c, p, random);
        buildFoundationSupports(world, c, p);
        // У четырёх сект теперь разные основные планы и силуэты.
        // Старый общий дворец с четырьмя одинаковыми пагодами больше не используется.
        if ("jade_lotus".equals(id)) {
            buildJadeLotusEstate(world, c, p, random);
        } else if ("heaven_thunder".equals(id)) {
            buildThunderFortress(world, c, p, random);
        } else if ("void_keepers".equals(id)) {
            buildVoidSanctum(world, c, p, random);
        } else {
            buildAzureSwordCitadel(world, c, p, random);
        }
        buildFunctionalSectWings(world, c, id, p);
        buildSectApproachAndLandmarks(world, c, id, p, random);
        buildSurfaceTreasures(world, c, id, random);
    }

    /**
     * Архитектурный внешний пояс: входная церемониальная ось и характерные
     * сооружения каждой секты. Он дополняет, а не заменяет уникальный план ядра.
     */
    /**
     * Функциональные крылья превращают комплекс в настоящую территорию секты:
     * архив, алхимия, оружейная и обсерватория имеют разные помещения и назначение.
     */
    private static void buildFunctionalSectWings(ServerWorld w, BlockPos c, String id, Palette p) {
        if ("azure_sword".equals(id)) {
            buildRolePavilion(w, c.add(-13, 0, -8), p, 0);
            buildRolePavilion(w, c.add(13, 0, -8), p, 1);
        } else if ("heaven_thunder".equals(id)) {
            furnishFortressWing(w, c.add(-10, 0, -8), p, false);
            furnishFortressWing(w, c.add(10, 0, -8), p, true);
        } else if ("void_keepers".equals(id)) {
            buildVoidObservatories(w, c, p);
        }
    }

    /** Архив / алхимический корпус с полноценным проходом и читаемым фасадом. */
    private static void buildRolePavilion(ServerWorld w, BlockPos c, Palette p, int role) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            w.setBlockState(c.add(x, 0, z), p.floor, 2);
            boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
            if (edge) {
                for (int y = 1; y <= 5; y++) {
                    boolean opening = z == 4 && Math.abs(x) <= 1 && y <= 3;
                    boolean window = y >= 2 && y <= 4 && ((x == -4 || x == 4) && z % 2 == 0);
                    if (opening || window) continue;
                    w.setBlockState(c.add(x, y, z), y == 5 ? p.accent :
                            (y == 1 || x % 2 == 0 || z % 2 == 0 ? p.column : p.wall), 2);
                }
            } else if (role == 0 && (Math.abs(x) == 2 || Math.abs(z) == 2)) {
                w.setBlockState(c.add(x, 1, z), p.trim, 2);
            }
        }
        roofTier(w, c.add(0, 6, 0), 5, 5, p);
        roofTier(w, c.add(0, 8, 0), 3, 3, p);
        for (int x : new int[]{-3, 3}) {
            w.setBlockState(c.add(x, 1, -2), p.column, 2);
            w.setBlockState(c.add(x, 1, 2), p.column, 2);
        }
        if (role == 0) {
            for (int x = -2; x <= 2; x += 2) {
                w.setBlockState(c.add(x, 1, -3), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x, 1, 3), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
            w.setBlockState(c.add(0, 1, 0), Blocks.LECTERN.getDefaultState(), 3);
            w.setBlockState(c.add(0, 2, 0), p.core, 3);
        } else {
            w.setBlockState(c.add(-2, 1, -2), Blocks.CAULDRON.getDefaultState(), 3);
            w.setBlockState(c.add(2, 1, -2), Blocks.BREWING_STAND.getDefaultState(), 3);
            w.setBlockState(c.add(-2, 1, 2), Blocks.FURNACE.getDefaultState(), 3);
            w.setBlockState(c.add(2, 1, 2), Blocks.BARREL.getDefaultState(), 3);
            w.setBlockState(c.add(0, 1, 0), p.core, 3);
        }
    }

    /** Внутреннее назначение грозовых крыльев: архив хранит записи, кузница — снаряжение. */
    private static void furnishFortressWing(ServerWorld w, BlockPos c, Palette p, boolean forge) {
        for (int x = -3; x <= 3; x++) for (int z = -4; z <= 4; z++)
            w.setBlockState(c.add(x, 1, z), Blocks.AIR.getDefaultState(), 2);
        if (forge) {
            for (int x : new int[]{-2, 2}) {
                w.setBlockState(c.add(x, 1, -2), Blocks.ANVIL.getDefaultState(), 3);
                w.setBlockState(c.add(x, 1, 2), Blocks.BLAST_FURNACE.getDefaultState(), 3);
            }
            w.setBlockState(c.add(0, 1, 0), Blocks.GRINDSTONE.getDefaultState(), 3);
            w.setBlockState(c.add(0, 1, 3), Blocks.BARREL.getDefaultState(), 3);
        } else {
            for (int x = -2; x <= 2; x += 2) {
                w.setBlockState(c.add(x, 1, -3), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x, 1, 3), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
            w.setBlockState(c.add(0, 1, 0), Blocks.LECTERN.getDefaultState(), 3);
            w.setBlockState(c.add(0, 2, 0), p.core, 3);
        }
        for (int z : new int[]{-4, 4})
            w.setBlockState(c.add(0, 2, z), p.lamp, 3);
    }

    /** Четыре обсерваторных поста Пустоты — малые самостоятельные точки исследования. */
    private static void buildVoidObservatories(ServerWorld w, BlockPos c, Palette p) {
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            int x = sx * 17, z = sz * 17;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 5) continue;
                w.setBlockState(c.add(x + dx, 2, z + dz), p.weathered, 2);
            }
            for (int side : new int[]{-1, 1}) for (int offset = -2; offset <= 2; offset += 4) {
                int px = x + side * 2, pz = z + offset;
                for (int y = 3; y <= 8; y++)
                    w.setBlockState(c.add(px, y, pz), y == 8 ? p.accent : p.column, 2);
            }
            roofTier(w, c.add(x, 9, z), 4, 4, p);
            w.setBlockState(c.add(x, 3, z), Blocks.LECTERN.getDefaultState(), 3);
            w.setBlockState(c.add(x, 4, z), p.core, 3);
            w.setBlockState(c.add(x, 10, z), Blocks.END_ROD.getDefaultState(), 3);
            // Подвесные цепи подчёркивают, что площадка удерживается пространственной печатью.
            for (int y = 0; y <= 1; y++)
                w.setBlockState(c.add(x, y, z), Blocks.CHAIN.getDefaultState(), 2);
        }
    }

    private static void buildSectApproachAndLandmarks(ServerWorld w, BlockPos c, String id,
                                                       Palette p, Random random) {
        if ("jade_lotus".equals(id)) {
            buildJadeOuterGallery(w, c, p, random);
        } else if ("heaven_thunder".equals(id)) {
            buildThunderEntryFortifications(w, c, p);
        } else if ("void_keepers".equals(id)) {
            buildVoidThresholds(w, c, p);
        } else {
            buildAzureProcessionalGate(w, c, p);
        }
    }

    /** Нефритовый дворец: крытые галереи, пруды и каменные переходы. */
    private static void buildJadeOuterGallery(ServerWorld w, BlockPos c, Palette p, Random r) {
        for (int side : new int[]{-1, 1}) {
            int galleryX = side * 17;
            for (int z = -11; z <= 11; z++) {
                w.setBlockState(c.add(galleryX, 0, z), p.trim, 2);
                if (z % 4 == 0) {
                    for (int y = 1; y <= 5; y++)
                        w.setBlockState(c.add(galleryX, y, z), y == 5 ? p.accent : p.column, 2);
                    w.setBlockState(c.add(galleryX, 6, z), p.roof, 2);
                    w.setBlockState(c.add(galleryX - side, 6, z), p.roof, 2);
                    w.setBlockState(c.add(galleryX + side, 6, z), p.roof, 2);
                }
            }
            // Пруд с островком и переходом — не просто декоративная лужа.
            for (int dx = -2; dx <= 2; dx++) for (int z = -4; z <= 4; z++) {
                boolean rim = Math.abs(dx) == 2 || Math.abs(z) == 4;
                w.setBlockState(c.add(galleryX + dx, 0, z),
                        rim ? p.trim : Blocks.WATER.getDefaultState(), 2);
            }
            for (int z = -3; z <= 3; z++) {
                w.setBlockState(c.add(galleryX, 0, z), p.floor, 2);
                if (z % 2 == 0) w.setBlockState(c.add(galleryX, 1, z), p.roof, 2);
            }
            w.setBlockState(c.add(galleryX, 1, 0), p.core, 3);
            w.setBlockState(c.add(galleryX, 2, 0), p.lamp, 3);
            // Каменные лотосы на углах садового водоёма.
            for (int z : new int[]{-5, 5}) {
                w.setBlockState(c.add(galleryX, 0, z), p.trim, 2);
                w.setBlockState(c.add(galleryX, 1, z), p.core, 3);
                if (r.nextBoolean()) w.setBlockState(c.add(galleryX, 2, z), p.lamp, 3);
            }
        }
        // Переходы связывают внутренний двор с боковыми садами.
        for (int side : new int[]{-1, 1}) for (int z = -2; z <= 2; z++) {
            w.setBlockState(c.add(side * 14, 0, z), p.trim, 2);
            if (Math.abs(z) == 2) w.setBlockState(c.add(side * 14, 1, z), p.column, 2);
        }
    }

    /** Храм Грома: укреплённый внешний вход и две сторожевые башни. */
    private static void buildThunderEntryFortifications(ServerWorld w, BlockPos c, Palette p) {
        for (int side : new int[]{-1, 1}) {
            int x = side * 10;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int y = 0; y <= 9; y++) {
                    if (edge) w.setBlockState(c.add(x + dx, y, 18 + dz),
                            y == 8 || y == 9 ? p.accent : p.wall, 2);
                }
            }
            for (int y = 0; y <= 10; y++) {
                w.setBlockState(c.add(x, y, 18), p.column, 2);
                w.setBlockState(c.add(x, y, 22), p.column, 2);
            }
            roofTier(w, c.add(x, 10, 20), 4, 4, p);
            w.setBlockState(c.add(x, 11, 20), Blocks.END_ROD.getDefaultState(), 3);
        }
        // Ворота с массивной перемычкой и намеренно пробитым центральным пролётом.
        for (int x = -7; x <= 7; x++) {
            if (Math.abs(x) >= 5) {
                for (int y = 1; y <= 8; y++)
                    w.setBlockState(c.add(x, y, 20), y == 8 ? p.accent : p.column, 2);
            }
            w.setBlockState(c.add(x, 9, 20), p.roof, 2);
            if (x % 3 == 0) w.setBlockState(c.add(x, 10, 20), p.trim, 2);
        }
        for (int z = 10; z <= 22; z++) for (int x = -3; x <= 3; x++)
            w.setBlockState(c.add(x, 0, z), z % 4 == 0 ? p.trim : p.floor, 2);
        for (int x : new int[]{-4, 4}) for (int z = 12; z <= 20; z += 4) {
            w.setBlockState(c.add(x, 1, z), p.lamp, 3);
            w.setBlockState(c.add(x, 0, z), p.trim, 2);
        }
    }

    /** Орден Пустоты: два порога-портала и разомкнутый звёздный круг. */
    private static void buildVoidThresholds(ServerWorld w, BlockPos c, Palette p) {
        for (int side : new int[]{-1, 1}) {
            int x = side * 18;
            for (int z : new int[]{-3, 3}) {
                for (int y = 0; y <= 8; y++)
                    w.setBlockState(c.add(x, y, z), y == 8 ? p.accent : p.column, 2);
                w.setBlockState(c.add(x, 9, z), p.core, 3);
            }
            for (int dx = -2; dx <= 2; dx++) {
                w.setBlockState(c.add(x + dx, 8, 0), p.trim, 2);
                if (Math.abs(dx) == 2) w.setBlockState(c.add(x + dx, 9, 0), p.accent, 2);
            }
            w.setBlockState(c.add(x, 10, 0), Blocks.END_ROD.getDefaultState(), 3);
            // Фрагменты арки намеренно отсутствуют: это след древнего разлома.
            w.setBlockState(c.add(x, 7, -1), Blocks.CHAIN.getDefaultState(), 2);
            w.setBlockState(c.add(x, 7, 1), Blocks.CHAIN.getDefaultState(), 2);
        }
        for (int angle = 0; angle < 24; angle++) {
            if (angle == 0 || angle == 1 || angle == 12 || angle == 13) continue;
            double a = angle * Math.PI / 12.0D;
            int x = (int) Math.round(Math.cos(a) * 18);
            int z = (int) Math.round(Math.sin(a) * 18);
            w.setBlockState(c.add(x, 0, z), p.weathered, 2);
            if (angle % 3 == 0) w.setBlockState(c.add(x, 1, z), p.accent, 2);
        }
        // Небольшие парящие платформы на подходе к главному кругу.
        for (int side : new int[]{-1, 1}) for (int z : new int[]{-8, 8}) {
            int x = side * 15;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -2; dz <= 2; dz++)
                if (Math.abs(dx) + Math.abs(dz) <= 2)
                    w.setBlockState(c.add(x + dx, 3, z + dz), p.weathered, 2);
            w.setBlockState(c.add(x, 4, z), p.core, 3);
        }
    }

    /** Секта Меча: парадные врата, мечевые стелы и ось к тренировочным дворам. */
    private static void buildAzureProcessionalGate(ServerWorld w, BlockPos c, Palette p) {
        for (int side : new int[]{-1, 1}) {
            int x = side * 9;
            for (int y = 0; y <= 10; y++) {
                w.setBlockState(c.add(x, y, 19), y == 10 ? p.accent : p.column, 2);
                if (y <= 7) w.setBlockState(c.add(x - side, y, 19), p.wall, 2);
            }
            for (int dx = -2; dx <= 2; dx++)
                w.setBlockState(c.add(x + dx, 11, 19), p.roof, 2);
            w.setBlockState(c.add(x, 12, 19), p.lamp, 3);
        }
        for (int x = -5; x <= 5; x++) {
            if (Math.abs(x) >= 4) w.setBlockState(c.add(x, 8, 19), p.roof, 2);
            w.setBlockState(c.add(x, 0, 19), p.trim, 2);
        }
        for (int z = 12; z <= 22; z++) for (int x = -3; x <= 3; x++)
            w.setBlockState(c.add(x, 0, z), z % 3 == 0 ? p.trim : p.floor, 2);
        // Две каменные стелы в форме клинка отмечают вход в древнюю школу меча.
        for (int side : new int[]{-1, 1}) {
            int x = side * 6;
            for (int y = 0; y <= 5; y++) {
                w.setBlockState(c.add(x, y, 14), y == 5 ? p.core : p.column, 2);
                if (y >= 2) w.setBlockState(c.add(x + side, y, 14), p.accent, 2);
            }
            w.setBlockState(c.add(x, 6, 14), Blocks.END_ROD.getDefaultState(), 3);
            w.setBlockState(c.add(x, 0, 13), p.trim, 2);
        }
    }

    // Дворец Нефритового Лотоса: асимметричные водные дворы, два крыла и
    // центральный павильон с приподнятой многоярусной крышей.
    private static void buildJadeLotusEstate(ServerWorld w, BlockPos c, Palette p, Random r) {
        terrace(w,c,p,19);
        for(int side:new int[]{-1,1}) {
            int x=side*11;
            // Западное крыло хранит свитки, восточное служит алхимическим павильоном.
            pavilion(w,c.add(x,0,-7),p,side < 0);            for(int z=-15;z<=15;z++) {
                if(z%3==0) w.setBlockState(c.add(x,0,z),p.trim,2);
            }
            // Арочные мостики и водные каналы.
            for(int z=-3;z<=10;z++) for(int dx=-2;dx<=2;dx++) {
                boolean edge=Math.abs(dx)==2;
                w.setBlockState(c.add(x+dx,0,z),edge?p.trim:Blocks.WATER.getDefaultState(),2);
            }
            for(int z=-2;z<=9;z++) w.setBlockState(c.add(x,1,z),p.roof,2);
            pagoda(w,c.add(x,0,14),p);
        }
        pavilion(w,c.add(0,0,-8),p,false);
        roofTier(w,c.add(0,7,-8),12,9,p);
        roofTier(w,c.add(0,9,-8),9,7,p);
        roofTier(w,c.add(0,11,-8),6,5,p);
        for(int x=-7;x<=7;x+=2) {
            w.setBlockState(c.add(x,1,1),p.column,2);
            w.setBlockState(c.add(x,1,2),p.trim,2);
        }
        // Сад каменных лотосов.
        for(int x:new int[]{-16,-8,8,16}) for(int z:new int[]{-16,16}) {
            w.setBlockState(c.add(x,0,z),p.trim,2);
            w.setBlockState(c.add(x,1,z),p.core,3);
            for(int y=2;y<=4;y++) w.setBlockState(c.add(x,y,z),y==4?p.accent:p.column,2);
        }
        brokenRuins(w,c,p,r,18);
    }

    // Храм Небесного Грома: массивная крепость с высокой центральной башней,
    // двумя боковыми башнями и укреплённым входом.
    private static void buildThunderFortress(ServerWorld w, BlockPos c, Palette p, Random r) {
        terrace(w,c,p,19);
        fortressWing(w,c.add(-10,0,-8),p);
        fortressWing(w,c.add(10,0,-8),p);
        for(int x=-7;x<=7;x++) for(int z=-8;z<=8;z++) {
            w.setBlockState(c.add(x,0,z),p.floor,2);
            for(int y=1;y<=8;y++) {
                boolean perimeter=Math.abs(x)==7||Math.abs(z)==8;
                if(perimeter && !(z==8&&Math.abs(x)<=2))
                    w.setBlockState(c.add(x,y,z),y==8?p.accent:p.wall,2);
                else w.setBlockState(c.add(x,y,z),Blocks.AIR.getDefaultState(),2);
            }
        }
        for(int y=8;y<=20;y++) {
            int radius=y<13?5:y<17?3:2;
            for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++)
                if(Math.abs(x)==radius||Math.abs(z)==radius)
                    w.setBlockState(c.add(x,y,z-8),y%4==0?p.accent:p.column,2);
        }
        roofTier(w,c.add(0,12,-8),8,9,p);
        roofTier(w,c.add(0,16,-8),6,7,p);
        roofTier(w,c.add(0,20,-8),4,5,p);
        for(int x:new int[]{-16,16}) for(int z:new int[]{-15,15}) {
            for(int y=0;y<=13;y++) {
                int rad=y<7?3:2;
                for(int dx=-rad;dx<=rad;dx++) for(int dz=-rad;dz<=rad;dz++)
                    if(Math.abs(dx)==rad||Math.abs(dz)==rad)
                        w.setBlockState(c.add(x+dx,y,z+dz),y%4==0?p.accent:p.column,2);
            }
            roofTier(w,c.add(x,14,z),4,4,p);
        }
        for(int x=-5;x<=5;x++) {
            w.setBlockState(c.add(x,0,19),p.trim,2);
            for(int y=1;y<=9;y++) if(Math.abs(x)>=4)
                w.setBlockState(c.add(x,y,19),y==9?p.accent:p.column,2);
        }
        brokenRuins(w,c,p,r,14);
    }

    // Орден Хранителей Пустоты: разомкнутые кольца, четыре изолированных
    // обелиска и центральный открытый святилищный колодец вместо дворца.
    private static void buildVoidSanctum(ServerWorld w, BlockPos c, Palette p, Random r) {
        terrace(w,c,p,19);
        for(int ring=0;ring<2;ring++) {
            int radius=ring==0?8:15;
            for(int a=0;a<32;a++) {
                if((a+ring*3)%11==0) continue;
                double angle=a*Math.PI/16.0D;
                int x=(int)Math.round(Math.cos(angle)*radius);
                int z=(int)Math.round(Math.sin(angle)*radius);
                w.setBlockState(c.add(x,ring==0?1:0,z),p.trim,2);
                if(a%4==0) w.setBlockState(c.add(x,ring==0?2:1,z),p.accent,2);
            }
        }
        for(int x:new int[]{-12,12}) for(int z:new int[]{-12,12}) {
            for(int y=0;y<=15;y++) {
                int radius=y<8?2:1;
                for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++)
                    if(Math.abs(dx)==radius||Math.abs(dz)==radius)
                        w.setBlockState(c.add(x+dx,y,z+dz),y%5==0?p.accent:p.column,2);
            }
            w.setBlockState(c.add(x,16,z),p.lamp,3);
        }
        // Плавающие на разных высотах фрагменты удерживаются тонкими опорами.
        for(int i=0;i<7;i++) {
            int x=-12+i*4,z=(i%2==0?-17:17),y=5+(i%3)*3;
            for(int dx=-2;dx<=2;dx++) for(int dz=-2;dz<=2;dz++)
                if(Math.abs(dx)+Math.abs(dz)<=3)
                    w.setBlockState(c.add(x+dx,y,z+dz),((dx+dz)&1)==0?p.weathered:p.trim,2);
            w.setBlockState(c.add(x,y+1,z),p.core,3);
        }
        w.setBlockState(c.add(0,1,0),p.core,3);
        for(int y=2;y<=8;y++) w.setBlockState(c.add(0,y,0),y==8?p.lamp:p.column,3);
        brokenRuins(w,c,p,r,22);
    }

    // Секта Лазурного Меча: горная цитадель с длинной лестницей,
    // двумя тренировочными дворами и центральным залом на высокой платформе.
    private static void buildAzureSwordCitadel(ServerWorld w, BlockPos c, Palette p, Random r) {
        terrace(w,c,p,19);
        for(int x=-8;x<=8;x++) for(int z=-8;z<=8;z++) {
            w.setBlockState(c.add(x,0,z),p.floor,2);
            boolean wall=Math.abs(x)==8||Math.abs(z)==8;
            for(int y=1;y<=7;y++) {
                if(wall && !(z==8&&Math.abs(x)<=2))
                    w.setBlockState(c.add(x,y,z),y==7?p.accent:p.wall,2);
                else w.setBlockState(c.add(x,y,z),Blocks.AIR.getDefaultState(),2);
            }
        }
        for(int y=7;y<=13;y++) {
            int rad=10-y/2;
            for(int x=-rad;x<=rad;x++) for(int z=-rad;z<=rad;z++)
                if(Math.abs(x)==rad||Math.abs(z)==rad)
                    w.setBlockState(c.add(x,y,z-8),y%3==0?p.accent:p.column,2);
        }
        roofTier(w,c.add(0,8,-8),12,11,p);
        roofTier(w,c.add(0,10,-8),10,9,p);
        roofTier(w,c.add(0,12,-8),7,7,p);
        // Два тренировочных двора с рядами каменных стоек-мечей.
        for(int side:new int[]{-1,1}) {
            int cx=side*13;
            for(int x=-4;x<=4;x++) for(int z=-5;z<=5;z++)
                w.setBlockState(c.add(cx+x,0,z+8),p.floor,2);
            for(int x:new int[]{-3,0,3}) {
                for(int y=1;y<=5;y++)
                    w.setBlockState(c.add(cx+x,y,8),y==5?p.accent:p.column,2);
                w.setBlockState(c.add(cx+x,6,8),Blocks.IRON_BARS.getDefaultState(),2);
            }
            for(int z:new int[]{3,13}) {
                for(int y=1;y<=4;y++) w.setBlockState(c.add(cx,y,z),y==4?p.accent:p.column,2);
            }
        }
        // Длинная ступенчатая дорога к горной цитадели.
        for(int z=18;z<=22;z++) for(int x=-4;x<=4;x++)
            w.setBlockState(c.add(x,0,z),p.trim,2);
        for(int step=0;step<7;step++) for(int x=-3;x<=3;x++)
            w.setBlockState(c.add(x,step,18+step),p.stair,2);
        brokenRuins(w,c,p,r,20);
    }

    private static void terrace(ServerWorld w,BlockPos c,Palette p,int radius) {
        for(int x=-radius;x<=radius;x++) for(int z=-radius;z<=radius;z++) {
            if(Math.abs(x)+Math.abs(z)>radius*2-3) continue;
            w.setBlockState(c.add(x,-1,z),p.floor,2);
        }
        for(int x=-radius;x<=radius;x+=2) for(int z:new int[]{-radius,radius})
            w.setBlockState(c.add(x,0,z),p.weathered,2);
        for(int z=-radius;z<=radius;z+=2) for(int x:new int[]{-radius,radius})
            w.setBlockState(c.add(x,0,z),p.weathered,2);
    }

    private static void fortressWing(ServerWorld w,BlockPos c,Palette p) {
        for(int x=-4;x<=4;x++) for(int z=-5;z<=5;z++) {
            w.setBlockState(c.add(x,0,z),p.floor,2);
            boolean edge=Math.abs(x)==4||Math.abs(z)==5;
            for(int y=1;y<=6;y++)
                w.setBlockState(c.add(x,y,z),edge?(y==6?p.accent:p.wall):Blocks.AIR.getDefaultState(),2);
        }
        roofTier(w,c.add(0,7,0),6,7,p);
        roofTier(w,c.add(0,9,0),4,5,p);
    }

    /**
     * Обломки лежат отдельными группами у внешних границ комплекса.
     * Они не ставятся поверх залов, колонн и центральных площадей: разрушение
     * должно выглядеть как обвал стены, а не случайные столбы посреди двора.
     */
    private static void brokenRuins(ServerWorld w, BlockPos c, Palette p, Random r, int count) {
        for (int i = 0; i < count; i++) {
            int side = r.nextInt(4);
            int along = -17 + r.nextInt(35);
            int x = side < 2 ? along : (side == 2 ? -19 : 19);
            int z = side < 2 ? (side == 0 ? -19 : 19) : along;
            int length = 1 + r.nextInt(3);
            for (int n = 0; n < length; n++) {
                int px = x + (side < 2 ? n - 1 : 0);
                int pz = z + (side < 2 ? 0 : n - 1);
                BlockPos base = c.add(px, 0, pz);
                if (!w.isAirBlock(base)) continue;
                w.setBlockState(base, r.nextBoolean() ? p.weathered : p.wall, 2);
                if (r.nextInt(3) == 0 && w.isAirBlock(base.up()))
                    w.setBlockState(base.up(), p.weathered, 2);
                if (r.nextInt(4) == 0 && w.isAirBlock(base.up(2)))
                    w.setBlockState(base.up(2), p.stair, 2);
            }
        }
        // Несколько обломков у входной дороги, но не на самой дорожке.
        for (int side : new int[]{-1, 1}) {
            for (int z = 16; z <= 20; z += 2) {
                BlockPos rubble = c.add(side * (7 + r.nextInt(3)), 0, z);
                if (w.isAirBlock(rubble))
                    w.setBlockState(rubble, p.weathered, 2);
            }
        }
    }

    private static void clearAndFoundation(ServerWorld w, BlockPos c, Palette p, Random r) {
        // Центральное плато остаётся ровным для залов, но внешний контур
        // превращается в многоярусную каменную платформу с уступами и подпорками.
        for (int x = -22; x <= 22; x++) for (int z = -22; z <= 22; z++) {
            int ax = Math.abs(x), az = Math.abs(z);
            int edge = Math.max(ax, az);
            int chamferedEdge = edge + Math.min(ax, az) / 2;
            if (chamferedEdge > 30) continue;
            int level = edge <= 12 ? -1 : edge <= 16 ? -2 : edge <= 19 ? -3 : -4;
            BlockPos floor = c.add(x, level, z);
            boolean cracked = edge > 14 && r.nextInt(4) != 0;
            w.setBlockState(floor, cracked ? p.weathered : p.floor, 2);
            if (edge <= 17) {
                for (int y = 0; y <= 5; y++)
                    w.setBlockState(c.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
            }
            // Открытые торцы уступов получают подпорные каменные блоки.
            if (edge >= 13 && edge <= 20 && (ax == edge || az == edge)
                    && (x + z) % 3 != 0) {
                for (int y = level + 1; y <= -1; y++)
                    w.setBlockState(c.add(x, y, z), p.weathered, 2);
            }
        }
        // Контрфорсы по четырём сторонам: платформа визуально опирается на склон.
        for (int along = -18; along <= 18; along += 6) {
            for (int side : new int[]{-1, 1}) {
                int x = side * 20;
                int z = along;
                for (int y = -4; y <= -1; y++) {
                    if (y == -1 || (y + along) % 3 == 0)
                        w.setBlockState(c.add(x, y, z), p.wall, 2);
                }
                x = along;
                z = side * 20;
                for (int y = -4; y <= -1; y++) {
                    if (y == -1 || (y + along) % 3 == 0)
                        w.setBlockState(c.add(x, y, z), p.wall, 2);
                }
            }
        }
        // Широкая южная лестница связывает нижний уровень с верхним двором.
        for (int x = -7; x <= 7; x++) {
            for (int step = 0; step < 4; step++) {
                int z = 22 - step;                w.setBlockState(c.add(x, -4 + step, z), p.stair, 2);
                if (step < 3) w.setBlockState(c.add(x, -5 + step, z), p.weathered, 2);
            }
        }
        // Сломанные участки парапета и каменные ограничители вдоль подъёма.
        for (int side : new int[]{-1, 1}) {
            for (int z = 19; z <= 22; z++) {
                if (z == 20 && side == 1) continue;
                w.setBlockState(c.add(side * 8, -1, z), p.trim, 2);
                if ((z + side) % 3 != 0)
                    w.setBlockState(c.add(side * 8, 0, z), p.weathered, 2);
            }
        }
    }

    /**
     * Каменные опоры связывают террасу с реальным рельефом. Это особенно важно
     * на лесных склонах: платформа больше не должна выглядеть висящей в воздухе.
     */
    private static void buildFoundationSupports(ServerWorld w, BlockPos c, Palette p) {
        for (int i = -20; i <= 20; i += 4) {
            placeSupport(w, c, p, i, -20);
            placeSupport(w, c, p, i, 20);
            placeSupport(w, c, p, -20, i);
            placeSupport(w, c, p, 20, i);
        }
    }

    private static void placeSupport(ServerWorld w, BlockPos c, Palette p, int dx, int dz) {
        int x = c.getX() + dx;
        int z = c.getZ() + dz;
        int groundY = w.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        int topY = c.getY() - 1;
        if (groundY >= topY - 1) return;
        for (int y = groundY - 1; y <= topY; y++) {
            boolean buttress = y == topY || y == groundY - 1 || ((y + dx + dz) & 3) == 0;
            if (buttress) w.setBlockState(new BlockPos(x, y, z),
                    y == topY ? p.wall : p.weathered, 2);
        }
    }

    private static void buildOuterWall(ServerWorld w, BlockPos c, Palette p, Random r) {
        // Разрушенное оборонительное кольцо с неровной высотой и крупными проломами.
        for (int i = -20; i <= 20; i++) {
            int height = 2 + (int) (1.5D + 1.5D * Math.sin(i * 0.27D));
            boolean collapsedGap = Math.abs(i) > 6 && (Math.abs(i * 7 + 13) % 19 < 4);
            for (int y = 0; y <= height; y++) {
                boolean upperDamage = y > 1 && ((i * 11 + y * 7) % 13 == 0
                        || (Math.abs(i) > 12 && y == height));
                if (collapsedGap || upperDamage) continue;
                BlockState wallState = (y == 0 || (i + y) % 5 == 0) ? p.weathered : p.wall;
                w.setBlockState(c.add(i, y, -20), wallState, 2);
                w.setBlockState(c.add(i, y, 20), wallState, 2);
                w.setBlockState(c.add(-20, y, i), wallState, 2);
                w.setBlockState(c.add(20, y, i), wallState, 2);
            }
            if (i % 3 == 0 && !collapsedGap) {
                w.setBlockState(c.add(i, height + 1, -20), p.roof, 2);
                w.setBlockState(c.add(i, height + 1, 20), p.roof, 2);
                w.setBlockState(c.add(-20, height + 1, i), p.roof, 2);
                w.setBlockState(c.add(20, height + 1, i), p.roof, 2);
            }
        }
        // Угловые башни тоже частично обрушены.
        for (int x : new int[]{-20, 20}) for (int z : new int[]{-20, 20}) {
            int towerHeight = 6 + r.nextInt(5);
            for (int y = 0; y <= towerHeight; y++) {
                boolean brokenFace = y > 3 && ((x + z + y * 3) & 3) == 0;
                if (!brokenFace) w.setBlockState(c.add(x, y, z), y == towerHeight ? p.accent : p.wall, 2);
                if (y > 1 && y < towerHeight - 1) {
                    w.setBlockState(c.add(x + (x < 0 ? 1 : -1), y, z), Blocks.AIR.getDefaultState(), 2);
                }
            }
            w.setBlockState(c.add(x, towerHeight + 1, z), p.roof, 2);
        }
        // Обломки у стен и проломов.
        for (int i = 0; i < 34; i++) {
            int side = r.nextInt(4);
            int along = -19 + r.nextInt(39);
            int inward = r.nextInt(3);
            int x = side < 2 ? along : (side == 2 ? -20 + inward : 20 - inward);
            int z = side < 2 ? (side == 0 ? -20 + inward : 20 - inward) : along;
            BlockPos rubble = c.add(x, 0, z);
            w.setBlockState(rubble, r.nextBoolean() ? p.weathered : Blocks.MOSSY_COBBLESTONE.getDefaultState(), 2);
            if (r.nextInt(3) == 0) w.setBlockState(rubble.up(), p.stair, 2);
        }
    }

    private static void buildMainHall(ServerWorld w, BlockPos c, Palette p) {
        // Главный дворец 19x15, высокий зал с колоннадой и многоярусной крышей.
        int hx = 0, hz = -8;
        for (int x = -9; x <= 9; x++) for (int z = -7; z <= 7; z++) {
            BlockState floorState = ((x * 13 + z * 7) & 15) == 0 ? p.weathered : p.floor;
            w.setBlockState(c.add(hx + x, 0, hz + z), floorState, 2);
            for (int y = 1; y <= 9; y++) {
                boolean corner = Math.abs(x) == 9 && Math.abs(z) == 7;
                boolean pillar = (Math.abs(x) == 8 || Math.abs(z) == 6) && (x % 4 == 0 || z % 4 == 0);
                boolean wall = Math.abs(x) == 9 || Math.abs(z) == 7;
                if (corner || pillar) w.setBlockState(c.add(hx + x, y, hz + z), y == 9 ? p.accent : p.column, 2);
                else if (wall && y <= 5 && !(Math.abs(x) <= 2 && z == 7)
                        && !((x * 5 + z * 3 + y * 11) % 17 == 0))
                    w.setBlockState(c.add(hx + x, y, hz + z), (y == 1 || (x + z) % 6 == 0) ? p.weathered : p.wall, 2);
                else w.setBlockState(c.add(hx + x, y, hz + z), Blocks.AIR.getDefaultState(), 2);
            }
        }
        // Внутренние колонны, ступени, тронный алтарь.
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-3, 3}) {
            for (int y = 1; y <= 7; y++) w.setBlockState(c.add(x, y, hz + z), p.column, 2);
        }
        // Прорезанные арочные окна и разрушенные пролёты не дают фасадам
        // выглядеть сплошными прямоугольными стенами.
        for (int side : new int[]{-1, 1}) {
            int wallZ = hz + side * 7;
            for (int wx : new int[]{-6, -2, 2, 6}) {
                for (int wy = 2; wy <= 4; wy++) {
                    w.setBlockState(c.add(wx, wy, wallZ), Blocks.AIR.getDefaultState(), 2);
                    if (wy == 2) {
                        w.setBlockState(c.add(wx - 1, wy, wallZ), p.column, 2);
                        w.setBlockState(c.add(wx + 1, wy, wallZ), p.column, 2);
                    }
                }
                w.setBlockState(c.add(wx, 5, wallZ), p.stair, 2);
            }
        }
        // Часть верхней кладки обрушена; у основания лежат разрозненные камни.
        for (int side : new int[]{-1, 1}) {
            int wallZ = hz + side * 7;
            for (int wx = -8; wx <= 8; wx++) {
                if (Math.abs(wx) < 4 && (wx & 1) == 0) continue;
                if ((wx * 13 + side * 7) % 9 == 0) {
                    w.setBlockState(c.add(wx, 5, wallZ), Blocks.AIR.getDefaultState(), 2);
                    w.setBlockState(c.add(wx, 6, wallZ), Blocks.AIR.getDefaultState(), 2);
                    w.setBlockState(c.add(wx, 1, wallZ + side), p.weathered, 2);
                    if ((wx & 1) == 0) w.setBlockState(c.add(wx, 2, wallZ + side), p.stair, 2);
                }
            }
        }
        for (int step = 0; step < 4; step++)
            for (int x = -5 - step; x <= 5 + step; x++)
                w.setBlockState(c.add(x, step, hz + 7 + step), p.stair, 2);
        for (int x = -3; x <= 3; x++) for (int z = -2; z <= 2; z++)
            w.setBlockState(c.add(x, 1, hz - 1 + z), p.trim, 2);
        w.setBlockState(c.add(0, 2, hz - 1), p.core, 3);
        w.setBlockState(c.add(0, 3, hz - 1), p.lamp, 3);
        // Три яруса крыши, заметные издалека.
        roofTier(w, c.add(0, 9, hz), 11, 9, p);
        roofTier(w, c.add(0, 11, hz), 9, 7, p);
        roofTier(w, c.add(0, 13, hz), 6, 4, p);
        // Обрушенные участки кровли и следы многовекового зарастания.
        for (int x = -10; x <= 10; x++) {
            for (int z = -8; z <= 8; z++) {
                if ((x * 17 + z * 11) % 23 == 0) {
                    w.setBlockState(c.add(x, 9, hz + z), Blocks.AIR.getDefaultState(), 2);
                }
            }
        }
        for (int x : new int[]{-9, -6, 7, 10}) {
            for (int y = 1; y <= 3; y++) {
                if ((x + y) % 2 == 0) w.setBlockState(c.add(x, y, hz + 7), p.weathered, 2);
            }
        }
        for (int y = 9; y <= 14; y++) w.setBlockState(c.add(0, y, hz), y == 14 ? p.accent : p.column, 2);
    }

    private static void roofTier(ServerWorld w, BlockPos c, int rx, int rz, Palette p) {
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            if (Math.abs(x) == rx || Math.abs(z) == rz || Math.abs(x) == rx - 1 || Math.abs(z) == rz - 1)
                w.setBlockState(c.add(x, 0, z), p.roof, 2);
        }
        for (int x : new int[]{-rx, rx}) for (int z : new int[]{-rz, rz})
            w.setBlockState(c.add(x, 1, z), p.accent, 2);
    }

    private static void buildSidePavilions(ServerWorld w, BlockPos c, Palette p) {
        pavilion(w, c.add(-13, 0, -7), p, true);
        pavilion(w, c.add(13, 0, -7), p, true);
        pavilion(w, c.add(-13, 0, 9), p, false);
        pavilion(w, c.add(13, 0, 9), p, false);
    }

    private static void pavilion(ServerWorld w, BlockPos c, Palette p, boolean library) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            w.setBlockState(c.add(x, 0, z), p.floor, 2);
            boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
            for (int y = 1; y <= 5; y++) {
                if (edge && (x % 2 == 0 || z % 2 == 0)) w.setBlockState(c.add(x, y, z), y == 5 ? p.accent : p.column, 2);
                else if (y <= 3) w.setBlockState(c.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
            }
        }
        roofTier(w, c.add(0, 6, 0), 5, 5, p);
        if (library) {
            for (int x = -2; x <= 2; x += 2) {
                w.setBlockState(c.add(x, 1, -3), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x, 1, 3), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
                w.setBlockState(c.add(0, 1, 0), Blocks.LECTERN.getDefaultState(), 3);
        } else {
            w.setBlockState(c.add(0, 1, 0), Blocks.CAULDRON.getDefaultState(), 3);
            w.setBlockState(c.add(0, 2, 0), p.core, 3);
        }
    }

    private static void buildGateAndProcessionalRoad(ServerWorld w, BlockPos c, Palette p) {
        // Торжественные врата, две башни и прямая дорога к главному залу.
        for (int x : new int[]{-7, 7}) {
            for (int y = 0; y <= 10; y++) {
                w.setBlockState(c.add(x, y, 19), y == 10 ? p.accent : p.column, 2);
                w.setBlockState(c.add(x + (x < 0 ? 1 : -1), y, 19), p.wall, 2);
            }
            for (int z = 17; z <= 20; z++) w.setBlockState(c.add(x, 11, z), p.roof, 2);
        }
        for (int x = -6; x <= 6; x++) {
            w.setBlockState(c.add(x, 8, 19), p.roof, 2);
            w.setBlockState(c.add(x, 9, 19), p.trim, 2);
        }
        for (int z = 1; z <= 18; z++) {
            for (int x = -2; x <= 2; x++) w.setBlockState(c.add(x, 0, z), z % 4 == 0 ? p.trim : p.floor, 2);
            if (z % 4 == 0) {
                w.setBlockState(c.add(-4, 1, z), p.lamp, 3);
                w.setBlockState(c.add(4, 1, z), p.lamp, 3);
            }
        }
    }

    private static void buildCornerPagodas(ServerWorld w, BlockPos c, Palette p) {
        pagoda(w, c.add(-15, 0, -15), p);
        pagoda(w, c.add(15, 0, -15), p);
        pagoda(w, c.add(-15, 0, 15), p);
        pagoda(w, c.add(15, 0, 15), p);
    }

    private static void pagoda(ServerWorld w, BlockPos c, Palette p) {
        for (int y = 0; y <= 12; y++) {
            int radius = y < 5 ? 3 : y < 9 ? 2 : 1;
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (Math.abs(x) == radius || Math.abs(z) == radius)
                    w.setBlockState(c.add(x, y, z), y == 0 || y == 4 || y == 8 || y == 12 ? p.accent : p.column, 2);
            }
        }
        roofTier(w, c.add(0, 5, 0), 4, 4, p);
        roofTier(w, c.add(0, 9, 0), 3, 3, p);
        roofTier(w, c.add(0, 13, 0), 2, 2, p);
        w.setBlockState(c.up(1), p.lamp, 3);
    }

    private static void buildCourtyard(ServerWorld w, BlockPos c, Palette p, Random r) {
        for (int x = -8; x <= 8; x++) for (int z = 3; z <= 15; z++) {
            if (Math.abs(x) == 8 || z == 3 || z == 15)
                w.setBlockState(c.add(x, 0, z), p.trim, 2);
        }        // Два бассейна/сада и каменные фонари во внутреннем дворе.
        for (int side : new int[]{-1, 1}) {
            int x = side * 6;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -3; dz <= 3; dz++) {
                BlockPos pos = c.add(x + dx, 0, 8 + dz);
                if (Math.abs(dx) == 2 || Math.abs(dz) == 3) w.setBlockState(pos, p.trim, 2);
                else w.setBlockState(pos, idWater(p) ? Blocks.WATER.getDefaultState() : Blocks.MOSSY_COBBLESTONE.getDefaultState(), 2);
            }
            w.setBlockState(c.add(x, 1, 8), p.lamp, 3);
        }
        for (int x : new int[]{-9, 9}) for (int z : new int[]{-2, 5, 12})
            for (int y = 0; y <= 3; y++) w.setBlockState(c.add(x, y, z), y == 3 ? p.lamp : p.column, 3);
        for (int i = 0; i < 10; i++) {
            int x = -17 + r.nextInt(35), z = -17 + r.nextInt(35);
            if (Math.abs(x) > 10 || Math.abs(z) > 10)
                w.setBlockState(c.add(x, 0, z), r.nextBoolean() ? p.weathered : p.trim, 2);
        }
    }

    private static boolean idWater(Palette p) { return p.waterFeature; }

    private static void buildSectMonument(ServerWorld w, BlockPos c, Palette p) {
        // Монумент секты в центре двора: ступенчатый постамент и высокая духовная печать.
        for (int y = 0; y <= 4; y++) {
            int radius = 4 - y;
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
                w.setBlockState(c.add(x, y, z), y == 4 ? p.core : p.trim, 2);
        }
        for (int y = 5; y <= 12; y++) {
            w.setBlockState(c.add(0, y, 0), y == 12 ? p.accent : p.column, 2);
            if (y % 2 == 0) {
                w.setBlockState(c.add(1, y, 0), p.accent, 2);
                w.setBlockState(c.add(-1, y, 0), p.accent, 2);
            }
        }
        w.setBlockState(c.add(0, 13, 0), p.lamp, 3);
    }

    /**
     * У каждой древней секты есть собственный архитектурный знак.
     * Эти элементы меняют силуэт и планировку комплекса, а не только палитру.
     */
    private static void buildSectIdentityFeature(ServerWorld w, BlockPos c, Palette p, String id) {
        if ("jade_lotus".equals(id)) {
            // Нефритовый сад: два бассейна, островки и переход через воду.
            for (int side : new int[]{-1, 1}) {
                int cx = side * 12;
                for (int x = -3; x <= 3; x++) for (int z = -4; z <= 4; z++) {
                    boolean rim = Math.abs(x) == 3 || Math.abs(z) == 4;
                    w.setBlockState(c.add(cx + x, 0, 5 + z),
                            rim ? p.trim : Blocks.WATER.getDefaultState(), 2);
                    if (rim && (x + z) % 3 == 0)
                        w.setBlockState(c.add(cx + x, 1, 5 + z), p.weathered, 2);
                }
                for (int z = -3; z <= 3; z++)
                    w.setBlockState(c.add(cx, 1, 5 + z), p.roof, 2);
                w.setBlockState(c.add(cx, 2, 5), p.core, 3);
            }
            for (int z = 1; z <= 9; z++)
                w.setBlockState(c.add(0, 1, z), z % 2 == 0 ? p.trim : Blocks.STONE_BRICK_SLAB.getDefaultState(), 2);
        } else if ("heaven_thunder".equals(id)) {
            // Грозовой алтарь: широкая ступенчатая площадка и четыре громоотвода.
            for (int y = 0; y <= 3; y++) {
                int radius = 6 - y;
                for (int x = -radius; x <= radius; x++)
                    for (int z = -radius; z <= radius; z++)
                        w.setBlockState(c.add(x, y, 14 + z), y == 3 ? p.core : p.trim, 2);
            }
            for (int x : new int[]{-5, 5}) for (int z : new int[]{9, 19}) {
                for (int y = 4; y <= 11; y++)
                    w.setBlockState(c.add(x, y, z), y == 11 ? p.accent : Blocks.OBSIDIAN.getDefaultState(), 2);
                w.setBlockState(c.add(x, 12, z), Blocks.END_ROD.getDefaultState(), 3);
            }
            w.setBlockState(c.add(0, 4, 14), p.lamp, 3);
        } else if ("void_keepers".equals(id)) {
            // Печать Пустоты: разомкнутый каменный круг с парящими на стойках осколками.
            for (int angle = 0; angle < 16; angle++) {
                double a = angle * Math.PI / 8.0D;
                int x = (int) Math.round(Math.cos(a) * 8);
                int z = (int) Math.round(Math.sin(a) * 8) + 8;
                if (angle == 0 || angle == 7 || angle == 8) continue;
                w.setBlockState(c.add(x, 2, z), p.trim, 2);
                w.setBlockState(c.add(x, 3, z), p.accent, 2);
            }
            for (int x : new int[]{-8, 8}) for (int z : new int[]{0, 16}) {
                for (int y = 0; y <= 7; y++)
                    w.setBlockState(c.add(x, y, z), y == 7 ? p.core : p.column, 2);
                w.setBlockState(c.add(x, 8, z), Blocks.END_ROD.getDefaultState(), 3);
            }
            w.setBlockState(c.add(0, 3, 8), p.lamp, 3);
        } else {
            // Зал Меча: тренировочный двор с каменными клинками и дорожкой.
            for (int z = 2; z <= 16; z++) {
                w.setBlockState(c.add(0, 0, z), p.trim, 2);
                if (z % 2 == 0) {
                    w.setBlockState(c.add(-1, 0, z), p.weathered, 2);
                    w.setBlockState(c.add(1, 0, z), p.weathered, 2);
                }
            }
            for (int x : new int[]{-10, -5, 5, 10}) {
                for (int y = 0; y <= 5; y++)
                    w.setBlockState(c.add(x, y, 12), y == 5 ? p.accent : p.column, 2);
                w.setBlockState(c.add(x, 6, 12), Blocks.IRON_BARS.getDefaultState(), 2);
                w.setBlockState(c.add(x, 7, 12), p.roof, 2);
            }
            for (int x = -4; x <= 4; x += 2)
                w.setBlockState(c.add(x, 1, 18), Blocks.STONE_BRICK_WALL.getDefaultState(), 2);
        }
    }

    /** Обставляет главный зал как древнее святилище, а не пустую коробку. */
    private static void buildHallInterior(ServerWorld w, BlockPos c, Palette p, String id) {
        int hz = -8;
        // Центральный помост и трон/алтарь предка.
        for (int y = 1; y <= 3; y++) {
            int radius = 4 - y;
            for (int x = -radius; x <= radius; x++) {
                w.setBlockState(c.add(x, y, hz - 1), y == 3 ? p.core : p.trim, 2);
            }
        }
        w.setBlockState(c.add(0, 4, hz - 1), p.lamp, 3);
        // Ряды реликвариев и архивных ниш вдоль боковых стен.
        for (int side : new int[]{-1, 1}) {
            int x = side * 7;
            for (int z : new int[]{-4, 0, 4}) {
                w.setBlockState(c.add(x, 1, hz + z), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 2);
                w.setBlockState(c.add(x, 2, hz + z), p.accent, 2);
                w.setBlockState(c.add(x - side, 1, hz + z), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x - side, 2, hz + z), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
        }
        // Подвесные светильники и декоративные балки под крышей.
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-4, 0, 4}) {
            w.setBlockState(c.add(x, 7, hz + z), Blocks.CHAIN.getDefaultState(), 2);
            w.setBlockState(c.add(x, 6, hz + z), p.lamp, 3);
        }
        // Ковровая церемониальная дорожка к алтарю.
        for (int z = -5; z <= 5; z++) {
            w.setBlockState(c.add(0, 1, hz + z), "heaven_thunder".equals(id)
                    ? Blocks.RED_CARPET.getDefaultState() : Blocks.BLUE_CARPET.getDefaultState(), 2);
        }
    }

    /** Добавляет памятные стелы и малые святилища во внутреннем дворе. */
    private static void buildMemorialCourtyard(ServerWorld w, BlockPos c, Palette p) {
        for (int side : new int[]{-1, 1}) {
            int x = side * 11;
            for (int z : new int[]{-1, 7, 15}) {
                for (int y = 0; y <= 4; y++) {
                    w.setBlockState(c.add(x, y, z), y == 4 ? p.accent : p.column, 2);
                }
                w.setBlockState(c.add(x, 5, z), p.lamp, 3);
                w.setBlockState(c.add(x - side, 1, z), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 2);
            }
        }
        // Низкие алтарные столы и реликвии в боковых павильонах.
        for (int x : new int[]{-13, 13}) {
            w.setBlockState(c.add(x, 1, -7), Blocks.LECTERN.getDefaultState(), 3);
            w.setBlockState(c.add(x, 1, 9), Blocks.CAULDRON.getDefaultState(), 3);
            w.setBlockState(c.add(x, 2, 9), p.core, 3);
        }
    }

    private static void buildSurfaceTreasures(ServerWorld w, BlockPos c, String id, Random r) {
        BlockPos chestPos = c.add(id.equals("void_keepers") ? 16 : -16, 0, 0);
        w.setBlockState(chestPos, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH), 3);
        if (w.getTileEntity(chestPos) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) w.getTileEntity(chestPos);
            chest.setInventorySlotContents(0, new ItemStack(Items.ENCHANTED_BOOK));
            chest.setInventorySlotContents(1, new ItemStack(Items.PRISMARINE_CRYSTALS, 3 + r.nextInt(5)));
            chest.setInventorySlotContents(2, new ItemStack(Items.GOLD_INGOT, 4 + r.nextInt(5)));
            chest.markDirty();
        }
    }

    private static final class Palette {
        final BlockState floor, wall, column, trim, roof, accent, core, weathered, stair, lamp;
        final boolean waterFeature;
        Palette(BlockState floor, BlockState wall, BlockState column, BlockState trim,
                BlockState roof, BlockState accent, BlockState core, BlockState weathered,
                BlockState stair, BlockState lamp, boolean waterFeature) {
            this.floor=floor; this.wall=wall; this.column=column; this.trim=trim; this.roof=roof;
            this.accent=accent; this.core=core; this.weathered=weathered; this.stair=stair;
            this.lamp=lamp; this.waterFeature=waterFeature;
        }
        static Palette forSect(String id) {
            BlockState jadeBrick = ModBlocks.CELESTIAL_JADE_BRICKS.get().getDefaultState();
            BlockState runeStone = ModBlocks.ANCIENT_RUNE_STONE.get().getDefaultState();
            BlockState altar = ModBlocks.SPIRIT_ALTAR.get().getDefaultState();
            BlockState jadeSlab = ModBlocks.JADE_SLAB.get().getDefaultState();
            if ("jade_lotus".equals(id)) return new Palette(
                    Blocks.STONE_BRICKS.getDefaultState(), runeStone, Blocks.QUARTZ_PILLAR.getDefaultState(),
                    Blocks.DARK_PRISMARINE.getDefaultState(), Blocks.STONE_BRICK_SLAB.getDefaultState(),
                    jadeBrick, altar, Blocks.MOSSY_STONE_BRICKS.getDefaultState(),
                    Blocks.STONE_BRICK_STAIRS.getDefaultState(), Blocks.LANTERN.getDefaultState(), true);
            if ("heaven_thunder".equals(id)) return new Palette(
                    Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), runeStone,
                    Blocks.OBSIDIAN.getDefaultState(), Blocks.GILDED_BLACKSTONE.getDefaultState(),
                    jadeSlab, Blocks.GOLD_BLOCK.getDefaultState(), altar,
                    Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState(),
                    Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.getDefaultState(), Blocks.SOUL_LANTERN.getDefaultState(), false);
            if ("void_keepers".equals(id)) return new Palette(
                    Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), runeStone,
                    Blocks.CRYING_OBSIDIAN.getDefaultState(), Blocks.PURPUR_BLOCK.getDefaultState(),
                    jadeSlab, Blocks.PURPUR_PILLAR.getDefaultState(), altar,
                    Blocks.CRACKED_STONE_BRICKS.getDefaultState(),
                    Blocks.PURPUR_STAIRS.getDefaultState(), Blocks.SOUL_LANTERN.getDefaultState(), false);
            return new Palette(
                    Blocks.STONE_BRICKS.getDefaultState(), runeStone, Blocks.QUARTZ_PILLAR.getDefaultState(),
                    Blocks.LAPIS_BLOCK.getDefaultState(), jadeSlab, jadeBrick,
                    altar, Blocks.CRACKED_STONE_BRICKS.getDefaultState(),
                    Blocks.STONE_BRICK_STAIRS.getDefaultState(), Blocks.LANTERN.getDefaultState(), false);
        }
    }
}