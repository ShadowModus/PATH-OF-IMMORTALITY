package ru.pathofimmortality.registry;

import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.entity.AncientGuardianEntity;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITIES, PathOfImmortality.MOD_ID);

    public static final RegistryObject<EntityType<AncientGuardianEntity>> ANCIENT_GUARDIAN =
            ENTITIES.register("ancient_guardian",
                    () -> EntityType.Builder.<AncientGuardianEntity>create(
                                    AncientGuardianEntity::new, EntityClassification.MONSTER)
                            .size(0.9F, 2.65F)
                            .setTrackingRange(10)
                            .setUpdateInterval(2)
                            .immuneToFire()
                            .build("pathofimmortality:ancient_guardian"));

    private ModEntities() { }

    /**
     * Start with the complete vanilla mob attribute set, then override the
     * guardian's combat values. Constructing AttributeModifierMap from a
     * hand-built partial map can leave attributes queried by LivingEntity
     * absent during its normal tick.
     */
    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ANCIENT_GUARDIAN.get(),
                MobEntity.func_233666_p_()
                        .createMutableAttribute(Attributes.MAX_HEALTH, 180.0D)
                        .createMutableAttribute(Attributes.ATTACK_DAMAGE, 12.0D)
                        .createMutableAttribute(Attributes.MOVEMENT_SPEED, 0.30D)
                        .createMutableAttribute(Attributes.FOLLOW_RANGE, 32.0D)
                        .createMutableAttribute(Attributes.ARMOR, 10.0D)
                        .createMutableAttribute(Attributes.KNOCKBACK_RESISTANCE, 0.75D)
                        .create());
    }
}
