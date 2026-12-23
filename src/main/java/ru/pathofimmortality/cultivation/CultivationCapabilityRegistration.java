package ru.pathofimmortality.cultivation;

import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CultivationCapabilityRegistration {
    private CultivationCapabilityRegistration() { }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.register(CultivatorData.class);
    }
}
