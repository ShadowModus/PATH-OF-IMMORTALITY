package ru.pathofimmortality.client;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.util.InputMappings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.client.renderer.AncientGuardianRenderer;
import ru.pathofimmortality.registry.ModEntities;

/** Client-only registrations for Forge 1.16.5. */
@Mod.EventBusSubscriber(
        modid = PathOfImmortality.MOD_ID,
        bus = Mod.EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT
)
public final class ClientSetup {
    private static final Logger LOGGER = LogManager.getLogger("PathOfImmortality");

    public static final KeyBinding OPEN_CULTIVATION = new KeyBinding(
            "key.pathofimmortality.cultivation", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_K, "key.categories.pathofimmortality");
    public static final KeyBinding CLOUD_STEP = new KeyBinding(
            "key.pathofimmortality.cloud_step", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_Z, "key.categories.pathofimmortality");
    public static final KeyBinding SPIRITUAL_PALM = new KeyBinding(
            "key.pathofimmortality.spiritual_palm", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_X, "key.categories.pathofimmortality");
    public static final KeyBinding QI_SHIELD = new KeyBinding(
            "key.pathofimmortality.qi_shield", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_C, "key.categories.pathofimmortality");
    public static final KeyBinding WEAPON_ABILITY = new KeyBinding(
            "key.pathofimmortality.weapon_ability", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_R, "key.categories.pathofimmortality");
    public static final KeyBinding DODGE = new KeyBinding(
            "key.pathofimmortality.dodge", InputMappings.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT, "key.categories.movement");

    private ClientSetup() { }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Keep this registration visible in the log while diagnosing the guardian renderer.
        RenderingRegistry.registerEntityRenderingHandler(
                ModEntities.ANCIENT_GUARDIAN.get(), AncientGuardianRenderer::new);
        LOGGER.info("Ancient Guardian renderer registration executed. Entity ID: {}",
                ModEntities.ANCIENT_GUARDIAN.getId());

        event.enqueueWork(() -> {
            ClientRegistry.registerKeyBinding(OPEN_CULTIVATION);
            ClientRegistry.registerKeyBinding(DODGE);
            ClientRegistry.registerKeyBinding(CLOUD_STEP);
            ClientRegistry.registerKeyBinding(SPIRITUAL_PALM);
            ClientRegistry.registerKeyBinding(QI_SHIELD);
            ClientRegistry.registerKeyBinding(WEAPON_ABILITY);
        });
    }
}
