package ru.pathofimmortality.client.renderer;

import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.util.ResourceLocation;
import ru.pathofimmortality.client.model.AncientGuardianModel;
import ru.pathofimmortality.entity.AncientGuardianEntity;

/** Рендерер полноценной модели древнего хранителя с текстурами по вариантам. */
public class AncientGuardianRenderer extends MobRenderer<AncientGuardianEntity, AncientGuardianModel<AncientGuardianEntity>> {
    private static final ResourceLocation JADE_TEXTURE =
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_jade.png");
    private static final ResourceLocation THUNDER_TEXTURE =
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_thunder.png");
    private static final ResourceLocation VOID_TEXTURE =
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_void.png");
    private static final ResourceLocation SWORD_TEXTURE =
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_sword.png");

    public AncientGuardianRenderer(EntityRendererManager manager) {
        super(manager, new AncientGuardianModel<>(), 0.65F);
    }

    @Override
    public ResourceLocation getEntityTexture(AncientGuardianEntity entity) {
        switch (entity.getGuardianVariant()) {
            case AncientGuardianEntity.THUNDER:
                return THUNDER_TEXTURE;
            case AncientGuardianEntity.VOID:
                return VOID_TEXTURE;
            case AncientGuardianEntity.SWORD:
                return SWORD_TEXTURE;
            case AncientGuardianEntity.JADE:
            default:
                return JADE_TEXTURE;
        }
    }
}
