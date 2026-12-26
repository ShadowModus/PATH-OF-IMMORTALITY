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
import ru.pathofimmortality.registry.ModItems;

import java.util.function.Supplier;

public class CultivationActionPacket {
    public static final int TOGGLE_MEDITATION = 0, BREAKTHROUGH = 1, DODGE = 2,
            CLOUD_STEP = 3, SPIRITUAL_PALM = 4, QI_SHIELD = 5, CHOOSE_PATH_BASE = 100,
            CHOOSE_SECONDARY_PATH_BASE = 200, WEAPON_ABILITY = 6;
    private final int action;

    public CultivationActionPacket(int action) { this.action = action; }
    public static void encode(CultivationActionPacket p, PacketBuffer b) { b.writeVarInt(p.action); }
    public static CultivationActionPacket decode(PacketBuffer b) { return new CultivationActionPacket(b.readVarInt()); }


    /** Серверная активация уникального приёма предмета в основной руке. */
    private static void useWeaponAbility(ServerPlayerEntity player,
            ru.pathofimmortality.cultivation.CultivatorData data) {
        net.minecraft.item.Item held = player.getHeldItemMainhand().getItem();
        int cost = 28, cooldown = 100, rank = 0;
        String name = "Духовный удар";
        int mode = 0;
        if (held == ModItems.AZURE_WIND_SWORD.get()) { name = "Лазурный рассекатель"; cost = 30; cooldown = 90; rank = 1; mode = 0; }
        else if (held == ModItems.JADE_CLOUD_SPEAR.get()) { name = "Пронзающий дракон"; cost = 34; cooldown = 110; rank = 2; mode = 1; }
        else if (held == ModItems.JADE_SPIRIT_FAN.get()) { name = "Тысяча нефритовых лепестков"; cost = 42; cooldown = 150; rank = 4; mode = 2; }
        else if (held == ModItems.CELESTIAL_QI_STAFF.get()) { name = "Небесная молния"; cost = 40; cooldown = 130; rank = 3; mode = 3; }
        else if (held == ModItems.CRIMSON_LOTUS_DAGGER.get()) { name = "Шаг алого лотоса"; cost = 24; cooldown = 65; rank = 0; mode = 4; }
        else if (held == ModItems.THUNDER_HALBERD.get()) { name = "Громовой круг"; cost = 38; cooldown = 120; rank = 3; mode = 5; }
        else if (held == ModItems.VOID_CHAIN_BLADE.get()) { name = "Цепь разрыва пустоты"; cost = 40; cooldown = 115; rank = 4; mode = 6; }
        else if (held == ModItems.MOUNTAINBREAKER_AXE.get()) { name = "Раскол гор"; cost = 45; cooldown = 140; rank = 4; mode = 5; }
        else if (held == ModItems.STARFALL_HAMMER.get()) { name = "Падающая звезда"; cost = 55; cooldown = 180; rank = 5; mode = 5; }
        else if (held == ModItems.MOONLIGHT_UMBRELLA.get()) { name = "Лунный заслон"; cost = 30; cooldown = 150; rank = 2; mode = 7; }
        else if (held == ModItems.TWIN_SERPENT_BLADES.get()) { name = "Танец двух змей"; cost = 34; cooldown = 95; rank = 3; mode = 8; }
        else if (held == ModItems.SPIRITUAL_RIBBON.get()) { name = "Связывающая лента"; cost = 32; cooldown = 105; rank = 2; mode = 9; }
        else {
            player.sendStatusMessage(new StringTextComponent("§7Возьмите в руку оружие с особой техникой."), true);
            return;
        }
        ServerWorld world = (ServerWorld) player.world;
        List<LivingEntity> targets = world.getEntitiesWithinAABB(LivingEntity.class,
                player.getBoundingBox().grow(mode == 3 ? 7.0D : 4.5D),
                target -> target != player && target.isAlive() && !(target instanceof net.minecraft.entity.player.PlayerEntity));
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (LivingEntity target : targets) {
            double distance = player.getDistanceSq(target);
            if (distance < nearestDistance) { nearestDistance = distance; nearest = target; }
        }
        if (nearest == null && mode != 7 && mode != 2 && mode != 5) {
            player.sendStatusMessage(new StringTextComponent("§7" + name + ": рядом нет цели. Ци не потрачена."), true);
            return;
        }
        if (!data.tryUseWeaponAbility(cost, cooldown, rank)) {
            player.sendStatusMessage(new StringTextComponent("§cНедостаточно Ци, ранг культивации слишком низок или техника перезаряжается."), true);
            return;
        }
        if (mode == 7) {
            player.addPotionEffect(new EffectInstance(Effects.RESISTANCE, 120, 1));
            world.spawnParticle(ParticleTypes.ENCHANT, player.getPosX(), player.getPosY() + 1.0D,
                    player.getPosZ(), 45, 0.8D, 0.9D, 0.8D, 0.7D);
        } else if (mode == 2 || mode == 5) {
            double radius = mode == 5 ? 4.5D : 4.0D;
            List<LivingEntity> area = world.getEntitiesWithinAABB(LivingEntity.class,
                    player.getBoundingBox().grow(radius), target -> target != player && target.isAlive()
                            && !(target instanceof net.minecraft.entity.player.PlayerEntity));
            for (LivingEntity target : area) {
                target.attackEntityFrom(DamageSource.causePlayerDamage(player), mode == 5 ? 10.0F : 7.0F);
                double dx = target.getPosX() - player.getPosX(), dz = target.getPosZ() - player.getPosZ();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 0.001D) { target.setMotion(target.getMotion().add(dx / len * 0.45D, 0.18D, dz / len * 0.45D)); target.velocityChanged = true; }
            }
            world.spawnParticle(mode == 5 ? ParticleTypes.CRIT : ParticleTypes.SWEEP_ATTACK,
                    player.getPosX(), player.getPosY() + 1.0D, player.getPosZ(), 36, 1.8D, 0.4D, 1.8D, 0.12D);
        } else if (nearest != null) {
            float damage = mode == 8 ? 4.5F : mode == 6 ? 6.0F : mode == 3 ? 9.0F
                    : mode == 1 ? 11.0F : mode == 5 ? 10.0F : mode == 4 ? 9.0F : 8.0F;
            if (mode == 8) {
                for (int strike = 0; strike < 3; strike++)
                    nearest.attackEntityFrom(DamageSource.causePlayerDamage(player), damage);
            } else {
                nearest.attackEntityFrom(DamageSource.causePlayerDamage(player), damage);
            }
            if (mode == 6) {
                Vector3d pull = new Vector3d(player.getPosX() - nearest.getPosX(),
                        0.15D, player.getPosZ() - nearest.getPosZ()).normalize().scale(0.9D);
                nearest.setMotion(nearest.getMotion().add(pull)); nearest.velocityChanged = true;
            } else if (mode == 9) {
                nearest.addPotionEffect(new EffectInstance(Effects.SLOWNESS, 100, 3));
            } else if (mode == 4) {
                Vector3d look = player.getLookVec();
                player.setMotion(player.getMotion().add(look.x * 0.9D, 0.12D, look.z * 0.9D));
                player.velocityChanged = true; player.fallDistance = 0.0F;
            } else {
                Vector3d away = new Vector3d(nearest.getPosX() - player.getPosX(), 0.1D,
                        nearest.getPosZ() - player.getPosZ()).normalize().scale(0.55D);
                nearest.setMotion(nearest.getMotion().add(away)); nearest.velocityChanged = true;
            }
            world.spawnParticle(mode == 3 ? ParticleTypes.CRIT
                    : mode == 6 ? ParticleTypes.PORTAL : ParticleTypes.CRIT,
                    nearest.getPosX(), nearest.getPosY() + nearest.getHeight() * 0.5D,
                    nearest.getPosZ(), 24, 0.35D, 0.45D, 0.35D, 0.12D);
        } else {
            player.sendStatusMessage(new StringTextComponent("§7" + name + ": рядом нет цели."), true);
            // The technique cost/cooldown is intentionally retained: failed casts are not free.
        }
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,
                SoundCategory.PLAYERS, 0.9F, 0.8F + world.rand.nextFloat() * 0.4F);
        player.sendStatusMessage(new StringTextComponent("§b" + name + " §7— расход Ци: "
                + data.getTechniqueQiCost(cost, "weapon_ability") + ", перезарядка: " + (cooldown / 20) + " сек."), true);
    }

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
                } else if (p.action == WEAPON_ABILITY) {
                    useWeaponAbility(player, data);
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
