package ru.pathofimmortality.client.model;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;
import ru.pathofimmortality.entity.AncientGuardianEntity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Модель одного из четырёх хранителей. Геометрия — в {@link GuardianGeometry},
 * здесь только сборка и анимации. Единицы модели вдвое мельче обычных (масштаб 0.5).
 */
public class GuardianModel extends EntityModel<AncientGuardianEntity> {
    private static final float PI = (float) Math.PI;

    /** Деталь вместе с исходной позой, к которой анимация прибавляется каждый кадр. */
    private static final class Bone {
        final ModelRenderer part;
        final float x, y, z, rx, ry, rz;

        Bone(ModelRenderer part, float x, float y, float z, float rx, float ry, float rz) {
            this.part = part;
            this.x = x; this.y = y; this.z = z;
            this.rx = rx; this.ry = ry; this.rz = rz;
        }

        void reset() {
            part.setRotationPoint(x, y, z);
            part.rotateAngleX = rx;
            part.rotateAngleY = ry;
            part.rotateAngleZ = rz;
        }
    }

    private final int variant;
    private final Map<String, Bone> bones = new LinkedHashMap<>();
    private final List<Bone> roots = new ArrayList<>();
    private ModelRenderer building;
    private final Bone[] petals, drums, shards, blades;

    public GuardianModel(int variant) {
        this.variant = variant;
        textureWidth = GuardianGeometry.TEXTURE_WIDTH;
        textureHeight = GuardianGeometry.TEXTURE_HEIGHT[variant];
        GuardianGeometry.build(this, variant);
        // Наборы одинаковых деталей ищем по имени один раз, а не в каждом кадре.
        petals = series("petal");
        drums = series("drum");
        shards = series("orbitShard");
        blades = series("flying");
    }

    private Bone[] series(String prefix) {
        List<Bone> found = new ArrayList<>();
        for (int i = 0; bones.containsKey(prefix + i); i++) found.add(bones.get(prefix + i));
        return found.toArray(new Bone[0]);
    }

    void part(String name, String parent, float x, float y, float z, float rx, float ry, float rz) {
        building = new ModelRenderer(this);
        Bone bone = new Bone(building, x, y, z, rx, ry, rz);
        bone.reset();
        bones.put(name, bone);
        if (parent == null) roots.add(bone);
        else bones.get(parent).part.addChild(building);
    }

    void box(int u, int v, float x, float y, float z, int width, int height, int depth) {
        building.setTextureOffset(u, v).addBox(x, y, z, width, height, depth);
    }

    private ModelRenderer get(String name) {
        return bones.get(name).part;
    }

    @Override
    public void setRotationAngles(AncientGuardianEntity entity, float limbSwing, float limbSwingAmount,
                                  float age, float yaw, float pitch) {
        for (Bone bone : bones.values()) bone.reset();

        float walk = Math.min(1.0F, limbSwingAmount);
        float step = MathHelper.cos(limbSwing * 0.6662F);
        float breath = MathHelper.sin(age * 0.07F);
        int ticks = entity.getSkillAnimation();
        // progress: 0..1 за время умения; cast: плавный подъём и возврат позы.
        float progress = ticks > 0
                ? MathHelper.clamp(1.0F - (ticks - (age - entity.ticksExisted)) / 28.0F, 0.0F, 1.0F) : 0.0F;
        float cast = ticks > 0 ? Math.min(1.0F, MathHelper.sin(progress * PI) * 1.6F) : 0.0F;
        float strike = swingProgress > 0.0F ? MathHelper.sin(MathHelper.sqrt(swingProgress) * PI) : 0.0F;

        ModelRenderer head = get("head");
        head.rotateAngleY += yaw * PI / 180.0F;
        head.rotateAngleX += pitch * PI / 180.0F;

        ModelRenderer body = get("body");
        ModelRenderer leftArm = get("leftArm");
        ModelRenderer rightArm = get("rightArm");
        get("leftLeg").rotateAngleX += step * 0.9F * walk;
        get("rightLeg").rotateAngleX -= step * 0.9F * walk;
        boolean armed = variant == AncientGuardianEntity.THUNDER || variant == AncientGuardianEntity.SWORD;
        leftArm.rotateAngleX -= step * 0.8F * walk;
        rightArm.rotateAngleX += step * (armed ? 0.25F : 0.8F) * walk;
        leftArm.rotateAngleZ -= 0.05F + breath * 0.04F;
        rightArm.rotateAngleZ += 0.05F + breath * 0.04F;
        rightArm.rotateAngleX -= strike * 1.8F;
        body.rotateAngleY += strike * 0.25F;

        switch (variant) {
            case AncientGuardianEntity.THUNDER:
                thunder(age, breath, progress, cast);
                break;
            case AncientGuardianEntity.VOID:
                floating(age, walk, progress, cast);
                break;
            case AncientGuardianEntity.SWORD:
                sword(age, walk, progress, cast);
                break;
            default:
                jade(age, breath, cast);
                break;
        }
    }

