package ru.pathofimmortality.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.pathofimmortality.client.screen.CultivationScreen;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;

@Mod.EventBusSubscriber(modid = "pathofimmortality", value = Dist.CLIENT)
public final class ClientInputEvents {
    private ClientInputEvents() { }

    @SubscribeEvent
    public static void onKey(InputEvent.KeyInputEvent event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        if (ClientSetup.OPEN_CULTIVATION.isPressed()) {
            Minecraft.getInstance().displayGuiScreen(new CultivationScreen());
        }
        if (ClientSetup.DODGE.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.DODGE);
        }
        if (ClientSetup.CLOUD_STEP.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.CLOUD_STEP);
        }
        if (ClientSetup.SPIRITUAL_PALM.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.SPIRITUAL_PALM);
        }
        if (ClientSetup.QI_SHIELD.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.QI_SHIELD);
        }
    }
}
