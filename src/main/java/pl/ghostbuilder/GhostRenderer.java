package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DrawStyle;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.debug.gizmo.GizmoDrawing;

import java.util.Map;

/** Rysuje ghost bloki jako półprzezroczyste kostki w kolorze bloku. */
public final class GhostRenderer {
    private static final int MAX_DRAWN = 3000;

    public static void render() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;

        if (Config.data.renderGhosts) {
            int drawn = 0;
            for (Map.Entry<BlockPos, Block> e : Config.ghosts().entrySet()) {
                BlockPos p = e.getKey();
                if (p.getSquaredDistance(mc.player.getBlockPos()) > 96 * 96) continue;
                if (!mc.world.getBlockState(p).isReplaceable()) continue;
                int rgb = e.getValue().getDefaultState().getMapColor(mc.world, p).color & 0xFFFFFF;
                GizmoDrawing.box(new Box(p).contract(0.04),
                        DrawStyle.filledAndStroked(0xFF55FFFF, 1.5f, 0x80000000 | rgb));
                if (++drawn >= MAX_DRAWN) break;
            }
        }
        BlockPos a = Painter.cornerA, b = Painter.cornerB;
        if (a != null && b != null) {
            Box box = new Box(
                    Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                    Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
            GizmoDrawing.box(box, DrawStyle.filledAndStroked(0xFFFFFF00, 2.5f, 0x30FFFF00));
        }
    }
}
