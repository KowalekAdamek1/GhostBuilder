package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.*;

/** Buduje ghost bloki tak jak gracz: chodzi, celuje, kuca i klika. */
public final class Bot {
    private static final double REACH = 4.3;

    public static boolean running = false;
    public static String status = "Zatrzymany";
    // sterowanie ruchem (czytane przez KeyboardInputMixin)
    public static boolean forward, jump, sneak;

    private static BlockPos target;
    private static List<BlockPos> path = new ArrayList<>();
    private static int delay, aimed, sneakTicks, walkStuck, aimStuck;
    private static Vec3d lastPos = Vec3d.ZERO;
    private static final Map<BlockPos, Integer> cooldown = new HashMap<>();

    public static void toggle(MinecraftClient mc) {
        if (mc.player == null) return;
        if (running) {
            stop();
            GhostBuilder.message("Bot §czatrzymany");
        } else if (Config.ghosts().isEmpty()) {
            GhostBuilder.message("Najpierw zaznacz ghost bloki patykiem.");
        } else {
            running = true;
            cooldown.clear();
            status = "Start";
            GhostBuilder.message("Bot §auruchomiony");
        }
    }

    public static void stop() {
        running = false;
        target = null;
        path.clear();
        forward = jump = sneak = false;
        sneakTicks = aimed = 0;
        status = "Zatrzymany";
    }

