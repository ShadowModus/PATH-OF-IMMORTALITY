package ru.pathofimmortality.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import ru.pathofimmortality.entity.AncientGuardianEntity;

/** Бронированная модель четырёх вариантов древнего хранителя. */
public class AncientGuardianModel<T extends Entity> extends EntityModel<T> {
    private int currentVariant = AncientGuardianEntity.JADE;
    private final ModelRenderer body = new ModelRenderer(this, 0, 0);
    private final ModelRenderer head = new ModelRenderer(this, 0, 32);
    private final ModelRenderer leftArm = new ModelRenderer(this, 40, 32);
    private final ModelRenderer rightArm = new ModelRenderer(this, 40, 32);
    private final ModelRenderer leftLeg = new ModelRenderer(this, 0, 52);
    private final ModelRenderer rightLeg = new ModelRenderer(this, 0, 52);

    private final ModelRenderer chest = new ModelRenderer(this, 64, 0);
    private final ModelRenderer rune = new ModelRenderer(this, 96, 0);
    private final ModelRenderer belt = new ModelRenderer(this, 64, 20);
    private final ModelRenderer tabard = new ModelRenderer(this, 80, 20);
    private final ModelRenderer leftShoulder = new ModelRenderer(this, 64, 36);
    private final ModelRenderer rightShoulder = new ModelRenderer(this, 64, 36);
    private final ModelRenderer leftBracer = new ModelRenderer(this, 88, 36);
    private final ModelRenderer rightBracer = new ModelRenderer(this, 88, 36);
    private final ModelRenderer leftThigh = new ModelRenderer(this, 0, 76);
    private final ModelRenderer rightThigh = new ModelRenderer(this, 0, 76);
    private final ModelRenderer leftBoot = new ModelRenderer(this, 24, 76);
    private final ModelRenderer rightBoot = new ModelRenderer(this, 24, 76);

    private final ModelRenderer helmet = new ModelRenderer(this, 48, 76);
    private final ModelRenderer faceGuard = new ModelRenderer(this, 72, 76);
    private final ModelRenderer jadeCrest = new ModelRenderer(this, 96, 76);
    private final ModelRenderer leftHorn = new ModelRenderer(this, 104, 0);
    private final ModelRenderer rightHorn = new ModelRenderer(this, 104, 0);
    private final ModelRenderer voidCape = new ModelRenderer(this, 0, 96);
    private final ModelRenderer voidShardLeft = new ModelRenderer(this, 32, 96);
    private final ModelRenderer voidShardRight = new ModelRenderer(this, 32, 96);
    private final ModelRenderer swordBlade = new ModelRenderer(this, 48, 96);
    private final ModelRenderer swordGuard = new ModelRenderer(this, 56, 96);
    private final ModelRenderer jadeMantle = new ModelRenderer(this, 80, 96);
    private final ModelRenderer thunderCrown = new ModelRenderer(this, 96, 96);
    private final ModelRenderer voidHaloLeft = new ModelRenderer(this, 112, 80);
    private final ModelRenderer voidHaloRight = new ModelRenderer(this, 112, 80);
    private final ModelRenderer swordBackplate = new ModelRenderer(this, 80, 112);
    private final ModelRenderer jadePauldronLeft = new ModelRenderer(this, 64, 36);
    private final ModelRenderer jadePauldronRight = new ModelRenderer(this, 64, 36);
    private final ModelRenderer jadeTasselLeft = new ModelRenderer(this, 0, 96);
    private final ModelRenderer jadeTasselRight = new ModelRenderer(this, 0, 96);
    private final ModelRenderer thunderMantle = new ModelRenderer(this, 64, 36);
    private final ModelRenderer thunderSpireLeft = new ModelRenderer(this, 104, 0);
    private final ModelRenderer thunderSpireRight = new ModelRenderer(this, 104, 0);
    private final ModelRenderer voidHaloTop = new ModelRenderer(this, 32, 96);
    private final ModelRenderer voidHaloBottom = new ModelRenderer(this, 32, 96);
    private final ModelRenderer voidHaloSideLeft = new ModelRenderer(this, 32, 96);
    private final ModelRenderer voidHaloSideRight = new ModelRenderer(this, 32, 96);
    private final ModelRenderer swordSash = new ModelRenderer(this, 0, 96);
    private final ModelRenderer swordPauldronLeft = new ModelRenderer(this, 64, 36);
    private final ModelRenderer swordPauldronRight = new ModelRenderer(this, 64, 36);
    private final ModelRenderer jadeBackPetals = new ModelRenderer(this, 80, 96);
    private final ModelRenderer jadeBackCore = new ModelRenderer(this, 96, 96);
    private final ModelRenderer thunderChestSigil = new ModelRenderer(this, 96, 96);
    private final ModelRenderer thunderArmSpikesLeft = new ModelRenderer(this, 104, 0);
    private final ModelRenderer thunderArmSpikesRight = new ModelRenderer(this, 104, 0);
    private final ModelRenderer voidOrbitShardTop = new ModelRenderer(this, 32, 96);
    private final ModelRenderer voidOrbitShardBottom = new ModelRenderer(this, 32, 96);
    private final ModelRenderer swordBackBlade = new ModelRenderer(this, 48, 96);
    private final ModelRenderer swordBackGuard = new ModelRenderer(this, 56, 96);

