package ru.pathofimmortality.client.renderer;

import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.util.ResourceLocation;
import ru.pathofimmortality.client.model.AncientGuardianModel;
import ru.pathofimmortality.entity.AncientGuardianEntity;

public class AncientGuardianRenderer extends MobRenderer<AncientGuardianEntity, BipedModel<AncientGuardianEntity>> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[] {
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_jade.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_thunder.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_void.png"),
            new ResourceLocation("pathofimmortality", "textures/entity/guardian_sword.png")
    };
    public AncientGuardianRenderer(EntityRendererManager manager) { super(manager, new BipedModel<>(0.0F), 0.65F); }
    @Override public ResourceLocation getEntityTexture(AncientGuardianEntity entity) {
        return new ResourceLocation("minecraft", "textures/entity/zombie/zombie.png");
    }
}
