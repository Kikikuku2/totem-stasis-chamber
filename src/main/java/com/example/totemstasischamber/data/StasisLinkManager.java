package com.example.totemstasischamber.data;

import com.example.totemstasischamber.TotemStasisChamberMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.StorageKey;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public class StasisLinkManager {
    private static StasisLinkManager instance;
    private final List<StasisLink> links = new ArrayList<>();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private File dataFile;

    private StasisLinkManager() {}

    public static StasisLinkManager getInstance() {
        if (instance == null) {
            instance = new StasisLinkManager();
        }
        return instance;
    }

    public void load(MinecraftServer server) {
        links.clear();
        dataFile = new File(server.getSavePath(StorageKey.createRegistryKey(RegistryKey.of(World.WORLD_REGISTRY_KEY, net.minecraft.util.Identifier.of("minecraft", "overworld")))).toFile(), "totemstasischamber_links.json");

        if (!dataFile.exists()) {
            TotemStasisChamberMod.LOGGER.info("No stasis links data file found, starting fresh");
            return;
        }

        try (FileReader reader = new FileReader(dataFile)) {
            Type listType = new TypeToken<List<StasisLink>>(){}.getType();
            List<StasisLink> loaded = gson.fromJson(reader, listType);
            if (loaded != null) {
                links.addAll(loaded);
            }
            TotemStasisChamberMod.LOGGER.info("Loaded {} stasis links from disk", links.size());
        } catch (IOException e) {
            TotemStasisChamberMod.LOGGER.error("Failed to load stasis links", e);
        }
    }

    public void save(MinecraftServer server) {
        if (dataFile == null) {
            dataFile = new File(server.getSavePath(StorageKey.createRegistryKey(RegistryKey.of(World.WORLD_REGISTRY_KEY, net.minecraft.util.Identifier.of("minecraft", "overworld")))).toFile(), "totemstasischamber_links.json");
        }

        try (FileWriter writer = new FileWriter(dataFile)) {
            gson.toJson(links, writer);
            TotemStasisChamberMod.LOGGER.info("Saved {} stasis links to disk", links.size());
        } catch (IOException e) {
            TotemStasisChamberMod.LOGGER.error("Failed to save stasis links", e);
        }
    }

    public void addLink(StasisLink link) {
        // Remove any existing link for same barrel (one totem per barrel)
        links.removeIf(l -> l.getBarrelPos().equals(link.getBarrelPos()) && l.getDimension().equals(link.getDimension()));
        links.add(link);
    }

    public void removeLink(StasisLink link) {
        links.remove(link);
    }

    public List<StasisLink> getAllLinks() {
        return new ArrayList<>(links);
    }

    public List<StasisLink> getLinksForPlayer(UUID playerUuid) {
        return links.stream()
            .filter(l -> l.getPlayerUuid().equals(playerUuid))
            .collect(Collectors.toList());
    }

    public Optional<StasisLink> getLinkForBarrel(BlockPos barrelPos, RegistryKey<World> dimension) {
        return links.stream()
            .filter(l -> l.getBarrelPos().equals(barrelPos) && l.getDimension().equals(dimension))
            .findFirst();
    }

    public void clear() {
        links.clear();
    }
}