package com.equilibrium.entity.projectile;

import com.equilibrium.entity.goal.ranged.TargetMotionTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WebPlacement {

    // 命中时的第二次预判。发射时的提前量在 SpiderWebAttackGoal 中单独设置。
    private static final int IMPACT_PREDICTION_TICKS = 4;

    private WebPlacement() {
    }

    static void atTarget(ServerLevel world, LivingEntity target, boolean burning) {
        BlockPos feet = target.blockPosition();
        BlockPos predictedFeet = predictFeet(target, feet.getY());

        // 每次最多放一张网。优先拦住去路，再试脚下，最后找碰撞箱内的空位。
        if (!predictedFeet.equals(feet) && place(world, predictedFeet, burning)) {
            return;
        }
        if (place(world, feet, burning)) {
            return;
        }
        placeInsideBoundingBox(world, target.getBoundingBox(), burning);
    }

    private static BlockPos predictFeet(LivingEntity target, int footY) {
        // 飞行期间目标可能变向，或者有别的生物挡住了网。这里读取实际命中者的最新位移。
        Vec3 motion = target.getKnownMovement();
        Vec3 velocity = TargetMotionTracker.horizontalVelocity(motion.x, motion.z);
        return BlockPos.containing(
                target.getX() + velocity.x * IMPACT_PREDICTION_TICKS,
                footY,
                target.getZ() + velocity.z * IMPACT_PREDICTION_TICKS
        );
    }

    private static void placeInsideBoundingBox(ServerLevel world, AABB box, boolean burning) {
        // 碰撞箱最大坐标恰好是整数时，不应占用相邻的下一格。
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ));

        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    if (place(world, new BlockPos(x, y, z), burning)) {
                        return;
                    }
                }
            }
        }
    }

    static void atBlock(ServerLevel world, BlockPos hit, BlockPos adjacent, boolean burning) {
        BlockPos pos = canReplace(world, hit) ? hit : adjacent;
        if (!place(world, pos, burning)) {
            place(world, pos.above(), burning);
        }
    }

    private static boolean canReplace(ServerLevel world, BlockPos pos) {
        if (!world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }

        BlockState state = world.getBlockState(pos);
        return state.isAir() || (state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1);
    }

    private static boolean place(ServerLevel world, BlockPos pos, boolean burning) {
        if (!canReplace(world, pos) || !world.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState())) {
            return false;
        }

        if (burning) {
            igniteWeb(world, pos);
        }
        return true;
    }

    private static void igniteWeb(ServerLevel world, BlockPos pos) {
        // 每找到第 n 个可点燃的空位，就以 1/n 的概率选中它，保证六个方向机会均等。
        BlockPos firePos = null;
        int candidateCount = 0;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!world.isInWorldBounds(next) || !world.getWorldBorder().isWithinBounds(next)
                    || !world.isEmptyBlock(next) || !BaseFireBlock.getState(world, next).canSurvive(world, next)) {
                continue;
            }

            candidateCount++;
            if (world.getRandom().nextInt(candidateCount) == 0) {
                firePos = next;
            }
        }

        if (firePos != null) {
            world.setBlockAndUpdate(firePos, BaseFireBlock.getState(world, firePos));
        }
        for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, new AABB(pos), e -> !e.isSpectator())) {
            entity.igniteForSeconds(WebProjectileEntity.TARGET_BURN_SECONDS);
        }
    }
}
