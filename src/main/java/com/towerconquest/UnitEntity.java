package com.towerconquest;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class UnitEntity extends PathAwareEntity {
    private float pilotStrafe;
    private float pilotForward;
    private float pilotYaw;
    private boolean pilotJump;

    public UnitEntity(EntityType<? extends UnitEntity> type, World world) {
        super(type, world);
    }

    @Override
    public float getMaxHealth() {
        if (this.getType() == ModEntities.HRUN) return 2500.0F;
        return super.getMaxHealth();
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 90.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 12.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48.0)
                .add(EntityAttributes.GENERIC_ARMOR, 2.0);
    }

    @Override
    protected void initGoals() {
        if (this.getType() == ModEntities.TOWER_CORE) return;
        this.goalSelector.add(1, new SwimGoal(this));
        this.goalSelector.add(2, new MeleeAttackGoal(this, 1.12, true));
        this.goalSelector.add(7, new WanderAroundFarGoal(this, 0.72));
        this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 10.0F));
        this.goalSelector.add(9, new LookAroundGoal(this));
    }

    @Override
    public LivingEntity getControllingPassenger() {
        Entity passenger = this.getFirstPassenger();
        return passenger instanceof PlayerEntity player ? player : null;
    }

    public void setPilotInput(ServerPlayerEntity player, float strafe, float forward, float yaw, boolean jump) {
        if (getControllingPassenger() != player) return;
        this.pilotStrafe = Math.max(-1.0F, Math.min(1.0F, strafe));
        this.pilotForward = Math.max(-1.0F, Math.min(1.0F, forward));
        this.pilotYaw = yaw;
        this.pilotJump = jump;
    }

    @Override
    public void travel(Vec3d movementInput) {
        if (getControllingPassenger() != null) {
            setYaw(pilotYaw);
            if (pilotJump && isOnGround()) {
                setVelocity(getVelocity().x, 0.42, getVelocity().z);
            }
            super.travel(new Vec3d(pilotStrafe, 0.0, pilotForward));
        } else {
            super.travel(movementInput);
        }
    }

    @Override
    public void tick() {
        if (this.getType() == ModEntities.TOWER_CORE) {
            setNoGravity(true);
            setVelocity(Vec3d.ZERO);
        } else if (getControllingPassenger() != null) {
            getNavigation().stop();
        }
        super.tick();
    }
}