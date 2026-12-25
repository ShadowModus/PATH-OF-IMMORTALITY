package ru.pathofimmortality.network;

import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.world.server.ServerWorld;
import java.util.List;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.fml.network.NetworkEvent;
import ru.pathofimmortality.cultivation.CultivatorProvider;
import ru.pathofimmortality.cultivation.CultivationPath;

import java.util.function.Supplier;

public class CultivationActionPacket {
    public static final int TOGGLE_MEDITATION = 0, BREAKTHROUGH = 1, DODGE = 2,
            CLOUD_STEP = 3, SPIRITUAL_PALM = 4, QI_SHIELD = 5, CHOOSE_PATH_BASE = 100,
            CHOOSE_SECONDARY_PATH_BASE = 200;
    private final int action;

    public CultivationActionPacket(int action) { this.action = action; }
    public static void encode(CultivationActionPacket p, PacketBuffer b) { b.writeVarInt(p.action); }
    public static CultivationActionPacket decode(PacketBuffer b) { return new CultivationActionPacket(b.readVarInt()); }

    public static void handle(CultivationActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayerEntity player = c.getSender();
            if (player == null) return;
            player.getCapability(CultivatorProvider.CAPABILITY).ifPresent(data -> {
                if (p.action >= CHOOSE_PATH_BASE && p.action < CHOOSE_PATH_BASE + 16) {
                    CultivationPath path = CultivationPath.selectable(p.action - CHOOSE_PATH_BASE, data.getUnlockedPaths());
                    if (path != null && data.choosePrimaryPath(path.getId())) {
                        player.sendStatusMessage(new StringTextComponent("§6Вы избрали " + path.getDisplayName() + ". Ваш путь начинается."), false);
                    } else {
                        player.sendStatusMessage(new StringTextComponent("§cОсновной путь уже выбран или направление недоступно."), true);
                    }
                } else if (p.action >= CHOOSE_SECONDARY_PATH_BASE && p.action < CHOOSE_SECONDARY_PATH_BASE + 16) {
                    CultivationPath path = CultivationPath.selectableSecondary(
                            p.action - CHOOSE_SECONDARY_PATH_BASE, data.getPrimaryPath(), data.getUnlockedPaths());
                    if (CultivationPath.firstUnlockedHidden(data.getUnlockedPaths()) != null
                            && path != null && data.learnSecondaryPath(path.getId())) {
                        player.sendStatusMessage(new StringTextComponent("§dНаследие позволило постичь второй путь: "
                                + path.getDisplayName() + "."), false);
                    } else {
                        player.sendStatusMessage(new StringTextComponent("§cЭтот путь недоступен или несовместим с основным."), true);
                    }
                } else if (p.action == TOGGLE_MEDITATION) {
                    if (!data.isTribulationActive()) {
                        data.setMeditating(!data.isMeditating());
                        player.sendStatusMessage(new StringTextComponent(
                                data.isMeditating() ? "§bВы погружаетесь в медитацию." : "§7Медитация завершена."), true);
                    }
                } else if (p.action == BREAKTHROUGH) {
                    if (data.canBreakthrough()) {
                        data.beginTribulation(player.getPosX(), player.getPosY(), player.getPosZ());
                        player.sendStatusMessage(new StringTextComponent(
                                "§bНебесные тучи сгущаются. Следите за метками молний и уклоняйтесь клавишей Left Alt!"), true);
                    } else {
                        player.sendStatusMessage(new StringTextComponent(
                                "§cНедостаточно Ци или прорыв уже начат."), true);
                    }
                } else if (p.action == DODGE) {
                    if (data.tryStartDodge()) {
                        Vector3d look = player.getLookVec();
                        double length = Math.sqrt(look.x * look.x + look.z * look.z);
                        if (length > 0.0001D) {
                            double dx = -look.x / length * 1.45D;
                            double dz = -look.z / length * 1.45D;
                            Vector3d motion = player.getMotion();
                            player.setMotion(new Vector3d(dx, Math.max(0.12D, motion.y), dz));
                            player.velocityChanged = true;
                            player.fallDistance = 0.0F;
                        }
                    }
                } else if (p.action == CLOUD_STEP) {
                    if (data.tryUseCloudStep()) {
                        Vector3d look = player.getLookVec();
                        double length = Math.sqrt(look.x * look.x + look.z * look.z);
                        if (length > 0.0001D) {
                            Vector3d motion = player.getMotion();
                            double distance = 1.65D * data.getCloudStepDistanceMultiplier();
                            player.setMotion(new Vector3d(look.x / length * distance,
                                    Math.max(0.18D, motion.y), look.z / length * distance));
                            player.velocityChanged = true;
                            player.fallDistance = 0.0F;
                            ((ServerWorld) player.world).spawnParticle(ParticleTypes.CLOUD,
                                    player.getPosX(), player.getPosY() + 0.2D, player.getPosZ(),
                                    18, 0.35D, 0.15D, 0.35D, 0.03D);
                            player.sendStatusMessage(new StringTextComponent("§bШаг облачного ветра! §7−" + data.getTechniqueQiCost(20, "cloud_step") + " Ци"), true);
                        }
                    } else player.sendStatusMessage(new StringTextComponent("§cНедостаточно Ци или техника перезаряжается."), true);
                } else if (p.action == SPIRITUAL_PALM) {
                    List<LivingEntity> targets = player.world.getEntitiesWithinAABB(LivingEntity.class,
                            player.getBoundingBox().grow(4.5D), target -> target != player && target.isAlive());
                    LivingEntity nearest = null;
                    double nearestDistance = Double.MAX_VALUE;
                    for (LivingEntity target : targets) {
                        double distance = player.getDistanceSq(target);
                        if (distance < nearestDistance) { nearestDistance = distance; nearest = target; }
                    }
                    if (nearest == null) {
                        player.sendStatusMessage(new StringTextComponent("§7Рядом нет цели для духовной ладони."), true);
                    } else if (data.tryUseSpiritualPalm()) {
                        nearest.attackEntityFrom(DamageSource.causePlayerDamage(player),
                                7.0F + data.getSpiritualPalmDamageBonus());
                        if ("demonic".equals(data.getPrimaryPath()) || "demonic".equals(data.getSecondaryPath())) {
                            player.heal(2.0F);
                        }
                        double pushX = nearest.getPosX() - player.getPosX();
                        double pushZ = nearest.getPosZ() - player.getPosZ();
                        double pushLength = Math.sqrt(pushX * pushX + pushZ * pushZ);
                        if (pushLength > 0.0001D) {
                            Vector3d targetMotion = nearest.getMotion();
                            nearest.setMotion(targetMotion.add(pushX / pushLength * 0.65D,
                                    0.18D, pushZ / pushLength * 0.65D));
                            nearest.velocityChanged = true;
                        }
                        ((ServerWorld) player.world).spawnParticle(ParticleTypes.CRIT,
                                nearest.getPosX(), nearest.getPosY() + nearest.getHeight() * 0.5D,
                                nearest.getPosZ(), 16, 0.35D, 0.35D, 0.35D, 0.15D);
                        player.world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,
                                SoundCategory.PLAYERS, 0.8F, 0.8F);
                        player.sendStatusMessage(new StringTextComponent("§6Удар духовной ладони! §7−" + data.getTechniqueQiCost(25, "spiritual_palm") + " Ци"), true);
                    } else player.sendStatusMessage(new StringTextComponent("§cНедостаточно Ци или техника перезаряжается."), true);
                } else if (p.action == QI_SHIELD) {
                    if (data.tryUseQiShield()) {
                        player.addPotionEffect(new EffectInstance(Effects.RESISTANCE, data.getQiShieldDurationTicks(), 1));
                        ((ServerWorld) player.world).spawnParticle(ParticleTypes.ENCHANT,
                                player.getPosX(), player.getPosY() + 1.0D, player.getPosZ(),
                                28, 0.65D, 0.8D, 0.65D, 0.6D);
                        player.world.playSound(null, player.getPosition(), SoundEvents.BLOCK_BEACON_POWER_SELECT,
                                SoundCategory.PLAYERS, 0.7F, 1.2F);
                        player.sendStatusMessage(new StringTextComponent("§bЩит Ци активирован! §7−" + data.getTechniqueQiCost(30, "qi_shield") + " Ци"), true);
                    } else player.sendStatusMessage(new StringTextComponent("§cНедостаточно Ци или техника перезаряжается."), true);
                }
                CultivationNetwork.sync(player, data);
            });
        });
        c.setPacketHandled(true);
    }
}
