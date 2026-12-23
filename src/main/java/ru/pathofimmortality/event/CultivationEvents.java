package ru.pathofimmortality.event;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.LightningBoltEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.server.ServerWorld;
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
    private static final ResourceLocation KEY =
            new ResourceLocation(PathOfImmortality.MOD_ID, "cultivator_data");

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof PlayerEntity)) return;
        CultivatorProvider provider = new CultivatorProvider();
        event.addCapability(KEY, provider);
        event.addListener(provider::invalidate);
    }

    @SubscribeEvent
    public static void playerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getPlayer() instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) event.getPlayer();
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                data.initializeRoot(player.getUniqueID());
                CultivationNetwork.sync(player, data);
            });
        }
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote) return;
        if (!(event.player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.player;
        player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
            data.tickDodgeCooldown();
            data.tickTechniqueCooldowns();
            boolean changed = false;

            // Один день жизни уходит за один полный игровой день (24 000 тиков).
            // Истощение не убивает персонажа: вместо этого появляются постепенно
            // усиливающиеся ослабления, а срок можно будет восстановить пилюлями.
            if (player.isAlive() && data.tickLifetime()) {
                changed = true;
                int daysLeft = data.getLifetimeDays();
                if (daysLeft == 3650) {
                    player.sendStatusMessage(new StringTextComponent(
                            "§6Жизненная сущность слабеет. Осталось около десяти лет жизни."), false);
                } else if (daysLeft == 365) {
                    player.sendStatusMessage(new StringTextComponent(
                            "§cОстался примерно один год жизни. Найдите способ продлить долголетие."), false);
                } else if (daysLeft == 0) {
                    player.sendStatusMessage(new StringTextComponent(
                            "§4Жизненная сущность истощена! Вы не умерли, но тело стало значительно слабее."), false);
                }

                if (daysLeft <= 0) {
                    player.addPotionEffect(new EffectInstance(Effects.WEAKNESS, 24000, 1));
                    player.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 24000, 1));
                    player.addPotionEffect(new EffectInstance(Effects.MINING_FATIGUE, 24000, 1));
                } else if (daysLeft <= 365) {
                    player.addPotionEffect(new EffectInstance(Effects.WEAKNESS, 24000, 1));
                    player.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 24000, 0));
                    player.addPotionEffect(new EffectInstance(Effects.MINING_FATIGUE, 24000, 0));
                } else if (daysLeft <= 3650) {
                    player.addPotionEffect(new EffectInstance(Effects.WEAKNESS, 24000, 0));
                }
            }

            // После полного истощения ослабления поддерживаются постоянно,
            // но обновляются раз в минуту игрового времени, а не каждый тик.
            if (data.getLifetimeDays() <= 0 && player.ticksExisted % 1200 == 0) {
                player.addPotionEffect(new EffectInstance(Effects.WEAKNESS, 2400, 1));
                player.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 2400, 1));
                player.addPotionEffect(new EffectInstance(Effects.MINING_FATIGUE, 2400, 1));
            }

            if (data.isMeditating() && player.ticksExisted % 20 == 0) {
                net.minecraft.util.math.vector.Vector3d motion = player.getMotion();
                boolean still = player.isAlive() && !player.isSprinting()
                        && motion.x * motion.x + motion.z * motion.z < 0.0025D;
                if (!still) {
                    data.setMeditating(false);
                    player.sendStatusMessage(new StringTextComponent("§7Медитация прервана: вы начали двигаться."), true);
                    changed = true;
                } else if (data.getQi() >= data.getMaxQi()) {
                    data.setMeditating(false);
                    player.sendStatusMessage(new StringTextComponent("§bЗапас Ци достиг предела."), true);
                    changed = true;
                } else {
                    int before = data.getQi();
                    data.addQi(data.getMeditationGain());
                    if (player.ticksExisted % 100 == 0) data.recordMeditationPractice();
                    int gained = data.getQi() - before;
                    player.sendStatusMessage(new StringTextComponent(
                            "§bМедитация: +" + gained + " Ци §7(" + data.getQi() + "/" + data.getMaxQi() + ")"), true);
                    changed = gained > 0;
                    if (data.getQi() >= data.getMaxQi()) {
                        data.setMeditating(false);
                        player.sendStatusMessage(new StringTextComponent("§bЗапас Ци достиг предела."), true);
                        changed = true;
                    }
                }
            }

            if (data.isTribulationActive()) {
                data.advanceTribulationTick();
                int tick = data.getTribulationTicks();
                int strikeIndex = tick == 40 ? 0 : tick == 100 ? 1 : tick == 160 ? 2 : -1;
                int warningIndex = tick == 32 ? 0 : tick == 92 ? 1 : tick == 152 ? 2 : -1;

                if (warningIndex >= 0 || strikeIndex >= 0) {
                    int index = warningIndex >= 0 ? warningIndex : strikeIndex;
                    // Не переводим 64-битный UUID в double: на больших значениях прибавка
                    // индекса теряется из-за точности double, и все молнии попадают в один сектор.
                    double baseAngle = Math.floorMod(player.getUniqueID().hashCode(), 360)
                            * (Math.PI / 180.0D);
                    double angle = baseAngle + index * (Math.PI * 2.0D / 3.0D);
                    double radius = 3.0D + (index % 2) * 1.5D;
                    ServerWorld world = (ServerWorld) player.world;
                    double sx;
                    double sy;
                    double sz;

                    if (warningIndex >= 0) {
                        // Новая метка привязывается к текущему положению игрока.
                        // После появления метки точка фиксируется до удара, чтобы уклонение
                        // оставалось возможным и молния не "догоняла" игрока.
                        sx = player.getPosX() + Math.cos(angle) * radius;
                        sy = player.getPosY();
                        sz = player.getPosZ() + Math.sin(angle) * radius;
                        data.setNextLightningPosition(sx, sy, sz);
                        world.spawnParticle(ParticleTypes.CRIT, sx, sy + 0.2D,
                                sz, 22, 0.35D, 0.45D, 0.35D, 0.02D);
                        world.playSound(null, player.getPosition(), SoundEvents.BLOCK_BEACON_AMBIENT,
                                SoundCategory.PLAYERS, 0.7F, 0.8F);
                        player.sendStatusMessage(new StringTextComponent(
                                "§bМетка молнии! Посмотрите на неё и нажмите Left Alt для уворота назад."), true);
                    } else {
                        sx = data.getNextLightningX();
                        sy = data.getNextLightningY();
                        sz = data.getNextLightningZ();
                        LightningBoltEntity bolt = new LightningBoltEntity(EntityType.LIGHTNING_BOLT, world);
                        bolt.setPosition(sx, sy, sz);
                        world.addEntity(bolt);
                        if (player.getDistanceSq(sx, sy, sz) < 16.0D) {
                            data.failTribulation();
                            player.sendStatusMessage(new StringTextComponent(
                                    "§cНебесная кара провалена! Потеряна Ци, меридианы повреждены."), true);
                        } else {
                            data.recordTribulationStrike();
                            player.sendStatusMessage(new StringTextComponent(
                                    "§aУдар молнии уклонён! (" + data.getTribulationStrikes() + "/3)"), true);
                        }
                    }
                    changed = true;
                }

                if (data.isTribulationActive() && data.getTribulationTicks() >= 200) {
                    if (data.getTribulationStrikes() >= 3) {
                        data.endTribulation();
                        boolean success = data.breakthrough();
                        player.sendStatusMessage(new StringTextComponent(success
                                ? "§6Три удара уклонены! Небесная кара пройдена, ваше царство возросло."
                                : "§cПрорыв не состоялся: не удалось закрепить новое царство."), true);
                    } else {
                        data.failTribulation();
                        player.sendStatusMessage(new StringTextComponent(
                                "§cИспытание не завершено. Не удалось уклониться от всех ударов."), true);
                    }
                    changed = true;
                }
            }

            if (changed) CultivationNetwork.sync(player, data);
        });
    }

    @SubscribeEvent
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (event.getEntityLiving() instanceof PlayerEntity && !event.getEntityLiving().world.isRemote) {
            PlayerEntity player = (PlayerEntity) event.getEntityLiving();
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                if (data.isMeditating()) {
                    data.setMeditating(false);
                    if (player instanceof ServerPlayerEntity) {
                        player.sendStatusMessage(new StringTextComponent("§7Медитация прервана полученным уроном."), true);
                        CultivationNetwork.sync((ServerPlayerEntity) player, data);
                    }
                }
            });
        }
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().getCapability(CultivatorProvider.CAPABILITY).ifPresent(oldData ->
                event.getPlayer().getCapability(CultivatorProvider.CAPABILITY)
                        .ifPresent(newData -> newData.copyFrom(oldData)));
    }
}
