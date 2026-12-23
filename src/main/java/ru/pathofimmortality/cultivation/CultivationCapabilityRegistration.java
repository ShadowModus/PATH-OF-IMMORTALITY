package ru.pathofimmortality.cultivation;

import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.INBT;
import net.minecraft.util.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import ru.pathofimmortality.PathOfImmortality;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CultivationCapabilityRegistration {
    private CultivationCapabilityRegistration() { }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> CapabilityManager.INSTANCE.register(CultivatorData.class,
                new Capability.IStorage<CultivatorData>() {
                    @Nullable
                    @Override
                    public INBT writeNBT(Capability<CultivatorData> capability, CultivatorData instance, Direction side) {
                        return instance.serializeNBT();
                    }

                    @Override
                    public void readNBT(Capability<CultivatorData> capability, CultivatorData instance, Direction side, INBT nbt) {
                        if (nbt instanceof CompoundNBT) instance.deserializeNBT((CompoundNBT) nbt);
                    }
                }, CultivatorData::new));
    }
}
