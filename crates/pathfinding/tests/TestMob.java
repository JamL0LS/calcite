import java.lang.reflect.Field;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

final class TestMob extends Pig {
    PathShells.ShellLevel shell;
    Map<PathType, Float> malus;
    RandomSource random;
    MoveControl<?> control;
    float step;
    int fall;
    boolean ground;
    boolean water;
    boolean floatable;
    boolean liquid;
    boolean lavaWalker;
    boolean passenger;
    double followRange;
    float speed;

    TestMob() {
        super(null, null);
    }

    void moveTo(double x, double y, double z) {
        Vec3 position = new Vec3(x, y, z);
        PathShells.set(this, Entity.class, "position", position);
        PathShells.set(this, Entity.class, "blockPosition", BlockPos.containing(x, y, z));
        PathShells.set(this, Entity.class, "bb", this.dimensions().makeBoundingBox(position));
    }

    EntityDimensions dimensions() {
        try {
            Field field = Entity.class.getDeclaredField("dimensions");
            field.setAccessible(true);
            return (EntityDimensions) field.get(this);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    @Override
    public float getPathfindingMalus(PathType type) {
        Float value = this.malus.get(type);
        return value == null ? type.getMalus() : value;
    }

    @Override
    public void setPathfindingMalus(PathType type, float cost) {
        this.malus.put(type, cost);
    }

    @Override
    public void onPathfindingStart() {
    }

    @Override
    public void onPathfindingDone() {
    }

    @Override
    public float maxUpStep() {
        return this.step;
    }

    @Override
    public int getMaxFallDistance() {
        return this.fall;
    }

    @Override
    public boolean onGround() {
        return this.ground;
    }

    @Override
    public boolean isInWater() {
        return this.water;
    }

    @Override
    public boolean isInFloatableFluid() {
        return this.floatable;
    }

    @Override
    public boolean isInLiquid() {
        return this.liquid;
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return this.lavaWalker && fluid.is(FluidTags.LAVA);
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getLiquidCollisionShape() {
        return this.lavaWalker ? net.minecraft.world.level.block.Block.column(16.0, 0.0, 8.0) : net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    public boolean isDescending() {
        return false;
    }

    @Override
    public net.minecraft.world.item.ItemStack getMainHandItem() {
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    @Override
    public boolean isPassenger() {
        return this.passenger;
    }

    @Override
    public Entity getControlledVehicle() {
        return null;
    }

    @Override
    public Level level() {
        return this.shell;
    }

    @Override
    public RandomSource getRandom() {
        return this.random;
    }

    @Override
    public BlockPos blockPosition() {
        return BlockPos.containing(this.getX(), this.getY(), this.getZ());
    }

    @Override
    public double getAttributeValue(Holder<Attribute> attribute) {
        return this.followRange;
    }

    @Override
    public double getAttributeBaseValue(Holder<Attribute> attribute) {
        return this.followRange;
    }

    @Override
    public float getSpeed() {
        return this.speed;
    }

    @Override
    public MoveControl getMoveControl() {
        return this.control;
    }
}
