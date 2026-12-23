package ru.pathofimmortality.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.client.renderer.AncientGuardianRenderer;
import ru.pathofimmortality.client.screen.CultivationScreen;
import ru.pathofimmortality.network.CultivationActionPacket;
import ru.pathofimmortality.network.CultivationNetwork;
import ru.pathofimmortality.registry.ModEntities;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    public static final KeyBinding OPEN_CULTIVATION = new KeyBinding(
            "key.pathofimmortality.cultivation", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_K, "key.categories.pathofimmortality");
    public static final KeyBinding DODGE = new KeyBinding(
            "key.pathofimmortality.dodge", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.movement");

    private ClientSetup() { }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RenderingRegistry.registerEntityRenderingHandler(
                    ModEntities.ANCIENT_GUARDIAN.get(), AncientGuardianRenderer::new);
            ClientRegistry.registerKeyBinding(OPEN_CULTIVATION);
            ClientRegistry.registerKeyBinding(DODGE);
        });
    }

    @Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, value = Dist.CLIENT)
    public static final class InputHandler {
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
}
