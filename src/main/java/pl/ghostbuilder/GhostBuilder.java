package pl.ghostbuilder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class GhostBuilder implements ClientModInitializer {
    private static KeyBinding menuKey;
    private static KeyBinding toggleKey;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of("ghostbuilder", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ghostbuilder.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, category));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ghostbuilder.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.player != null) client.setScreen(new MainScreen());
            }
            while (toggleKey.wasPressed()) Bot.toggle(client);
            Painter.tick(client);
            Bot.tick(client);
            // gizmo z ticka są widoczne do następnego ticka
            if (client.world != null) {
                try (var scope = client.newGizmoScope()) {
                    GhostRenderer.render();
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            Bot.stop();
            Painter.reset();
            Config.save();
        });

        HudElementRegistry.addLast(Identifier.of("ghostbuilder", "hud"), (context, tickCounter) -> Hud.render(context));
    }

    /** Patyk w ręce = różdżka. */
    public static boolean wandActive() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return Config.data.wandEnabled && mc.player != null && mc.world != null
                && mc.currentScreen == null && mc.player.getMainHandStack().isOf(Items.STICK);
    }

    public static void message(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal("§b[GhostBuilder] §f" + text), true);
    }
}
