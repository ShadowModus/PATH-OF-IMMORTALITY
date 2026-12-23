package ru.pathofimmortality.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.network.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraft.entity.effect.LightningBoltEntity;

/** Уникальный хранитель древней секты. Вариант определяет внешний вид и боевые умения. */
public class AncientGuardianEntity extends MonsterEntity {
    public static final int JADE = 0, THUNDER = 1, VOID = 2, SWORD = 3;
    private int skillCooldown = 100;
    private static final DataParameter<Integer> GUARDIAN_VARIANT = EntityDataManager.defineId(AncientGuardianEntity.class, DataSerializers.INT);
    private static final DataParameter<Integer> SKILL_TICKS = EntityDataManager.defineId(AncientGuardianEntity.class, DataSerializers.INT);
    private int particleClock;

    public AncientGuardianEntity(EntityType<? extends AncientGuardianEntity> type, World world) { super(type, world); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(GUARDIAN_VARIANT, JADE);
        this.entityData.define(SKILL_TICKS, 0);
    }

    @Override protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.12D, true));
        this.goalSelector.addGoal(2, new LookAtGoal(this, PlayerEntity.class, 12.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, true));
    }

    public int getGuardianVariant() { return this.entityData.get(GUARDIAN_VARIANT); }
    public void setGuardianVariant(int value) { this.entityData.set(GUARDIAN_VARIANT, Math.max(0, Math.min(3, value))); }
    public int getSkillAnimation() { return this.entityData.get(SKILL_TICKS); }

    @Override public void tick() {
        super.tick();
        if (skillCooldown > 0) skillCooldown--;
        if (!level.isClientSide && getSkillAnimation() > 0) this.entityData.set(SKILL_TICKS, getSkillAnimation() - 1);
        if (level.isClientSide && tickCount % 3 == 0) spawnAuraParticles();
        LivingEntity target = getTarget();
        if (!level.isClientSide && target != null && target.isAlive() && distanceToSqr(target) < 100.0D && skillCooldown <= 0) {
            useSignatureSkill(target);
            skillCooldown = getHealth() <= getMaxHealth() * 0.5F ? 65 : 105;
            this.entityData.set(SKILL_TICKS, 28);
        }
    }

    private void spawnAuraParticles() {
        double radius = getGuardianVariant() == VOID ? 0.75D : 0.55D;
        double angle = (tickCount + particleClock++) * 0.22D;
        double x = getX() + Math.cos(angle) * radius;
        double z = getZ() + Math.sin(angle) * radius;
        if (getGuardianVariant() == THUNDER) {
            level.addParticle(ParticleTypes.CRIT, x, getY() + 1.0D + random.nextDouble(), z, 0.0D, 0.025D, 0.0D);
            if (tickCount % 9 == 0) level.addParticle(ParticleTypes.CRIT, x, getY() + 1.2D, z, 0.0D, 0.03D, 0.0D);
        } else if (getGuardianVariant() == VOID) {
            level.addParticle(ParticleTypes.PORTAL, x, getY() + random.nextDouble() * 2.0D, z, 0.0D, 0.02D, 0.0D);
        } else if (getGuardianVariant() == JADE) {
            level.addParticle(ParticleTypes.HAPPY_VILLAGER, x, getY() + 1.0D + random.nextDouble(), z, 0.0D, 0.015D, 0.0D);
        } else {
            level.addParticle(ParticleTypes.ENCHANT, x, getY() + 1.0D + random.nextDouble(), z, 0.0D, 0.035D, 0.0D);
        }
        if (getSkillAnimation() > 0 && tickCount % 2 == 0) {
            for (int i = 0; i < 8; i++) {
                double a = (Math.PI * 2.0D * i) / 8.0D;
                level.addParticle(getGuardianVariant() == VOID ? ParticleTypes.PORTAL : ParticleTypes.ENCHANT,
                        getX() + Math.cos(a) * 1.1D, getY() + 0.15D, getZ() + Math.sin(a) * 1.1D,
                        Math.cos(a) * 0.08D, 0.02D, Math.sin(a) * 0.08D);
            }
        }
    }

    private void useSignatureSkill(LivingEntity target) {
        switch (getGuardianVariant()) {
            case JADE:
                // Нефритовая регенерация и ударная волна вокруг хранителя.
                heal(5.0F);
                pulse(3.6D, 5.0F);
                break;
            case THUNDER:
                // Небесный гром: молния в точке цели и небольшой урон по области.
                LightningBoltEntity bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(target.getX(), target.getY(), target.getZ());
                    level.addFreshEntity(bolt);
                }
                pulseAt(target.position(), 2.8D, 4.0F);
                break;
            case VOID:
                // Скачок в пустоте за спину противника.
                Vector3d look = target.getLookAngle();
                double tx = target.getX() - look.x * 1.8D;
                double tz = target.getZ() - look.z * 1.8D;
                if (level.isEmptyBlock(new BlockPos(tx, target.getY(), tz))) teleportTo(tx, target.getY(), tz);
                pulse(2.8D, 6.0F);
                break;
            default:
                // Древний мечник выпускает широкую дугу духовной энергии.
                pulseAt(target.position(), 4.5D, 6.0F);
                break;
        }
        playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.65F + random.nextFloat() * 0.2F);
    }

    private void pulse(double radius, float damage) { pulseAt(position(), radius, damage); }
    private void pulseAt(Vector3d center, double radius, float damage) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(radius), e -> e != this && e instanceof PlayerEntity && e.isAlive())) {
            if (victim.distanceToSqr(center.x, center.y, center.z) <= radius * radius)
                victim.hurt(DamageSource.mobAttack(this), damage);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        // В фазе ярости хранитель получает немного меньше урона.
        if (getHealth() <= getMaxHealth() * 0.5F) amount *= 0.85F;
        return super.hurt(source, amount);
    }

    @Override public void addAdditionalSaveData(CompoundNBT tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GuardianVariant", getGuardianVariant());
        tag.putInt("SkillCooldown", skillCooldown);
    }
    @Override public void readAdditionalSaveData(CompoundNBT tag) {
        super.readAdditionalSaveData(tag);
        setGuardianVariant(tag.getInt("GuardianVariant"));
        skillCooldown = tag.contains("SkillCooldown") ? tag.getInt("SkillCooldown") : 80;
    }
}
