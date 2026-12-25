package ru.pathofimmortality.registry;
import net.minecraft.block.Block; import net.minecraft.block.Blocks; import net.minecraft.block.SlabBlock; import ru.pathofimmortality.block.SpiritAltarBlock;
import net.minecraftforge.registries.DeferredRegister; import net.minecraftforge.registries.ForgeRegistries; import net.minecraftforge.fml.RegistryObject; import ru.pathofimmortality.PathOfImmortality;
public class ModBlocks {
 public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,PathOfImmortality.MOD_ID);
 public static final RegistryObject<Block> CELESTIAL_JADE_BRICKS=BLOCKS.register("celestial_jade_bricks",()->new Block(Block.Properties.from(Blocks.STONE).hardnessAndResistance(2.5F,6.0F)));
 public static final RegistryObject<Block> ANCIENT_RUNE_STONE=BLOCKS.register("ancient_rune_stone",()->new Block(Block.Properties.from(Blocks.STONE).hardnessAndResistance(3.0F,9.0F).setLightLevel(state->2)));
 public static final RegistryObject<Block> SPIRIT_ALTAR=BLOCKS.register("spirit_altar",()->new SpiritAltarBlock(Block.Properties.from(Blocks.STONE).hardnessAndResistance(4.0F,12.0F).notSolid().setLightLevel(state->7)));
 public static final RegistryObject<SlabBlock> JADE_SLAB=BLOCKS.register("jade_slab",()->new SlabBlock(Block.Properties.from(Blocks.STONE).hardnessAndResistance(2.0F,5.0F)));
}