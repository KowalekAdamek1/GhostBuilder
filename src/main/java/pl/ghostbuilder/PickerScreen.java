package pl.ghostbuilder;

import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Wybór bloku: z ekwipunku albo ze wszystkich. */
public class PickerScreen extends Screen {
    private static final int COLS = 9, ROWS = 5, CELL = 22;
    private static boolean inventoryOnly = true;

    private final Screen parent;
    private String query = "";
    private int page = 0;
    private int left, top;
    private List<Block> blocks = new ArrayList<>();
    private final List<ButtonWidget> cells = new ArrayList<>();

    public PickerScreen(Screen parent) {
        super(Text.literal("Wybierz blok"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        cells.clear();
        left = (width - COLS * CELL) / 2;
        top = (height - ROWS * CELL) / 2;

        TextFieldWidget search = new TextFieldWidget(textRenderer, left, top - 24, 110, 18, Text.literal("Szukaj"));
        search.setPlaceholder(Text.literal("Szukaj..."));
        search.setText(query);
        search.setChangedListener(s -> {
            query = s;
            page = 0;
            refresh();
        });
        addDrawableChild(search);
        addDrawableChild(ButtonWidget.builder(Text.literal(inventoryOnly ? "Z ekwipunku" : "Wszystkie"), b -> {
            inventoryOnly = !inventoryOnly;
            b.setMessage(Text.literal(inventoryOnly ? "Z ekwipunku" : "Wszystkie"));
            page = 0;
            refresh();
        }).dimensions(left + 114, top - 25, COLS * CELL - 114, 20).build());

        for (int i = 0; i < COLS * ROWS; i++) {
            final int index = i;
            ButtonWidget cell = ButtonWidget.builder(Text.empty(), b -> {
                int n = page * COLS * ROWS + index;
                if (n < blocks.size()) {
                    Config.select(blocks.get(n));
                    GhostBuilder.message("Wybrano: §a" + blocks.get(n).getName().getString());
                    close();
                }
            }).dimensions(left + (i % COLS) * CELL, top + (i / COLS) * CELL, CELL - 2, CELL - 2).build();
            cells.add(cell);
            addDrawableChild(cell);
        }
        int by = top + ROWS * CELL + 4;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> turn(-1)).dimensions(left, by, 40, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> turn(1))
                .dimensions(left + COLS * CELL - 42, by, 40, 20).build());
        refresh();
    }

    private int pages() {
        return Math.max(1, (blocks.size() + COLS * ROWS - 1) / (COLS * ROWS));
    }

    private void turn(int dir) {
        page = Math.floorMod(page + dir, pages());
        refresh();
    }

    private void refresh() {
        LinkedHashSet<Block> found = new LinkedHashSet<>();
        if (inventoryOnly) {
            for (int i = 0; i < 36; i++) {
                ItemStack s = client.player.getInventory().getStack(i);
                if (s.getItem() instanceof BlockItem item) found.add(item.getBlock());
            }
        } else {
            Registries.BLOCK.stream()
                    .filter(b -> b.asItem() instanceof BlockItem item && item.getBlock() == b)
                    .forEach(found::add);
        }
        String q = query.toLowerCase(Locale.ROOT).trim();
        blocks = found.stream().filter(b -> q.isEmpty()
                || b.getName().getString().toLowerCase(Locale.ROOT).contains(q)
                || Registries.BLOCK.getId(b).getPath().contains(q)).toList();
        for (int i = 0; i < cells.size(); i++) {
            cells.get(i).visible = page * COLS * ROWS + i < blocks.size();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0) turn(vertical > 0 ? -1 : 1);
        return true;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int w = COLS * CELL;
        ctx.fill(left - 8, top - 44, left + w + 6, top + ROWS * CELL + 30, 0xE0101420);
        ctx.drawStrokedRectangle(left - 8, top - 44, w + 14, ROWS * CELL + 74, 0xFF33DDFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "§lWybierz blok", left + w / 2, top - 38, 0xFFFFFFFF);
        super.render(ctx, mouseX, mouseY, delta);

        String tooltip = null;
        for (int i = 0; i < cells.size(); i++) {
            int n = page * COLS * ROWS + i;
            if (n >= blocks.size()) break;
            int x = left + (i % COLS) * CELL, y = top + (i / COLS) * CELL;
            ctx.drawItem(new ItemStack(blocks.get(n)), x + 2, y + 2);
            if (cells.get(i).isHovered()) tooltip = blocks.get(n).getName().getString();
        }
        String bottom = tooltip != null ? tooltip : "Strona " + (page + 1) + "/" + pages();
        ctx.drawCenteredTextWithShadow(textRenderer, bottom, left + w / 2, top + ROWS * CELL + 10, 0xFFFFFFFF);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
