package ru.pathofimmortality.registry;

import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.entity.AncientGuardianEntity;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, PathOfImmortality.MOD_ID);
    public static final RegistryObject<EntityType<AncientGuardianEntity>> ANCIENT_GUARDIAN = ENTITIES.register("ancient_guardian",
            () -> EntityType.Builder.<AncientGuardianEntity>create(AncientGuardianEntity::new, EntityClassification.MONSTER)
                    .size(0.9F, 2.65F).setTrackingRange(10).immuneToFire().build("pathofimmortality:ancient_guardian"));

    private ModEntities() { }

    @SubscribeEvent public static void onAttributes(EntityAttributeCreationEvent event) {
        net.minecraft.entity.ai.attributes.AttributeModifierMap.MutableAttribute attributes =
                new net.minecraft.entity.ai.attributes.AttributeModifierMap.MutableAttribute();
        attributes.func_233815_a_(Attributes.MAX_HEALTH, 180.0D)
                .func_233815_a_(Attributes.ATTACK_DAMAGE, 12.0D)
                .func_233815_a_(Attributes.MOVEMENT_SPEED, 0.30D)
                .func_233815_a_(Attributes.FOLLOW_RANGE, 32.0D)
                .func_233815_a_(Attributes.ARMOR, 10.0D)
                .func_233815_a_(Attributes.KNOCKBACK_RESISTANCE, 0.75D);
        event.put(ANCIENT_GUARDIAN.get(), attributes.func_233813_a_());
    }
}
