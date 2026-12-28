package com.equilibrium.entity.projectile;

import com.equilibrium.entity.ModEntities;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public final class WebProjectileEntity extends ThrownItemEntity {

    static final int TARGET_BURN_SECONDS = 5;

    public WebProjectileEntity(EntityType<? extends WebProjectileEntity> type, World world) {
        super(type, world);
    }

    public WebProjectileEntity(LivingEntity shooter) {
        super(ModEntities.THROWN_WEB, shooter, shooter.getWorld());
    }

    @Override
    protected Item getDefaultItem() {
        return Items.COBWEB;
    }

    @Override
    public void tick() {
        if (this.getWorld() instanceof ServerWorld world && this.dissolveIfFluidHitFirst(world)) {
            return;
        }
        super.tick();
    }

    // 原版投掷物会穿过液面。若途中先撞到生物，仍交给原版处理这次碰撞。
    private boolean dissolveIfFluidHitFirst(ServerWorld world) {
        Vec3d from = this.getPos();
        Vec3d velocity = this.getVelocity();
        BlockHitResult hit = world.raycast(new RaycastContext(
                from, from.add(velocity), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, this
        ));
        if (hit.getType() != HitResult.Type.BLOCK || world.getFluidState(hit.getBlockPos()).isEmpty()) {
            return false;
        }

        EntityHitResult entityHit = ProjectileUtil.getEntityCollision(
                world, this, from, hit.getPos(),
                this.getBoundingBox().stretch(velocity).expand(1.0), this::canHit
        );
        if (entityHit != null) {
            return false;
        }

        this.dissolve(world, hit.getBlockPos());
        return true;
    }

    @Override
    protected void onCollision(HitResult hit) {
        if (!(this.getWorld() instanceof ServerWorld world)) {
            return;
        }

        boolean burning = this.isOnFire();
        boolean canPlace = world.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING);

        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target) {
            // 关闭生物破坏后仍可点燃命中者，但不生成蛛网和火焰方块。
            if (burning) {
                target.setOnFireFor(TARGET_BURN_SECONDS);
            }
            if (canPlace) {
                WebPlacement.atTarget(world, target, burning);
            }
        } else if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockPos adjacent = pos.offset(blockHit.getSide());

            if (!world.getFluidState(pos).isEmpty()) {
                this.dissolve(world, pos);
                return;
            }
            if (!world.getFluidState(adjacent).isEmpty() || world.getBlockState(adjacent).isIn(BlockTags.FIRE)) {
                this.dissolve(world, adjacent);
                return;
            }
            if (canPlace) {
                WebPlacement.atBlock(world, pos, adjacent, burning);
            }
        }
        this.discard();
    }

    private void dissolve(ServerWorld world, BlockPos pos) {
        boolean inWater = world.getFluidState(pos).isIn(FluidTags.WATER);
        world.spawnParticles(inWater ? ParticleTypes.SPLASH : ParticleTypes.SMOKE,
                this.getX(), this.getY(), this.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
        this.discard();
    }
}
