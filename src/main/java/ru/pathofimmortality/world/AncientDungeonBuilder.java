package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;
import ru.pathofimmortality.entity.AncientGuardianEntity;
import ru.pathofimmortality.registry.ModEntities;
import ru.pathofimmortality.registry.ModBlocks;

import java.util.Random;

/**
 * Многоуровневое подземное владение: архив, зал испытаний и запечатанное
 * святилище предка. Все помещения соединены лестничной шахтой и коридорами.
 */
public final class AncientDungeonBuilder {
    private static final boolean ENABLE_GUARDIAN_SPAWNING = true;
    private AncientDungeonBuilder() { }

    /** Число небольших этапов, чтобы не строить всё подземелье за один серверный тик. */
    public static int getBuildStepCount() { return 10; }

    /**
     * Выполняет один этап подземелья и возвращает индекс следующего этапа.
     * Этапы сделаны повторяемыми: если мир сохранится между ними, генератор
     * безопасно продолжит с начала подземелья на той же площадке.
     */
    public static int buildStep(ServerWorld world, BlockPos surface, String sectId, int step) {
        int libraryY = surface.getY() - 12;
        int trialY = surface.getY() - 26;
        int vaultY = surface.getY() - 40;
        if (vaultY < 8 || step >= getBuildStepCount()) return getBuildStepCount();

        BlockState brick = brickFor(sectId);
        BlockState trim = trimFor(sectId);
        BlockPos library = new BlockPos(surface.getX(), libraryY, surface.getZ());
        BlockPos trial = new BlockPos(surface.getX(), trialY, surface.getZ());
        BlockPos vault = new BlockPos(surface.getX(), vaultY, surface.getZ());
        long seed = world.getSeed() ^ ((long) sectId.hashCode() * 341873128712L)
                ^ (0x9E3779B97F4A7C15L * (step + 1L));
        Random random = new Random(seed);

        switch (step) {
            case 0: carveRoom(world, library, 11, 8, 7, brick, sectId); break;
            case 1: carveRoom(world, trial, 12, 10, 8, brick, sectId); break;
            case 2: carveRoom(world, vault, 9, 9, 9, brick, sectId); break;
            case 3: buildShaft(world, surface, libraryY, trialY, vaultY, brick, trim); break;
            case 4: connectToShaft(world, library, brick); break;
            case 5: connectToShaft(world, trial, brick); break;
            case 6: connectToShaft(world, vault, brick); break;
            case 7: buildArchive(world, library, sectId, random, brick, trim); break;
            case 8: buildTrialHall(world, trial, sectId, random, brick, trim); break;
            case 9: buildAncestorSanctum(world, vault, sectId, random, brick, trim); break;
            default: break;
        }
        return step + 1;
    }

    /** Совместимый синхронный вход для старых вызовов и инструментальных тестов. */
    public static void build(ServerWorld world, BlockPos surface, String sectId) {
        for (int step = 0; step < getBuildStepCount(); step++)
            buildStep(world, surface, sectId, step);
    }

    private static BlockState brickFor(String id) {
        if ("heaven_thunder".equals(id)) return Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
        if ("void_keepers".equals(id)) return Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
        if ("jade_lotus".equals(id)) return Blocks.PRISMARINE_BRICKS.getDefaultState();
        return Blocks.STONE_BRICKS.getDefaultState();
    }

    private static BlockState trimFor(String id) {
        if ("heaven_thunder".equals(id)) return Blocks.GILDED_BLACKSTONE.getDefaultState();
        if ("void_keepers".equals(id)) return Blocks.PURPUR_BLOCK.getDefaultState();
        if ("jade_lotus".equals(id)) return Blocks.SEA_LANTERN.getDefaultState();
        return Blocks.LAPIS_BLOCK.getDefaultState();
    }

