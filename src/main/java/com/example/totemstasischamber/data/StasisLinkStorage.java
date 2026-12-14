package com.example.totemstasischamber.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.UUIDUtil;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class StasisLinkStorage {
    private static StasisLinkStorage INSTANCE;
    private final Map<BlockPos, LinkData> links = new ConcurrentHashMap<>();
    private final Map<BlockPos, ItemStack> originalTotems = new ConcurrentHashMap<>();

    private StasisLinkStorage() {}

    public static StasisLinkStorage getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new StasisLinkStorage();
        }
        return INSTANCE;
    }

    public static final String ORIGINAL_TAG = "totemstasischamber:original";
    public static final String LINK_POS_TAG = "totemstasischamber:link_pos";
    public static final String LINK_UUID_TAG = "totemstasischamber:link_uuid";
    public static final String IS_COPY_TAG = "totemstasischamber:is_copy";

    public record LinkData(BlockPos barrelPos, UUID playerUuid, long createdTime) {
        public static final Codec<LinkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("barrel_pos").forGetter(LinkData::barrelPos),
            UUIDUtil.CODEC.fieldOf("player_uuid").forGetter(LinkData::playerUuid),
            Codec.LONG.fieldOf("created_time").forGetter(LinkData::createdTime)
        ).apply(instance, LinkData::new));
    }

    public void createLink(BlockPos barrelPos, UUID playerUuid, ItemStack originalTotem) {
        LinkData link = new LinkData(barrelPos, playerUuid, System.currentTimeMillis());
        links.put(barrelPos, link);
        // Store a copy of the original totem for verification
        originalTotems.put(barrelPos, originalTotem.copy());
        markAsOriginal(originalTotem, barrelPos);
    }

    public LinkData getLink(BlockPos barrelPos) {
        return links.get(barrelPos);
    }

    public boolean hasLink(BlockPos barrelPos) {
        return links.containsKey(barrelPos);
    }

    public void removeLink(BlockPos barrelPos) {
        links.remove(barrelPos);
        originalTotems.remove(barrelPos);
    }

    public void markAsOriginal(ItemStack stack, BlockPos barrelPos) {
        NbtCompound tag = stack.getOrCreateNbt();
        tag.putBoolean(ORIGINAL_TAG, true);
        tag.putLong(LINK_POS_TAG, barrelPos.asLong());
    }

    public void markAsCopy(ItemStack stack, BlockPos barrelPos) {
        NbtCompound tag = stack.getOrCreateNbt();
        tag.putBoolean(IS_COPY_TAG, true);
        tag.putLong(LINK_POS_TAG, barrelPos.asLong());
    }

    public boolean isOriginalTotem(ItemStack stack, LinkData link) {
        NbtCompound tag = stack.getNbt();
        if (tag == null) return false;
        if (!tag.getBoolean(ORIGINAL_TAG)) return false;
        long storedPos = tag.getLong(LINK_POS_TAG);
        return storedPos == link.barrelPos().asLong();
    }

    public boolean isCopy(ItemStack stack) {
        NbtCompound tag = stack.getNbt();
        if (tag == null) return false;
        return tag.getBoolean(IS_COPY_TAG);
    }

    public Optional<BlockPos> getLinkPosFromCopy(ItemStack stack) {
        NbtCompound tag = stack.getNbt();
        if (tag == null || !tag.contains(LINK_POS_TAG)) return Optional.empty();
        return Optional.of(BlockPos.fromLong(tag.getLong(LINK_POS_TAG)));
    }

    public void clear() {
        links.clear();
        originalTotems.clear();
    }

    // Persistent state for saving/loading
    public static class State extends PersistentState {
        private final Map<BlockPos, LinkData> savedLinks = new HashMap<>();

        @Override
        public NbtCompound writeNbt(NbtCompound nbt) {
            NbtList list = new NbtList();
            for (Map.Entry<BlockPos, LinkData> entry : savedLinks.entrySet()) {
                NbtCompound compound = new NbtCompound();
                compound.put("barrel_pos", entry.getKey().toNbt());
                compound.put("link_data", LinkData.CODEC.encodeStart(NbtOps.INSTANCE, entry.getValue()).getOrThrow());
                list.add(compound);
            }
            nbt.put("links", list);
            return nbt;
        }

        public static State createFromNbt(NbtCompound nbt) {
            State state = new State();
            NbtList list = nbt.getList("links", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < list.size(); i++) {
                NbtCompound compound = list.getCompound(i);
                BlockPos pos = BlockPos.fromNbt(compound.getCompound("barrel_pos"));
                LinkData link = LinkData.CODEC.parse(NbtOps.INSTANCE, compound.get("link_data")).getOrThrow();
                state.savedLinks.put(pos, link);
            }
            return state;
        }
    }

    public static StasisLinkStorage getOrCreate(World world) {
        StasisLinkStorage storage = getInstance();
        if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            PersistentStateManager manager = serverWorld.getPersistentStateManager();
            State state = manager.getOrCreate(() -> State.createFromNbt(new NbtCompound()), MOD_ID);
            // Restore links from saved state
            for (Map.Entry<BlockPos, LinkData> entry : state.savedLinks.entrySet()) {
                storage.links.put(entry.getKey(), entry.getValue());
            }
        }
        return storage;
    }

    public void save(World world) {
        if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            PersistentStateManager manager = serverWorld.getPersistentStateManager();
            State state = new State();
            state.savedLinks.putAll(links);
            manager.set(state);
        }
    }

    public static final String MOD_ID = "totemstasischamber";
}