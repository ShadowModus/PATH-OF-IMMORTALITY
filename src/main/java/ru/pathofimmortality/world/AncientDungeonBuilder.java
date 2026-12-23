package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import ru.pathofimmortality.entity.AncientGuardianEntity;
import ru.pathofimmortality.registry.ModEntities;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;

import java.util.Random;

/** Подземное наследие: библиотека, переходный зал и запечатанное святилище. */
public final class AncientDungeonBuilder {
    // Временный диагностический переключатель: false отключает только появление хранителей.
    // После проверки вернуть true, не меняя остальную генерацию руин.
    private static final boolean ENABLE_GUARDIAN_SPAWNING = false;

    private AncientDungeonBuilder() { }

    public static void build(ServerWorld world, BlockPos surface, String sectId) {
        // Камеры разделены минимум на 13 блоков, чтобы их объёмы не пересекались.
        int libraryY = surface.getY() - 12;
        int vaultY = libraryY - 13;
        if (vaultY < 8) return;
        Random random = new Random(world.getSeed() ^ ((long) sectId.hashCode() * 341873128712L));
        BlockState brick = sectId.equals("heaven_thunder")
                ? Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState()
                : Blocks.STONE_BRICKS.getDefaultState();
        BlockState cracked = Blocks.CRACKED_STONE_BRICKS.getDefaultState();

        room(world, new BlockPos(surface.getX(), libraryY, surface.getZ()), brick, cracked);
        room(world, new BlockPos(surface.getX(), vaultY, surface.getZ()), brick, cracked);
        connectShaft(world, surface, libraryY, vaultY, brick);
        buildLibrary(world, new BlockPos(surface.getX(), libraryY, surface.getZ()), sectId);
        buildVault(world, new BlockPos(surface.getX(), vaultY, surface.getZ()), sectId, random, brick);
    }

