package ru.pathofimmortality.client.renderer;

import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.util.ResourceLocation;
import ru.pathofimmortality.client.model.AncientGuardianModel;
import ru.pathofimmortality.entity.AncientGuardianEntity;

public class AncientGuardianRenderer extends MobRenderer<AncientGuardianEntity, AncientGuardianModel<AncientGuardianEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[] {
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_jade.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_thunder.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_void.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_sword.png")
    };
    public AncientGuardianRenderer(EntityRendererManager manager) { super(manager, new AncientGuardianModel<>(), 0.65F); }
    @Override public ResourceLocation getTextureLocation(AncientGuardianEntity entity) {
        return TEXTURES[Math.max(0, Math.min(3, entity.getGuardianVariant()))];
    }
}
