package ru.pathofimmortality.network;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import java.util.function.Supplier;

public class CultivationActionPacket {
    public static final int TOGGLE_MEDITATION = 0, BREAKTHROUGH = 1;
    private final int action;
    public CultivationActionPacket(int action) { this.action = action; }
    public static void encode(CultivationActionPacket p, PacketBuffer b) { b.writeVarInt(p.action); }
    public static CultivationActionPacket decode(PacketBuffer b) { return new CultivationActionPacket(b.readVarInt()); }
    public static void handle(CultivationActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayerEntity player = c.getSender();
            if (player == null) return;
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                if (p.action == TOGGLE_MEDITATION) data.setMeditating(!data.isMeditating());
                else if (p.action == BREAKTHROUGH) {
                    if (data.canBreakthrough()) {
                        data.beginTribulation(player.getPosX(), player.getPosY(), player.getPosZ());
                        player.sendStatusMessage(new net.minecraft.util.text.StringTextComponent("§bНебесные тучи сгущаются... Уклоняйтесь от трёх ударов молнии!"), true);
                    } else {
                        player.sendStatusMessage(new net.minecraft.util.text.StringTextComponent("§cНедостаточно Ци или прорыв уже начат."), true);
                    }
                }
                CultivationNetwork.sync(player, data);
            });
        });
        c.setPacketHandled(true);
    }
}
