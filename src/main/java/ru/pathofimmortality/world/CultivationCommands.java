package ru.pathofimmortality.world;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class CultivationCommands {
    private CultivationCommands() { }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSource> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("poi")
                .then(Commands.literal("ruins").executes(context -> {
                    CommandSource source = context.getSource();
                    ServerPlayerEntity player = source.asPlayer();
                    ServerWorld overworld = source.getServer().getWorld(World.OVERWORLD);
                    if (overworld == null) {
                        source.sendFeedback(new StringTextComponent("Верхний мир недоступен."), false);
                        return 0;
                    }
                    AncientSectWorldData data = overworld.getSavedData().getOrCreate(
                            () -> AncientSectWorldData.createForWorld(overworld.getSeed(), overworld.getSpawnPoint()),
                            AncientSectWorldData.DATA_NAME);
                    source.sendFeedback(new StringTextComponent("§6Координаты четырёх древних владений:"), false);
                    for (AncientSectWorldData.AncientSectRecord sect : data.getSects()) {
                        BlockPos pos = sect.getPosition();
                        double distance = Math.sqrt(player.getDistanceSq(
                                pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D));
                        source.sendFeedback(new StringTextComponent("§b" + sect.name + " §7— X: "
                                + pos.getX() + ", Z: " + pos.getZ() + " §8(примерно "
                                + (int) distance + " блоков; " + (sect.isGenerated() ? "создано" : "ещё не создано")
                                + ")"), false);
                    }
                    source.sendFeedback(new StringTextComponent(
                            "§7Руина появляется при первой загрузке чанка с указанными координатами."), false);
                    return 1;
                })));
    }
}
