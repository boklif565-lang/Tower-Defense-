package com.towerconquest;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<UnitEntity> RONIN = register("ronin", SpawnGroup.CREATURE, 0.62F, 1.92F);
    public static final EntityType<UnitEntity> HRUN = register("hrun", SpawnGroup.CREATURE, 0.82F, 2.05F);
    public static final EntityType<UnitEntity> GOLEM = register("golem", SpawnGroup.CREATURE, 0.95F, 2.15F);
    public static final EntityType<UnitEntity> STORM_MAGE = register("storm_mage", SpawnGroup.CREATURE, 0.62F, 1.92F);
    public static final EntityType<UnitEntity> BURROWER = register("burrower", SpawnGroup.CREATURE, 0.66F, 1.8F);
    public static final EntityType<UnitEntity> RUNE_KNIGHT = register("rune_knight", SpawnGroup.CREATURE, 0.72F, 2.0F);
    public static final EntityType<UnitEntity> CHICKEN_KNIGHT = register("chicken_knight", SpawnGroup.CREATURE, 0.58F, 1.75F);
    public static final EntityType<UnitEntity> GOBLIN_ACCOUNTANT = register("goblin_accountant", SpawnGroup.CREATURE, 0.58F, 1.65F);
    public static final EntityType<UnitEntity> TOWER_CORE = register("tower_core", SpawnGroup.MISC, 0.35F, 0.65F);

    private ModEntities() {}

    private static EntityType<UnitEntity> register(String id, SpawnGroup group, float width, float height) {
        return Registry.register(Registries.ENTITY_TYPE, new Identifier(TowerConquestMod.MOD_ID, id),
                FabricEntityTypeBuilder.create(group, UnitEntity::new)
                        .dimensions(EntityDimensions.fixed(width, height))
                        .build());
    }

    public static void registerAttributes() {
        FabricDefaultAttributeRegistry.register(RONIN, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(HRUN, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOLEM, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(STORM_MAGE, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BURROWER, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RUNE_KNIGHT, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CHICKEN_KNIGHT, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(GOBLIN_ACCOUNTANT, UnitEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TOWER_CORE, UnitEntity.createAttributes());
    }
}