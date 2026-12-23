package ru.pathofimmortality.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.Entity;
import ru.pathofimmortality.entity.AncientGuardianEntity;

/** Самодельный геометрический силуэт хранителя: корона/рога, наплечники и плащ меняются по варианту. */
public class AncientGuardianModel<T extends Entity> extends EntityModel<T> {
    private final ModelRenderer body = new ModelRenderer(this, 0, 0);
    private final ModelRenderer head = new ModelRenderer(this, 0, 32);
    private final ModelRenderer leftArm = new ModelRenderer(this, 40, 32);
    private final ModelRenderer rightArm = new ModelRenderer(this, 40, 32);
    private final ModelRenderer leftLeg = new ModelRenderer(this, 0, 52);
    private final ModelRenderer rightLeg = new ModelRenderer(this, 0, 52);
    private final ModelRenderer crest = new ModelRenderer(this, 64, 0);
    private final ModelRenderer mantle = new ModelRenderer(this, 64, 24);
    private final ModelRenderer leftHorn = new ModelRenderer(this, 88, 0);
    private final ModelRenderer rightHorn = new ModelRenderer(this, 88, 0);

    public AncientGuardianModel() {
        textureWidth = 128; textureHeight = 128;
        body.addBox(-5.0F, -7.0F, -3.0F, 10, 14, 6); body.setRotationPoint(0.0F, 5.0F, 0.0F);
        head.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8); head.setRotationPoint(0.0F, -2.0F, 0.0F);
        leftArm.addBox(-2.0F, -2.0F, -2.5F, 4, 13, 5); leftArm.setRotationPoint(7.0F, -3.0F, 0.0F);
        rightArm.addBox(-2.0F, -2.0F, -2.5F, 4, 13, 5); rightArm.setRotationPoint(-7.0F, -3.0F, 0.0F);
        leftLeg.addBox(-2.5F, 0.0F, -2.5F, 5, 12, 5); leftLeg.setRotationPoint(2.5F, 12.0F, 0.0F);
        rightLeg.addBox(-2.5F, 0.0F, -2.5F, 5, 12, 5); rightLeg.setRotationPoint(-2.5F, 12.0F, 0.0F);
        crest.addBox(-5.0F, -12.0F, -1.0F, 10, 4, 2); crest.setRotationPoint(0.0F, -2.0F, 0.0F);
        mantle.addBox(-7.0F, -2.0F, 2.5F, 14, 16, 1); mantle.setRotationPoint(0.0F, 1.0F, 0.0F);
        leftHorn.addBox(0.0F, -7.0F, -1.0F, 2, 7, 2); leftHorn.setRotationPoint(3.0F, -7.0F, 0.0F);
        rightHorn.addBox(-2.0F, -7.0F, -1.0F, 2, 7, 2); rightHorn.setRotationPoint(-3.0F, -7.0F, 0.0F);
    }

    @Override
    public void setRotationAngles(T entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        head.rotateAngleY = yaw * ((float)Math.PI / 180F);
        head.rotateAngleX = pitch * ((float)Math.PI / 180F);
        float walk = limbSwingAmount;
        float sway = (float)Math.sin(age * 0.08F) * 0.035F;
        body.rotateAngleY = sway;
        mantle.rotateAngleY = (float)Math.sin(age * 0.12F) * 0.08F;
        head.rotationPointY = -2.0F + (float)Math.sin(age * 0.10F) * 0.12F;
        leftArm.rotateAngleX = (float)Math.cos(limbSwing * 0.6662F + Math.PI) * 1.4F * walk;
        rightArm.rotateAngleX = (float)Math.cos(limbSwing * 0.6662F) * 1.4F * walk;
        leftLeg.rotateAngleX = (float)Math.cos(limbSwing * 0.6662F) * 1.2F * walk;
        rightLeg.rotateAngleX = (float)Math.cos(limbSwing * 0.6662F + Math.PI) * 1.2F * walk;
        int variant = entity instanceof AncientGuardianEntity ? ((AncientGuardianEntity)entity).getGuardianVariant() : 0;
        crest.showModel = variant == AncientGuardianEntity.JADE || variant == AncientGuardianEntity.SWORD;
        mantle.showModel = variant == AncientGuardianEntity.VOID || variant == AncientGuardianEntity.SWORD;
        leftHorn.showModel = rightHorn.showModel = variant == AncientGuardianEntity.THUNDER || variant == AncientGuardianEntity.VOID;
        if (entity instanceof AncientGuardianEntity) {
            int anim = ((AncientGuardianEntity)entity).getSkillAnimation();
            if (anim > 0) {
                float progress = 1.0F - Math.min(1.0F, anim / 28.0F);
                float windup = (float)Math.sin(progress * Math.PI);
                leftArm.rotateAngleX = -1.7F - windup * 0.9F;
                rightArm.rotateAngleX = -1.7F - windup * 0.9F;
                body.rotateAngleX = -0.12F - windup * 0.22F;
                if (variant == AncientGuardianEntity.THUNDER) { leftArm.rotateAngleZ = 0.18F; rightArm.rotateAngleZ = -0.18F; }
            } else {
                body.rotateAngleX = 0.0F; leftArm.rotateAngleZ = 0.0F; rightArm.rotateAngleZ = 0.0F;
            }
        }
    }

    @Override
    public void render(MatrixStack stack, IVertexBuilder vertices, int light, int overlay, float r, float g, float b, float a) {
        body.render(stack, vertices, light, overlay, r, g, b, a);
        head.render(stack, vertices, light, overlay, r, g, b, a);
        leftArm.render(stack, vertices, light, overlay, r, g, b, a);
        rightArm.render(stack, vertices, light, overlay, r, g, b, a);
        leftLeg.render(stack, vertices, light, overlay, r, g, b, a);
        rightLeg.render(stack, vertices, light, overlay, r, g, b, a);
        if (crest.showModel) crest.render(stack, vertices, light, overlay, r, g, b, a);
        if (mantle.showModel) mantle.render(stack, vertices, light, overlay, r, g, b, a);
        if (leftHorn.showModel) { leftHorn.render(stack, vertices, light, overlay, r, g, b, a); rightHorn.render(stack, vertices, light, overlay, r, g, b, a); }
    }
}
