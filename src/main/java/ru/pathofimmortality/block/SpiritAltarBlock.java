package ru.pathofimmortality.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;

/**
 * The altar model is a stepped, non-cube shape. Its default full-cube
 * occlusion shape caused adjacent blocks to cull visible altar side faces.
 */
public class SpiritAltarBlock extends Block {
    public SpiritAltarBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, IBlockReader world, BlockPos pos) {
        // Keep the decorative model faces visible even when another block
        // is placed directly beside the altar.
        return VoxelShapes.empty();
    }
}
