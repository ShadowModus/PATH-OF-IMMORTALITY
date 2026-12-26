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
 * Большой трёхуровневый подземный комплекс древней секты.
 * Каждый этап независим и повторяем: после перезапуска мира строительство
 * можно безопасно продолжить с первого этапа.
 */
public final class AncientDungeonBuilder {
    private static final boolean ENABLE_GUARDIAN_SPAWNING = true;
    private static final int SHAFT_X = -8;
    private AncientDungeonBuilder() { }

    public static int getBuildStepCount() { return 12; }

    public static int buildStep(ServerWorld world, BlockPos surface, String sectId, int step) {
        int libraryY = surface.getY() - 14;
        int trialY = surface.getY() - 34;
        int vaultY = surface.getY() - 54;
        if (vaultY < 8 || step >= getBuildStepCount()) return getBuildStepCount();

        BlockState brick = brickFor(sectId);
        BlockState trim = trimFor(sectId);
        BlockPos library = new BlockPos(surface.getX(), libraryY, surface.getZ());
        BlockPos trial = new BlockPos(surface.getX(), trialY, surface.getZ());
        BlockPos vault = new BlockPos(surface.getX(), vaultY, surface.getZ());
        Random random = new Random(world.getSeed() ^ ((long) sectId.hashCode() * 341873128712L)
                ^ (0x9E3779B97F4A7C15L * (step + 1L)));

        switch (step) {
            case 0: buildGrandChamber(world, library, 15, 12, 10, sectId, brick, trim, random); break;
            case 1: buildGrandChamber(world, trial, 17, 14, 12, sectId, brick, trim, random); break;
            case 2: buildSanctumShell(world, vault, sectId, brick, trim); break;
            case 3: buildMainShaft(world, surface, libraryY, trialY, vaultY, brick, trim); break;
            case 4: buildNorthWing(world, library, sectId, brick, trim, random, 7); break;
            case 5: buildNorthWing(world, trial, sectId, brick, trim, random, 8); break;
            case 6: buildNorthWing(world, vault, sectId, brick, trim, random, 9); break;
            case 7: furnishArchive(world, library, sectId, random, brick, trim); break;
            case 8: furnishTrialHall(world, trial, sectId, random, brick, trim); break;
            case 9: awakenSanctum(world, vault, sectId, random, brick, trim); break;
            case 10: buildHiddenReliquary(world, library, sectId, random, brick, trim); break;
            case 11: finishProcessionalRoute(world, surface, library, trial, vault, brick, trim); break;
            default: break;
        }
        return step + 1;
    }

    public static void build(ServerWorld world, BlockPos surface, String sectId) {
        for (int step = 0; step < getBuildStepCount(); step++) buildStep(world, surface, sectId, step);
    }

    private static BlockState brickFor(String id) {
        if ("heaven_thunder".equals(id) || "void_keepers".equals(id))
            return Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();
        if ("jade_lotus".equals(id)) return Blocks.PRISMARINE_BRICKS.getDefaultState();
        return Blocks.STONE_BRICKS.getDefaultState();
    }

    private static BlockState trimFor(String id) {
        if ("heaven_thunder".equals(id)) return Blocks.GILDED_BLACKSTONE.getDefaultState();
        if ("void_keepers".equals(id)) return Blocks.PURPUR_BLOCK.getDefaultState();
        if ("jade_lotus".equals(id)) return Blocks.SEA_LANTERN.getDefaultState();
        return Blocks.LAPIS_BLOCK.getDefaultState();
    }

    private static BlockState wornFor(String id) {
        return "heaven_thunder".equals(id) || "void_keepers".equals(id)
                ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState()
                : Blocks.CRACKED_STONE_BRICKS.getDefaultState();
    }