    private static void carveRoom(ServerWorld w, BlockPos c, int rx, int rz, int height,
                                  BlockState brick, String sectId) {
        BlockState cracked = "heaven_thunder".equals(sectId)
                ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState()
                : Blocks.CRACKED_STONE_BRICKS.getDefaultState();
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            for (int y = -1; y <= height; y++) {
                BlockPos pos = c.add(x, y, z);
                boolean shell = y == -1 || y == height || Math.abs(x) == rx || Math.abs(z) == rz;
                if (shell) {
                    boolean damaged = (Math.abs(x) == rx || Math.abs(z) == rz)
                            && y > 0 && y < height && ((x * 3 + z + y) & 7) == 0;
                    w.setBlockState(pos, damaged ? cracked : brick, 2);
                } else {
                    w.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
                }
            }
        }
        // Ribbed ceiling and heavy corner piers.
        for (int x : new int[]{-rx + 1, rx - 1}) for (int z : new int[]{-rz + 1, rz - 1}) {
            for (int y = 0; y <= height; y++) w.setBlockState(c.add(x, y, z), brick, 2);
        }
    }

    private static void buildShaft(ServerWorld w, BlockPos surface, int libraryY, int trialY,
                                   int vaultY, BlockState brick, BlockState trim) {
        int x = surface.getX() - 8;
        int z = surface.getZ();
        // Reinforced 5x5 shaft, naturally connected to all three levels.
        for (int y = vaultY + 1; y < surface.getY(); y++) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                BlockPos pos = new BlockPos(x + dx, y, z + dz);
                w.setBlockState(pos, wall ? brick : Blocks.AIR.getDefaultState(), 2);
            }
            w.setBlockState(new BlockPos(x - 1, y, z), Blocks.LADDER.getDefaultState()
                    .with(net.minecraft.block.LadderBlock.FACING, Direction.EAST), 3);
            if (y % 5 == 0) w.setBlockState(new BlockPos(x + 1, y, z), trim, 3);
        }
        for (int y : new int[]{libraryY, trialY, vaultY}) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                w.setBlockState(new BlockPos(x + dx, y, z + dz), brick, 2);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                w.setBlockState(new BlockPos(x + dx, y, z + dz), Blocks.AIR.getDefaultState(), 2);
            w.setBlockState(new BlockPos(x, y + 1, z), trim, 3);
        }
    }

    private static void connectToShaft(ServerWorld w, BlockPos c, BlockState brick) {
        int shaftX = c.getX() - 8;
        int y = c.getY() + 1;
        int z = c.getZ();
        for (int x = c.getX() - 10; x <= c.getX() - 9; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                w.setBlockState(new BlockPos(x, y, z + dz), Blocks.AIR.getDefaultState(), 2);
                w.setBlockState(new BlockPos(x, y + 1, z + dz), Blocks.AIR.getDefaultState(), 2);
            }
        }
        // Open a doorway in the western wall of each chamber.
        for (int dy = 0; dy <= 3; dy++) for (int dz = -1; dz <= 1; dz++)
            w.setBlockState(c.add(-11, dy, dz), Blocks.AIR.getDefaultState(), 2);
    }

    private static void buildArchive(ServerWorld w, BlockPos c, String id, Random random,
                                     BlockState brick, BlockState trim) {
        // Tall archive galleries, paired shelves, lecterns and a central reading table.
        for (int x = -9; x <= 9; x += 3) {
            for (int y = 0; y <= 4; y++) {
                w.setBlockState(c.add(x, y, -6), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x, y, 6), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
        }
        for (int z = -4; z <= 4; z += 2) {
            w.setBlockState(c.add(-9, 1, z), Blocks.BOOKSHELF.getDefaultState(), 2);
            w.setBlockState(c.add(9, 1, z), Blocks.BOOKSHELF.getDefaultState(), 2);
        }
        w.setBlockState(c.add(0, 0, 0), Blocks.ENCHANTING_TABLE.getDefaultState(), 3);
        w.setBlockState(c.add(0, 1, 0), trim, 3);
        w.setBlockState(c.add(0, 3, 0), Blocks.SOUL_LANTERN.getDefaultState(), 3);
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-4, 4}) {
            for (int y = 0; y <= 5; y++) w.setBlockState(c.add(x, y, z), brick, 2);
            w.setBlockState(c.add(x, 6, z), trim, 3);
        }
        BlockPos archiveChest = c.add(8, 0, 0);
        placeChest(w, archiveChest, Direction.WEST, new ItemStack[]{
                new ItemStack(Items.ENCHANTED_BOOK), new ItemStack(Items.BOOK, 8),
                new ItemStack(Items.EXPERIENCE_BOTTLE, 6), new ItemStack(Items.PRISMARINE_CRYSTALS, 3)
        });
        BlockPos secret = c.add(-8, -1, 0);
        w.setBlockState(secret, Blocks.CHEST.getDefaultState(), 3);
        if (w.getTileEntity(secret) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) w.getTileEntity(secret);
            chest.setInventorySlotContents(0, new ItemStack(Items.GOLD_INGOT, 4 + random.nextInt(5)));
            chest.setInventorySlotContents(1, new ItemStack(Items.ENDER_PEARL, 3));
            chest.markDirty();
        }
    }

    private static void buildTrialHall(ServerWorld w, BlockPos c, String id, Random random,
                                       BlockState brick, BlockState trim) {
        // Grand 25x21 trial chamber with four elemental pillars and a sunken central arena.
        for (int x = -9; x <= 9; x++) for (int z = -7; z <= 7; z++) {
            if (Math.abs(x) <= 5 && Math.abs(z) <= 4)
                w.setBlockState(c.add(x, -1, z), (Math.abs(x) == 5 || Math.abs(z) == 4)
                        ? Blocks.MAGMA_BLOCK.getDefaultState() : Blocks.POLISHED_BLACKSTONE.getDefaultState(), 2);
        }
        for (int x : new int[]{-8, 8}) for (int z : new int[]{-6, 6}) {
            for (int y = 0; y <= 6; y++) w.setBlockState(c.add(x, y, z), brick, 2);
            w.setBlockState(c.add(x, 7, z), trim, 3);
            w.setBlockState(c.add(x, 8, z), Blocks.SOUL_LANTERN.getDefaultState(), 3);
        }
        for (int x = -8; x <= 8; x += 4) {
            w.setBlockState(c.add(x, 0, -8), trim, 2);
            w.setBlockState(c.add(x, 0, 8), trim, 2);
        }
        // Four sealed side alcoves hold the trial's symbolic keys.
        for (int side : new int[]{-1, 1}) {
            int x = side * 10;
            for (int z : new int[]{-5, 5}) {
                for (int y = 0; y <= 4; y++) w.setBlockState(c.add(x, y, z), brick, 2);
                w.setBlockState(c.add(x, 1, z), Blocks.IRON_BARS.getDefaultState(), 3);
                w.setBlockState(c.add(x, 2, z), trim, 3);
                w.setBlockState(c.add(x, 3, z), Blocks.SOUL_LANTERN.getDefaultState(), 3);
            }
        }
        // Broken stepping stones form a route across the arena.
        for (int i = -4; i <= 4; i++) {
            w.setBlockState(c.add(i, -1, i / 2), trim, 2);
            if ((i & 1) == 0) w.setBlockState(c.add(i, 0, i / 2 + 1), Blocks.COBWEB.getDefaultState(), 2);
        }
        BlockPos reward = c.add(0, 0, -8);
        placeChest(w, reward, Direction.SOUTH, new ItemStack[]{
                new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.DIAMOND, 1 + random.nextInt(3)),
                new ItemStack(Items.EXPERIENCE_BOTTLE, 8), new ItemStack(Items.ENCHANTED_BOOK)
        });
    }

    private static void buildAncestorSanctum(ServerWorld w, BlockPos c, String id, Random random,
                                             BlockState brick, BlockState trim) {
        // Deepest chamber: circular altar, four memorial pillars, sealed treasure vault.
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
            if (x * x + z * z <= 49) {
                w.setBlockState(c.add(x, -1, z), trim, 2);
                if (x * x + z * z <= 25) w.setBlockState(c.add(x, 0, z), Blocks.AIR.getDefaultState(), 2);
            }
        }
        for (int x : new int[]{-7, 7}) for (int z : new int[]{-7, 7}) {
            for (int y = 0; y <= 7; y++) w.setBlockState(c.add(x, y, z), brick, 2);
            w.setBlockState(c.add(x, 8, z), trim, 3);
        }
        for (int x : new int[]{-5, 5}) for (int z : new int[]{-5, 5}) {
            for (int y = 0; y <= 6; y++) w.setBlockState(c.add(x, y, z), brick, 2);
            w.setBlockState(c.add(x, 7, z), trim, 3);
        }
        for (int y = 0; y <= 3; y++) {
            int radius = 4 - y;
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (y == 0 || x != 0 || z != 0)
                    w.setBlockState(c.add(x, y, z), y == 3 ? trim : brick, 2);
            }
        }
        // Центральный алтарь — точка пробуждения наследия, а не контейнер с добычей.
        w.setBlockState(c, ModBlocks.SPIRIT_ALTAR.get().getDefaultState(), 3);
        w.setBlockState(c.up(), Blocks.END_ROD.getDefaultState(), 3);
        for (int x = -3; x <= 3; x++) {
            w.setBlockState(c.add(x, 0, -8), Blocks.IRON_BARS.getDefaultState(), 3);
            w.setBlockState(c.add(x, 0, 8), Blocks.IRON_BARS.getDefaultState(), 3);
        }
        w.setBlockState(c.add(0, 0, -8), Blocks.AIR.getDefaultState(), 3);

        // Четыре рунических столпа. Их порядок различается у каждой секты.
        int[][] directions = new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int[] direction : directions) {
            int px = direction[0] * 5;
            int pz = direction[1] * 5;
            for (int y = 0; y <= 3; y++) w.setBlockState(c.add(px, y, pz), brick, 2);
            w.setBlockState(c.add(px, 4, pz), ModBlocks.ANCIENT_RUNE_STONE.get().getDefaultState(), 3);
            w.setBlockState(c.add(px, 5, pz), trim, 3);
        }

        // Цветные метки на полу подсказывают последовательность активации.
        int[] sequence = inheritanceSequence(id);
        BlockState[] marks = new BlockState[]{
                Blocks.BLUE_CARPET.getDefaultState(), Blocks.LIME_CARPET.getDefaultState(),
                Blocks.YELLOW_CARPET.getDefaultState(), Blocks.PURPLE_CARPET.getDefaultState()
        };
        for (int step = 0; step < sequence.length; step++) {
            int[] direction = directions[sequence[step]];
            w.setBlockState(c.add(direction[0] * 6, 0, direction[1] * 6), marks[step], 3);
        }

        if (!ENABLE_GUARDIAN_SPAWNING) return;
        AxisAlignedBB area = new AxisAlignedBB(c.add(-10, -1, -10), c.add(11, 10, 11));
        boolean existing = !w.getEntitiesWithinAABB(AncientGuardianEntity.class, area,
                entity -> entity.isAlive()).isEmpty();
        if (!existing) {
            AncientGuardianEntity guardian = ModEntities.ANCIENT_GUARDIAN.get().create(w);
            if (guardian != null) {
                guardian.setLocationAndAngles(c.getX() + 0.5D, c.getY() + 2.0D, c.getZ() + 0.5D, 0.0F, 0.0F);
                guardian.setGuardianVariant(guardianVariant(id));
                guardian.setCustomName(new StringTextComponent(guardianName(id)));
                guardian.setCustomNameVisible(true);
                guardian.enablePersistence();
                guardian.setItemStackToSlot(net.minecraft.inventory.EquipmentSlotType.MAINHAND,
                        new ItemStack(Items.IRON_SWORD));
                w.addEntity(guardian);
            }
        }
    }

    private static int[] inheritanceSequence(String id) {
        if ("jade_lotus".equals(id)) return new int[]{1, 0, 3, 2};
        if ("heaven_thunder".equals(id)) return new int[]{0, 1, 2, 3};
        if ("void_keepers".equals(id)) return new int[]{0, 2, 3, 1};
        return new int[]{0, 2, 1, 3};
    }

    private static void placeChest(ServerWorld w, BlockPos pos, Direction facing, ItemStack[] stacks) {
        w.setBlockState(pos, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, facing), 3);
        if (w.getTileEntity(pos) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) w.getTileEntity(pos);
            for (int i = 0; i < stacks.length; i++) chest.setInventorySlotContents(i, stacks[i]);
            chest.markDirty();
        }
    }

    private static int guardianVariant(String id) {
        if ("jade_lotus".equals(id)) return AncientGuardianEntity.JADE;
        if ("heaven_thunder".equals(id)) return AncientGuardianEntity.THUNDER;
        if ("void_keepers".equals(id)) return AncientGuardianEntity.VOID;
        return AncientGuardianEntity.SWORD;
    }

    private static String guardianName(String id) {
        if ("jade_lotus".equals(id)) return "Страж Нефритового Лотоса";
        if ("heaven_thunder".equals(id)) return "Громовой хранитель";
        if ("void_keepers".equals(id)) return "Страж Пустоты";
        return "Древний мечник";
    }
}