    public static void tick(MinecraftClient mc) {
        if (!running) return;
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.world == null || mc.interactionManager == null || !player.isAlive()) {
            stop();
            return;
        }
        // ręczne ruszenie się zatrzymuje bota (tylko bez otwartego okna)
        if (mc.currentScreen == null && (mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed())) {
            stop();
            GhostBuilder.message("Bot zatrzymany (ruszyłeś się).");
            return;
        }
        forward = jump = false;
        sneak = Config.data.sneak;
        sneakTicks = sneak ? sneakTicks + 1 : 0;
        if (mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen)) {
            status = "Pauza (otwarte okno)";
            return;
        }
        cooldown.replaceAll((p, t) -> t - 1);
        cooldown.values().removeIf(t -> t <= 0);
        if (delay > 0) delay--;

        if (target != null && !needs(mc, target)) {
            target = null;
            path.clear();
        }
        if (target == null) pickTarget(mc);
        if (target == null) return;

        if (!path.isEmpty()) {
            walk(mc);
            return;
        }
        place(mc);
    }

    private static boolean needs(MinecraftClient mc, BlockPos pos) {
        return Config.ghosts().containsKey(pos) && mc.world.getBlockState(pos).isReplaceable();
    }

    private static void pickTarget(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        List<BlockPos> list = new ArrayList<>();
        int left = 0;
        boolean missing = false;
        for (Map.Entry<BlockPos, Block> e : Config.ghosts().entrySet()) {
            BlockPos p = e.getKey();
            if (!mc.world.getBlockState(p).isReplaceable()) continue;
            left++;
            if (findSlot(player, e.getValue()) < 0) {
                missing = true;
                continue;
            }
            if (!cooldown.containsKey(p) && hasSupport(mc, p)) list.add(p);
        }
        if (left == 0) {
            stop();
            status = "Gotowe!";
            GhostBuilder.message("§aZbudowane!");
            return;
        }
        if (list.isEmpty()) {
            status = !cooldown.isEmpty() ? "Czekam i próbuję ponownie"
                    : missing ? "Brak bloków w ekwipunku" : "Brak oparcia dla reszty bloków";
            return;
        }
        Vec3d pos = player.getEntityPos();
        list.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY)
                .thenComparingDouble(p -> pos.squaredDistanceTo(Vec3d.ofCenter(p))));

        int tried = 0;
        for (BlockPos p : list) {
            if (!intersects(player.getBoundingBox(), p) && findHit(mc, player.getEyePos(), p) != null) {
                target = p;
                aimStuck = 0;
                return;
            }
            List<BlockPos> route = findPath(mc, player.getBlockPos(), p);
            if (route != null && !route.isEmpty()) {
                target = p;
                path = route;
                aimStuck = 0;
                walkStuck = 0;
                return;
            }
            cooldown.put(p, 60);
            if (++tried >= 6) break;
        }
        status = "Nie mogę dojść do bloku";
    }

    // ---------------- stawianie ----------------

    private static void place(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        Block block = Config.ghosts().get(target);
        BlockHitResult wanted = findHit(mc, player.getEyePos(), target);
        if (wanted == null || intersects(player.getBoundingBox(), target) || ++aimStuck > 80) {
            skip(40);
            return;
        }
        status = "Stawiam: " + block.getName().getString();
        if (!selectBlock(mc, block)) return;

        aimed = rotate(player, wanted.getPos()) ? aimed + 1 : 0;
        if (aimed < 2 || delay > 0 || (Config.data.sneak && sneakTicks < 3)) return;

        // sprawdź prawdziwym raycastem, że celownik jest na właściwej ściance
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0f);
        BlockHitResult hit = ray(mc, eye, eye.add(look.x * REACH, look.y * REACH, look.z * REACH));
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().offset(hit.getSide()).equals(target)) return;

        mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        player.swingHand(Hand.MAIN_HAND);
        delay = Config.data.placeDelay;
        // jeśli serwer odrzuci blok, wrócimy do niego później
        cooldown.put(target, Config.data.placeDelay + 10);
        target = null;
        aimed = 0;
    }

    private static void skip(int ticks) {
        if (target != null) cooldown.put(target, ticks);
        target = null;
        path.clear();
        aimed = 0;
    }

    private static int findSlot(ClientPlayerEntity player, Block block) {
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.getInventory().getStack(i);
            if (!s.isEmpty() && s.getItem() instanceof BlockItem item && item.getBlock() == block) return i;
        }
        return -1;
    }

    /** Bierze blok do ręki (z plecaka przekłada na hotbar jak klawiszem 1-9). */
    private static boolean selectBlock(MinecraftClient mc, Block block) {
        ClientPlayerEntity player = mc.player;
        int slot = findSlot(player, block);
        if (slot < 0) {
            skip(40);
            return false;
        }
        if (slot < 9) {
            if (player.getInventory().getSelectedSlot() != slot) {
                player.getInventory().setSelectedSlot(slot);
                delay = Math.max(delay, 2);
            }
            return true;
        }
        int hotbar = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).isEmpty()) {
                hotbar = i;
                break;
            }
        }
        mc.interactionManager.clickSlot(player.playerScreenHandler.syncId, slot, hotbar, SlotActionType.SWAP, player);
        player.getInventory().setSelectedSlot(hotbar);
        delay = Math.max(delay, 4);
        return false;
    }

    private static BlockHitResult ray(MinecraftClient mc, Vec3d from, Vec3d to) {
        return mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, mc.player));
    }

    private static boolean hasSupport(MinecraftClient mc, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            BlockState s = mc.world.getBlockState(n);
            if (!s.isReplaceable() && !s.getOutlineShape(mc.world, n).isEmpty()) return true;
        }
        return false;
    }

    /** Szuka widocznej ścianki sąsiada, w którą można kliknąć, żeby postawić blok na pos. */
    private static BlockHitResult findHit(MinecraftClient mc, Vec3d eye, BlockPos pos) {
        double[] offsets = {0.0, -0.3, 0.3};
        for (Direction d : Direction.values()) {
            BlockPos n = pos.offset(d);
            if (mc.world.getBlockState(n).isReplaceable()) continue;
            Direction side = d.getOpposite();
            for (double a : offsets) {
                for (double b : offsets) {
                    double x = n.getX() + 0.5 + side.getOffsetX() * 0.5 + (side.getOffsetX() == 0 ? a : 0);
                    double y = n.getY() + 0.5 + side.getOffsetY() * 0.5 + (side.getOffsetY() == 0 ? (side.getOffsetX() == 0 ? b : a) : 0);
                    double z = n.getZ() + 0.5 + side.getOffsetZ() * 0.5 + (side.getOffsetZ() == 0 ? b : 0);
                    Vec3d point = new Vec3d(x, y, z);
                    if (eye.squaredDistanceTo(point) > REACH * REACH) continue;
                    Vec3d dir = point.subtract(eye).normalize();
                    BlockHitResult hit = ray(mc, eye, point.add(dir.x * 0.05, dir.y * 0.05, dir.z * 0.05));
                    if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(n) && hit.getSide() == side) {
                        return hit;
                    }
                }
            }
        }
        return null;
    }

    /** Płynny obrót głowy. Zwraca true, gdy wycelowane. */
    private static boolean rotate(ClientPlayerEntity player, Vec3d point) {
        Vec3d d = point.subtract(player.getEyePos());
        double horizontal = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horizontal));
        float speed = Config.data.rotationSpeed;
        float yawDiff = MathHelper.wrapDegrees(yaw - player.getYaw());
        float pitchDiff = pitch - player.getPitch();
        player.setYaw(player.getYaw() + MathHelper.clamp(yawDiff, -speed, speed));
        player.setPitch(MathHelper.clamp(player.getPitch() + MathHelper.clamp(pitchDiff, -speed, speed), -90.0f, 90.0f));
        return Math.abs(yawDiff) <= speed && Math.abs(pitchDiff) <= speed;
    }

    // ---------------- chodzenie ----------------

    private static void walk(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        status = "Idę do bloku";
        BlockPos next = path.get(0);
        double dx = next.getX() + 0.5 - player.getX();
        double dz = next.getZ() + 0.5 - player.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        double dy = next.getY() - player.getY();

        if (dist < 0.3 && Math.abs(dy) < 0.6) {
            path.remove(0);
            walkStuck = 0;
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float diff = MathHelper.wrapDegrees(yaw - player.getYaw());
        float speed = Math.max(Config.data.rotationSpeed, 15);
        player.setYaw(player.getYaw() + MathHelper.clamp(diff, -speed, speed));
        player.setPitch(player.getPitch() + MathHelper.clamp(25.0f - player.getPitch(), -speed, speed));

        forward = Math.abs(diff) < 25 && dist > 0.15;
        jump = dy > 0.5 && dist < 1.4 && player.isOnGround();
        // na kucaniu nie da się zejść z krawędzi, więc przy schodzeniu puszczamy shift
        if (dy < -0.5) {
            sneak = false;
            sneakTicks = 0;
        }

        if (player.getEntityPos().squaredDistanceTo(lastPos) < 0.0004) walkStuck++;
        else walkStuck = 0;
        lastPos = player.getEntityPos();
        if (walkStuck > 60) skip(100);
    }

    private static boolean passable(MinecraftClient mc, BlockPos p) {
        BlockState s = mc.world.getBlockState(p);
        return s.getCollisionShape(mc.world, p).isEmpty() && s.getFluidState().isEmpty();
    }

    private static boolean floor(MinecraftClient mc, BlockPos p) {
        BlockPos below = p.down();
        return !mc.world.getBlockState(below).getCollisionShape(mc.world, below).isEmpty();
    }

    private static boolean intersects(Box box, BlockPos pos) {
        return box.intersects(new Box(pos));
    }

    private record Node(BlockPos pos, Node parent, int cost, double score) {}

    /** A*: szuka miejsca, z którego da się postawić blok. */
    private static List<BlockPos> findPath(MinecraftClient mc, BlockPos start, BlockPos goal) {
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::score));
        Map<BlockPos, Integer> best = new HashMap<>();
        open.add(new Node(start, null, 0, 0));
        best.put(start, 0);
        double eyeHeight = Config.data.sneak ? 1.27 : 1.62;
        int visited = 0;
        while (!open.isEmpty() && visited++ < 4000) {
            Node node = open.poll();
            BlockPos p = node.pos();
            if (node.parent() != null && !goal.equals(p) && !goal.equals(p.up())
                    && Vec3d.ofCenter(p).squaredDistanceTo(Vec3d.ofCenter(goal)) < 30
                    && findHit(mc, new Vec3d(p.getX() + 0.5, p.getY() + eyeHeight, p.getZ() + 0.5), goal) != null) {
                List<BlockPos> route = new ArrayList<>();
                for (Node n = node; n.parent() != null; n = n.parent()) route.add(n.pos());
                Collections.reverse(route);
                return route;
            }
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos n = p.offset(d);
                BlockPos step = null;
                if (passable(mc, n) && passable(mc, n.up())) {
                    // prosto albo w dół (max 3 bloki)
                    BlockPos q = n;
                    for (int i = 0; i <= 3 && passable(mc, q); i++, q = q.down()) {
                        if (floor(mc, q)) {
                            step = q;
                            break;
                        }
                    }
                } else if (passable(mc, p.up(2)) && passable(mc, n.up()) && passable(mc, n.up(2))) {
                    // wskok o 1 blok
                    BlockPos q = n.up();
                    if (floor(mc, q)) step = q;
                }
                if (step == null) continue;
                int cost = node.cost() + 1;
                if (cost >= best.getOrDefault(step, Integer.MAX_VALUE)) continue;
                best.put(step, cost);
                double h = Math.sqrt(step.getSquaredDistance(goal));
                open.add(new Node(step, node, cost, cost + h));
            }
        }
        return null;
    }
}