    public AncientGuardianModel() {
        textureWidth = 128;
        textureHeight = 128;

        body.addBox(-5, -7, -3, 10, 14, 6);
        body.setRotationPoint(0, 5, 0);
        head.addBox(-4, -8, -4, 8, 8, 8);
        head.setRotationPoint(0, -2, 0);

        leftArm.addBox(-2, -2, -2, 4, 13, 5);
        leftArm.setRotationPoint(7, -3, 0);
        rightArm.addBox(-2, -2, -2, 4, 13, 5);
        rightArm.setRotationPoint(-7, -3, 0);
        leftLeg.addBox(-2, 0, -2, 5, 12, 5);
        leftLeg.setRotationPoint(2, 12, 0);
        rightLeg.addBox(-2, 0, -2, 5, 12, 5);
        rightLeg.setRotationPoint(-2, 12, 0);

        // Броня корпуса и центральная духовная печать.
        chest.addBox(-6, -7, -4, 12, 9, 2);
        rune.addBox(-2, -5, -5, 4, 4, 1);
        belt.addBox(-6, 1, -4, 12, 2, 8);
        tabard.addBox(-3, 3, -4, 6, 8, 1);
        body.addChild(chest);
        body.addChild(rune);
        body.addChild(belt);
        body.addChild(tabard);

        // Тяжёлые наплечники, наручи, наколенники и поножи.
        leftShoulder.addBox(-3, -3, -3, 7, 5, 7);
        rightShoulder.addBox(-4, -3, -3, 7, 5, 7);
        leftBracer.addBox(-3, 4, -3, 6, 6, 6);
        rightBracer.addBox(-3, 4, -3, 6, 6, 6);
        leftArm.addChild(leftShoulder);
        rightArm.addChild(rightShoulder);
        leftArm.addChild(leftBracer);
        rightArm.addChild(rightBracer);

        leftThigh.addBox(-3, 1, -3, 6, 6, 6);
        rightThigh.addBox(-3, 1, -3, 6, 6, 6);
        leftBoot.addBox(-3, 7, -3, 6, 5, 6);
        rightBoot.addBox(-3, 7, -3, 6, 5, 6);
        leftLeg.addChild(leftThigh);
        rightLeg.addChild(rightThigh);
        leftLeg.addChild(leftBoot);
        rightLeg.addChild(rightBoot);

        // Шлем, лицевая пластина, гребень и рога.
        helmet.addBox(-5, -9, -5, 10, 5, 10);
        faceGuard.addBox(-4, -4, -5, 8, 3, 1);
        jadeCrest.addBox(-1, -13, -1, 2, 5, 2);
        leftHorn.addBox(0, -7, -1, 2, 7, 2);
        leftHorn.setRotationPoint(3, -6, 0);
        rightHorn.addBox(-2, -7, -1, 2, 7, 2);
        rightHorn.setRotationPoint(-3, -6, 0);
        head.addChild(helmet);
        head.addChild(faceGuard);
        head.addChild(jadeCrest);
        head.addChild(leftHorn);
        head.addChild(rightHorn);

        // Плащ и левитирующие обломки брони хранителя пустоты.
        voidCape.addBox(-7, -2, 3, 14, 17, 1);
        voidShardLeft.addBox(-1, -2, -1, 3, 7, 3);
        voidShardLeft.setRotationPoint(9, -2, 0);
        voidShardRight.addBox(-2, -2, -1, 3, 7, 3);
        voidShardRight.setRotationPoint(-9, -2, 0);
        body.addChild(voidCape);
        body.addChild(voidShardLeft);
        body.addChild(voidShardRight);

        // Меч закреплён на руке и участвует в её анимации.
        swordBlade.addBox(-1, 10, -4, 2, 16, 1);
        swordBlade.rotateAngleZ = -0.28F;
        swordGuard.addBox(-3, 10, -4, 6, 2, 2);
        rightArm.addChild(swordBlade);
        rightArm.addChild(swordGuard);

        // Дополнительные объёмные регалии: нефритовый воротник, грозовой венец,
        // парящие осколки нимба и широкая спинная пластина мечника.
        jadeMantle.addBox(-8, -5, 2, 16, 3, 5);
        jadeMantle.addBox(-6, -7, 3, 12, 2, 4);
        body.addChild(jadeMantle);
        thunderCrown.addBox(-6, -12, -2, 12, 2, 4);
        thunderCrown.addBox(-4, -15, -1, 2, 4, 2);
        thunderCrown.addBox(2, -15, -1, 2, 4, 2);
        head.addChild(thunderCrown);
        voidHaloLeft.addBox(-2, -3, -1, 4, 8, 2);
        voidHaloLeft.setRotationPoint(8, -5, 2);
        voidHaloRight.addBox(-2, -3, -1, 4, 8, 2);
        voidHaloRight.setRotationPoint(-8, -5, 2);
        body.addChild(voidHaloLeft);
        body.addChild(voidHaloRight);
        swordBackplate.addBox(-6, -8, 3, 12, 13, 2);
        swordBackplate.addBox(-2, -12, 3, 4, 5, 2);
        body.addChild(swordBackplate);

        // Нефритовый хранитель: широкие лепестковые наплечники и парные подвесы.
        jadePauldronLeft.addBox(-4, -4, -4, 8, 4, 8);
        jadePauldronLeft.setRotationPoint(7, -3, 0);
        jadePauldronRight.addBox(-4, -4, -4, 8, 4, 8);
        jadePauldronRight.setRotationPoint(-7, -3, 0);
        leftArm.addChild(jadePauldronLeft);
        rightArm.addChild(jadePauldronRight);
        jadeTasselLeft.addBox(-1, 0, 0, 2, 13, 1);
        jadeTasselLeft.setRotationPoint(5, 5, -4);
        jadeTasselRight.addBox(-1, 0, 0, 2, 13, 1);
        jadeTasselRight.setRotationPoint(-5, 5, -4);
        body.addChild(jadeTasselLeft);
        body.addChild(jadeTasselRight);

        // Грозовой хранитель: тяжёлый воротник и высокие рога-всплески.
        thunderMantle.addBox(-8, -6, -4, 16, 4, 8);
        body.addChild(thunderMantle);
        thunderSpireLeft.addBox(-1, -9, -1, 3, 10, 3);
        thunderSpireLeft.setRotationPoint(4, -7, 0);
        thunderSpireLeft.rotateAngleZ = -0.22F;
        thunderSpireRight.addBox(-2, -9, -1, 3, 10, 3);
        thunderSpireRight.setRotationPoint(-4, -7, 0);
        thunderSpireRight.rotateAngleZ = 0.22F;
        head.addChild(thunderSpireLeft);
        head.addChild(thunderSpireRight);

        // Хранитель Пустоты: замкнутый сегментированный нимб за головой.
        voidHaloTop.addBox(-7, -2, 0, 14, 3, 2);
        voidHaloTop.setRotationPoint(0, -13, 5);
        voidHaloBottom.addBox(-7, -1, 0, 14, 3, 2);
        voidHaloBottom.setRotationPoint(0, 3, 5);
        voidHaloSideLeft.addBox(-2, -6, 0, 3, 12, 2);
        voidHaloSideLeft.setRotationPoint(7, -4, 5);
        voidHaloSideRight.addBox(-1, -6, 0, 3, 12, 2);
        voidHaloSideRight.setRotationPoint(-7, -4, 5);
        head.addChild(voidHaloTop);
        head.addChild(voidHaloBottom);
        head.addChild(voidHaloSideLeft);
        head.addChild(voidHaloSideRight);

        // Мечник: длинная наплечная лента и массивные асимметричные наплечники.
        swordSash.addBox(-6, -1, 3, 12, 15, 1);
        swordSash.rotateAngleZ = -0.10F;
        body.addChild(swordSash);
        swordPauldronLeft.addBox(-4, -3, -4, 8, 5, 8);
        swordPauldronLeft.setRotationPoint(7, -3, 0);
        swordPauldronRight.addBox(-4, -3, -4, 8, 5, 8);
        swordPauldronRight.setRotationPoint(-7, -3, 0);
        leftArm.addChild(swordPauldronLeft);
        rightArm.addChild(swordPauldronRight);

        // Нефритовый хранитель: веер из крупных каменных лепестков за спиной.
        jadeBackPetals.addBox(-10, -7, 4, 20, 9, 2);
        jadeBackPetals.addBox(-8, -11, 5, 16, 6, 2);
        jadeBackPetals.addBox(-6, -14, 5, 12, 4, 2);
        jadeBackCore.addBox(-2, -5, 6, 4, 5, 2);
        body.addChild(jadeBackPetals);
        body.addChild(jadeBackCore);

        // Грозовой хранитель: нагрудная печать и шипы на внешней стороне рук.
        thunderChestSigil.addBox(-3, -5, -5, 6, 7, 1);
        body.addChild(thunderChestSigil);
        thunderArmSpikesLeft.addBox(-4, -5, -2, 4, 7, 4);
        thunderArmSpikesLeft.setRotationPoint(1, -2, 0);
        thunderArmSpikesRight.addBox(0, -5, -2, 4, 7, 4);
        thunderArmSpikesRight.setRotationPoint(-1, -2, 0);
        leftArm.addChild(thunderArmSpikesLeft);
        rightArm.addChild(thunderArmSpikesRight);

        // Хранитель Пустоты: два дополнительных фрагмента, вращающихся вокруг нимба.
        voidOrbitShardTop.addBox(-2, -2, -1, 4, 5, 3);
        voidOrbitShardTop.setRotationPoint(0, -14, 5);
        voidOrbitShardBottom.addBox(-2, -2, -1, 4, 5, 3);
        voidOrbitShardBottom.setRotationPoint(0, 7, 5);
        body.addChild(voidOrbitShardTop);
        body.addChild(voidOrbitShardBottom);

        // Мечник: длинный реликтовый клинок и гарда за спиной.
        swordBackBlade.addBox(-1, -15, 5, 2, 21, 1);
        swordBackGuard.addBox(-4, -5, 4, 8, 2, 3);
        body.addChild(swordBackBlade);
        body.addChild(swordBackGuard);
    }

