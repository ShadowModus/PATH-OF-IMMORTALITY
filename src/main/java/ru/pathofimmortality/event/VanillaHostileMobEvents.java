package ru.pathofimmortality.event;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.monster.IMob;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.world.BiomeLoadingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;

/**
 * The cultivation world does not use ordinary Minecraft hostile creatures.
 * Modded hostile entities (including our ancient guardians and future bosses)
 * are deliberately left untouched.
 */
@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public final class VanillaHostileMobEvents {
    private VanillaHostileMobEvents() { }

    /**
     * Убираем ванильных монстров из списков спауна биомов, чтобы игра не создавала
     * их впустую каждый тик. Отмена ниже остаётся для спаунеров, патрулей и построек.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBiomeLoading(BiomeLoadingEvent event) {
        event.getSpawns().getSpawner(EntityClassification.MONSTER).removeIf(
                spawner -> "minecraft".equals(spawner.type.getRegistryName().getNamespace()));
    }

    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote) return;

        Entity entity = event.getEntity();
        if (!(entity instanceof IMob)) return;

        ResourceLocation id = entity.getType().getRegistryName();
        if (id != null && "minecraft".equals(id.getNamespace())) {
            event.setCanceled(true);
        }
    }
}
