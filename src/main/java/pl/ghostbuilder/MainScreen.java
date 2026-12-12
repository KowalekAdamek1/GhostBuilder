package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class MainScreen extends Screen {
    private int left, top;
    private boolean confirmClear = false;
    private static final int W = 340, H = 226;

    public MainScreen() {
        super(Text.literal("GhostBuilder"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int x = left + 10, y = top + 26, w = 180;

        button(x, y, w, () -> Bot.running ? "§cStop bota" : "§aStart bota", () -> {
            Bot.toggle(client);
            if (Bot.running) close();
        });
        y += 22;
        button(x, y, 88, () -> "Wybierz blok", () -> client.setScreen(new PickerScreen(this)));
        button(x + 92, y, 88, () -> Painter.mode.label, () -> Painter.cycle(1));
        y += 22;
        button(x, y, 88, () -> "Kucanie: " + on(Config.data.sneak), () -> Config.data.sneak = !Config.data.sneak);
        button(x + 92, y, 88, () -> "Patyk: " + on(Config.data.wandEnabled),
                () -> Config.data.wandEnabled = !Config.data.wandEnabled);
        y += 22;
        button(x, y, 88, () -> "Ghosty: " + on(Config.data.renderGhosts),
                () -> Config.data.renderGhosts = !Config.data.renderGhosts);
        button(x + 92, y, 88, () -> "HUD: " + on(Config.data.hud), () -> Config.data.hud = !Config.data.hud);
        y += 22;
        slider(x, y, w, 2, 20, Config.data.placeDelay, v -> "Opóźnienie: " + v + " ticków", v -> Config.data.placeDelay = v);
        y += 22;
        slider(x, y, w, 5, 60, Config.data.rotationSpeed, v -> "Obrót głowy: " + v + "°/tick", v -> Config.data.rotationSpeed = v);
        y += 22;
        slider(x, y, w, 5, 64, Config.data.paintRange, v -> "Zasięg zaznaczania: " + v, v -> Config.data.paintRange = v);
        y += 22;
        button(x, y, w, () -> confirmClear ? "§cNa pewno? Kliknij jeszcze raz" : "Usuń wszystkie ghost bloki", () -> {
            if (confirmClear) {
                Bot.stop();
                Config.ghosts().clear();
                Config.saveGhosts();
            }
            confirmClear = !confirmClear;
        });
    }

    private static String on(boolean b) {
        return b ? "§aTAK" : "§cNIE";
    }

    private interface Label { String get(); }

    private void button(int x, int y, int w, Label label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label.get()), b -> {
            action.run();
            b.setMessage(Text.literal(label.get()));
        }).dimensions(x, y, w, 20).build());
    }

    private void slider(int x, int y, int w, int min, int max, int value, IntFunction<String> label, IntConsumer setter) {
        addDrawableChild(new SliderWidget(x, y, w, 20, Text.literal(label.apply(value)),
                (value - min) / (double) (max - min)) {
            private int current() {
                return min + (int) Math.round(this.value * (max - min));
            }

            @Override
            protected void updateMessage() {
                setMessage(Text.literal(label.apply(current())));
            }

            @Override
            protected void applyValue() {
                setter.accept(current());
            }
        });
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(left, top, left + W, top + H, 0xE0101420);
        ctx.fill(left, top, left + W, top + 20, 0xFF16405A);
        ctx.fill(left, top + 20, left + W, top + 21, 0xFF33DDFF);
        ctx.drawStrokedRectangle(left, top, W, H, 0xFF33DDFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "§lGhostBuilder", left + W / 2, top + 6, 0xFFFFFFFF);

        // lista materiałów
        int x = left + 200, y = top + 28;
        ctx.drawTextWithShadow(textRenderer, "Materiały (mam/trzeba)", x, y, 0xFF33DDFF);
        y += 14;
        Map<Block, Integer> need = new LinkedHashMap<>();
        Config.ghosts().forEach((pos, block) -> {
            if (client.world.getBlockState(pos).isReplaceable()) need.merge(block, 1, Integer::sum);
        });
        if (need.isEmpty()) ctx.drawTextWithShadow(textRenderer, "Nic do budowania", x, y, 0xFF888888);
        int rows = 0;
        for (Map.Entry<Block, Integer> e : need.entrySet()) {
            if (rows++ >= 8) {
                ctx.drawTextWithShadow(textRenderer, "+ " + (need.size() - 8) + " więcej", x, y, 0xFF888888);
                break;
            }
            int have = 0;
            for (int i = 0; i < 36; i++) {
                ItemStack s = client.player.getInventory().getStack(i);
                if (s.getItem() instanceof BlockItem item && item.getBlock() == e.getKey()) have += s.getCount();
            }
            ctx.drawItem(new ItemStack(e.getKey()), x, y - 2);
            ctx.drawTextWithShadow(textRenderer, have + " / " + e.getValue(), x + 22, y + 3,
                    have >= e.getValue() ? 0xFF55FF55 : 0xFFFF6666);
            y += 18;
        }
        ctx.drawTextWithShadow(textRenderer, "§7G - menu  B - start/stop", left + 200, top + H - 14, 0xFFFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
