package ru.pathofimmortality.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tags.BlockTags;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.server.ServerWorld;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Строит одну руину маленькими порциями, чтобы сервер не замирал:
 * поиск площадки -> расчистка -> блоки -> соединения -> основание -> подземелье.
 */
final class RuinBuildJob {
    private static final Logger LOGGER = LogManager.getLogger();
    /** Половина ширины площадки: шаблоны 77x77, см. tools/build_ruins.py. */
    static final int RADIUS = 38;
    /** Нижний слой шаблона относительно пола владения. */
    static final int TEMPLATE_BOTTOM = -4;
    private static final int CLEAR_HEIGHT = 40;
    /** Бюджет работы за один тик. */
    private static final long TICK_BUDGET_NANOS = 20_000_000L;
    /** Чанк, где игрок провёл больше 5 минут, считаем обжитым. */
    private static final long LIVED_IN_TICKS = 6000L;
    private static final int RETRY_TICKS = 1200;

    private enum Phase { LOAD, SURVEY, CLEAR, PLACE, CONNECT, FOUNDATION, DUNGEON, DONE }

    final ServerWorld world;
    final AncientSectWorldData data;
    final AncientSectWorldData.AncientSectRecord sect;
    private final Random random;
    private final List<BlockPos> candidates = new ArrayList<>();
    private final List<BlockPos> connectable = new ArrayList<>();
    private final int[] heights = new int[225];
    private List<RuinTemplate.Entry> blocks;
    private Phase phase = Phase.LOAD;
    private int candidate, cursor, wet, cooldown;
    private BlockPos best, center;
    private int bestScore = Integer.MAX_VALUE;

    RuinBuildJob(ServerWorld world, AncientSectWorldData data, AncientSectWorldData.AncientSectRecord sect) {
        this.world = world;
        this.data = data;
        this.sect = sect;
        this.random = new Random(world.getSeed() ^ sect.id.hashCode());
        if (sect.isStarted()) {
            // Стройку прервал выход из мира: продолжаем ровно на том же месте.
            center = sect.getPosition();
            phase = Phase.CLEAR;
        } else {
            resetSearch();
        }
    }

