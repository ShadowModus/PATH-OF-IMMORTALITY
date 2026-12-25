package ru.pathofimmortality.block;

import net.minecraft.block.Block;

/**
 * Non-opaque altar block. Its stepped baked model must remain visible beside
 * full cubes; the nonSolid block property is configured at registration.
 */
public class SpiritAltarBlock extends Block {
    public SpiritAltarBlock(Properties properties) {
        super(properties);
    }
}
