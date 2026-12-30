package dev.anillosmundo.cliente;

import dev.anillosmundo.CaballeroOscuro;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class CaballeroRenderer extends BipedEntityRenderer<CaballeroOscuro, PlayerEntityModel<CaballeroOscuro>> {
    static final Identifier PIEL = Identifier.of("anillosmundo", "textures/entity/caballero.png");

    public CaballeroRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER), false), 0.6f);
    }

    @Override
    protected void scale(CaballeroOscuro e, MatrixStack matrices, float delta) {
        matrices.scale(1.15f, 1.15f, 1.15f);
    }

    @Override
    public Identifier getTexture(CaballeroOscuro e) {
        return PIEL;
    }
}