    /** Овальный зал с толстыми стенами, контрфорсами и рёбрами свода. */
    private static void buildGrandChamber(ServerWorld w, BlockPos c, int rx, int rz, int height,
                                          String id, BlockState brick, BlockState trim, Random random) {
        BlockState worn = wornFor(id);
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            double d = (x * x) / (double) (rx * rx) + (z * z) / (double) (rz * rz);
            if (d > 1.12) continue;
            for (int y = -1; y <= height; y++) {
                BlockPos p = c.add(x, y, z);
                if (y == -1) {
                    w.setBlockState(p, d > 0.78 ? trim : brick, 2);
                } else if (y == height) {
                    if (d > 0.76) w.setBlockState(p, brick, 2);
                    else if ((Math.abs(x) % 5 == 0 || Math.abs(z) % 5 == 0) && d < 0.72)
                        w.setBlockState(p, brick, 2);
                } else if (d > 0.82 && d <= 1.12) {
                    w.setBlockState(p, random.nextInt(9) == 0 ? worn : brick, 2);
                } else {
                    w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                }
            }
        }
        // Массивные опоры разбивают пространство на нефы.
        for (int x : new int[]{-rx + 3, -rx / 2, rx / 2, rx - 3}) {
            for (int z : new int[]{-rz + 3, rz - 3}) {
                buildPier(w, c.add(x, 0, z), height - 1, brick, trim);
            }
        }
        for (int z : new int[]{-rz + 3, -rz / 2, rz / 2, rz - 3}) {
            for (int x : new int[]{-rx + 3, rx - 3}) {
                buildPier(w, c.add(x, 0, z), height - 1, brick, trim);
            }
        }
        // Поперечные арки под потолком.
        for (int z = -rz + 3; z <= rz - 3; z += 4) {
            for (int x = -rx + 2; x <= rx - 2; x++) {
                if (Math.abs(x) == rx - 2 || Math.abs(x) == rx - 3)
                    w.setBlockState(c.add(x, height - 1, z), trim, 2);
                else if (Math.abs(x) % 4 == 0)
                    w.setBlockState(c.add(x, height, z), brick, 2);
            }
        }
        // Входная ось от лестничной шахты к центральной площадке.
        for (int x = -9; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            w.setBlockState(c.add(x, -1, z), (Math.abs(z) == 2) ? trim : brick, 2);
            for (int y = 0; y <= 3; y++) w.setBlockState(c.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
        }
    }

