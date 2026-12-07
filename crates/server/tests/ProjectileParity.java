import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ProjectileParity extends TickShell {
    static class Target extends Entity {
        final int index;

        Target(final Level level, final int index, final AABB box) {
            super(EntityTypes.MARKER, level);
            this.index = index;
            this.setBoundingBox(box);
        }

        @Override
        public boolean isPickable() {
            return true;
        }

        @Override
        protected void defineSynchedData(final SynchedEntityData.Builder entityData) {
        }

        @Override
        protected void readAdditionalSaveData(final ValueInput input) {
        }

        @Override
        protected void addAdditionalSaveData(final ValueOutput output) {
        }

        @Override
        public Entity teleport(final net.minecraft.world.level.portal.TeleportTransition transition) {
            out.println(label + " teleport " + index + " " + bits(transition.position()));
            return this;
        }

        @Override
        public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
            out.println(label + " hurt " + index + " " + source.typeHolder().getRegisteredName() + " " + Float.floatToRawIntBits(damage));
            return false;
        }
    }

    static BlockState state(String text) throws Exception {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }

    static Vec3 vector(String[] words, int first) {
        return new Vec3(Double.parseDouble(words[first]), Double.parseDouble(words[first + 1]), Double.parseDouble(words[first + 2]));
    }

    static String bits(Vec3 vector) {
        return Double.doubleToRawLongBits(vector.x) + "," + Double.doubleToRawLongBits(vector.y) + "," + Double.doubleToRawLongBits(vector.z);
    }

    static void report(String name, int tick, Projectile projectile) {
        out.println(name + " tick " + tick + " pos=" + bits(projectile.position()) + " delta=" + bits(projectile.getDeltaMovement())
            + " rot=" + Float.floatToRawIntBits(projectile.getYRot()) + "," + Float.floatToRawIntBits(projectile.getXRot())
            + " water=" + projectile.isInWater() + " removed=" + projectile.isRemoved());
    }

    static void script(BufferedReader input) throws Exception {
        ShellLevel level = null;
        Projectile projectile = null;
        String name = "";
        int ticks = 0;
        String line;
        while ((line = input.readLine()) != null) {
            int comment = line.indexOf('#');
            String text = (comment >= 0 ? line.substring(0, comment) : line).trim();
            if (text.isEmpty()) {
                continue;
            }
            String[] words = text.split("\\s+");
            int[] numbers = new int[words.length];
            for (int i = 1; i < words.length; i++) {
                try {
                    numbers[i] = Integer.parseInt(words[i]);
                } catch (NumberFormatException notNumber) {
                    numbers[i] = 0;
                }
            }
            switch (words[0]) {
                case "scenario" -> {
                    name = words[1];
                    label = name;
                    level = level(words[2], "minecraft:plains", 63);
                    set(level, Level.class, "damageSources", new DamageSources(level.registryAccess()));
                    projectile = null;
                    ticks = 0;
                }
                case "fill" -> {
                    BlockState state = state(words[7]);
                    for (int y = numbers[2]; y <= numbers[5]; y++) {
                        for (int z = numbers[3]; z <= numbers[6]; z++) {
                            for (int x = numbers[1]; x <= numbers[4]; x++) {
                                rawSet(level, x, y, z, state);
                            }
                        }
                    }
                }
                case "set" -> rawSet(level, numbers[1], numbers[2], numbers[3], state(words[4]));
                case "start" -> start(level);
                case "border" -> {
                    level.border.setCenter(Double.parseDouble(words[1]), Double.parseDouble(words[2]));
                    level.border.setSize(Double.parseDouble(words[3]));
                }
                case "target" -> level.present.add(new Target(level, level.present.size(), new AABB(vector(words, 1), vector(words, 4))));
                case "snowball" -> {
                    projectile = new Snowball(level, Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]), new ItemStack(Items.SNOWBALL));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "egg" -> {
                    projectile = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEgg(
                        level, Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]), new ItemStack(Items.EGG));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "pearl" -> {
                    projectile = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl(EntityTypes.ENDER_PEARL, level);
                    projectile.setPos(Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "bottle" -> {
                    projectile = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle(
                        level, Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]), new ItemStack(Items.EXPERIENCE_BOTTLE));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "splash" -> {
                    projectile = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion(
                        level, Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]), new ItemStack(Items.SPLASH_POTION));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "lingering" -> {
                    projectile = new net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion(
                        level, Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]), new ItemStack(Items.LINGERING_POTION));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "wind" -> {
                    projectile = new net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge(EntityTypes.WIND_CHARGE, level);
                    projectile.setPos(Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "arrow" -> {
                    projectile = new net.minecraft.world.entity.projectile.arrow.Arrow(EntityTypes.ARROW, level);
                    projectile.setPos(Double.parseDouble(words[1]), Double.parseDouble(words[2]), Double.parseDouble(words[3]));
                    ((RandomSource) get(projectile, Entity.class, "random")).setSeed(Long.parseLong(words[4]));
                }
                case "acceleration" -> ((net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile) projectile).accelerationPower =
                    Double.parseDouble(words[1]);
                case "owner" -> projectile.setOwner(level.present.get(numbers[1]));
                case "shoot" -> {
                    Target still = new Target(level, -1, new AABB(0, 0, 0, 0, 0, 0));
                    float xRot = Float.parseFloat(words[1]);
                    float yRot = Float.parseFloat(words[2]);
                    projectile.shootFromRotation(still, xRot, yRot, 0.0F, Float.parseFloat(words[3]), Float.parseFloat(words[4]));
                    report(name + " shot", 0, projectile);
                }
                case "motion" -> projectile.setDeltaMovement(vector(words, 1));
                case "nogravity" -> projectile.setNoGravity(true);
                case "tick" -> {
                    for (int i = 0; i < numbers[1] && !projectile.isRemoved(); i++) {
                        ticks++;
                        label = name + " tick " + ticks;
                        projectile.commonTick();
                        projectile.tick();
                        flush();
                        report(name, ticks, projectile);
                    }
                }
                case "end" -> out.println(name + " end random=" + ((RandomSource) get(projectile, Entity.class, "random")).nextLong());
                default -> throw new IllegalArgumentException("unknown projectile script command " + words[0]);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        setUp();
        try {
            script(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)));
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   at " + element);
                }
            }
            throw error;
        }
    }
}
