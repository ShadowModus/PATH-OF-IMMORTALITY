package ru.pathofimmortality.network;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.network.NetworkEvent;
import ru.pathofimmortality.cultivation.CultivatorProvider;

import java.util.function.Supplier;

public class CultivationActionPacket {
    public static final int TOGGLE_MEDITATION = 0, BREAKTHROUGH = 1, DODGE = 2;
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
                if (p.action == TOGGLE_MEDITATION) {
                    if (!data.isTribulationActive()) {
                        data.setMeditating(!data.isMeditating());
                        player.sendStatusMessage(new StringTextComponent(
                                data.isMeditating() ? "§bВы погружаетесь в медитацию." : "§7Медитация завершена."), true);
                    }
                } else if (p.action == BREAKTHROUGH) {
                    if (data.canBreakthrough()) {
                        data.beginTribulation(player.getPosX(), player.getPosY(), player.getPosZ());
                        player.sendStatusMessage(new StringTextComponent(
                                "§bНебесные тучи сгущаются. Следите за метками молний и уклоняйтесь клавишей Left Alt!"), true);
                    } else {
                        player.sendStatusMessage(new StringTextComponent(
                                "§cНедостаточно Ци или прорыв уже начат."), true);
                    }
                } else if (p.action == DODGE) {
                    if (data.tryStartDodge()) {
                        Vector3d look = player.getLookVec();
                        double length = Math.sqrt(look.x * look.x + look.z * look.z);
                        if (length > 0.0001D) {
                            // Уворот назад относительно направления взгляда: во время кары
                            // игрок смотрит на предупреждающую метку и уходит от неё.
                            double dx = -look.x / length * 1.45D;
                            double dz = -look.z / length * 1.45D;
                            Vector3d motion = player.getMotion();
                            player.setMotion(new Vector3d(dx, Math.max(0.12D, motion.y), dz));
                            player.velocityChanged = true;
                            player.fallDistance = 0.0F;
                        }
                    }
                }
                CultivationNetwork.sync(player, data);
            });
        });
        c.setPacketHandled(true);
    }
}
