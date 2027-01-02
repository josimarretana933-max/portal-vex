package dev.ascendancy.client;

import dev.ascendancy.Npc;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.EntityType;
import net.minecraft.util.Identifier;

public class NpcRenderer extends BipedEntityRenderer<Npc, PlayerEntityModel<Npc>> {
    public NpcRenderer(EntityRendererFactory.Context contexto) {
        super(contexto, new PlayerEntityModel<>(contexto.getPart(EntityModelLayers.PLAYER), false), 0.5f);
        getModel().setVisible(false);
        addFeature(new Voxel<>(this, n -> EntityType.getId(n.getType()).getPath()));
    }

    @Override
    public Identifier getTexture(Npc n) {
        return Identifier.of("ascendancy", "textures/npc/" + EntityType.getId(n.getType()).getPath() + ".png");
    }
}