    private void jade(float age, float breath, float cast) {
        get("leftArm").rotateAngleZ -= cast * 1.6F;
        get("rightArm").rotateAngleZ += cast * 1.6F;
        get("leftArm").rotateAngleX -= cast * 0.5F;
        get("rightArm").rotateAngleX -= cast * 0.5F;
        // Лотос за спиной дышит и раскрывается во время умения.
        for (Bone petal : petals) {
            petal.part.rotateAngleZ = petal.rz * (1.0F + breath * 0.04F + cast * 0.22F);
            petal.part.rotateAngleX = -cast * 0.35F;
        }
        get("halo").rotateAngleZ += MathHelper.sin(age * 0.03F) * 0.06F;
        Bone pearl = bones.get("pearl");
        float orbit = age * (0.05F) + cast * PI;
        pearl.part.setRotationPoint(MathHelper.cos(orbit) * 27.0F,
                pearl.y + MathHelper.sin(age * 0.1F) * 3.0F - cast * 30.0F, MathHelper.sin(orbit) * 22.0F);
        pearl.part.rotateAngleY = age * 0.08F;
        get("ribbonLeft").rotateAngleX += MathHelper.sin(age * 0.09F) * 0.08F + 0.05F;
        get("ribbonRight").rotateAngleX += MathHelper.sin(age * 0.09F + 1.0F) * 0.08F + 0.05F;
    }

    private void thunder(float age, float breath, float progress, float cast) {
        ModelRenderer leftArm = get("leftArm");
        ModelRenderer rightArm = get("rightArm");
        // Замах молотом над головой.
        rightArm.rotateAngleX = MathHelper.lerp(cast, rightArm.rotateAngleX, -2.9F);
        leftArm.rotateAngleX = MathHelper.lerp(cast, leftArm.rotateAngleX, -1.3F);
        leftArm.rotateAngleZ -= cast * 0.5F;
        get("body").rotateAngleX -= cast * 0.12F;
        // Барабаны медленно вращаются; умение прокручивает кольцо на пол-оборота.
        float eased = progress * progress * (3.0F - 2.0F * progress);
        get("drums").rotateAngleZ = age * 0.012F + eased * PI;
        for (Bone drum : drums) {
            float spread = 1.0F + breath * 0.015F + cast * 0.14F;
            drum.part.setRotationPoint(drum.x * spread, drum.y * spread, drum.z);
        }
        get("beard").rotateAngleX -= Math.abs(breath) * 0.08F + cast * 0.5F;
    }

    private void floating(float age, float walk, float progress, float cast) {
        float hover = -7.0F + MathHelper.sin(age * 0.07F) * 2.5F - cast * 5.0F;
        for (Bone root : roots) root.part.rotationPointY += hover;
        get("body").rotateAngleX += walk * 0.22F;
        get("leftArm").rotateAngleX -= cast * 1.7F + 0.12F;
        get("rightArm").rotateAngleX -= cast * 1.7F + 0.12F;
        get("leftArm").rotateAngleZ -= cast * 0.45F;
        get("rightArm").rotateAngleZ += cast * 0.45F;
        String[] cloth = {"skirtFront", "skirtBack", "underFront", "underBack", "cape", "veil"};
        for (int i = 0; i < cloth.length; i++) {
            get(cloth[i]).rotateAngleX += walk * 0.55F + MathHelper.sin(age * 0.09F + i) * 0.06F + cast * 0.15F;
        }
        get("halo").rotateAngleZ = age * 0.008F + progress * PI * 0.5F;
        get("orbit").rotateAngleY = age * 0.035F + progress * PI * 2.0F;
        for (int i = 0; i < shards.length; i++) {
            Bone shard = shards[i];
            float reach = 1.0F + cast * 0.6F;
            shard.part.setRotationPoint(shard.x * reach,
                    shard.y + MathHelper.sin(age * 0.11F + i * 1.7F) * 2.5F, shard.z * reach);
            shard.part.rotateAngleY += age * 0.04F;
        }
    }

    private void sword(float age, float walk, float progress, float cast) {
        ModelRenderer rightArm = get("rightArm");
        rightArm.rotateAngleX = MathHelper.lerp(cast, rightArm.rotateAngleX, -2.3F);
        rightArm.rotateAngleZ += cast * 0.5F;
        get("leftArm").rotateAngleX -= cast * 1.4F;
        get("cape").rotateAngleX += walk * 0.6F + MathHelper.sin(age * 0.08F) * 0.05F + cast * 0.25F;
        get("plume").rotateAngleX += walk * 0.35F + MathHelper.sin(age * 0.12F) * 0.09F;
        get("tabardFront").rotateAngleX -= walk * 0.4F;
        // Летающие мечи парят; при умении веер делает оборот и целится вперёд.
        float eased = progress * progress * (3.0F - 2.0F * progress);
        get("fan").rotateAngleZ = MathHelper.sin(age * 0.03F) * 0.07F + eased * PI * 2.0F;
        for (int i = 0; i < blades.length; i++) {
            Bone blade = blades[i];
            float drift = MathHelper.sin(age * 0.09F + i * 1.3F) * 1.8F + cast * 12.0F;
            blade.part.setRotationPoint(MathHelper.sin(blade.rz) * drift,
                    -MathHelper.cos(blade.rz) * drift, blade.z);
            blade.part.rotateAngleX = cast * 0.9F;
        }
    }

    @Override
    public void render(MatrixStack stack, IVertexBuilder vertices, int light, int overlay,
                       float red, float green, float blue, float alpha) {
        float scale = GuardianGeometry.SCALE[variant];
        stack.push();
        // Увеличиваем от уровня земли (1.5 блока в пространстве модели), чтобы ноги не тонули.
        stack.translate(0.0D, 1.5D * (1.0D - scale), 0.0D);
        stack.scale(scale * 0.5F, scale * 0.5F, scale * 0.5F);
        for (Bone root : roots) root.part.render(stack, vertices, light, overlay, red, green, blue, alpha);
        stack.pop();
    }
}