    private static void buildSanctumShell(ServerWorld w, BlockPos c, String id,
                                          BlockState brick, BlockState trim) {
        BlockState worn = wornFor(id);
        int radius = 14, height = 14;
        for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > radius + 0.4) continue;
            for (int y = -1; y <= height; y++) {
                if (y == -1) w.setBlockState(c.add(x, y, z), d > 11 ? trim : brick, 2);
                else if (d > 12.2 && d <= 14.4)
                    w.setBlockState(c.add(x, y, z), ((x + z + y) & 11) == 0 ? worn : brick, 2);
                else if (y == height && d > 4 && d < 12)
                    w.setBlockState(c.add(x, y, z), brick, 2);
                else if (d < 12) w.setBlockState(c.add(x, y, z), Blocks.AIR.getDefaultState(), 2);
            }
        }
        // Купольные рёбра сходятся к центральному световому отверстию.
        for (int angle = 0; angle < 360; angle += 30) {
            double a = Math.toRadians(angle);
            for (int r = 5; r <= 13; r++) {
                int x = (int) Math.round(Math.cos(a) * r);
                int z = (int) Math.round(Math.sin(a) * r);
                int y = height - Math.max(0, (r - 5) / 2);
                w.setBlockState(c.add(x, y, z), trim, 2);
            }
        }
    }

    private static void buildPier(ServerWorld w, BlockPos base, int height, BlockState brick, BlockState trim) {
        for (int y = 0; y <= height; y++) {
            w.setBlockState(base.add(0, y, 0), brick, 2);
            if (y == 0 || y == height || y % 4 == 0)
                w.setBlockState(base.add(0, y, 1), trim, 2);
        }
        w.setBlockState(base.add(0, height + 1, 0), trim, 2);
    }

    /** Усиленная шахта 7x7 с площадками, цепями и лестничным спуском. */
    private static void buildMainShaft(ServerWorld w, BlockPos surface, int libraryY, int trialY,
                                       int vaultY, BlockState brick, BlockState trim) {
        int x = surface.getX() + SHAFT_X, z = surface.getZ();
        for (int y = vaultY + 1; y < surface.getY() + 2; y++) {
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                w.setBlockState(new BlockPos(x + dx, y, z + dz),
                        wall ? brick : Blocks.AIR.getDefaultState(), 2);
            }
            w.setBlockState(new BlockPos(x - 2, y, z),
                    Blocks.LADDER.getDefaultState().with(net.minecraft.block.LadderBlock.FACING, Direction.EAST), 3);
            if (y % 6 == 0) {
                w.setBlockState(new BlockPos(x + 2, y, z), Blocks.CHAIN.getDefaultState(), 3);
                w.setBlockState(new BlockPos(x, y, z + 2), trim, 3);
            }
        }
        for (int y : new int[]{libraryY, trialY, vaultY}) {
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                boolean rim = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                w.setBlockState(new BlockPos(x + dx, y - 1, z + dz), rim ? trim : brick, 2);
                if (!rim) w.setBlockState(new BlockPos(x + dx, y, z + dz), Blocks.AIR.getDefaultState(), 2);
            }
            w.setBlockState(new BlockPos(x, y + 1, z), trim, 3);
        }
    }

    /** Тоннель с арочным порталом и боковыми нишами памяти. */
    private static void buildNorthWing(ServerWorld w, BlockPos c, String id,
                                       BlockState brick, BlockState trim, Random random, int height) {
        int halfWidth = 2;
        for (int z = -13; z >= -24; z--) {
            for (int x = -halfWidth; x <= halfWidth; x++) {
                w.setBlockState(c.add(x, -1, z), Math.abs(x) == halfWidth ? trim : brick, 2);
                w.setBlockState(c.add(x, height, z), brick, 2);
                for (int y = 0; y < height; y++) {
                    boolean wall = Math.abs(x) == halfWidth;
                    w.setBlockState(c.add(x, y, z), wall ? brick : Blocks.AIR.getDefaultState(), 2);
                }
            }
            if ((z + 24) % 4 == 0) {
                for (int x = -halfWidth; x <= halfWidth; x += 4)
                    w.setBlockState(c.add(x, height - 1, z), trim, 2);
            }
        }
        // Камерная ниша в конце галереи.
        for (int y = 0; y <= 3; y++) w.setBlockState(c.add(0, y, -24), Blocks.AIR.getDefaultState(), 2);
        int roomZ = -30, rx = 7, rz = 6;
        for (int x = -rx; x <= rx; x++) for (int z = -rz; z <= rz; z++) {
            boolean edge = Math.abs(x) == rx || Math.abs(z) == rz;
            w.setBlockState(c.add(x, -1, roomZ + z), edge ? trim : brick, 2);
            for (int y = 0; y <= height; y++)
                w.setBlockState(c.add(x, y, roomZ + z), edge || y == height ? brick : Blocks.AIR.getDefaultState(), 2);
        }
        for (int x : new int[]{-5, 5}) {
            for (int y = 0; y < height; y++) w.setBlockState(c.add(x, y, roomZ), brick, 2);
            w.setBlockState(c.add(x, height, roomZ), trim, 2);
        }
        for (int y = 0; y <= 3; y++) w.setBlockState(c.add(0, y, -24), Blocks.AIR.getDefaultState(), 2);
        w.setBlockState(c.add(0, 0, roomZ), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 3);
        if (random.nextBoolean()) w.setBlockState(c.add(0, 1, roomZ), Blocks.SOUL_LANTERN.getDefaultState(), 3);
    }

    private static void furnishArchive(ServerWorld w, BlockPos c, String id, Random random,
                                        BlockState brick, BlockState trim) {
        // Двухъярусные книгохранилища и балконы вдоль длинных стен.
        for (int x = -12; x <= 12; x += 3) {
            for (int y = 0; y <= 5; y++) {
                w.setBlockState(c.add(x, y, -9), Blocks.BOOKSHELF.getDefaultState(), 2);
                w.setBlockState(c.add(x, y, 9), Blocks.BOOKSHELF.getDefaultState(), 2);
            }
            w.setBlockState(c.add(x, 6, -9), trim, 2);
            w.setBlockState(c.add(x, 6, 9), trim, 2);
        }
        for (int z = -7; z <= 7; z += 2) {
            w.setBlockState(c.add(-12, 1, z), Blocks.BOOKSHELF.getDefaultState(), 2);
            w.setBlockState(c.add(12, 1, z), Blocks.BOOKSHELF.getDefaultState(), 2);
        }
        // Центральный круг чтения, четыре постамента и парящий свет.
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            if (x * x + z * z <= 25 && (x * x + z * z >= 20))
                w.setBlockState(c.add(x, -1, z), trim, 2);
        }
        w.setBlockState(c.add(0, 0, 0), Blocks.ENCHANTING_TABLE.getDefaultState(), 3);
        w.setBlockState(c.add(0, 2, 0), Blocks.SOUL_LANTERN.getDefaultState(), 3);
        for (int x : new int[]{-7, 7}) for (int z : new int[]{-6, 6}) {
            buildPier(w, c.add(x, 0, z), 6, brick, trim);
            w.setBlockState(c.add(x, 7, z), Blocks.LANTERN.getDefaultState(), 3);
        }
        for (int x : new int[]{-10, 10}) {
            w.setBlockState(c.add(x, 0, 0), Blocks.LECTERN.getDefaultState(), 3);
        }
        placeChest(w, c.add(11, 0, 0), Direction.WEST, new ItemStack[]{
                new ItemStack(Items.ENCHANTED_BOOK), new ItemStack(Items.BOOK, 12),
                new ItemStack(Items.EXPERIENCE_BOTTLE, 8), new ItemStack(Items.PRISMARINE_CRYSTALS, 5)
        });
    }

    private static void furnishTrialHall(ServerWorld w, BlockPos c, String id, Random random,
                                          BlockState brick, BlockState trim) {
        // Утопленная арена, четыре входа и трибуны.
        for (int x = -10; x <= 10; x++) for (int z = -8; z <= 8; z++) {
            double d = (x * x) / 100.0 + (z * z) / 64.0;
            if (d <= 1.0) {
                w.setBlockState(c.add(x, -1, z), d > 0.7 ? trim : Blocks.POLISHED_BLACKSTONE.getDefaultState(), 2);
                if (d < 0.48) w.setBlockState(c.add(x, 0, z), Blocks.AIR.getDefaultState(), 2);
            }
        }
        for (int x : new int[]{-12, 12}) for (int z : new int[]{-9, 9}) {
            buildPier(w, c.add(x, 0, z), 9, brick, trim);
            w.setBlockState(c.add(x, 10, z), Blocks.SOUL_LANTERN.getDefaultState(), 3);
        }
        for (int side : new int[]{-1, 1}) {
            for (int z : new int[]{-6, 0, 6}) {
                int x = side * 14;
                for (int y = 0; y <= 5; y++) w.setBlockState(c.add(x, y, z), brick, 2);
                w.setBlockState(c.add(x, 2, z), Blocks.IRON_BARS.getDefaultState(), 3);
                w.setBlockState(c.add(x, 4, z), trim, 3);
            }
        }
        // Путь испытания через центр арены.
        for (int i = -7; i <= 7; i++) {
            w.setBlockState(c.add(i, -1, i / 2), trim, 2);
            if ((i & 1) == 0) w.setBlockState(c.add(i, 0, i / 2 + 1), Blocks.COBWEB.getDefaultState(), 2);
        }
        placeChest(w, c.add(0, 0, -11), Direction.SOUTH, new ItemStack[]{
                new ItemStack(Items.GOLDEN_APPLE, 2), new ItemStack(Items.DIAMOND, 3 + random.nextInt(3)),
                new ItemStack(Items.EXPERIENCE_BOTTLE, 12), new ItemStack(Items.ENCHANTED_BOOK)
        });
    }

    private static void awakenSanctum(ServerWorld w, BlockPos c, String id, Random random,
                                       BlockState brick, BlockState trim) {
        // Круглый зал предков с концентрическими ступенями и четырьмя руническими монументами.
        for (int radius = 12; radius >= 3; radius -= 3) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= radius && d > radius - 1.4)
                    w.setBlockState(c.add(x, -1, z), trim, 2);
            }
        }
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
            w.setBlockState(c.add(x, -1, z), brick, 2);
        // Ступенчатый алтарь.
        for (int y = 0; y <= 4; y++) {
            int r = 4 - y;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++)
                if (y == 0 || Math.abs(x) == r || Math.abs(z) == r)
                    w.setBlockState(c.add(x, y, z), y == 4 ? trim : brick, 2);
        }
        w.setBlockState(c, ModBlocks.SPIRIT_ALTAR.get().getDefaultState(), 3);
        w.setBlockState(c.up(), Blocks.END_ROD.getDefaultState(), 3);

        int[][] directions = new int[][]{{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int[] direction : directions) {
            int px = direction[0] * 9, pz = direction[1] * 9;
            for (int y = 0; y <= 7; y++) {
                w.setBlockState(c.add(px, y, pz), brick, 2);
                if (y == 6) w.setBlockState(c.add(px, y + 1, pz), trim, 3);
            }
            w.setBlockState(c.add(px, 8, pz), ModBlocks.ANCIENT_RUNE_STONE.get().getDefaultState(), 3);
            w.setBlockState(c.add(px, 9, pz), trim, 3);
        }
        int[] sequence = inheritanceSequence(id);
        BlockState[] marks = new BlockState[]{Blocks.BLUE_CARPET.getDefaultState(), Blocks.LIME_CARPET.getDefaultState(),
                Blocks.YELLOW_CARPET.getDefaultState(), Blocks.PURPLE_CARPET.getDefaultState()};
        for (int i = 0; i < sequence.length; i++) {
            int[] d = directions[sequence[i]];
            w.setBlockState(c.add(d[0] * 6, 0, d[1] * 6), marks[i], 3);
        }
        // Глубокие боковые ниши с саркофагами хранителей.
        for (int x : new int[]{-11, 11}) {
            for (int z : new int[]{-4, 4}) {
                for (int y = 0; y <= 4; y++) w.setBlockState(c.add(x, y, z), brick, 2);
                w.setBlockState(c.add(x, 1, z), Blocks.CHEST.getDefaultState(), 3);
                w.setBlockState(c.add(x, 3, z), trim, 3);
            }
        }

        if (!ENABLE_GUARDIAN_SPAWNING) return;
        AxisAlignedBB area = new AxisAlignedBB(c.add(-15, -1, -15), c.add(16, 16, 16));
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

    private static void buildHiddenReliquary(ServerWorld w, BlockPos c, String id, Random random,
                                              BlockState brick, BlockState trim) {
        BlockPos hidden = c.add(0, 0, -30);
        for (int x = -5; x <= 5; x++) for (int z = -4; z <= 4; z++) {
            for (int y = 0; y <= 6; y++) {
                boolean wall = Math.abs(x) == 5 || Math.abs(z) == 4 || y == 6;
                w.setBlockState(hidden.add(x, y, z), wall ? brick : Blocks.AIR.getDefaultState(), 2);
            }
        }
        for (int x : new int[]{-3, 3}) for (int z : new int[]{-2, 2}) {
            buildPier(w, hidden.add(x, 0, z), 5, brick, trim);
        }
        w.setBlockState(hidden.add(0, 0, 0), trim, 3);
        w.setBlockState(hidden.add(0, 1, 0), Blocks.CHEST.getDefaultState(), 3);
        if (w.getTileEntity(hidden.add(0, 1, 0)) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) w.getTileEntity(hidden.add(0, 1, 0));
            chest.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 4 + random.nextInt(5)));
            chest.setInventorySlotContents(1, new ItemStack(Items.ENDER_PEARL, 4));
            chest.setInventorySlotContents(2, new ItemStack(Items.ENCHANTED_BOOK));
            chest.markDirty();
        }
    }

    private static void finishProcessionalRoute(ServerWorld w, BlockPos surface, BlockPos library,
                                                 BlockPos trial, BlockPos vault, BlockState brick, BlockState trim) {
        // Площадки на каждом уровне и безопасные выходы из шахты.
        for (BlockPos level : new BlockPos[]{library, trial, vault}) {
            int sx = surface.getX() + SHAFT_X, sz = surface.getZ();
            for (int x = -4; x <= 4; x++) {
                w.setBlockState(new BlockPos(sx + x, level.getY() - 1, sz + 4), trim, 2);
                for (int y = 0; y <= 2; y++)
                    w.setBlockState(new BlockPos(sx + x, level.getY() + y, sz + 4), Blocks.AIR.getDefaultState(), 2);
            }
            w.setBlockState(new BlockPos(sx, level.getY(), sz + 4), brick, 2);
        }
        // Световые метки на стенах шахты подчёркивают глубину.
        for (int y = vault.getY() + 4; y < surface.getY(); y += 8) {
            w.setBlockState(new BlockPos(surface.getX() + SHAFT_X + 3, y, surface.getZ()), trim, 3);
            w.setBlockState(new BlockPos(surface.getX() + SHAFT_X - 3, y, surface.getZ()), Blocks.SOUL_LANTERN.getDefaultState(), 3);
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
