package ru.pathofimmortality.network;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.PacketDistributor;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.cultivation.CultivatorData;

public final class CultivationNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PathOfImmortality.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static int id = 0;
    private CultivationNetwork() { }
    public static void register() {
        CHANNEL.registerMessage(id++, CultivationSyncPacket.class, CultivationSyncPacket::encode, CultivationSyncPacket::decode, CultivationSyncPacket::handle);
        CHANNEL.registerMessage(id++, CultivationActionPacket.class, CultivationActionPacket::encode, CultivationActionPacket::decode, CultivationActionPacket::handle);
    }
    public static void sendAction(int action) { CHANNEL.sendToServer(new CultivationActionPacket(action)); }
    public static void sync(ServerPlayerEntity player, CultivatorData d) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CultivationSyncPacket(
                d.getRealm().getDisplayName(), d.getStage(), d.getQi(), d.getMaxQi(),
                d.getLifetimeDays(), d.getMaxLifetimeDays(), d.getLifetimeTickProgress(),
                d.getSpiritualRoot(), d.getOpenMeridians(), d.getDamagedMeridians(),
                d.isMeditating(), d.isTribulationActive(), d.getTribulationTicks(), d.getTribulationStrikes(),
                d.getPathAffinity(), d.getPrimaryPath(), d.getSecondaryPath(), d.getPathMastery(), d.getDaoInsight(), d.getUnlockedPaths()));
    }
}
