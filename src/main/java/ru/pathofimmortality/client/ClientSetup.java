package ru.pathofimmortality.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.InputEvent.KeyInputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.glfw.GLFW;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.client.renderer.AncientGuardianRenderer;
import ru.pathofimmortality.registry.ModEntities;

/** Client-only registrations for Forge 1.16.5. */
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
        // Рендереры регистрируем сразу, без отложенной очереди: этот метод потокобезопасен.
        RenderingRegistry.registerEntityRenderingHandler(
                ModEntities.ANCIENT_GUARDIAN.get(), AncientGuardianRenderer::new);
        LogManager.getLogger().info("[pathofimmortality] Guardian renderer registered");

        event.enqueueWork(() -> {
            ClientRegistry.registerKeyBinding(OPEN_CULTIVATION);
            ClientRegistry.registerKeyBinding(DODGE);
        });
    }
}
