package com.towerconquest;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class UnitEntityRenderer extends MobEntityRenderer<UnitEntity, BipedEntityModel<UnitEntity>> {
    public UnitEntityRenderer(EntityRendererFactory.Context context) {
        super(context, new BipedEntityModel<>(context.getPart(TowerConquestClient.UNIT_MODEL_LAYER)), 0.42F);
    }

    @Override
    public Identifier getTexture(UnitEntity entity) {
        String path = Registries.ENTITY_TYPE.getId(entity.getType()).getPath();
        return new Identifier(TowerConquestMod.MOD_ID, "textures/entity/" + path + ".png");
    }
}