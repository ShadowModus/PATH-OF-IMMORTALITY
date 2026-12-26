package ru.pathofimmortality.client.renderer;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.IEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ResourceLocation;
import ru.pathofimmortality.client.model.GuardianModel;
import ru.pathofimmortality.entity.AncientGuardianEntity;

/** Рендерер древнего хранителя: своя модель, текстура и свечение у каждого варианта. */
public class AncientGuardianRenderer extends MobRenderer<AncientGuardianEntity, GuardianModel> {
    // Порядок совпадает с номерами вариантов сущности.
    private static final String[] NAMES = {"jade", "thunder", "void", "sword"};
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[NAMES.length];
    private static final ResourceLocation[] GLOW = new ResourceLocation[NAMES.length];

    static {
        for (int i = 0; i < NAMES.length; i++) {
            TEXTURES[i] = new ResourceLocation("pathofimmortality", "textures/entity/guardian_" + NAMES[i] + ".png");
            GLOW[i] = new ResourceLocation("pathofimmortality", "textures/entity/guardian_" + NAMES[i] + "_glow.png");
        }
    }

    private final GuardianModel[] models = new GuardianModel[NAMES.length];

    public AncientGuardianRenderer(EntityRendererManager manager) {
        super(manager, new GuardianModel(AncientGuardianEntity.JADE), 0.65F);
        models[AncientGuardianEntity.JADE] = entityModel;
        for (int i = 0; i < models.length; i++) {
            if (models[i] == null) models[i] = new GuardianModel(i);
        }
        addLayer(new GlowLayer(this));
    }

    @Override
    public void render(AncientGuardianEntity entity, float yaw, float partialTicks, MatrixStack stack,
                       IRenderTypeBuffer buffer, int light) {
        entityModel = models[entity.getGuardianVariant()];
        super.render(entity, yaw, partialTicks, stack, buffer, light);
    }

    @Override
    public ResourceLocation getEntityTexture(AncientGuardianEntity entity) {
        return TEXTURES[entity.getGuardianVariant()];
    }

    /** Глаза, руны, кристаллы и клинки светятся в темноте. */
    private static final class GlowLayer extends LayerRenderer<AncientGuardianEntity, GuardianModel> {
        GlowLayer(IEntityRenderer<AncientGuardianEntity, GuardianModel> renderer) {
            super(renderer);
        }

        @Override
        public void render(MatrixStack stack, IRenderTypeBuffer buffer, int light, AncientGuardianEntity entity,
                           float limbSwing, float limbSwingAmount, float partialTicks, float age,
                           float yaw, float pitch) {
            if (entity.isInvisible()) return;
            IVertexBuilder vertices = buffer.getBuffer(RenderType.getEyes(GLOW[entity.getGuardianVariant()]));
            getEntityModel().render(stack, vertices, 15728640, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
