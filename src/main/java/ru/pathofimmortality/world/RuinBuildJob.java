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
    /** Сетка проверки построек через один блок: быстрее, но достаточно плотная для домов и стен. */
    private static final int SURVEY_STRIDE = 2;
    /** Бюджет работы за один тик. */
    private static final long TICK_BUDGET_NANOS = 20_000_000L;
    /** Чанк, где игрок провёл больше 5 минут, считаем обжитым. */
    private static final long LIVED_IN_TICKS = 6000L;
    private static final int RETRY_TICKS = 1200;

    private enum Phase { LOAD, LOAD_RESUME, SURVEY, CLEAR, PLACE, CONNECT, FOUNDATION, DUNGEON, DONE, FAILED }

    final ServerWorld world;
    final AncientSectWorldData data;
    final AncientSectWorldData.AncientSectRecord sect;
    private final Random random;
    private final List<BlockPos> candidates = new ArrayList<>();
    private final List<BlockPos> connectable = new ArrayList<>();
    private final int[] heights = new int[225];
    private List<RuinTemplate.Entry> blocks;
    private Phase phase = Phase.LOAD;
    private int candidate, cursor, wet, cooldown, constructionBlocks, dungeonStep;
    private BlockPos center;
    /** Чанк только что загружен: остальная работа подождёт следующего тика. */
    private boolean yield;

    RuinBuildJob(ServerWorld world, AncientSectWorldData data, AncientSectWorldData.AncientSectRecord sect) {
        this.world = world;
        this.data = data;
        this.sect = sect;
        this.random = new Random(world.getSeed() ^ sect.id.hashCode());
        if (sect.isStarted()) {
            // После перезахода сначала снова загружаем весь прямоугольник стройки.
            // Это исключает случайные синхронные подгрузки чанков во время очистки.
            center = sect.getPosition();
            phase = Phase.LOAD_RESUME;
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
        phase = Phase.LOAD;
    }

    /** @return true, когда руина полностью построена. */
    boolean tick() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
        yield = false;
        do {
            try {
                step();
            } catch (RuntimeException error) {
                LOGGER.error("Ruin {}: build step failed; stopping this ruin safely", sect.id, error);
                AncientRuinGenerator.markFailed(sect.id);
                phase = Phase.FAILED;
            }
        } while (phase != Phase.DONE && phase != Phase.FAILED
                && cooldown == 0 && !yield && System.nanoTime() < deadline);
        return phase == Phase.DONE || phase == Phase.FAILED;
    }

    private void step() {
        switch (phase) {
            case LOAD: load(); break;
            case LOAD_RESUME: loadResume(); break;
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
        yield = true;
        if (chunk.getInhabitedTime() > LIVED_IN_TICKS) {
            reject();
            return;
        }
        if (++cursor >= width * depth) {
            cursor = 0;
            wet = 0;
            constructionBlocks = 0;
            center = null;
            phase = Phase.SURVEY;
        }
    }

    /** При восстановлении незавершённой руины подготавливаем чанки до начала записи блоков. */
    private void loadResume() {
        int minX = (center.getX() - RADIUS - 2) >> 4;
        int minZ = (center.getZ() - RADIUS - 2) >> 4;
        int width = ((center.getX() + RADIUS + 2) >> 4) - minX + 1;
        int depth = ((center.getZ() + RADIUS + 2) >> 4) - minZ + 1;
        world.getChunk(minX + cursor % width, minZ + cursor / width);
        yield = true;
        if (++cursor >= width * depth) {
            cursor = 0;
            phase = Phase.CLEAR;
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
                int median = sorted[112];
                // Подземелье уходит на 40 блоков вниз; ниже 48-й высоты оно не поместится.
                if (median < 48 || median > 200) {
                    reject();
                    return;
                }
                center = new BlockPos(c.getX(), median, c.getZ());
            }
            return;
        }
        int column = cursor - heights.length;
        int sampleSize = (2 * RADIUS) / SURVEY_STRIDE + 1;
        int scanColumns = sampleSize * sampleSize;
        int x = c.getX() - RADIUS + (column / sampleSize) * SURVEY_STRIDE;
        int z = c.getZ() - RADIUS + (column % sampleSize) * SURVEY_STRIDE;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int y = Math.max(1, center.getY() - 48); y <= center.getY() + CLEAR_HEIGHT; y++) {
            pos.setPos(x, y, z);
            if (isManMade(pos)) {
                reject();
                return;
            }
        }
        if (++cursor < heights.length + scanColumns) return;

        int[] sorted = heights.clone();
        Arrays.sort(sorted);
        int spread = sorted[202] - sorted[22];
        // Не ставим огромный комплекс на склоне или в заболоченной низине.
        // Если ни одна площадка не подходит, поиск повторится позднее.
        // После нескольких переносов соглашаемся на более неровное место: основание всё сгладит.
        int limit = sect.getMoves() >= 3 ? 24 : 12;
        if (spread <= limit && wet <= limit) {
            // Принимаем первую площадку в допустимых пределах, не тратя минуты
            // на проверку десятков соседних вариантов.
            startBuilding();
            return;
        }
        nextCandidate();
    }

    /**
     * Защищаем явные следы поселения сразу, а кладку и декоративные блоки
     * учитываем накопительно: одиночный природный блок не должен блокировать площадку.
     */
    private boolean isManMade(BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return false;
        Block block = state.getBlock();
        // Глубоко под землёй доски, заборы и факелы - это обычно природные шахты.
        // Там ищем только то, что ставит игрок.
        if (pos.getY() < center.getY() - 8) {
            return state.isIn(BlockTags.BEDS) || block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE
                    || block == Blocks.BARREL || block == Blocks.ENCHANTING_TABLE
                    || block == Blocks.BREWING_STAND || block == Blocks.ANVIL;
        }
        if (state.hasTileEntity() || state.isIn(BlockTags.PLANKS) || state.isIn(BlockTags.DOORS)
                || state.isIn(BlockTags.BEDS) || state.isIn(BlockTags.WOOL) || state.isIn(BlockTags.FENCES)
                || block == Blocks.FARMLAND || block == Blocks.TORCH || block == Blocks.WALL_TORCH
                || block == Blocks.GLASS || block == Blocks.GLASS_PANE || block == Blocks.LADDER
                || block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE || block == Blocks.CHEST
                || block == Blocks.BARREL || block == Blocks.LANTERN || block == Blocks.SOUL_LANTERN
                || block == Blocks.CAMPFIRE || block == Blocks.BELL || block == Blocks.BREWING_STAND
                || block == Blocks.ENCHANTING_TABLE || block == Blocks.ANVIL || block == Blocks.LECTERN) {
            return true;
        }
        if (block == Blocks.COBBLESTONE || block == Blocks.MOSSY_COBBLESTONE
                || block == Blocks.STONE_BRICKS || block == Blocks.MOSSY_STONE_BRICKS
                || block == Blocks.CRACKED_STONE_BRICKS || block == Blocks.BRICKS
                || block == Blocks.SMOOTH_STONE || block == Blocks.POLISHED_GRANITE
                || block == Blocks.POLISHED_DIORITE || block == Blocks.POLISHED_ANDESITE
                || block == Blocks.QUARTZ_BLOCK || block == Blocks.PRISMARINE
                || block == Blocks.PRISMARINE_BRICKS || block == Blocks.DARK_PRISMARINE
                || block == Blocks.SEA_LANTERN || block == Blocks.NETHER_BRICKS
                || block == Blocks.RED_NETHER_BRICKS || block == Blocks.END_STONE_BRICKS
                || block == Blocks.PURPUR_BLOCK || block == Blocks.OBSIDIAN) {
            constructionBlocks++;
            return constructionBlocks >= 16;
        }
        return false;
    }

    private void reject() {
        LOGGER.info("Ruin {}: site {} skipped, it looks inhabited", sect.id, candidates.get(candidate));
        nextCandidate();
    }

    private void nextCandidate() {
        cursor = 0;
        constructionBlocks = 0;
        if (++candidate < candidates.size()) {
            phase = Phase.LOAD;
        } else if (data.relocate(world, sect)) {
            LOGGER.warn("Ruin {}: no suitable site here, moved to {}", sect.id, sect.getPosition());
            announceMove();
            // Задание завершается; стройка начнётся, когда игрок подойдёт к новому месту.
            phase = Phase.DONE;
        } else {
            LOGGER.warn("Ruin {}: every nearby site is inhabited or unsuitable, will retry later", sect.id);
            resetSearch();
            cooldown = RETRY_TICKS;
        }
    }

    private void announceMove() {
        for (net.minecraft.entity.player.ServerPlayerEntity player : world.getPlayers()) {
            player.sendStatusMessage(new net.minecraft.util.text.StringTextComponent(
                    "§eЗдесь нет следов «" + sect.name + "». Новые координаты: /poi ruins"), false);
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
            try {
                blocks = RuinTemplate.load(sect.id);
                phase = Phase.PLACE;
            } catch (RuntimeException error) {
                LOGGER.error("Ruin {}: template could not be loaded; generation stopped safely", sect.id, error);
                AncientRuinGenerator.markFailed(sect.id);
                phase = Phase.FAILED;
            }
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
        try {
            dungeonStep = AncientDungeonBuilder.buildStep(world, center, sect.id, dungeonStep);
            if (dungeonStep >= AncientDungeonBuilder.getBuildStepCount()) {
                sect.markGenerated();
                data.markDirty();
                LOGGER.info("Ruin {}: finished", sect.id);
                phase = Phase.DONE;
            }
        } catch (RuntimeException error) {
            LOGGER.error("Ruin {}: dungeon generation failed; generation stopped safely", sect.id, error);
            AncientRuinGenerator.markFailed(sect.id);
            phase = Phase.FAILED;
        }
    }
}