    private void resetSearch() {
        BlockPos origin = sect.getPosition();
        candidates.clear();
        for (int step : new int[]{0, 32, 96}) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if ((step == 0) == (dx == 0 && dz == 0)) candidates.add(origin.add(dx * step, 0, dz * step));
            }
        }
        candidate = 0;
        cursor = 0;
        best = null;
        bestScore = Integer.MAX_VALUE;
        phase = Phase.LOAD;
    }

    /** @return true, когда руина полностью построена. */
    boolean tick() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
        do {
            step();
        } while (phase != Phase.DONE && cooldown == 0 && System.nanoTime() < deadline);
        return phase == Phase.DONE;
    }

    private void step() {
        switch (phase) {
            case LOAD: load(); break;
            case SURVEY: survey(); break;
            case CLEAR: clear(); break;
            case PLACE: place(); break;
            case CONNECT: connect(); break;
            case FOUNDATION: foundation(); break;
            case DUNGEON: dungeon(); break;
            default: break;
        }
    }

    // ---------- поиск площадки ----------

    private void load() {
        BlockPos c = candidates.get(candidate);
        int minX = (c.getX() - RADIUS - 2) >> 4, minZ = (c.getZ() - RADIUS - 2) >> 4;
        int width = ((c.getX() + RADIUS + 2) >> 4) - minX + 1;
        int depth = ((c.getZ() + RADIUS + 2) >> 4) - minZ + 1;
        Chunk chunk = world.getChunk(minX + cursor % width, minZ + cursor / width);
        if (chunk.getInhabitedTime() > LIVED_IN_TICKS) {
            reject();
            return;
        }
        if (++cursor >= width * depth) {
            cursor = 0;
            wet = 0;
            center = null;
            phase = Phase.SURVEY;
        }
    }

    /** Сначала замеряет рельеф, потом по столбцам ищет следы чужих построек. */
    private void survey() {
        BlockPos c = candidates.get(candidate);
        if (cursor < heights.length) {
            int x = c.getX() - 35 + 5 * (cursor / 15);
            int z = c.getZ() - 35 + 5 * (cursor % 15);
            int y = groundHeight(x, z);
            if (!world.getBlockState(new BlockPos(x, y - 1, z)).getFluidState().isEmpty()) wet++;
            heights[cursor++] = y;
            if (cursor == heights.length) {
                int[] sorted = heights.clone();
                Arrays.sort(sorted);
                // Не ниже 53: под руиной должны поместиться три яруса подземелья.
                center = new BlockPos(c.getX(), Math.max(53, Math.min(200, sorted[112])), c.getZ());
            }
            return;
        }
        int column = cursor - heights.length;
        int size = 2 * RADIUS + 1;
        int x = c.getX() - RADIUS + column / size;
        int z = c.getZ() - RADIUS + column % size;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int y = center.getY() - 8; y <= center.getY() + CLEAR_HEIGHT; y++) {
            pos.setPos(x, y, z);
            if (isManMade(pos)) {
                reject();
                return;
            }
        }
        if (++cursor < heights.length + size * size) return;

        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        int spread = sorted[202] - sorted[22];
        int score = spread * 10 + wet * 4 + candidate;
        if (score < bestScore) {
            bestScore = score;
            best = center;
        }
        if (candidate == 0 && spread <= 3 && wet == 0) startBuilding();
        else nextCandidate();
    }

    /** Сундуки, кровати, двери, доски и т.п. - значит, здесь кто-то строил (игрок или деревня). */
    private boolean isManMade(BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return false;
        return state.hasTileEntity() || state.isIn(BlockTags.PLANKS) || state.isIn(BlockTags.DOORS)
                || state.isIn(BlockTags.BEDS) || state.isIn(BlockTags.WOOL) || state.isIn(BlockTags.FENCES)
                || state.getBlock() == Blocks.FARMLAND || state.getBlock() == Blocks.TORCH || state.getBlock() == Blocks.GLASS;
    }

    private void reject() {
        LOGGER.info("Ruin {}: site {} skipped, it looks inhabited", sect.id, candidates.get(candidate));
        nextCandidate();
    }

    private void nextCandidate() {
        cursor = 0;
        if (++candidate < candidates.size()) {
            phase = Phase.LOAD;
        } else if (best != null) {
            center = best;
            startBuilding();
        } else {
            LOGGER.warn("Ruin {}: every nearby site is inhabited, will retry later", sect.id);
            resetSearch();
            cooldown = RETRY_TICKS;
        }
    }

    private void startBuilding() {
        sect.setGeneratedPosition(center);
        sect.markStarted();
        data.markDirty();
        LOGGER.info("Ruin {}: building at {}", sect.id, center);
        cursor = 0;
        phase = Phase.CLEAR;
    }

    /** Высота грунта без учёта деревьев, травы и снега. Для воды - уровень поверхности. */
    private int groundHeight(int x, int z) {
        // getHeight не подгружает чанк и для выгруженного возвращает 0, а мы работаем несколько тиков.
        world.getChunk(x >> 4, z >> 4);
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

    // ---------- строительство ----------

    private void clear() {
        int size = 2 * RADIUS + 1;
        int dx = cursor / size - RADIUS, dz = cursor % size - RADIUS;
        if (2 * RADIUS - Math.abs(dx) - Math.abs(dz) >= 10) {
            BlockPos.Mutable pos = new BlockPos.Mutable();
            for (int dy = CLEAR_HEIGHT; dy >= 0; dy--) {
                pos.setPos(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                if (!world.isAirBlock(pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2 | 16);
            }
        }
        if (++cursor >= size * size) {
            cursor = 0;
            blocks = RuinTemplate.load(sect.id);
            phase = Phase.PLACE;
        }
    }

    /** Флаг 16 отключает реакцию соседей: лозы и фонари не осыпаются, пока нет опоры. */
    private void place() {
        for (int i = 0; i < 64 && cursor < blocks.size(); i++, cursor++) {
            RuinTemplate.Entry e = blocks.get(cursor);
            BlockPos pos = center.add(e.x - RADIUS, e.y + TEMPLATE_BOTTOM, e.z - RADIUS);
            world.setBlockState(pos, e.state, 2 | 16);
            Block block = e.state.getBlock();
            if (block instanceof StairsBlock || block instanceof WallBlock
                    || block instanceof FenceBlock || block instanceof PaneBlock) connectable.add(pos);
            if (e.items != null) fillChest(pos, e);
        }
        if (cursor >= blocks.size()) {
            cursor = 0;
            phase = Phase.CONNECT;
        }
    }

    private void fillChest(BlockPos pos, RuinTemplate.Entry e) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof ChestTileEntity)) return;
        ChestTileEntity chest = (ChestTileEntity) tile;
        for (int i = 0; i < e.items.size(); i++) {
            CompoundNBT item = e.items.getCompound(i);
            chest.setInventorySlotContents(item.getByte("Slot"), ItemStack.read(item));
        }
        chest.markDirty();
    }

    private void connect() {
        for (int i = 0; i < 64 && cursor < connectable.size(); i++, cursor++) {
            BlockPos pos = connectable.get(cursor);
            BlockState old = world.getBlockState(pos);
            BlockState shaped = Block.getValidBlockForPosition(old, world, pos);
            if (shaped != old && !shaped.isAir()) world.setBlockState(pos, shaped, 2 | 16);
        }
        if (cursor >= connectable.size()) {
            cursor = 0;
            phase = Phase.FOUNDATION;
        }
    }

    /** Продолжает основание террасы вниз до грунта. */
    private void foundation() {
        int size = 2 * RADIUS + 1;
        int dx = cursor / size - RADIUS, dz = cursor % size - RADIUS;
        if (!world.isAirBlock(center.add(dx, TEMPLATE_BOTTOM, dz))) {
            boolean dark = "heaven_thunder".equals(sect.id) || "void_keepers".equals(sect.id);
            BlockState main = (dark ? Blocks.BLACKSTONE : Blocks.STONE_BRICKS).getDefaultState();
            BlockState worn = (dark ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS
                    : Blocks.MOSSY_STONE_BRICKS).getDefaultState();
            int top = center.getY() + TEMPLATE_BOTTOM - 1;
            for (int y = top; y > top - 40 && y > 1; y--) {
                BlockPos pos = new BlockPos(center.getX() + dx, y, center.getZ() + dz);
                BlockState old = world.getBlockState(pos);
                if (old.getMaterial().blocksMovement() && !old.isIn(BlockTags.LOGS)
                        && !old.isIn(BlockTags.LEAVES)) break;
                world.setBlockState(pos, random.nextInt(5) == 0 ? worn : main, 2);
            }
        }
        if (++cursor >= size * size) phase = Phase.DUNGEON;
    }

    private void dungeon() {
        AncientDungeonBuilder.build(world, center, sect.id);
        sect.markGenerated();
        data.markDirty();
        LOGGER.info("Ruin {}: finished", sect.id);
        phase = Phase.DONE;
    }
}
