package com.example.utilitypack.party;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Every party on the server. Saved with the world, so parties survive leaving, rejoining and restarts. */
public class PartyData extends SavedData {
    public static final class Party {
        public String name;
        public UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();

        Party(String name, UUID leader) {
            this.name = name;
            this.leader = leader;
        }
    }

    public final Map<String, Party> parties = new LinkedHashMap<>();
    /** Last known names, so offline members still show up properly. */
    public final Map<UUID, String> names = new LinkedHashMap<>();

    public static PartyData get(MinecraftServer s) {
        return s.overworld().getDataStorage().computeIfAbsent(PartyData::load, PartyData::new, "utilitypack_parties");
    }

    public Party partyOf(UUID id) {
        for (Party p : parties.values()) if (p.members.contains(id)) return p;
        return null;
    }

    public Party find(String name) {
        for (Party p : parties.values()) if (p.name.equalsIgnoreCase(name)) return p;
        return null;
    }

    public Party create(String name, UUID leader) {
        Party p = new Party(name, leader);
        p.members.add(leader);
        parties.put(name.toLowerCase(), p);
        setDirty();
        return p;
    }

    /** Take someone out of their party. A leader leaving hands it to the next member; an empty party is gone. */
    public void remove(UUID id) {
        Party p = partyOf(id);
        if (p == null) return;
        p.members.remove(id);
        if (p.members.isEmpty()) parties.remove(p.name.toLowerCase());
        else if (id.equals(p.leader)) p.leader = p.members.iterator().next();
        setDirty();
    }

    public String name(UUID id) {
        return names.getOrDefault(id, id.toString().substring(0, 8));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Party p : parties.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("name", p.name);
            t.putUUID("leader", p.leader);
            ListTag m = new ListTag();
            for (UUID id : p.members) {
                CompoundTag e = new CompoundTag();
                e.putUUID("id", id);
                m.add(e);
            }
            t.put("members", m);
            list.add(t);
        }
        tag.put("parties", list);
        CompoundTag n = new CompoundTag();
        names.forEach((id, s) -> n.putString(id.toString(), s));
        tag.put("names", n);
        return tag;
    }

    public static PartyData load(CompoundTag tag) {
        PartyData d = new PartyData();
        for (Tag x : tag.getList("parties", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            Party p = new Party(t.getString("name"), t.getUUID("leader"));
            for (Tag y : t.getList("members", Tag.TAG_COMPOUND)) p.members.add(((CompoundTag) y).getUUID("id"));
            if (!p.members.isEmpty()) d.parties.put(p.name.toLowerCase(), p);
        }
        CompoundTag n = tag.getCompound("names");
        for (String k : n.getAllKeys()) {
            try {
                d.names.put(UUID.fromString(k), n.getString(k));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return d;
    }

    public java.util.List<Party> all() {
        return new ArrayList<>(parties.values());
    }
}
