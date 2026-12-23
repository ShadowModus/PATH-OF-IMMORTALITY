package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.tileentity.ChestTileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;

import java.util.Random;

/** Небольшие процедурные руины. Каждое владение создаётся только один раз. */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class AncientRuinGenerator {
    private AncientRuinGenerator() { }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld world = (ServerWorld) event.getWorld();
        if (!world.getDimension().equals(World.OVERWORLD)) return;
        Chunk chunk = (Chunk) event.getChunk();
        AncientSectWorldData data = world.getSavedData().getOrCreate(
                () -> AncientSectWorldData.createForWorld(world.getSeed(), world.getSharedSpawnPos()),
                AncientSectWorldData.DATA_NAME);
        if (data == null) return;

        for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
            BlockPos pos = sect.getPosition();
            if (sect.isGenerated()) continue;
            if (Math.floorDiv(pos.getX(), 16) != chunk.getPos().x || Math.floorDiv(pos.getZ(), 16) != chunk.getPos().z) continue;
            int surfaceY = world.getHeight(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
            BlockPos center = new BlockPos(pos.getX(), surfaceY, pos.getZ());
            buildRuin(world, center, sect.id);
            // Подземная часть строится в том же чанке и только один раз вместе с руинами.
            if (surfaceY >= 38) {
                AncientDungeonBuilder.build(world, center, sect.id);
            }
            sect.markGenerated();
            data.markDirty();
        }
    }

    private static void buildRuin(ServerWorld world, BlockPos center, String id) {
        Random random = new Random(id.hashCode() * 341873128712L + world.getSeed());
        BlockState floor = id.equals("heaven_thunder") ? Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState();
        BlockState cracked = Blocks.CRACKED_STONE_BRICKS.getDefaultState();
        BlockState mossy = Blocks.MOSSY_STONE_BRICKS.getDefaultState();

        // Площадка 11x11, полностью внутри чанка благодаря координатам центра.
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            BlockPos p = center.offset(dx, -1, dz);
            world.setBlockState(p, floor, 2);
            if (Math.abs(dx) == 5 || Math.abs(dz) == 5) {
                if (random.nextInt(100) < 68) world.setBlockState(p.up(), random.nextBoolean() ? cracked : mossy, 2);
            }
        }

        // Разрушенные угловые колонны и остатки стен.
        for (int dx : new int[]{-5, 5}) for (int dz : new int[]{-5, 5}) {
            int height = 2 + random.nextInt(3);
            for (int y = 0; y < height; y++) world.setBlockState(center.offset(dx, y, dz), y == height - 1 ? Blocks.CHISELED_STONE_BRICKS.getDefaultState() : floor, 2);
        }
        for (int i = -3; i <= 3; i++) {
            if (random.nextBoolean()) world.setBlockState(center.offset(i, 0, -5), mossy, 2);
            if (random.nextInt(3) == 0) world.setBlockState(center.offset(i, 0, 5), cracked, 2);
        }

        // Центральный алтарь с узнаваемым цветом для каждой древней секты.
        BlockState core = id.equals("jade_lotus") ? Blocks.EMERALD_BLOCK.getDefaultState()
                : id.equals("heaven_thunder") ? Blocks.REDSTONE_BLOCK.getDefaultState()
                : id.equals("void_keepers") ? Blocks.CRYING_OBSIDIAN.getDefaultState()
                : Blocks.LAPIS_BLOCK.getDefaultState();
        world.setBlockState(center, Blocks.CHISELED_STONE_BRICKS.getDefaultState(), 2);
        world.setBlockState(center.up(), core, 3);
        world.setBlockState(center.up(2), Blocks.LANTERN.getDefaultState(), 3);

        // Сундук наследия. Предметы — временная добыча-прототип до отдельной системы артефактов.
        BlockPos chestPos = center.offset(2, 0, 2);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, net.minecraft.util.Direction.NORTH), 3);
        if (world.getTileEntity(chestPos) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) world.getTileEntity(chestPos);
            chest.setInventorySlotContents(0, new ItemStack(Items.ENCHANTED_BOOK));
            chest.setInventorySlotContents(1, new ItemStack(Items.PRISMARINE_CRYSTALS, 2 + random.nextInt(4)));
            chest.setInventorySlotContents(2, new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(3)));
            chest.markDirty();
        }

        // Скрытая ниша под алтарём с дополнительной наградой.
        BlockPos hidden = center.offset(-2, -2, 2);
        world.setBlockState(center.offset(-2, 0, 2), Blocks.AIR.getDefaultState(), 3);
        world.setBlockState(center.offset(-2, -1, 2), Blocks.AIR.getDefaultState(), 3);
        world.setBlockState(hidden, Blocks.CHEST.getDefaultState(), 3);
        if (world.getTileEntity(hidden) instanceof ChestTileEntity) {
            ChestTileEntity chest = (ChestTileEntity) world.getTileEntity(hidden);
            chest.setInventorySlotContents(0, new ItemStack(Items.DIAMOND));
            chest.setInventorySlotContents(1, new ItemStack(Items.ENDER_PEARL, 2));
            chest.markDirty();
        }
    }
}
