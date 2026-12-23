package ru.pathofimmortality.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.glfw.GLFW;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.client.renderer.AncientGuardianRenderer;
import ru.pathofimmortality.client.screen.CultivationScreen;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.registry.ModEntities;

/**
 * Client-only event wiring is installed explicitly from the mod constructor.
 * This avoids relying on automatic nested @EventBusSubscriber discovery for
 * the renderer registration on Forge 1.16.5.
 */
public final class ClientSetup {
    public static final KeyBinding OPEN_CULTIVATION = new KeyBinding(
            "key.pathofimmortality.cultivation", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_K, "key.categories.pathofimmortality");
    public static final KeyBinding DODGE = new KeyBinding(
            "key.pathofimmortality.dodge", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.movement");

    private ClientSetup() { }

    public static void register() {
        net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get()
                .getModEventBus().addListener(ClientSetup::onClientSetup);
        MinecraftForge.EVENT_BUS.addListener(ClientSetup::onKey);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RenderingRegistry.registerEntityRenderingHandler(
                    ModEntities.ANCIENT_GUARDIAN.get(), AncientGuardianRenderer::new);
            ClientRegistry.registerKeyBinding(OPEN_CULTIVATION);
            ClientRegistry.registerKeyBinding(DODGE);
        });
    }

    @SubscribeEvent
    public static void onKey(InputEvent.KeyInputEvent event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        if (OPEN_CULTIVATION.isPressed()) {
            Minecraft.getInstance().displayGuiScreen(new CultivationScreen());
        }
        if (DODGE.isPressed()) {
            CultivationNetwork.sendAction(CultivationActionPacket.DODGE);
        }
    }
}