    @Override
    public void setRotationAngles(T entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        head.rotateAngleY = yaw * ((float) Math.PI / 180.0F);
        head.rotateAngleX = pitch * ((float) Math.PI / 180.0F);

        float walk = Math.min(1.0F, limbSwingAmount);
        body.rotateAngleY = (float) Math.sin(age * 0.08F) * 0.035F;
        body.rotateAngleX = 0.0F;
        leftArm.rotateAngleX = (float) Math.cos(limbSwing * 0.6662F + Math.PI) * 1.35F * walk;
        rightArm.rotateAngleX = (float) Math.cos(limbSwing * 0.6662F) * 1.35F * walk;
        leftArm.rotateAngleZ = 0.0F;
        rightArm.rotateAngleZ = 0.0F;
        leftLeg.rotateAngleX = (float) Math.cos(limbSwing * 0.6662F) * 1.15F * walk;
        rightLeg.rotateAngleX = (float) Math.cos(limbSwing * 0.6662F + Math.PI) * 1.15F * walk;

        int variant = entity instanceof AncientGuardianEntity
                ? ((AncientGuardianEntity) entity).getGuardianVariant() : AncientGuardianEntity.JADE;
        currentVariant = variant;
        jadeCrest.showModel = variant == AncientGuardianEntity.JADE;
        leftHorn.showModel = variant == AncientGuardianEntity.THUNDER || variant == AncientGuardianEntity.VOID;
        rightHorn.showModel = leftHorn.showModel;
        voidCape.showModel = variant == AncientGuardianEntity.VOID;
        voidShardLeft.showModel = variant == AncientGuardianEntity.VOID;
        voidShardRight.showModel = variant == AncientGuardianEntity.VOID;
        faceGuard.showModel = variant == AncientGuardianEntity.SWORD;
        swordBlade.showModel = variant == AncientGuardianEntity.SWORD;
        swordGuard.showModel = variant == AncientGuardianEntity.SWORD;
        jadeMantle.showModel = variant == AncientGuardianEntity.JADE;
        thunderCrown.showModel = variant == AncientGuardianEntity.THUNDER;
        voidHaloLeft.showModel = variant == AncientGuardianEntity.VOID;
        voidHaloRight.showModel = variant == AncientGuardianEntity.VOID;
        swordBackplate.showModel = variant == AncientGuardianEntity.SWORD;
        jadePauldronLeft.showModel = variant == AncientGuardianEntity.JADE;
        jadePauldronRight.showModel = variant == AncientGuardianEntity.JADE;
        jadeTasselLeft.showModel = variant == AncientGuardianEntity.JADE;
        jadeTasselRight.showModel = variant == AncientGuardianEntity.JADE;
        thunderMantle.showModel = variant == AncientGuardianEntity.THUNDER;
        thunderSpireLeft.showModel = variant == AncientGuardianEntity.THUNDER;
        thunderSpireRight.showModel = variant == AncientGuardianEntity.THUNDER;
        voidHaloTop.showModel = variant == AncientGuardianEntity.VOID;
        voidHaloBottom.showModel = variant == AncientGuardianEntity.VOID;
        voidHaloSideLeft.showModel = variant == AncientGuardianEntity.VOID;
        voidHaloSideRight.showModel = variant == AncientGuardianEntity.VOID;
        swordSash.showModel = variant == AncientGuardianEntity.SWORD;
        swordPauldronLeft.showModel = variant == AncientGuardianEntity.SWORD;
        swordPauldronRight.showModel = variant == AncientGuardianEntity.SWORD;
        jadeBackPetals.showModel = variant == AncientGuardianEntity.JADE;
        jadeBackCore.showModel = variant == AncientGuardianEntity.JADE;
        thunderChestSigil.showModel = variant == AncientGuardianEntity.THUNDER;
        thunderArmSpikesLeft.showModel = variant == AncientGuardianEntity.THUNDER;
        thunderArmSpikesRight.showModel = variant == AncientGuardianEntity.THUNDER;
        voidOrbitShardTop.showModel = variant == AncientGuardianEntity.VOID;
        voidOrbitShardBottom.showModel = variant == AncientGuardianEntity.VOID;
        swordBackBlade.showModel = variant == AncientGuardianEntity.SWORD;
        swordBackGuard.showModel = variant == AncientGuardianEntity.SWORD;

        voidCape.rotateAngleY = (float) Math.sin(age * 0.12F) * 0.08F;
        voidShardLeft.rotateAngleZ = (float) Math.sin(age * 0.11F) * 0.10F;
        voidShardRight.rotateAngleZ = -(float) Math.sin(age * 0.11F) * 0.10F;
        jadeTasselLeft.rotateAngleZ = (float) Math.sin(age * 0.09F) * 0.045F;
        jadeTasselRight.rotateAngleZ = -(float) Math.sin(age * 0.09F) * 0.045F;
        swordSash.rotateAngleX = (float) Math.sin(age * 0.07F) * 0.035F;
        voidHaloTop.rotateAngleZ = (float) Math.sin(age * 0.045F) * 0.025F;
        voidHaloBottom.rotateAngleZ = -voidHaloTop.rotateAngleZ;
        jadeBackPetals.rotateAngleZ = (float) Math.sin(age * 0.055F) * 0.025F;
        jadeBackCore.rotateAngleY = (float) Math.sin(age * 0.08F) * 0.04F;
        thunderArmSpikesLeft.rotateAngleZ = (float) Math.sin(age * 0.07F) * 0.025F;
        thunderArmSpikesRight.rotateAngleZ = -(float) Math.sin(age * 0.07F) * 0.025F;
        voidOrbitShardTop.rotateAngleY = age * 0.035F;
        voidOrbitShardBottom.rotateAngleY = -age * 0.035F;
        swordBackBlade.rotateAngleZ = (float) Math.sin(age * 0.045F) * 0.018F;

        if (entity instanceof AncientGuardianEntity) {
            int animation = ((AncientGuardianEntity) entity).getSkillAnimation();
            if (animation > 0) {
                float progress = 1.0F - Math.min(1.0F, animation / 28.0F);
                float windup = (float) Math.sin(progress * Math.PI);
                leftArm.rotateAngleX = -1.55F - windup * 0.85F;
                rightArm.rotateAngleX = -1.55F - windup * 0.85F;
                body.rotateAngleX = -0.10F - windup * 0.20F;
                if (variant == AncientGuardianEntity.THUNDER) {
                    leftArm.rotateAngleZ = 0.18F;
                    rightArm.rotateAngleZ = -0.18F;
                }
            }
        }
    }

