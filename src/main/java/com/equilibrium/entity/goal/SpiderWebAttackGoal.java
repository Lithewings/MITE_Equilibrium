package com.equilibrium.entity.goal;

import com.equilibrium.entity.goal.ranged.FixedTimePredictor;
import com.equilibrium.entity.goal.ranged.RangedAimController;
import com.equilibrium.entity.goal.ranged.WebBallistics;
import com.equilibrium.entity.projectile.WebProjectileEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** 与追逐、跳扑和近战并行，不占用移动或视角控制权。 */
public final class SpiderWebAttackGoal extends Goal {

    // 普通蜘蛛和洞穴蜘蛛各自的吐网检查周期。20 tick 为 1 秒。
    private static final int SPIDER_INTERVAL_TICKS = 500;
    private static final int CAVE_SPIDER_INTERVAL_TICKS = 200;

    // 库存只在出生时随机一次，读档也用这里的上限。
    private static final int SPIDER_MAX_WEBS = 2;
    private static final int CAVE_SPIDER_MAX_WEBS = 3;
    private static final String STOCK_KEY = "num_webs";

    private static final double ATTACK_RANGE = 8.0;
    private static final int PREDICTION_TICKS = 10;
    private static final double AIM_BELOW_EYES = 1.1;
    private static final float WEB_SPEED = 0.8F;
    private static final int WEB_BURN_SECONDS = 10;

    private final SpiderEntity spider;
    private final int intervalTicks;
    private final int maxWebCount;
    private int remainingWebs;

    private final RangedAimController aimController = new RangedAimController(
            new FixedTimePredictor(PREDICTION_TICKS), new WebBallistics()
    );

    public SpiderWebAttackGoal(SpiderEntity spider) {
        this.spider = spider;

        boolean isCaveSpider = spider.getType() == EntityType.CAVE_SPIDER;
        this.intervalTicks = isCaveSpider ? CAVE_SPIDER_INTERVAL_TICKS : SPIDER_INTERVAL_TICKS;
        this.maxWebCount = isCaveSpider ? CAVE_SPIDER_MAX_WEBS : SPIDER_MAX_WEBS;

        // R196 普通蜘蛛有两次抽到 0 的机会，默认结果为 0、0、1、2。
        // 洞穴蜘蛛则在 0 到库存上限之间等概率抽取。
        int extraEmptyRolls = isCaveSpider ? 0 : 1;
        int roll = spider.getRandom().nextInt(this.maxWebCount + 1 + extraEmptyRolls);
        this.remainingWebs = Math.max(0, roll - extraEmptyRolls);
    }

    public void writeStock(NbtCompound nbt) {
        nbt.putByte(STOCK_KEY, (byte) this.remainingWebs);
    }

    public void readStock(NbtCompound nbt) {
        // 旧存档没有这个字段时，沿用构造方法生成的库存。
        if (nbt.contains(STOCK_KEY)) {
            this.remainingWebs = MathHelper.clamp(nbt.getByte(STOCK_KEY), 0, this.maxWebCount);
        }
    }

    @Override
    public boolean canStart() {
        return this.remainingWebs > 0;
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        this.aimController.reset();
    }

    @Override
    public void tick() {
        // 按实体 ID 错开吐网时间。前一刻记录位置，到期再算位移，错过本轮就等下一轮。
        int offset = this.spider.getId() * 47;
        int cycleTick = Math.floorMod(this.spider.age + offset, this.intervalTicks);
        boolean readyToShoot = cycleTick == 0;
        boolean sampleBeforeShot = cycleTick == this.intervalTicks - 1;
        if (!readyToShoot && !sampleBeforeShot) {
            return;
        }

        LivingEntity target = this.spider.getTarget();
        if (this.remainingWebs == 0 || target == null || !target.isAlive()
                || this.spider.squaredDistanceTo(target) > ATTACK_RANGE * ATTACK_RANGE
                || !this.hasClearShot(target)) {
            this.aimController.reset();
            return;
        }

        this.aimController.observe(target);
        if (readyToShoot) {
            this.shootWeb(target);
            this.aimController.reset();
        }
    }

    private boolean hasClearShot(LivingEntity target) {
        Vec3d from = this.spider.getEyePos();
        Vec3d to = target.getEyePos();

        // 上半身被挡住时，再检查一次腿部。
        if (this.isBlocked(from, to)) {
            to = new Vec3d(target.getX(), target.getBodyY(0.25), target.getZ());
            if (this.isBlocked(from, to)) {
                return false;
            }
        }

        // 路径上有其他实体挡在前面时，保留这张网。
        EntityHitResult hit = ProjectileUtil.getEntityCollision(
                this.spider.getWorld(), this.spider, from, to,
                new Box(from, to).expand(1.0), Entity::canBeHitByProjectile
        );
        return hit != null && hit.getEntity() == target;
    }

    private boolean isBlocked(Vec3d from, Vec3d to) {
        RaycastContext context = new RaycastContext(
                from, to, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, this.spider
        );
        return this.spider.getWorld().raycast(context).getType() != HitResult.Type.MISS;
    }

    private void shootWeb(LivingEntity target) {
        WebProjectileEntity web = new WebProjectileEntity(this.spider);
        Vec3d direction = new Vec3d(
                target.getX() - this.spider.getX(),
                target.getEyeY() - AIM_BELOW_EYES - web.getY(),
                target.getZ() - this.spider.getZ()
        );

        Vec3d shot = this.aimController.aim(this.spider, target, direction).direction();
        web.setVelocity(shot.x, shot.y, shot.z, WEB_SPEED, 0.0F);
        if (this.spider.isOnFire()) {
            web.setOnFireFor(WEB_BURN_SECONDS);
        }

        if (this.spider.getWorld().spawnEntity(web)) {
            this.remainingWebs--;
            float pitch = 1.0F / (this.spider.getRandom().nextFloat() * 0.4F + 0.8F);
            this.spider.playSound(SoundEvents.ENTITY_ARROW_SHOOT, 1.0F, pitch);
        }
    }
}
