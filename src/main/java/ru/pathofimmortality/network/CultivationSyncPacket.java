package ru.pathofimmortality.network;

import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import java.util.function.Supplier;

public class CultivationSyncPacket {
    public final String realm, root, pathAffinity, primaryPath, secondaryPath, unlockedPaths;
    public final int stage, qi, maxQi, lifetimeDays, maxLifetimeDays, lifetimeTickProgress, openMeridians, damagedMeridians;
    public final boolean meditating, tribulationActive;
    public final int tribulationTicks, tribulationStrikes, pathMastery, daoInsight;

    public CultivationSyncPacket(String realm, int stage, int qi, int maxQi, int lifetimeDays,
            int maxLifetimeDays, int lifetimeTickProgress, String root, int open, int damaged,
            boolean meditating, boolean tribulationActive, int tribulationTicks, int tribulationStrikes,
            String pathAffinity, String primaryPath, String secondaryPath, int pathMastery, int daoInsight, String unlockedPaths) {
        this.realm = realm;
        this.stage = stage;
        this.qi = qi;
        this.maxQi = maxQi;
        this.lifetimeDays = lifetimeDays;
        this.maxLifetimeDays = maxLifetimeDays;
        this.lifetimeTickProgress = lifetimeTickProgress;
        this.root = root;
        this.openMeridians = open;
        this.damagedMeridians = damaged;
        this.meditating = meditating;
        this.tribulationActive = tribulationActive;
        this.tribulationTicks = tribulationTicks;
        this.tribulationStrikes = tribulationStrikes;
        this.pathAffinity = pathAffinity;
        this.primaryPath = primaryPath;
        this.secondaryPath = secondaryPath;
        this.pathMastery = pathMastery;
        this.daoInsight = daoInsight;
        this.unlockedPaths = unlockedPaths == null ? "" : unlockedPaths;
    }

    public static void encode(CultivationSyncPacket p, PacketBuffer b) {
        b.writeString(p.realm);
        b.writeInt(p.stage);
        b.writeInt(p.qi);
        b.writeInt(p.maxQi);
        b.writeInt(p.lifetimeDays);
        b.writeInt(p.maxLifetimeDays);
        b.writeInt(p.lifetimeTickProgress);
        b.writeString(p.root);
        b.writeInt(p.openMeridians);
        b.writeInt(p.damagedMeridians);
        b.writeBoolean(p.meditating);
        b.writeBoolean(p.tribulationActive);
        b.writeInt(p.tribulationTicks);
        b.writeInt(p.tribulationStrikes);
        b.writeString(p.pathAffinity);
        b.writeString(p.primaryPath);
        b.writeString(p.secondaryPath);
        b.writeInt(p.pathMastery);
        b.writeInt(p.daoInsight);
        b.writeString(p.unlockedPaths);
    }

    public static CultivationSyncPacket decode(PacketBuffer b) {
        return new CultivationSyncPacket(b.readString(128), b.readInt(), b.readInt(), b.readInt(),
                b.readInt(), b.readInt(), b.readInt(), b.readString(128), b.readInt(), b.readInt(),
                b.readBoolean(), b.readBoolean(), b.readInt(), b.readInt(),
                b.readString(64), b.readString(64), b.readString(64), b.readInt(), b.readInt(), b.readString(256));
    }

    public static void handle(CultivationSyncPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                () -> () -> ru.pathofimmortality.client.screen.CultivationScreen.updateData(p)));
        context.setPacketHandled(true);
    }
}
