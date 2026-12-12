package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

public final class Hud {
    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Config.data.hud || mc.player == null || mc.world == null) return;
        if (!Bot.running && !GhostBuilder.wandActive()) return;

        int total = Config.ghosts().size();
        long done = Config.ghosts().keySet().stream()
                .filter(p -> !mc.world.getBlockState(p).isReplaceable()).count();
        Block block = Config.selected();

        int x = 6, y = 6, w = 170;
        ctx.fill(x, y, x + w, y + 54, 0xB0101420);
        ctx.fill(x, y, x + 2, y + 54, 0xFF33DDFF);
        ctx.drawItem(new ItemStack(block), x + 7, y + 5);
        ctx.drawTextWithShadow(mc.textRenderer, "Tryb: " + Painter.mode.label, x + 28, y + 5, 0xFFFFFFFF);
        ctx.drawTextWithShadow(mc.textRenderer, block.getName().getString(), x + 28, y + 15, 0xFFAAAAAA);
        ctx.drawTextWithShadow(mc.textRenderer, "Bot: " + Bot.status, x + 7, y + 28,
                Bot.running ? 0xFF55FF55 : 0xFFFF7777);
        ctx.fill(x + 7, y + 43, x + w - 7, y + 48, 0xFF333333);
        if (total > 0) {
            ctx.fill(x + 7, y + 43, x + 7 + (int) ((w - 14) * done / total), y + 48, 0xFF33DDFF);
        }
    }
}
