package com.equilibrium.entity.projectile;

import com.equilibrium.entity.goal.ranged.TargetMotionTracker;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class WebPlacement {

    // 命中时的第二次预判。发射时的提前量在 SpiderWebAttackGoal 中单独设置。
    private static final int IMPACT_PREDICTION_TICKS = 4;

    private WebPlacement() {
    }

    static void atTarget(ServerWorld world, LivingEntity target, boolean burning) {
        BlockPos feet = target.getBlockPos();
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
        Vec3d motion = target.getMovement();
        Vec3d velocity = TargetMotionTracker.horizontalVelocity(motion.x, motion.z);
        return BlockPos.ofFloored(
                target.getX() + velocity.x * IMPACT_PREDICTION_TICKS,
                footY,
                target.getZ() + velocity.z * IMPACT_PREDICTION_TICKS
        );
    }

    private static void placeInsideBoundingBox(ServerWorld world, Box box, boolean burning) {
        // 碰撞箱最大坐标恰好是整数时，不应占用相邻的下一格。
        BlockPos min = BlockPos.ofFloored(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.ofFloored(Math.nextDown(box.maxX), Math.nextDown(box.maxY), Math.nextDown(box.maxZ));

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

    static void atBlock(ServerWorld world, BlockPos hit, BlockPos adjacent, boolean burning) {
        BlockPos pos = canReplace(world, hit) ? hit : adjacent;
        if (!place(world, pos, burning)) {
            place(world, pos.up(), burning);
        }
    }

    private static boolean canReplace(ServerWorld world, BlockPos pos) {
        if (!world.isInBuildLimit(pos) || !world.getWorldBorder().contains(pos)) {
            return false;
        }

        BlockState state = world.getBlockState(pos);
        return state.isAir() || (state.isOf(Blocks.SNOW) && state.get(SnowBlock.LAYERS) == 1);
    }

    private static boolean place(ServerWorld world, BlockPos pos, boolean burning) {
        if (!canReplace(world, pos) || !world.setBlockState(pos, Blocks.COBWEB.getDefaultState())) {
            return false;
        }

        if (burning) {
            igniteWeb(world, pos);
        }
        return true;
    }

    private static void igniteWeb(ServerWorld world, BlockPos pos) {
        // 每找到第 n 个可点燃的空位，就以 1/n 的概率选中它，保证六个方向机会均等。
        BlockPos firePos = null;
        int candidateCount = 0;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.offset(side);
            if (!world.isInBuildLimit(next) || !world.getWorldBorder().contains(next)
                    || !world.isAir(next) || !AbstractFireBlock.getState(world, next).canPlaceAt(world, next)) {
                continue;
            }

            candidateCount++;
            if (world.getRandom().nextInt(candidateCount) == 0) {
                firePos = next;
            }
        }

        if (firePos != null) {
            world.setBlockState(firePos, AbstractFireBlock.getState(world, firePos));
        }
        for (LivingEntity entity : world.getNonSpectatingEntities(LivingEntity.class, new Box(pos))) {
            entity.setOnFireFor(WebProjectileEntity.TARGET_BURN_SECONDS);
        }
    }
}
