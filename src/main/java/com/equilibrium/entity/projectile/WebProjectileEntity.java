package com.equilibrium.entity.projectile;

import com.equilibrium.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public final class WebProjectileEntity extends ThrowableItemProjectile {

    static final int TARGET_BURN_SECONDS = 5;

    public WebProjectileEntity(EntityType<? extends WebProjectileEntity> type, Level world) {
        super(type, world);
    }

    public WebProjectileEntity(LivingEntity shooter) {
        super(ModEntities.THROWN_WEB, shooter, shooter.level());
    }

    @Override
    protected Item getDefaultItem() {
        return Items.COBWEB;
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel world && this.dissolveIfFluidHitFirst(world)) {
            return;
        }
        super.tick();
    }

    // 原版投掷物会穿过液面。若途中先撞到生物，仍交给原版处理这次碰撞。
    private boolean dissolveIfFluidHitFirst(ServerLevel world) {
        Vec3 from = this.position();
        Vec3 velocity = this.getDeltaMovement();
        BlockHitResult hit = world.clip(new ClipContext(
                from, from.add(velocity), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this
        ));
        if (hit.getType() != HitResult.Type.BLOCK || world.getFluidState(hit.getBlockPos()).isEmpty()) {
            return false;
        }

        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                world, this, from, hit.getLocation(),
                this.getBoundingBox().expandTowards(velocity).inflate(1.0), this::canHitEntity
        );
        if (entityHit != null) {
            return false;
        }

        this.dissolve(world, hit.getBlockPos());
        return true;
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(this.level() instanceof ServerLevel world)) {
            return;
        }

        boolean burning = this.isOnFire();
        boolean canPlace = world.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                && EventHooks.canEntityGrief(world, this.getOwner() == null ? this : this.getOwner());

        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
            // 关闭生物破坏后仍可点燃命中者，但不生成蛛网和火焰方块。
            if (burning) {
                target.igniteForSeconds(TARGET_BURN_SECONDS);
            }
            if (canPlace) {
                WebPlacement.atTarget(world, target, burning);
            }
        } else if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockPos adjacent = pos.relative(blockHit.getDirection());

            if (!world.getFluidState(pos).isEmpty()) {
                this.dissolve(world, pos);
                return;
            }
            if (!world.getFluidState(adjacent).isEmpty() || world.getBlockState(adjacent).is(BlockTags.FIRE)) {
                this.dissolve(world, adjacent);
                return;
            }
            if (canPlace) {
                WebPlacement.atBlock(world, pos, adjacent, burning);
            }
        }
        this.discard();
    }

    private void dissolve(ServerLevel world, BlockPos pos) {
        boolean inWater = world.getFluidState(pos).is(FluidTags.WATER);
        world.sendParticles(inWater ? ParticleTypes.SPLASH : ParticleTypes.SMOKE,
                this.getX(), this.getY(), this.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
        this.discard();
    }
}