    private static void room(ServerWorld world, BlockPos center, BlockState brick, BlockState cracked) {
        // Камера 9x9x7, с достаточной высотой для крупного хранителя.
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            for (int dy = -1; dy <= 5; dy++) {
                BlockPos p = center.add(dx, dy, dz);
                boolean shell = dy == -1 || dy == 5 || Math.abs(dx) == 4 || Math.abs(dz) == 4;
                if (shell) {
                    BlockState state = (Math.abs(dx) == 4 || Math.abs(dz) == 4) && dy >= 0 && dy < 5
                            && ((dx + dz + dy) & 3) == 0 ? cracked : brick;
                    world.setBlockState(p, state, 2);
                } else {
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
                }
            }
        }
        // Тусклые источники света в углах.
        for (int dx : new int[]{-3, 3}) for (int dz : new int[]{-3, 3})
            world.setBlockState(center.add(dx, 2, dz), Blocks.SOUL_LANTERN.getDefaultState(), 3);
    }

    private static void connectShaft(ServerWorld world, BlockPos surface, int libraryY, int vaultY, BlockState brick) {
        int x = surface.getX() - 3;
        int z = surface.getZ();
        for (int y = vaultY + 1; y <= surface.getY() - 1; y++) {
            world.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), 2);
            world.setBlockState(new BlockPos(x - 1, y, z), brick, 2);
            world.setBlockState(new BlockPos(x + 1, y, z), brick, 2);
        }
        // Лестничные площадки соединяют обе камеры с шахтой.
        for (int y : new int[]{libraryY, vaultY}) {
            for (int dz = -1; dz <= 1; dz++)
                world.setBlockState(new BlockPos(x + 1, y, z + dz), brick, 2);
        }
        // Простая вертикальная шахта пока служит проходом; лестницы размещены внутри.
        for (int y = vaultY + 1; y < surface.getY() - 1; y++) {
            BlockPos ladderPos = new BlockPos(x, y, z);
            world.setBlockState(ladderPos, Blocks.LADDER.getDefaultState().with(net.minecraft.block.LadderBlock.FACING, Direction.WEST), 3);
        }
    }

    private static void buildLibrary(ServerWorld world, BlockPos center, String sectId) {
        // Стеллажи по стенам и кафедра с архивной книгой.
        for (int dx = -3; dx <= 3; dx += 2) {
            world.setBlockState(center.add(dx, 0, -3), Blocks.BOOKSHELF.getDefaultState(), 3);
            world.setBlockState(center.add(dx, 0, 3), Blocks.BOOKSHELF.getDefaultState(), 3);
        }
        world.setBlockState(center.add(0, 0, -2), Blocks.LECTERN.getDefaultState(), 3);
        world.setBlockState(center, Blocks.ENCHANTING_TABLE.getDefaultState(), 3);
        world.setBlockState(center.add(0, 2, 0), Blocks.SOUL_LANTERN.getDefaultState(), 3);

        BlockPos archive = center.add(2, 0, 2);
        world.setBlockState(archive, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH), 3);
        if (world.getTileEntity(archive) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) world.getTileEntity(archive);
            chest.setInventorySlotContents(0, new ItemStack(Items.ENCHANTED_BOOK));
            chest.setInventorySlotContents(1, new ItemStack(Items.BOOK, 4));
            chest.setInventorySlotContents(2, new ItemStack(Items.EXPERIENCE_BOTTLE, 3));
            chest.setInventorySlotContents(3, new ItemStack(Items.PRISMARINE_CRYSTALS, 2));
            chest.markDirty();
        }
    }

    private static void buildVault(ServerWorld world, BlockPos center, String sectId, Random random, BlockState brick) {
        // Камера награды закрыта решёткой; хранитель охраняет её центр.
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (Math.abs(dx) == 1 || Math.abs(dz) == 1)
                world.setBlockState(center.add(dx, 0, dz), Blocks.IRON_BARS.getDefaultState(), 3);
        }
        world.setBlockState(center.add(0, 0, -1), Blocks.AIR.getDefaultState(), 3);
        world.setBlockState(center.add(0, 0, 1), Blocks.REDSTONE_BLOCK.getDefaultState(), 3);
        world.setBlockState(center, Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 3);
        world.setBlockState(center.up(), Blocks.LODESTONE.getDefaultState(), 3);

        BlockPos reward = center.add(2, 0, 2);
        world.setBlockState(reward, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.WEST), 3);
        if (world.getTileEntity(reward) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) world.getTileEntity(reward);
            chest.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 2 + random.nextInt(3)));
            chest.setInventorySlotContents(1, new ItemStack(Items.GOLDEN_APPLE));
            chest.setInventorySlotContents(2, new ItemStack(Items.ENCHANTED_BOOK));
            chest.setInventorySlotContents(3, new ItemStack(Items.NETHER_STAR));
            chest.markDirty();
        }

        if (!ENABLE_GUARDIAN_SPAWNING) return;

        // Уникальный босс с собственной геометрией, текстурой и боевыми умениями.
        // Повторная загрузка чанка или повтор генерации после прерывания не должна
        // создавать второго хранителя в том же святилище.
        BlockPos guardianMin = center.add(-5, -1, -5);
        BlockPos guardianMax = center.add(6, 7, 6);
        net.minecraft.util.math.AxisAlignedBB guardianArea = new net.minecraft.util.math.AxisAlignedBB(
                guardianMin, guardianMax);
        boolean guardianAlreadyPresent = !world.getEntitiesWithinAABB(
                AncientGuardianEntity.class, guardianArea, entity -> entity.isAlive()).isEmpty();

        if (!guardianAlreadyPresent) {
            AncientGuardianEntity guardian = ModEntities.ANCIENT_GUARDIAN.get().create(world);
            if (guardian != null) {
                // Пол занимает y=0, алтарь — y=1; моб появляется над ним в свободном объёме.
                guardian.setLocationAndAngles(center.getX() + 0.5D, center.getY() + 2.0D, center.getZ() + 0.5D, 0.0F, 0.0F);
                guardian.setGuardianVariant(guardianVariant(sectId));
                guardian.setCustomName(new StringTextComponent(guardianName(sectId)));
                guardian.setCustomNameVisible(true);
                guardian.enablePersistence();
                guardian.setItemStackToSlot(net.minecraft.inventory.EquipmentSlotType.MAINHAND, new ItemStack(Items.IRON_SWORD));
                world.addEntity(guardian);
            }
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
