package ru.pathofimmortality.event;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.LightningBoltEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.pathofimmortality.PathOfImmortality;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.network.CultivationNetwork;

@Mod.EventBusSubscriber(modid = PathOfImmortality.MOD_ID)
public class CultivationEvents {
    private static final ResourceLocation KEY = new ResourceLocation(PathOfImmortality.MOD_ID, "cultivator_data");
    @SubscribeEvent public static void attach(AttachCapabilitiesEvent<PlayerEntity> event) {
        CultivatorProvider provider = new CultivatorProvider();
        event.addCapability(KEY, provider);
        event.addListener(provider::invalidate);
    }
    @SubscribeEvent public static void playerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                data.initializeRoot(player.getUUID());
                CultivationNetwork.sync(player, data);
            });
        }
    }
    @SubscribeEvent public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level.isClientSide) return;
        if (!(event.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
            boolean changed = false;
            if (data.isMeditating() && player.tickCount % 20 == 0) {
                boolean still = player.isAlive() && !player.isSprinting() && player.isOnGround()
                        && player.getDeltaMovement().horizontalDistanceSqr() < 0.0025D;
                if (still) data.addQi(data.getMeditationGain());
                else data.setMeditating(false);
                changed = true;
            }
            if (data.isTribulationActive()) {
                data.advanceTribulationTick();
                if (data.getTribulationTicks() % 5 == 0) changed = true;
                int tick = data.getTribulationTicks();
                if (tick == 40 || tick == 100 || tick == 160) {
                    int strike = data.getTribulationStrikes();
                    double angle = (player.getUUID().getLeastSignificantBits() + strike * 2.399963229728653D) % (Math.PI * 2.0D);
                    double radius = 3.0D + (strike % 2) * 1.5D;
                    double sx = data.getTribulationX() + Math.cos(angle) * radius;
                    double sz = data.getTribulationZ() + Math.sin(angle) * radius;
                    ServerWorld world = (ServerWorld) player.level;
                    world.sendParticles(ParticleTypes.ELECTRIC_SPARK, sx, data.getTribulationY() + 0.2D, sz, 30, 0.7D, 0.3D, 0.7D, 0.08D);
                    world.playSound(null, player.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundCategory.PLAYERS, 0.8F, 0.65F);
                    if (player.distanceToSqr(sx, data.getTribulationY(), sz) < 9.0D) {
                        LightningBoltEntity bolt = new LightningBoltEntity(EntityType.LIGHTNING_BOLT, world);
                        bolt.setPos(sx, data.getTribulationY(), sz);
                        world.addFreshEntity(bolt);
                        data.recordTribulationStrike();
                        data.failTribulation();
                        player.displayClientMessage(new net.minecraft.util.text.StringTextComponent("§cНебесная кара провалилась! Меридианы повреждены, Ци утрачена."), true);
                        changed = true;
                    } else {
                        LightningBoltEntity bolt = new LightningBoltEntity(EntityType.LIGHTNING_BOLT, world);
                        bolt.setPos(sx, data.getTribulationY(), sz);
                        bolt.setVisualOnly(true);
                        world.addFreshEntity(bolt);
                        data.recordTribulationStrike();
                        changed = true;
                    }
                }
                if (data.isTribulationActive() && data.getTribulationTicks() >= 200) {
                    data.endTribulation();
                    boolean success = data.breakthrough();
                    if (success) player.displayClientMessage(new net.minecraft.util.text.StringTextComponent("§6Небесная кара пройдена! Ваше царство возросло."), true);
                    changed = true;
                }
            }
            if (changed) CultivationNetwork.sync(player, data);
        });
    }
    @SubscribeEvent public static void onPlayerHurt(LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) event.getEntityLiving();
            if (!player.level.isClientSide) player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> data.setMeditating(false));
        }
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(CultivatorProvider.CAPABILITY).ifPresent(oldData ->
            event.getPlayer().getCapability(CultivatorProvider.CAPABILITY).ifPresent(newData -> newData.copyFrom(oldData)));
        event.getOriginal().invalidateCaps();
    }
}