    @Override
    public void render(MatrixStack stack, IVertexBuilder vertices, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        float scaleX = 1.0F;
        float scaleY = 1.0F;
        if (currentVariant == AncientGuardianEntity.JADE) { scaleX = 1.18F; scaleY = 1.02F; }
        else if (currentVariant == AncientGuardianEntity.THUNDER) { scaleX = 1.12F; scaleY = 1.16F; }
        else if (currentVariant == AncientGuardianEntity.VOID) { scaleX = 0.86F; scaleY = 1.12F; }
        else if (currentVariant == AncientGuardianEntity.SWORD) { scaleX = 0.94F; scaleY = 1.10F; }
        stack.push();
        stack.translate(0.0D, 1.5D * (1.0D - scaleY), 0.0D);
        stack.scale(scaleX, scaleY, scaleX);
        body.render(stack, vertices, light, overlay, red, green, blue, alpha);
        head.render(stack, vertices, light, overlay, red, green, blue, alpha);
        leftArm.render(stack, vertices, light, overlay, red, green, blue, alpha);
        rightArm.render(stack, vertices, light, overlay, red, green, blue, alpha);
        leftLeg.render(stack, vertices, light, overlay, red, green, blue, alpha);
        rightLeg.render(stack, vertices, light, overlay, red, green, blue, alpha);
        stack.pop();
    }
}