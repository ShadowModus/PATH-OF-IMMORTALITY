package ru.pathofimmortality.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.command.CommandSource;
import net.minecraft.command.Commands;
import net.minecraft.command.arguments.EntityArgument;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.network.CultivationNetwork;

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
                                + pos.getX() + ", Y: " + pos.getY() + ", Z: " + pos.getZ() + " §8(примерно "
                                + (int) distance + " блоков; " + (sect.isGenerated()
                                ? "построено — указаны фактические координаты"
                                : "ожидает генерации — координаты предварительные")
                                + ")"), false);
                    }
                    source.sendFeedback(new StringTextComponent(
                            "§7После постройки команда покажет точный центр владения. Если оно ещё не создано, подойди к предварительным координатам, чтобы запустить генерацию."), false);
                    return 1;
                }))
                .then(Commands.literal("qi").requires(source -> source.hasPermissionLevel(2))
                        .then(Commands.literal("give")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                .executes(context -> {
                                                    ServerPlayerEntity target = EntityArgument.getPlayer(context, "target");
                                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                                    return target.getCapability(CultivatorProvider.CAPABILITY).map(data -> {
                                                        int before = data.getQi();
                                                        data.addQi(amount);
                                                        CultivationNetwork.sync(target, data);
                                                        int gained = data.getQi() - before;
                                                        context.getSource().sendFeedback(new StringTextComponent(
                                                                "§bВыдано Ци: +" + gained + " игроку " + target.getName().getString()
                                                                        + " (" + data.getQi() + "/" + data.getMaxQi() + ")."), true);
                                                        return 1;
                                                    }).orElse(0);
                                                }))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                                .executes(context -> {
                                                    ServerPlayerEntity target = EntityArgument.getPlayer(context, "target");
                                                    int amount = IntegerArgumentType.getInteger(context, "amount");
                                                    return target.getCapability(CultivatorProvider.CAPABILITY).map(data -> {
                                                        data.setQi(amount);
                                                        CultivationNetwork.sync(target, data);
                                                        context.getSource().sendFeedback(new StringTextComponent(
                                                                "§bЦи игрока " + target.getName().getString() + ": "
                                                                        + data.getQi() + "/" + data.getMaxQi() + "."), true);
                                                        return 1;
                                                    }).orElse(0);
                                                }))))
                        .then(Commands.literal("get")
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(context -> {
                                            ServerPlayerEntity target = EntityArgument.getPlayer(context, "target");
                                            return target.getCapability(CultivatorProvider.CAPABILITY).map(data -> {
                                                context.getSource().sendFeedback(new StringTextComponent(
                                                        "§bЦи игрока " + target.getName().getString() + ": "
                                                                + data.getQi() + "/" + data.getMaxQi() + "."), false);
                                                return 1;
                                            }).orElse(0);
                                        })))));
    }
}
