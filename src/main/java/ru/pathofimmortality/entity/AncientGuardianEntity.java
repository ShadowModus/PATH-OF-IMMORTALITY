package ru.pathofimmortality.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.ai.goal.RandomWalkingGoal;
import net.minecraft.entity.effect.LightningBoltEntity;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.SoundEvent;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;

/** Уникальный хранитель древней секты. Вариант определяет внешний вид и боевые умения. */
public class AncientGuardianEntity extends MonsterEntity {
    public static final int JADE = 0, THUNDER = 1, VOID = 2, SWORD = 3;
    private static final DataParameter<Integer> GUARDIAN_VARIANT =
            EntityDataManager.createKey(AncientGuardianEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> SKILL_TICKS =
            EntityDataManager.createKey(AncientGuardianEntity.class, DataSerializers.VARINT);
    private int skillCooldown = 100;
    private int particleClock;

    public AncientGuardianEntity(EntityType<? extends AncientGuardianEntity> type, World world) {
        super(type, world);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(180.0D);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12.0D);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.30D);
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32.0D);
        getAttribute(Attributes.ARMOR).setBaseValue(10.0D);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75D);
        setHealth(180.0F);
    }

    @Override
    protected void registerData() {
        super.registerData();
        this.dataManager.register(GUARDIAN_VARIANT, JADE);
        this.dataManager.register(SKILL_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        // Самостоятельный набор целей: хранитель больше не получает ИИ зомби.
        this.goalSelector.addGoal(0, new SwimGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(5, new RandomWalkingGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtGoal(this, PlayerEntity.class, 12.0F));
        this.goalSelector.addGoal(7, new net.minecraft.entity.ai.goal.LookRandomlyGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, PlayerEntity.class, true));
    }

    public int getGuardianVariant() { return this.dataManager.get(GUARDIAN_VARIANT); }
    public void setGuardianVariant(int value) { this.dataManager.set(GUARDIAN_VARIANT, Math.max(0, Math.min(3, value))); }
    public int getSkillAnimation() { return this.dataManager.get(SKILL_TICKS); }

    @Override
    protected SoundEvent getAmbientSound() {
        switch (getGuardianVariant()) { case THUNDER: return SoundEvents.ENTITY_BLAZE_AMBIENT; case VOID: return SoundEvents.ENTITY_ENDERMAN_AMBIENT; case SWORD: return SoundEvents.ENTITY_EVOKER_AMBIENT; default: return SoundEvents.BLOCK_BEACON_AMBIENT; }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        switch (getGuardianVariant()) { case THUNDER: return SoundEvents.ENTITY_BLAZE_HURT; case VOID: return SoundEvents.ENTITY_ENDERMAN_HURT; case SWORD: return SoundEvents.ENTITY_EVOKER_HURT; default: return SoundEvents.ENTITY_IRON_GOLEM_HURT; }
    }

    @Override
    protected SoundEvent getDeathSound() {
        switch (getGuardianVariant()) { case THUNDER: return SoundEvents.ENTITY_BLAZE_DEATH; case VOID: return SoundEvents.ENTITY_ENDERMAN_DEATH; case SWORD: return SoundEvents.ENTITY_EVOKER_DEATH; default: return SoundEvents.ENTITY_IRON_GOLEM_DEATH; }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.ENTITY_IRON_GOLEM_STEP, 0.65F, 0.75F + rand.nextFloat() * 0.15F);
    }

    @Override
    public void tick() {
        super.tick();
        if (skillCooldown > 0) skillCooldown--;
        if (!world.isRemote && getSkillAnimation() > 0) this.dataManager.set(SKILL_TICKS, getSkillAnimation() - 1);
        if (world.isRemote && ticksExisted % 3 == 0) spawnAuraParticles();

        LivingEntity target = getAttackTarget();
        if (!world.isRemote && target != null && target.isAlive()
                && getDistanceSq(target) < 100.0D && skillCooldown <= 0) {
            useSignatureSkill(target);
            skillCooldown = getHealth() <= getMaxHealth() * 0.5F ? 65 : 105;
            this.dataManager.set(SKILL_TICKS, 28);
        }
    }

    private void spawnAuraParticles() {
        double radius = getGuardianVariant() == VOID ? 0.75D : 0.55D;
        double angle = (ticksExisted + particleClock++) * 0.22D;
        double x = getPosX() + Math.cos(angle) * radius;
        double z = getPosZ() + Math.sin(angle) * radius;
        if (getGuardianVariant() == THUNDER) {
            world.addParticle(ParticleTypes.CRIT, x, getPosY() + 1.0D + rand.nextDouble(), z, 0.0D, 0.025D, 0.0D);
        } else if (getGuardianVariant() == VOID) {
            world.addParticle(ParticleTypes.PORTAL, x, getPosY() + rand.nextDouble() * 2.0D, z, 0.0D, 0.02D, 0.0D);
        } else if (getGuardianVariant() == JADE) {
            world.addParticle(ParticleTypes.HAPPY_VILLAGER, x, getPosY() + 1.0D + rand.nextDouble(), z, 0.0D, 0.015D, 0.0D);
        } else {
            world.addParticle(ParticleTypes.ENCHANT, x, getPosY() + 1.0D + rand.nextDouble(), z, 0.0D, 0.035D, 0.0D);
        }
        if (getSkillAnimation() > 0 && ticksExisted % 2 == 0) {
            for (int i = 0; i < 8; i++) {
                double a = (Math.PI * 2.0D * i) / 8.0D;
                world.addParticle(getGuardianVariant() == VOID ? ParticleTypes.PORTAL : ParticleTypes.ENCHANT,
                        getPosX() + Math.cos(a) * 1.1D, getPosY() + 0.15D, getPosZ() + Math.sin(a) * 1.1D,
                        Math.cos(a) * 0.08D, 0.02D, Math.sin(a) * 0.08D);
            }
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && !world.isRemote) {
            playSound(signatureAttackSound(), 0.9F, 0.82F + rand.nextFloat() * 0.24F);
        }
        return hit;
    }

    private SoundEvent signatureAttackSound() {
        switch (getGuardianVariant()) {
            case THUNDER: return SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER;
            case VOID: return SoundEvents.ENTITY_ENDERMAN_TELEPORT;
            case SWORD: return SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP;
            case JADE:
            default: return SoundEvents.BLOCK_BEACON_ACTIVATE;
        }
    }

    private void useSignatureSkill(LivingEntity target) {
        switch (getGuardianVariant()) {
            case JADE:
                heal(5.0F);
                pulse(3.6D, 5.0F);
                break;
            case THUNDER:
                LightningBoltEntity bolt = new LightningBoltEntity(EntityType.LIGHTNING_BOLT, world);
                bolt.setPosition(target.getPosX(), target.getPosY(), target.getPosZ());
                world.addEntity(bolt);
                pulseAt(new Vector3d(target.getPosX(), target.getPosY(), target.getPosZ()), 2.8D, 4.0F);
                break;
            case VOID:
                Vector3d look = target.getLookVec();
                double tx = target.getPosX() - look.x * 1.8D;
                double tz = target.getPosZ() - look.z * 1.8D;
                if (world.isAirBlock(new BlockPos(tx, target.getPosY(), tz))) setPosition(tx, target.getPosY(), tz);
                pulse(2.8D, 6.0F);
                break;
            default:
                pulseAt(new Vector3d(target.getPosX(), target.getPosY(), target.getPosZ()), 4.5D, 6.0F);
                break;
        }
        playSound(signatureAttackSound(), 1.0F, 0.65F + rand.nextFloat() * 0.2F);
    }

    private void pulse(double radius, float damage) {
        pulseAt(new Vector3d(getPosX(), getPosY(), getPosZ()), radius, damage);
    }

    private void pulseAt(Vector3d center, double radius, float damage) {
        AxisAlignedBB area = getBoundingBox().grow(radius);
        for (LivingEntity victim : world.getEntitiesWithinAABB(LivingEntity.class, area,
                e -> e != this && e instanceof PlayerEntity && e.isAlive())) {
            if (victim.getDistanceSq(center.x, center.y, center.z) <= radius * radius) {
                victim.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
            }
        }
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (getHealth() <= getMaxHealth() * 0.5F) amount *= 0.85F;
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void writeAdditional(CompoundNBT tag) {
        super.writeAdditional(tag);
        tag.putInt("GuardianVariant", getGuardianVariant());
        tag.putInt("SkillCooldown", skillCooldown);
    }

    @Override
    public void readAdditional(CompoundNBT tag) {
        super.readAdditional(tag);
        setGuardianVariant(tag.getInt("GuardianVariant"));
        skillCooldown = tag.contains("SkillCooldown") ? tag.getInt("SkillCooldown") : 80;
    }
}
