package ru.pathofimmortality.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.client.screen.CultivationScreen;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;

/**
 * Consume queued key presses on the client tick. KeyBinding.isPressed()
 * keeps short taps even when the keyboard event and game tick do not line up.
 */
@Mod.EventBusSubscriber(modid = "pathofimmortality", value = Dist.CLIENT)
public final class ClientInputEvents {
    private ClientInputEvents() { }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft minecraft = Minecraft.getInstance();

        while (ClientSetup.OPEN_CULTIVATION.isPressed()) {
            if (minecraft.player != null && minecraft.world != null
                    && minecraft.currentScreen == null) {
                minecraft.displayGuiScreen(new CultivationScreen());
            }
        }

        // Do not trigger combat abilities while a menu or chat is open.
        if (minecraft.player == null || minecraft.world == null
                || minecraft.currentScreen != null) return;

        while (ClientSetup.WEAPON_ABILITY.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.WEAPON_ABILITY);
        }
        while (ClientSetup.DODGE.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.DODGE);
        }
        while (ClientSetup.CLOUD_STEP.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.CLOUD_STEP);
        }
        while (ClientSetup.SPIRITUAL_PALM.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.SPIRITUAL_PALM);
        }
        while (ClientSetup.QI_SHIELD.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.QI_SHIELD);
        }
    }
}
