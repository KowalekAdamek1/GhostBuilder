package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

/** Zaznaczanie ghost bloków patykiem. */
public final class Painter {
    public enum Mode {
        PEDZEL("Pędzel"), PUDELKO("Pudełko"), GUMKA("Gumka");
        public final String label;
        Mode(String label) { this.label = label; }
    }

    public static Mode mode = Mode.PEDZEL;
    private static boolean stroking = false;
    private static boolean erasing = false;
    private static boolean useLatch = false;
    // płaszczyzna malowania - dzięki niej ciągnięcie nie buduje "wieży" w stronę gracza
    private static Direction.Axis planeAxis;
    private static int planeValue;
    public static BlockPos cornerA;
    public static BlockPos cornerB;

    public static void reset() {
        stroking = false;
        cornerA = null;
        cornerB = null;
    }

    public static void cycle(int dir) {
        Mode[] m = Mode.values();
        mode = m[Math.floorMod(mode.ordinal() + dir, m.length)];
        reset();
        GhostBuilder.message("Tryb: §e" + mode.label);
    }

    /** Lewy przycisk wciśnięty z patykiem w ręce. */
    public static void leftPressed() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (stroking || mc.player == null) return;
        Aim aim = aim(mc);
        if (aim == null) return;
        stroking = true;
        erasing = mode == Mode.GUMKA || mc.options.sneakKey.isPressed();
        BlockPos start = erasing ? aim.hitGhost : aim.place;
        if (mode == Mode.PUDELKO) {
            cornerA = erasing && start == null ? aim.place : start;
            cornerB = cornerA;
        } else if (erasing) {
            erase(start);
        } else {
            planeAxis = aim.side.getAxis();
            planeValue = start.getComponentAlongAxis(planeAxis);
            put(mc, start);
        }
    }

    /** Prawy przycisk: kopiuj blok (z shiftem) albo otwórz wybór bloku. */
    public static void rightPressed() {
        if (useLatch) return;
        useLatch = true;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.sneakKey.isPressed()) {
            mc.setScreen(new PickerScreen(null));
            return;
        }
        Aim aim = aim(mc);
        if (aim == null) {
            mc.setScreen(new PickerScreen(null));
            return;
        }
        Block block = aim.hitGhost != null ? Config.ghosts().get(aim.hitGhost)
                : mc.world.getBlockState(aim.hitReal).getBlock();
        Config.select(block);
        GhostBuilder.message("Wybrano: §a" + block.getName().getString());
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        if (!mc.options.useKey.isPressed()) useLatch = false;
        if (!stroking) return;

        if (!GhostBuilder.wandActive()) {
            reset();
            return;
        }
        boolean held = mc.options.attackKey.isPressed();
        Aim aim = aim(mc);

        if (mode == Mode.PUDELKO) {
            if (aim != null) {
                BlockPos p = erasing && aim.hitGhost != null ? aim.hitGhost : aim.place;
                cornerB = p;
            }
            if (!held) fillBox(mc);
        } else if (held) {
            if (erasing) {
                if (aim != null) erase(aim.hitGhost);
            } else {
                BlockPos p = onPlane(mc);
                if (p != null) put(mc, p);
            }
        }
        if (!held) {
            stroking = false;
            cornerA = null;
            cornerB = null;
            Config.saveGhosts();
        }
    }

    private static void put(MinecraftClient mc, BlockPos pos) {
        if (pos == null || !mc.world.getBlockState(pos).isReplaceable()) return;
        Block block = Config.selected();
        if (block.asItem() == net.minecraft.item.Items.AIR) {
            GhostBuilder.message("Najpierw wybierz blok (prawy przycisk).");
            return;
        }
        Config.ghosts().put(pos.toImmutable(), block);
    }

    private static void erase(BlockPos pos) {
        if (pos != null) Config.ghosts().remove(pos);
    }

    private static void fillBox(MinecraftClient mc) {
        if (cornerA == null || cornerB == null) return;
        int x1 = Math.min(cornerA.getX(), cornerB.getX()), x2 = Math.max(cornerA.getX(), cornerB.getX());
        int y1 = Math.min(cornerA.getY(), cornerB.getY()), y2 = Math.max(cornerA.getY(), cornerB.getY());
        int z1 = Math.min(cornerA.getZ(), cornerB.getZ()), z2 = Math.max(cornerA.getZ(), cornerB.getZ());
        long volume = (long) (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1);
        if (volume > 4096) {
            GhostBuilder.message("§cZa duże pudełko (max 4096 bloków).");
            return;
        }
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (erasing) erase(p);
                    else put(mc, p);
                }
        GhostBuilder.message("Ghost bloków: " + Config.ghosts().size());
    }

    private static BlockPos onPlane(MinecraftClient mc) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0f);
        double o = eye.getComponentAlongAxis(planeAxis);
        double d = look.getComponentAlongAxis(planeAxis);
        if (Math.abs(d) < 1.0e-4) return null;
        double t = (planeValue + 0.5 - o) / d;
        if (t < 0 || t > Config.data.paintRange) return null;
        Vec3d p = eye.add(look.x * t, look.y * t, look.z * t);
        BlockPos pos = BlockPos.ofFloored(p.x, p.y, p.z);
        // dopilnuj, żeby pozycja została na płaszczyźnie
        return switch (planeAxis) {
            case X -> new BlockPos(planeValue, pos.getY(), pos.getZ());
            case Y -> new BlockPos(pos.getX(), planeValue, pos.getZ());
            case Z -> new BlockPos(pos.getX(), pos.getY(), planeValue);
        };
    }

    private record Aim(BlockPos place, BlockPos hitGhost, BlockPos hitReal, Direction side) {}

    /** Na co patrzy gracz: prawdziwy blok albo ghost, zależnie co bliżej. */
    private static Aim aim(MinecraftClient mc) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0f);
        double range = Config.data.paintRange;
        Vec3d end = eye.add(look.x * range, look.y * range, look.z * range);

        BlockHitResult real = mc.world.raycast(new RaycastContext(eye, end,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        double best = real.getType() == HitResult.Type.BLOCK ? eye.squaredDistanceTo(real.getPos()) : Double.MAX_VALUE;

        BlockPos ghost = null;
        Vec3d ghostHit = null;
        for (BlockPos p : Config.ghosts().keySet()) {
            if (!mc.world.getBlockState(p).isReplaceable()) continue;
            Optional<Vec3d> hit = new Box(p).raycast(eye, end);
            if (hit.isPresent() && eye.squaredDistanceTo(hit.get()) < best) {
                best = eye.squaredDistanceTo(hit.get());
                ghost = p;
                ghostHit = hit.get();
            }
        }
        if (ghost != null) {
            Direction side = faceOf(ghost, ghostHit);
            return new Aim(ghost.offset(side), ghost, null, side);
        }
        if (real.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = real.getBlockPos();
        BlockPos place = mc.world.getBlockState(pos).isReplaceable() ? pos : pos.offset(real.getSide());
        return new Aim(place, null, pos, real.getSide());
    }

    private static Direction faceOf(BlockPos pos, Vec3d hit) {
        double dx = hit.x - (pos.getX() + 0.5);
        double dy = hit.y - (pos.getY() + 0.5);
        double dz = hit.z - (pos.getZ() + 0.5);
        double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        if (ay >= ax && ay >= az) return dy > 0 ? Direction.UP : Direction.DOWN;
        if (ax >= az) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public static boolean ctrlDown() {
        var window = MinecraftClient.getInstance().getWindow();
        return InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL)
                || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
}
