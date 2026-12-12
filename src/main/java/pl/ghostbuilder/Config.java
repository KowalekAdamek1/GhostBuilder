package pl.ghostbuilder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ustawienia i ghost bloki (osobno dla każdego świata/serwera i wymiaru). */
public final class Config {
    public static class Data {
        public boolean wandEnabled = true;
        public boolean sneak = true;
        public boolean renderGhosts = true;
        public boolean hud = true;
        public int placeDelay = 6;       // ticki między blokami
        public int rotationSpeed = 20;   // stopnie na tick
        public int paintRange = 32;
        public String block = "minecraft:stone";
        public Map<String, Map<String, String>> worlds = new HashMap<>();
    }

    public static Data data = new Data();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ghostbuilder.json");
    }

    public static void load() {
        try {
            if (Files.exists(file())) {
                Data loaded = GSON.fromJson(Files.readString(file()), Data.class);
                if (loaded != null) data = loaded;
                if (data.worlds == null) data.worlds = new HashMap<>();
            }
        } catch (Exception e) {
            System.err.println("[GhostBuilder] Nie można wczytać konfiguracji: " + e);
        }
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(data));
        } catch (IOException e) {
            System.err.println("[GhostBuilder] Nie można zapisać konfiguracji: " + e);
        }
    }

    private static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String name = "unknown";
        if (mc.getCurrentServerEntry() != null) name = mc.getCurrentServerEntry().address;
        else if (mc.getServer() != null) name = mc.getServer().getSaveProperties().getLevelName();
        String dim = mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
        return name + "|" + dim;
    }

    private static final Map<BlockPos, Block> ghosts = new LinkedHashMap<>();
    private static String loadedKey = "";

    /** Ghost bloki aktualnego świata. */
    public static Map<BlockPos, Block> ghosts() {
        String key = worldKey();
        if (!key.equals(loadedKey)) {
            loadedKey = key;
            ghosts.clear();
            Map<String, String> saved = data.worlds.get(key);
            if (saved != null) {
                saved.forEach((pos, id) -> {
                    String[] p = pos.split(",");
                    ghosts.put(new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])),
                            Registries.BLOCK.get(Identifier.of(id)));
                });
            }
        }
        return ghosts;
    }

    public static void saveGhosts() {
        Map<String, String> out = new LinkedHashMap<>();
        ghosts().forEach((pos, block) -> out.put(pos.getX() + "," + pos.getY() + "," + pos.getZ(),
                Registries.BLOCK.getId(block).toString()));
        data.worlds.put(loadedKey, out);
        save();
    }

    public static Block selected() {
        return Registries.BLOCK.get(Identifier.of(data.block));
    }

    public static void select(Block block) {
        data.block = Registries.BLOCK.getId(block).toString();
        save();
    }
}
