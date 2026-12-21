package com.example.utilitypack.roaring;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModBlocks;
import com.example.utilitypack.registry.ModEntities;
import com.example.utilitypack.registry.ModItems;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Roaring: a secret Usurper gathers three items, wakes the Fountain of Darkness, and the world
 * goes through four stages while the survivors fight to stop it. Ends with either
 * THE AGE OF DARKNESS (the bar reaches 100%) or THE LAST LIGHT (the transformed Usurper is beaten).
 */
public class Roaring {
    /** About 45 minutes from 0 to 100% if nobody pushes back (and the Usurper is online). */
    public static final float PER_TICK = 100f / 54000f;
    public static final DustParticleOptions DARK = new DustParticleOptions(new Vector3f(0.12f, 0.02f, 0.16f), 1.6f);
    public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.85f, 0.08f, 0.2f), 1.3f);
    public static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.55f, 0.15f, 0.9f), 1.3f);

    private static final UUID HP_ID = UUID.fromString("6c7d2a1e-3b9f-4e57-8b11-0a2b3c4d5e61");
    private static final UUID ARMOR_ID = UUID.fromString("6c7d2a1e-3b9f-4e57-8b11-0a2b3c4d5e62");
    private static final UUID ATTACK_ID = UUID.fromString("6c7d2a1e-3b9f-4e57-8b11-0a2b3c4d5e63");
    private static final UUID KB_ID = UUID.fromString("6c7d2a1e-3b9f-4e57-8b11-0a2b3c4d5e64");

    private static ServerBossEvent progressBar, usurperBar;
    /** The credits songs: 53.4 s and 58.4 s, plus a little room either side. */
    public static final int CREDITS_DARK_TICKS = 1110, CREDITS_LIGHT_TICKS = 1210;
    private static final Map<UUID, Long> FOUNTAIN_HITS = new HashMap<>();
    private static final Map<UUID, UUID> OFFERS = new HashMap<>(); // player -> who offered (just for the log)
    private static final Map<UUID, Map<Integer, Long>> COOLDOWNS = new HashMap<>();
    private static int lastStage;
    /** Dev tool: freeze the Roaring's clock. */
    public static boolean paused;

    // ------------------------------------------------------------------ helpers

    public static RoaringData data(MinecraftServer s) {
        return RoaringData.get(s);
    }

    public static boolean isUsurper(Player p) {
        if (p.level().isClientSide() || p.getServer() == null) return false;
        RoaringData d = data(p.getServer());
        return d.usurper != null && d.usurper.equals(p.getUUID()) && d.phase != RoaringData.Phase.NONE;
    }

    /** Revealed = everyone knows (the Roaring is on, an ending is playing, or it won). */
    public static boolean revealedUsurper(Player p) {
        if (!isUsurper(p)) return false;
        RoaringData.Phase ph = data(p.getServer()).phase;
        return ph == RoaringData.Phase.ACTIVE || ph == RoaringData.Phase.ENDING || ph == RoaringData.Phase.CORRUPTED;
    }

    public static ServerPlayer usurperPlayer(MinecraftServer s) {
        RoaringData d = data(s);
        return d.usurper == null ? null : s.getPlayerList().getPlayer(d.usurper);
    }

    public static ServerLevel fountainLevel(MinecraftServer s) {
        RoaringData d = data(s);
        if (d.fountainDim == null) return null;
        return s.getLevel(ResourceKey.create(Registries.DIMENSION, d.fountainDim));
    }

    private static void title(ServerPlayer p, Component title, Component sub, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub == null ? Component.empty() : sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    private static void titleAll(MinecraftServer s, Component title, Component sub, int stay) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) title(p, title, sub, 10, stay, 20);
    }

    private static void chatAll(MinecraftServer s, Component c) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) p.sendSystemMessage(c);
    }

    public static void sync(MinecraftServer s) {
        Net.RoaringState st = state(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Net.toPlayer(p, st);
    }

    private static Net.RoaringState state(MinecraftServer s) {
        RoaringData d = data(s);
        // the secret stays secret: before the reveal clients only hear "nothing is happening"
        boolean hidden = d.phase == RoaringData.Phase.NONE || d.phase == RoaringData.Phase.SECRET;
        int flags = 0;
        if (d.transformed) flags |= 1;
        if (d.titans) flags |= 2;
        if (d.phase == RoaringData.Phase.ENDING && d.ending == 1) flags |= 4;
        if (d.phase == RoaringData.Phase.ENDING && d.ending == 2) flags |= 8;
        if (d.phase == RoaringData.Phase.CORRUPTED) flags |= 16;
        return new Net.RoaringState((byte) (hidden ? 0 : d.stage() == 0 && d.phase == RoaringData.Phase.CORRUPTED ? 4 : d.stage()),
                hidden ? 0 : d.progress, hidden || d.usurper == null ? "" : d.usurper.toString(), hidden ? 0 : flags,
                hidden || d.fountain == null ? 0L : d.fountain.asLong(), d.phase == RoaringData.Phase.ENDING ? d.endingTick : 0);
    }

    private static void cine(MinecraftServer s, byte kind, int ticks, String text) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) Net.toPlayer(p, new Net.RoaringCine(kind, ticks, text));
    }

    // ------------------------------------------------------------------ choosing the Usurper

    public static void offer(ServerPlayer target, ServerPlayer by) {
        OFFERS.put(target.getUUID(), by == null ? null : by.getUUID());
        Net.toPlayer(target, new Net.RoaringOffer());
    }

    public static void answer(ServerPlayer p, boolean accept) {
        if (!OFFERS.containsKey(p.getUUID())) return; // nobody offered: ignore
        OFFERS.remove(p.getUUID());
        RoaringData d = data(p.server);
        if (!accept) {
            UtilityPack.LOGGER.info("{} declined the Usurper role", p.getGameProfile().getName());
            for (ServerPlayer op : p.server.getPlayerList().getPlayers()) {
                if (op.hasPermissions(2) && op != p) op.sendSystemMessage(Component.literal("[Roaring] " + p.getGameProfile().getName() + " declined.").withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
        }
        if (d.phase != RoaringData.Phase.NONE) {
            p.sendSystemMessage(Component.literal("Someone else already took that role.").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        d.phase = RoaringData.Phase.SECRET;
        d.usurper = p.getUUID();
        d.usurperName = p.getGameProfile().getName();
        d.setDirty();
        UtilityPack.LOGGER.info("{} accepted the Usurper role", d.usurperName);
        for (ServerPlayer op : p.server.getPlayerList().getPlayers()) {
            if (op.hasPermissions(2) && op != p) op.sendSystemMessage(Component.literal("[Roaring] " + d.usurperName + " accepted.").withStyle(ChatFormatting.DARK_GRAY));
        }
        objectives(p);
        give(p, guide());
    }

    private static final String[] GUIDE = {
            "You said yes.\n\nGood. I knew you would.\n\nKeep this close and keep it hidden. They must never read it. Lose it, and I will simply write it again.",
            "§4THE GIFTS§r\n\nBring three things to my Fountain:\n\n§8-§r A Shadow Crystal. Echo shards, crying obsidian, amethyst. Shape it yourself.\n§8-§r The Key. It is somewhere in this world. Even I cannot see where.",
            "§8-§r The Sovereign's Ember. The First Sovereign carries it in his chest. Help them kill him. Smile while you do it.\n\nThen find my Fountain, and touch the water.",
            "§4THE SIGNS§r\n\nThe moment you touch it, they will know your name. Do not run.\n\nThe Roaring only grows while you walk this world. Leave, and it waits for you.",
            "Every creature of mine they slay pushes it back. Every blow against my Fountain cracks it. Guard it.\n\n§4THE DARKNESS§r\nAt the second stage I give you hands:\n§5[J]§r Dark Pulse\n§5[K]§r Rift Step",
            "§4THE ROARING§r\n\nAt the third stage you become what you truly are.\n\n§5[N]§r Titan's Grasp\n§5[U]§r World Corruption\n§5[Y]§r Summon\n\nMy Herald will stand at the Fountain.",
            "§4THE TITANS§r\n\nAt the fourth stage they arrive. Then you only have to last.\n\nIf they break your true form, it is over for you. If the sky fills, it is over for them.",
            "One warning.\n\nIf one of them is willing to give everything, truly everything, in one last ride...\n\nI cannot promise what happens next.\n\nDo not let them.",
            "§4AFTER§r\n\nIf you win, the world stays ours.\n\nIf you ever regret it, return to my Fountain wearing your horns, kneel, and touch the water.\n\nI will listen. Once."
    };

    /** The Usurper's book: the darkness explaining, in its own voice, how this goes. */
    public static ItemStack guide() {
        ItemStack b = new ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        CompoundTag t = b.getOrCreateTag();
        t.putString("title", "What the Dark Remembers");
        t.putString("author", "???");
        t.putInt("generation", 3); // "Tattered": it can't be copied
        net.minecraft.nbt.ListTag pages = new net.minecraft.nbt.ListTag();
        for (String page : GUIDE) pages.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(page))));
        t.put("pages", pages);
        return b;
    }

    /** The Usurper's private to-do list. */
    public static void objectives(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("Only you can see this. You are the Usurper.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        p.sendSystemMessage(Component.literal("To begin the Roaring, bring these to the Fountain of Darkness:").withStyle(ChatFormatting.GRAY));
        line(p, ModItems.SHADOW_CRYSTAL.get(), "Shadow Crystal", "crafted from echo shards, crying obsidian and amethyst");
        line(p, ModItems.ROARING_KEY.get(), "The Key", "hidden somewhere in this world");
        line(p, ModItems.SOVEREIGN_EMBER.get(), "Sovereign's Ember", "left behind by the First Sovereign when he falls");
        p.sendSystemMessage(Component.literal("  The Fountain itself is hidden. Find it, and use it.").withStyle(ChatFormatting.DARK_GRAY));
        p.sendSystemMessage(Component.literal("Help the others. Smile. Don't let them see.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    private static void line(ServerPlayer p, Item item, String name, String hint) {
        boolean has = p.getInventory().contains(new ItemStack(item));
        p.sendSystemMessage(Component.literal(has ? "  \u2714 " : "  \u2718 ").withStyle(has ? ChatFormatting.GREEN : ChatFormatting.RED)
                .append(Component.literal(name).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" - " + hint).withStyle(ChatFormatting.DARK_GRAY)));
    }

    // ------------------------------------------------------------------ the Fountain

    /** Someone used the Fountain of Darkness. */
    public static void useFountain(ServerPlayer p, ServerLevel l, BlockPos pos) {
        RoaringData d = data(p.server);
        if (d.phase == RoaringData.Phase.CORRUPTED && isUsurper(p)) {
            boolean horns = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(ModItems.USURPER_HORNS.get());
            if (!horns || !p.isShiftKeyDown()) {
                p.displayClientMessage(Component.literal(horns ? "Kneel, if you mean it." : "Come back wearing your horns.")
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), true);
                return;
            }
            if (revertT < 0) {
                revertT = 0;
                revertAt = pos;
                revertLevel = l;
            }
            return;
        }
        if (d.phase != RoaringData.Phase.SECRET || !isUsurper(p)) {
            p.displayClientMessage(Component.literal("The water is still and black.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
            return;
        }
        Item[] need = {ModItems.SHADOW_CRYSTAL.get(), ModItems.ROARING_KEY.get(), ModItems.SOVEREIGN_EMBER.get()};
        for (Item i : need) {
            if (!p.getInventory().contains(new ItemStack(i))) {
                p.displayClientMessage(Component.literal("The Fountain wants more than you have.").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), true);
                objectives(p);
                return;
            }
        }
        for (Item i : need) {
            for (int s = 0; s < p.getInventory().getContainerSize(); s++) {
                if (p.getInventory().getItem(s).is(i)) {
                    p.getInventory().getItem(s).shrink(1);
                    break;
                }
            }
        }
        reveal(p, l, pos);
    }

    private static void reveal(ServerPlayer u, ServerLevel l, BlockPos pos) {
        MinecraftServer s = u.server;
        RoaringData d = data(s);
        d.phase = RoaringData.Phase.ACTIVE;
        d.fountain = pos.immutable();
        d.fountainDim = l.dimension().location();
        d.progress = 0;
        d.setDirty();
        lastStage = 1;
        // the Usurper stands frozen while the Fountain answers
        u.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 10, false, false, false));
        u.addEffect(new MobEffectInstance(MobEffects.JUMP, 120, 250, false, false, false));
        u.refreshDisplayName();
        Vec3 c = Vec3.atCenterOf(pos);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 200, 1.5, 2, 1.5, 0.4);
        l.sendParticles(DARK, u.getX(), u.getY() + 1, u.getZ(), 120, 0.6, 1.2, 0.6, 0);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3f, 0.5f);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) p.playNotifySound(ModSounds.USURPER_REVEAL.get(), SoundSource.MASTER, 1f, 1f);
        cine(s, Net.RoaringCine.REVEAL, 140, d.usurperName);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p == u) {
                title(p, Component.literal("THE ROARING BEGINS").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        Component.literal("Protect the Fountain. Let it grow.").withStyle(ChatFormatting.GRAY), 10, 80, 20);
            } else {
                title(p, Component.literal("BETRAYED").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                        Component.literal(d.usurperName + " was the Usurper all along.").withStyle(ChatFormatting.GRAY), 10, 80, 20);
            }
        }
        chatAll(s, Component.literal("\u2620 " + d.usurperName + " has woken the Fountain of Darkness. The Roaring has started.")
                .withStyle(ChatFormatting.DARK_RED));
        chatAll(s, Component.literal("Hit the Fountain and destroy what comes out of it to hold it back. Beat the Usurper once they transform.")
                .withStyle(ChatFormatting.GRAY));
        ensureBars(s);
        sync(s);
    }

    /** Survivors chip away at the Roaring by hitting the Fountain. */
    @SubscribeEvent
    public void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(ModBlocks.FOUNTAIN_OF_DARKNESS.get())) return;
        RoaringData d = data(p.server);
        if (d.phase != RoaringData.Phase.ACTIVE || isUsurper(p)) return;
        long now = p.level().getGameTime();
        Long last = FOUNTAIN_HITS.get(p.getUUID());
        if (last != null && now - last < 12) return;
        FOUNTAIN_HITS.put(p.getUUID(), now);
        pushBack(p.server, 0.4f);
        ServerLevel l = p.serverLevel();
        Vec3 c = Vec3.atCenterOf(event.getPos());
        l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.6, c.z, 6, 0.4, 0.3, 0.4, 0.05);
        l.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.2f, 0.5f);
    }

    public static void pushBack(MinecraftServer s, float amount) {
        RoaringData d = data(s);
        if (d.phase != RoaringData.Phase.ACTIVE) return;
        d.progress = Math.max(0, d.progress - amount);
        d.setDirty();
    }

    // ------------------------------------------------------------------ ticking

    /** Promise this player the credits disc once the song has played out (kept with the player, so logging out doesn't lose it). */
    private static void creditsDisc(ServerPlayer p, String item, int ticks) {
        CompoundTag t = p.getPersistentData();
        t.putString("utilitypack_credits_disc", item);
        t.putLong("utilitypack_credits_at", p.server.overworld().getGameTime() + ticks);
    }

    private static void deliverDiscs(MinecraftServer s) {
        long now = s.overworld().getGameTime();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            CompoundTag t = p.getPersistentData();
            if (!t.contains("utilitypack_credits_disc") || now < t.getLong("utilitypack_credits_at")) continue;
            Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation(UtilityPack.MODID, t.getString("utilitypack_credits_disc")));
            t.remove("utilitypack_credits_disc");
            t.remove("utilitypack_credits_at");
            if (item == null) continue;
            give(p, new ItemStack(item));
            p.sendSystemMessage(Component.literal("The credits ended. A music disc was left with you.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer s = event.getServer();
        if (s.overworld().getGameTime() % 20 == 0) deliverDiscs(s);
        RoaringData d = data(s);
        long now = s.overworld().getGameTime();
        switch (d.phase) {
            case ACTIVE -> tickActive(s, d, now);
            case ENDING -> tickEnding(s, d);
            case CORRUPTED -> {
                if (now % 40 == 0) sync(s);
                if (revertT >= 0) tickRevert(s, d);
            }
            default -> {
                if (progressBar != null) removeBars();
            }
        }
    }

    private static void tickActive(MinecraftServer s, RoaringData d, long now) {
        ServerPlayer u = usurperPlayer(s);
        if (u != null && !paused && rideHero == null) { // the clock only runs with the Usurper around (and when a dev hasn't frozen it)
            d.progress = Math.min(100f, d.progress + PER_TICK);
            d.setDirty();
        }
        int stage = d.stage();
        if (stage != lastStage) {
            enterStage(s, d, stage, u);
            lastStage = stage;
        }
        if (d.progress >= 100f) {
            startEnding(s, d, 1);
            return;
        }
        // keep the transformed Usurper transformed (relogs, deaths before stage 3 etc.)
        if (crackedFor > 0) crackedFor--;
        if (u != null && d.transformed && now % 20 == 0) {
            applyForm(u, true);
            if (crackedFor > 0) { // the hero's punch broke the armor for a while
                modifier(u, Attributes.ARMOR, ARMOR_ID, "Usurper", 10, false);
                modifier(u, Attributes.KNOCKBACK_RESISTANCE, KB_ID, "Usurper", 0.6, false);
            }
        }

        ServerLevel fl = fountainLevel(s);
        if (fl != null && d.fountain != null && now % 4 == 0 && fl.isLoaded(d.fountain)) fountainFx(fl, d, now);

        if (now % 20 == 0) {
            updateBars(s, d, u);
            sync(s);
        }
        if (now % 100 == 0) {
            glowMobs(s, stage);
            spawnEnemies(s, d, stage, u);
        }
        // the distant roar
        if (now % 20 == 0 && s.overworld().random.nextInt(stage >= 3 ? 25 : 60) == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                p.playNotifySound(s.overworld().random.nextBoolean() ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.RAVAGER_ROAR,
                        SoundSource.AMBIENT, stage >= 3 ? 0.6f : 0.25f, 0.4f + s.overworld().random.nextFloat() * 0.15f);
            }
        }
    }

    private static void enterStage(MinecraftServer s, RoaringData d, int stage, ServerPlayer u) {
        String[] names = {"", "STAGE 1 - THE SIGNS", "STAGE 2 - THE DARKNESS", "STAGE 3 - THE ROARING", "STAGE 4 - THE TITANS"};
        String[] subs = {"", "Something is waking.", "The sky is turning.", "The Usurper reveals their true form.", "They have arrived."};
        if (stage > lastStage) {
            titleAll(s, Component.literal(names[stage]).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal(subs[stage]).withStyle(ChatFormatting.GRAY), 60);
            for (ServerPlayer p : s.getPlayerList().getPlayers())
                p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.AMBIENT, 0.8f, 0.35f);
        }
        if (stage == 2 && u != null && stage > lastStage)
            u.sendSystemMessage(Component.literal("New powers: Dark Pulse [J], Rift Step [K].").withStyle(ChatFormatting.DARK_PURPLE));
        if (stage >= 3 && !d.transformed) {
            d.transformed = true;
            d.setDirty();
            if (u != null) {
                applyForm(u, true);
                u.setHealth(u.getMaxHealth());
                ServerLevel l = u.serverLevel();
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, u.getX(), u.getY() + 1, u.getZ(), 1, 0, 0, 0, 0);
                l.sendParticles(DARK, u.getX(), u.getY() + 1, u.getZ(), 200, 1, 1.5, 1, 0);
                l.playSound(null, u.getX(), u.getY(), u.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 3f, 0.6f);
                u.sendSystemMessage(Component.literal("Your true form. New powers: Titan's Grasp [N], World Corruption [U], Summon [Y].")
                        .withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
        if (stage >= 3 && !d.heraldSpawned) {
            ServerLevel fl = fountainLevel(s);
            if (fl != null && d.fountain != null) {
                RoaringMob h = ModEntities.TITANS_HERALD.get().create(fl);
                if (h != null) {
                    h.moveTo(d.fountain.getX() + 3.5, d.fountain.getY() + 1, d.fountain.getZ() + 0.5, 0, 0);
                    fl.addFreshEntity(h);
                    d.heraldSpawned = true;
                    d.setDirty();
                    chatAll(s, Component.literal("The Titan's Herald guards the Fountain.").withStyle(ChatFormatting.DARK_PURPLE));
                }
            }
        }
        if (stage >= 4 && !d.titans) {
            d.titans = true;
            d.setDirty();
            chatAll(s, Component.literal("The Titans have arrived.").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            for (ServerPlayer p : s.getPlayerList().getPlayers()) p.playNotifySound(ModSounds.TITAN_ARRIVAL.get(), SoundSource.HOSTILE, 1f, 1f);
        }
        sync(s);
    }

    private static void fountainFx(ServerLevel l, RoaringData d, long now) {
        Vec3 c = Vec3.atCenterOf(d.fountain);
        int stage = d.stage();
        // dark cracks spreading over the ground around it
        double r = 2 + stage * 1.5;
        for (int i = 0; i < 3 + stage; i++) {
            double a = l.random.nextDouble() * Math.PI * 2, rr = l.random.nextDouble() * r;
            l.sendParticles(DARK, c.x + Math.cos(a) * rr, d.fountain.getY() + 0.05, c.z + Math.sin(a) * rr, 1, 0, 0, 0, 0);
        }
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 0.8, c.z, 2 + stage, 0.3, 0.5, 0.3, 0.05);
        if (stage >= 3 && now % 8 == 0) l.sendParticles(RED, c.x, c.y + 1.5, c.z, 6, 0.2, 2.5, 0.2, 0);
    }

    private static void glowMobs(MinecraftServer s, int stage) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40), x -> x instanceof Enemy)) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, true, false, false));
                if (stage >= 2 && p.getRandom().nextInt(4) == 0)
                    p.serverLevel().sendParticles(DARK, m.getX(), m.getY(0.5), m.getZ(), 4, 0.3, 0.4, 0.3, 0);
            }
        }
    }

    private static void spawnEnemies(MinecraftServer s, RoaringData d, int stage, ServerPlayer u) {
        if (stage < 2) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p == u || p.isSpectator() || p.isCreative()) continue;
            ServerLevel l = p.serverLevel();
            int near = l.getEntitiesOfClass(RoaringMob.class, p.getBoundingBox().inflate(48)).size();
            int cap = stage == 2 ? 6 : stage == 3 ? 12 : 18;
            if (near >= cap) continue;
            int husks = stage == 2 ? 1 : stage == 3 ? 2 : 3;
            for (int i = 0; i < husks; i++) spawnNear(l, p, ModEntities.DARKNER_HUSK.get().create(l), false);
            if (stage >= 3 && l.random.nextInt(stage == 4 ? 1 : 2) == 0) spawnNear(l, p, ModEntities.ROARING_WING.get().create(l), true);
        }
    }

    public static void spawnNear(ServerLevel l, LivingEntity around, Mob m, boolean air) {
        if (m == null) return;
        for (int t = 0; t < 10; t++) {
            double a = l.random.nextDouble() * Math.PI * 2, r = 14 + l.random.nextDouble() * 14;
            int x = (int) Math.floor(around.getX() + Math.cos(a) * r), z = (int) Math.floor(around.getZ() + Math.sin(a) * r);
            if (!l.hasChunk(x >> 4, z >> 4)) continue;
            int y = l.dimensionType().hasCeiling() ? (int) around.getY() : l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - around.getY()) > 16) continue;
            if (air) y += 10 + l.random.nextInt(6);
            m.moveTo(x + 0.5, y, z + 0.5, l.random.nextFloat() * 360, 0);
            if (!l.noCollision(m)) continue;
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null, null);
            l.addFreshEntity(m);
            l.sendParticles(DARK, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.8, 0.3, 0);
            return;
        }
    }

    // ------------------------------------------------------------------ the Usurper's form

    private static void modifier(LivingEntity e, Attribute a, UUID id, String name, double v, boolean on) {
        AttributeInstance inst = e.getAttribute(a);
        if (inst == null) return;
        boolean has = inst.getModifier(id) != null;
        if (on && !has) inst.addTransientModifier(new AttributeModifier(id, name, v, AttributeModifier.Operation.ADDITION));
        if (!on && has) inst.removeModifier(id);
    }

    public static void applyForm(ServerPlayer u, boolean on) {
        modifier(u, Attributes.MAX_HEALTH, HP_ID, "Usurper", 60, on);
        modifier(u, Attributes.ARMOR, ARMOR_ID, "Usurper", 10, on);
        modifier(u, Attributes.ATTACK_DAMAGE, ATTACK_ID, "Usurper", 4, on);
        modifier(u, Attributes.KNOCKBACK_RESISTANCE, KB_ID, "Usurper", 0.6, on);
        if (!on && u.getHealth() > u.getMaxHealth()) u.setHealth(u.getMaxHealth());
    }

    // ------------------------------------------------------------------ boss bars

    private static void ensureBars(MinecraftServer s) {
        if (progressBar == null) {
            progressBar = new ServerBossEvent(Component.literal("THE ROARING").withStyle(ChatFormatting.DARK_PURPLE),
                    BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_20);
            progressBar.setDarkenScreen(false);
        }
        if (usurperBar == null) {
            usurperBar = new ServerBossEvent(Component.literal("THE USURPER").withStyle(ChatFormatting.DARK_RED),
                    BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
            usurperBar.setDarkenScreen(true);
        }
    }

    private static void updateBars(MinecraftServer s, RoaringData d, ServerPlayer u) {
        ensureBars(s);
        progressBar.setProgress(Math.min(1f, d.progress / 100f));
        progressBar.setName(Component.literal("THE ROARING  " + (int) d.progress + "%").withStyle(ChatFormatting.DARK_PURPLE));
        usurperBar.setVisible(d.transformed && u != null);
        if (u != null) usurperBar.setProgress(Math.max(0, Math.min(1, u.getHealth() / u.getMaxHealth())));
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            progressBar.addPlayer(p);
            usurperBar.addPlayer(p);
        }
    }

    private static void removeBars() {
        if (progressBar != null) progressBar.removeAllPlayers();
        if (usurperBar != null) usurperBar.removeAllPlayers();
        progressBar = null;
        usurperBar = null;
    }

    // ------------------------------------------------------------------ death of the Usurper

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) {
            // survivors slow the Roaring by killing what it sends
            if (event.getSource().getEntity() instanceof ServerPlayer killer && !isUsurper(killer)) {
                if (event.getEntity() instanceof RoaringMob m) pushBack(killer.server, m.isHerald() ? 8f : 0.25f);
                else if (event.getEntity() instanceof RoaringWing) pushBack(killer.server, 0.5f);
            }
            return;
        }
        RoaringData d = data(p.server);
        if (!isUsurper(p)) return;
        if (d.phase == RoaringData.Phase.ACTIVE && d.transformed) {
            // the transformed Usurper doesn't die: they're beaten
            event.setCanceled(true);
            p.setHealth(1f);
            startEnding(p.server, d, 2);
        } else if (d.phase == RoaringData.Phase.ENDING) {
            event.setCanceled(true);
            p.setHealth(1f);
        }
    }

    // ------------------------------------------------------------------ endings

    private static void startEnding(MinecraftServer s, RoaringData d, int which) {
        d.phase = RoaringData.Phase.ENDING;
        d.ending = which;
        d.endingTick = 0;
        d.setDirty();
        if (which == 1) d.progress = 100;
        sync(s);
    }

    private static void tickEnding(MinecraftServer s, RoaringData d) {
        int t = d.endingTick++;
        d.setDirty();
        ServerPlayer u = usurperPlayer(s);
        if (t % 10 == 0) sync(s);
        if (d.ending == 1) usurperWins(s, d, u, t);
        else survivorsWin(s, d, u, t);
    }

    private static Component line(String s, ChatFormatting... f) {
        return Component.literal(s).withStyle(f);
    }

    private static void usurperWins(MinecraftServer s, RoaringData d, ServerPlayer u, int t) {
        ServerLevel fl = fountainLevel(s);
        Vec3 fc = d.fountain == null ? null : Vec3.atCenterOf(d.fountain);
        if (t > 100000) t = 999; // interrupted by a restart: skip to the end
        if (t == 0) {
            cine(s, Net.RoaringCine.MUSIC_STOP, 0, "");
            cine(s, Net.RoaringCine.FOCUS, 120, d.usurper == null ? "" : d.usurper.toString());
            chatAll(s, line("There is no stopping it now.", ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
            titleAll(s, Component.empty(), line("There is no stopping it now.", ChatFormatting.DARK_RED), 60);
            if (u != null) u.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 1, false, false, false));
        }
        if (t == 50 && u != null) u.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false, false));
        if (t >= 40 && t < 120 && fl != null && fc != null && t % 4 == 0) {
            fl.sendParticles(ParticleTypes.REVERSE_PORTAL, fc.x, fc.y + 1, fc.z, 80, 1, 3, 1, 0.6);
            fl.sendParticles(DARK, fc.x, fc.y + 2, fc.z, 60, 2, 4, 2, 0);
            if (t % 20 == 0) fl.playSound(null, fc.x, fc.y, fc.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3f, 0.4f);
        }
        if (t == 60) {
            cine(s, Net.RoaringCine.FINAL_FORM, 0, "");
            if (u != null) {
                u.serverLevel().sendParticles(RED, u.getX(), u.getY() + 1.6, u.getZ(), 80, 0.4, 0.4, 0.4, 0);
                u.serverLevel().playSound(null, u.getX(), u.getY(), u.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 3f, 0.5f);
            }
        }
        if (t == 100) {
            d.titans = true;
            cine(s, Net.RoaringCine.MUSIC_CLIMAX, 0, "");
            titleAll(s, line("THE ROARING HAS BEGUN.", ChatFormatting.DARK_RED, ChatFormatting.BOLD), null, 80);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                p.playNotifySound(ModSounds.TITAN_ARRIVAL.get(), SoundSource.HOSTILE, 1f, 0.9f);
                p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.8f, 0.3f);
            }
        }
        String[] last = {"You trusted them.", "They stood beside you.", "And now...", "They stand above you."};
        for (int i = 0; i < last.length; i++) {
            if (t == 200 + i * 45) {
                cine(s, Net.RoaringCine.FOCUS, 50, d.usurper == null ? "" : d.usurper.toString());
                titleAll(s, Component.empty(), line(last[i], ChatFormatting.GRAY, ChatFormatting.ITALIC), 40);
                chatAll(s, line(last[i], ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        }
        if (t == 400) {
            cine(s, Net.RoaringCine.END_DARK, CREDITS_DARK_TICKS, d.usurperName);
            for (ServerPlayer p : s.getPlayerList().getPlayers()) creditsDisc(p, "music_disc_age_of_darkness", CREDITS_DARK_TICKS);
        }
        if (t >= 640) {
            // the world stays like this
            if (u != null) {
                applyForm(u, false);
                reward(u, "age_of_darkness");
                u.getPersistentData().putString("utilitypack_title", "The One Who Started It All");
                u.refreshDisplayName();
                if (u.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty())
                    u.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.USURPER_HORNS.get()));
                else give(u, new ItemStack(ModItems.USURPER_HORNS.get()));
                u.sendSystemMessage(line("You are The One Who Started It All.", ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            }
            killRoaringMobs(s);
            removeBars();
            d.phase = RoaringData.Phase.CORRUPTED;
            d.transformed = false;
            d.setDirty();
            if (u != null) u.refreshDisplayName(); // now "[The One Who Started It All] name"
            sync(s);
        }
    }

    private static void survivorsWin(MinecraftServer s, RoaringData d, ServerPlayer u, int t) {
        ServerLevel fl = fountainLevel(s);
        Vec3 fc = d.fountain == null ? null : Vec3.atCenterOf(d.fountain);
        if (t > 100000) t = 999;
        if (u != null && t < 560) {
            // beaten: down on one knee, not going anywhere
            u.setHealth(Math.max(1f, Math.min(u.getHealth(), 1f)));
            u.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 10, false, false, false));
            u.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 250, false, false, false));
            u.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, false, false, false));
            u.setShiftKeyDown(true);
        }
        if (t == 0) {
            cine(s, Net.RoaringCine.MUSIC_FADE, 120, "");
            cine(s, Net.RoaringCine.FOCUS, 60, d.usurper == null ? "" : d.usurper.toString());
            titleAll(s, line("NO...", ChatFormatting.DARK_RED, ChatFormatting.BOLD), line("THIS WAS SUPPOSED TO BE THE END.", ChatFormatting.RED), 60);
            if (u != null) {
                u.serverLevel().sendParticles(ParticleTypes.EXPLOSION, u.getX(), u.getY() + 1, u.getZ(), 3, 0.3, 0.5, 0.3, 0);
                u.serverLevel().playSound(null, u.getX(), u.getY(), u.getZ(), SoundEvents.ANVIL_DESTROY, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
        }
        if (u != null && t < 120 && t % 5 == 0)
            u.serverLevel().sendParticles(DARK, u.getX(), u.getY() + 1, u.getZ(), 10, 0.4, 0.8, 0.4, 0.02);
        if (t >= 60 && t < 300 && fl != null && fc != null && t % 6 == 0) {
            fl.sendParticles(ParticleTypes.PORTAL, fc.x, fc.y + 1, fc.z, 40, 3, 3, 3, -1); // energy flowing back in
            fl.sendParticles(ParticleTypes.SMOKE, fc.x, fc.y + 0.5, fc.z, 10, 0.5, 0.3, 0.5, 0.02);
        }
        if (t == 80) {
            d.titans = false;
            d.transformed = false;
            if (u != null) {
                applyForm(u, false);
                u.serverLevel().sendParticles(DARK, u.getX(), u.getY() + 1, u.getZ(), 150, 0.5, 1, 0.5, 0.15);
                u.serverLevel().sendParticles(ParticleTypes.CRIT, u.getX(), u.getY() + 1, u.getZ(), 60, 0.5, 1, 0.5, 0.3);
                u.serverLevel().playSound(null, u.getX(), u.getY(), u.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2f, 0.5f);
            }
        }
        String[] words = {"You really think this changes anything?", "The darkness was here long before us.", "It will always be waiting."};
        for (int i = 0; i < words.length; i++) {
            if (t == 130 + i * 50) {
                Component c = line("THE USURPER: ", ChatFormatting.DARK_RED, ChatFormatting.BOLD).copy()
                        .append(line(words[i], ChatFormatting.GRAY, ChatFormatting.ITALIC));
                chatAll(s, c);
                titleAll(s, Component.empty(), line(words[i], ChatFormatting.GRAY, ChatFormatting.ITALIC), 40);
            }
        }
        if (t == 290 && fl != null && d.fountain != null) {
            // the Fountain collapses
            fl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, fc.x, fc.y, fc.z, 2, 0.5, 0.5, 0.5, 0);
            fl.sendParticles(ParticleTypes.END_ROD, fc.x, fc.y + 1, fc.z, 120, 0.5, 1, 0.5, 0.4);
            fl.playSound(null, fc.x, fc.y, fc.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 3f, 0.7f);
            fl.playSound(null, fc.x, fc.y, fc.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3f, 0.6f);
            if (fl.getBlockState(d.fountain).is(ModBlocks.FOUNTAIN_OF_DARKNESS.get()))
                fl.setBlock(d.fountain, ModBlocks.SEALED_FOUNTAIN.get().defaultBlockState(), 3);
        }
        if (t == 320) {
            killRoaringMobs(s);
            removeBars();
            cine(s, Net.RoaringCine.RESTORE, 0, "");
            chatAll(s, line("The Fountain has been sealed.", ChatFormatting.GOLD));
            chatAll(s, line("The world is safe... for now.", ChatFormatting.GRAY, ChatFormatting.ITALIC));
            titleAll(s, line("The Fountain has been sealed.", ChatFormatting.GOLD), line("The world is safe... for now.", ChatFormatting.GRAY), 60);
        }
        if (t == 400) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                Net.toPlayer(p, new Net.RoaringCine(p == u ? Net.RoaringCine.END_DEFEAT : Net.RoaringCine.END_LIGHT, CREDITS_LIGHT_TICKS, d.usurperName));
                creditsDisc(p, "music_disc_last_light", CREDITS_LIGHT_TICKS);
            }
        }
        if (t >= 640) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                if (p == u) {
                    p.setShiftKeyDown(false);
                    p.sendSystemMessage(line("Your power is gone.", ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
                    continue;
                }
                reward(p, "last_light");
                give(p, new ItemStack(ModItems.LIGHTBEARER_HALO.get()));
                give(p, new ItemStack(ModItems.FOUNTAIN_SHARD.get()));
            }
            d.clear();
            if (u != null) u.refreshDisplayName();
            sync(s);
        }
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static void reward(ServerPlayer p, String id) {
        Advancement adv = p.server.getAdvancements().getAdvancement(new ResourceLocation(UtilityPack.MODID, id));
        if (adv != null) p.getAdvancements().award(adv, "won");
    }

    public static void killRoaringMobs(MinecraftServer s) {
        for (ServerLevel l : s.getAllLevels()) {
            List<Entity> list = new ArrayList<>();
            for (Entity e : l.getAllEntities()) if (e instanceof RoaringMob || e instanceof RoaringWing) list.add(e);
            for (Entity e : list) {
                l.sendParticles(DARK, e.getX(), e.getY() + 1, e.getZ(), 12, 0.3, 0.6, 0.3, 0);
                e.discard();
            }
        }
    }

    // ------------------------------------------------------------------ the Usurper's powers

    private static boolean cooldown(ServerPlayer p, int ability, int ticks) {
        long now = p.level().getGameTime();
        Map<Integer, Long> m = COOLDOWNS.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        Long until = m.get(ability);
        if (until != null && now < until) {
            p.displayClientMessage(line("Recharging: " + (until - now + 19) / 20 + " s", ChatFormatting.DARK_GRAY), true);
            return false;
        }
        m.put(ability, now + ticks);
        return true;
    }

    /** 0 Dark Pulse, 1 Rift Step, 2 Titan's Grasp, 3 World Corruption, 4 Summon. */
    public static void power(ServerPlayer u, int ability) {
        RoaringData d = data(u.server);
        if (!isUsurper(u) || d.phase != RoaringData.Phase.ACTIVE) return;
        int stage = d.stage();
        int need = ability <= 1 ? 2 : 3;
        if (stage < need) {
            u.displayClientMessage(line("Not yet. (stage " + need + ")", ChatFormatting.DARK_GRAY), true);
            return;
        }
        ServerLevel l = u.serverLevel();
        Vec3 c = u.position();
        switch (ability) {
            case 0 -> {
                if (!cooldown(u, 0, 160)) return;
                for (Player p : l.getEntitiesOfClass(Player.class, u.getBoundingBox().inflate(8), x -> x != u && !x.isSpectator())) {
                    Vec3 away = p.position().subtract(c).multiply(1, 0, 1);
                    away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
                    p.hurt(l.damageSources().indirectMagic(u, u), 4f);
                    p.setDeltaMovement(away.scale(1.6).add(0, 0.6, 0));
                    p.hurtMarked = true;
                }
                for (int r = 1; r <= 8; r++)
                    for (int i = 0; i < r * 8; i++) {
                        double a = i * Math.PI * 2 / (r * 8);
                        l.sendParticles(r % 2 == 0 ? DARK : VIOLET, c.x + Math.cos(a) * r, c.y + 0.3, c.z + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
                    }
                l.playSound(null, c.x, c.y, c.z, ModSounds.DARK_PULSE.get(), SoundSource.PLAYERS, 1.6f, 1f);
            }
            case 1 -> {
                Vec3 eye = u.getEyePosition();
                var hit = l.clip(new net.minecraft.world.level.ClipContext(eye, eye.add(u.getLookAngle().scale(12)),
                        net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, u));
                Vec3 dest = hit.getLocation().subtract(u.getLookAngle().scale(0.8)).subtract(0, u.getEyeHeight(), 0);
                if (!l.noCollision(u, u.getBoundingBox().move(dest.subtract(u.position())))) dest = dest.add(0, 1, 0);
                if (!l.noCollision(u, u.getBoundingBox().move(dest.subtract(u.position())))) return;
                if (!cooldown(u, 1, 120)) return;
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y + 1, c.z, 60, 0.3, 0.8, 0.3, 0.2);
                l.sendParticles(DARK, c.x, c.y + 1, c.z, 30, 0.3, 0.8, 0.3, 0);
                u.teleportTo(dest.x, dest.y, dest.z);
                u.fallDistance = 0;
                l.sendParticles(ParticleTypes.REVERSE_PORTAL, dest.x, dest.y + 1, dest.z, 60, 0.3, 0.8, 0.3, 0.2);
                l.playSound(null, c.x, c.y, c.z, ModSounds.RIFT_STEP.get(), SoundSource.PLAYERS, 1.2f, 1f);
                l.playSound(null, dest.x, dest.y, dest.z, ModSounds.RIFT_STEP.get(), SoundSource.PLAYERS, 1.2f, 0.85f);
            }
            case 2 -> {
                if (!cooldown(u, 2, 400)) return;
                for (Player p : l.getEntitiesOfClass(Player.class, u.getBoundingBox().inflate(10), x -> x != u && !x.isSpectator())) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 4));
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP, 70, 250, false, false, false));
                    p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
                    p.hurtMarked = true;
                    // shadow hands rising around them
                    for (int k = 0; k < 6; k++) {
                        double a = k * Math.PI / 3;
                        for (int y = 0; y < 5; y++)
                            l.sendParticles(DARK, p.getX() + Math.cos(a) * 0.9, p.getY() + y * 0.4, p.getZ() + Math.sin(a) * 0.9, 2, 0.05, 0.05, 0.05, 0);
                    }
                }
                l.playSound(null, c.x, c.y, c.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.5f, 0.5f);
            }
            case 3 -> {
                if (!cooldown(u, 3, 800)) return;
                for (Player p : l.getEntitiesOfClass(Player.class, u.getBoundingBox().inflate(24), x -> x != u && !x.isSpectator())) {
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 300, 0));
                    Net.toPlayer((ServerPlayer) p, new Net.RoaringCine(Net.RoaringCine.CORRUPT, 300, ""));
                }
                Net.toPlayer(u, new Net.RoaringCine(Net.RoaringCine.CORRUPT, 300, ""));
                l.sendParticles(DARK, c.x, c.y + 2, c.z, 300, 12, 4, 12, 0);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.get(), SoundSource.PLAYERS, 3f, 0.5f);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 2f, 0.6f);
            }
            case 4 -> {
                if (!cooldown(u, 4, 600)) return;
                for (int i = 0; i < 4; i++) spawnNear(l, u, ModEntities.DARKNER_HUSK.get().create(l), false);
                l.playSound(null, c.x, c.y, c.z, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.5f, 0.6f);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ names, logins

    @SubscribeEvent
    public void onNameFormat(PlayerEvent.NameFormat event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide() && revealedUsurper(p) && data(p.getServer()).phase != RoaringData.Phase.CORRUPTED) {
            event.setDisplayname(Component.literal("THE USURPER").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            return;
        }
        if (p.level().isClientSide() && RoaringShared.isRevealedUsurper(p)) {
            event.setDisplayname(Component.literal("THE USURPER").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            return;
        }
        String title = p.getPersistentData().getString("utilitypack_title");
        if (!title.isEmpty()) {
            MutableComponent c = Component.literal("[" + title + "] ").withStyle(ChatFormatting.DARK_RED);
            event.setDisplayname(c.append(event.getDisplayname()));
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        RoaringData d = data(p.server);
        Net.toPlayer(p, state(p.server));
        if (d.phase == RoaringData.Phase.SECRET && isUsurper(p)) objectives(p);
        if (isUsurper(p) && d.transformed) applyForm(p, true);
        p.refreshDisplayName();
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        OFFERS.remove(event.getEntity().getUUID());
        FOUNTAIN_HITS.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ admin

    public static String status(MinecraftServer s) {
        RoaringData d = data(s);
        return "Phase " + d.phase + ", usurper " + (d.usurperName.isEmpty() ? "-" : d.usurperName) + ", progress " + (int) d.progress
                + "%, stage " + d.stage() + (d.fountain == null ? "" : ", fountain " + d.fountain.toShortString() + " in " + d.fountainDim);
    }

    public static void setProgress(MinecraftServer s, float v) {
        RoaringData d = data(s);
        if (d.phase != RoaringData.Phase.ACTIVE) return;
        d.progress = Math.max(0, Math.min(99.9f, v));
        d.setDirty();
        sync(s);
    }

    // ------------------------------------------------------------------ the Usurper lets go

    private static int revertT = -1;
    private static BlockPos revertAt;
    private static ServerLevel revertLevel;

    private static void tickRevert(MinecraftServer s, RoaringData d) {
        int t = revertT++;
        ServerPlayer u = usurperPlayer(s);
        Vec3 c = revertAt == null ? null : Vec3.atCenterOf(revertAt);
        if (u != null && t < 120) {
            u.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 10, false, false, false));
            u.setShiftKeyDown(true);
        }
        if (t == 0) {
            titleAll(s, Component.empty(), line("The Fountain is listening.", ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), 50);
            if (u != null) u.sendSystemMessage(line("...Are you sure?", ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        }
        if (c != null && revertLevel != null && t % 5 == 0 && t < 120) {
            revertLevel.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 10 + t / 4, 0.6, 1.5 + t / 40.0, 0.6, 0.08);
            revertLevel.sendParticles(DARK, c.x, c.y + 1, c.z, 30, 1.2, 1.2, 1.2, 0);
            if (t % 20 == 0) revertLevel.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 3f, 0.5f + t / 200f);
        }
        if (t == 60) {
            chatAll(s, line(d.usurperName + " let go.", ChatFormatting.GOLD, ChatFormatting.ITALIC));
            for (ServerPlayer p : s.getPlayerList().getPlayers()) p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.MASTER, 1f, 0.6f);
        }
        if (t >= 120) {
            revertT = -1;
            if (revertLevel != null && revertAt != null) {
                revertLevel.setBlock(revertAt, ModBlocks.SEALED_FOUNTAIN.get().defaultBlockState(), 3);
                revertLevel.sendParticles(ParticleTypes.FLASH, c.x, c.y + 1, c.z, 3, 0.2, 0.2, 0.2, 0);
                revertLevel.playSound(null, c.x, c.y, c.z, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 2f, 0.8f);
            }
            if (u != null) {
                u.setShiftKeyDown(false);
                u.getPersistentData().putString("utilitypack_title", "The One Who Let Go");
                u.sendSystemMessage(line("The dark is quiet. You are The One Who Let Go.", ChatFormatting.GOLD));
            }
            titleAll(s, line("THE SKY REMEMBERS", ChatFormatting.GOLD, ChatFormatting.BOLD), line("The Roaring is undone.", ChatFormatting.GRAY), 70);
            reset(s);
        }
    }

    // ------------------------------------------------------------------ a hero's last ride (Final Ride during stage 4)

    private static UUID rideHero;
    private static int crackedFor;

    /** Called when someone starts Final Ride. True if this is the special stage-4 ride. */
    public static boolean heroRide(ServerPlayer hero) {
        RoaringData d = data(hero.server);
        if (d.phase != RoaringData.Phase.ACTIVE || d.stage() < 4 || isUsurper(hero) || rideHero != null) return false;
        rideHero = hero.getUUID();
        MinecraftServer s = hero.server;
        cine(s, Net.RoaringCine.HERO_RIDE, 0, hero.getUUID().toString());
        titleAll(s, Component.empty(), line(hero.getGameProfile().getName() + " rides one last time.", ChatFormatting.GOLD, ChatFormatting.ITALIC), 60);
        ServerPlayer u = usurperPlayer(s);
        if (u != null) u.displayClientMessage(line("...No. Not this.", ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
        return true;
    }

    public static boolean heroRiding() {
        return rideHero != null;
    }

    /** The ride is over (the hero is gone). hitUsurper: they reached the Usurper in time. */
    public static void heroRideEnd(ServerPlayer hero, boolean hitUsurper) {
        if (rideHero == null || !rideHero.equals(hero.getUUID())) return;
        rideHero = null;
        MinecraftServer s = hero.server;
        RoaringData d = data(s);
        String name = hero.getGameProfile().getName();
        cine(s, Net.RoaringCine.HERO_FALTER, hitUsurper ? 1 : 0, "");
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.MASTER, 1f, 1.4f);
            p.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 0.8f, 0.6f);
            if (p == hero || isUsurper(p)) continue;
            // what they left behind
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 600, 1));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 0));
        }
        if (d.phase != RoaringData.Phase.ACTIVE) return; // the punch already ended it
        pushBack(s, hitUsurper ? 20f : 10f);
        titleAll(s, line("THE ROARING FALTERS", ChatFormatting.GOLD, ChatFormatting.BOLD),
                line(hitUsurper ? name + " struck the Usurper's heart." : name + " gave everything.", ChatFormatting.YELLOW), 80);
        chatAll(s, line(name + "'s light lingers with you.", ChatFormatting.GOLD, ChatFormatting.ITALIC));
        ServerPlayer u = usurperPlayer(s);
        if (hitUsurper && u != null) {
            crackedFor = 600;
            u.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 1));
            u.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 0));
            u.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600, 0));
            u.sendSystemMessage(line("Your armor is cracked. It will mend.", ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        }
        sync(s);
    }

    /** One of the hero's frozen punches just landed on the Usurper. */
    public static boolean isRideTarget(LivingEntity e) {
        return rideHero != null && e instanceof ServerPlayer p && isUsurper(p);
    }

    // ------------------------------------------------------------------ dev tools

    /** Make this player the (secret) Usurper right away, no offer screen. */
    public static void devBecome(ServerPlayer p) {
        RoaringData d = data(p.server);
        if (d.phase != RoaringData.Phase.NONE) reset(p.server);
        d.phase = RoaringData.Phase.SECRET;
        d.usurper = p.getUUID();
        d.usurperName = p.getGameProfile().getName();
        d.setDirty();
        objectives(p);
        give(p, guide());
    }

    public static void devItems(ServerPlayer p) {
        give(p, new ItemStack(ModItems.SHADOW_CRYSTAL.get()));
        give(p, new ItemStack(ModItems.ROARING_KEY.get()));
        give(p, new ItemStack(ModItems.SOVEREIGN_EMBER.get()));
    }

    /** Start the Roaring with this player as the Usurper, wherever they are: a Fountain appears next to them. */
    public static void devStart(ServerPlayer p) {
        devBecome(p);
        ServerLevel l = p.serverLevel();
        BlockPos at = p.blockPosition().relative(p.getDirection(), 2);
        l.setBlock(at, ModBlocks.FOUNTAIN_OF_DARKNESS.get().defaultBlockState(), 3);
        reveal(p, l, at);
    }

    /** Jump to a stage (1-4). Stages 3+ transform the Usurper. */
    public static void devStage(MinecraftServer s, int stage) {
        RoaringData d = data(s);
        if (d.phase != RoaringData.Phase.ACTIVE) return;
        float[] at = {0, 0, 15.5f, 40.5f, 75.5f};
        d.progress = at[Math.max(1, Math.min(4, stage))];
        d.setDirty();
        sync(s);
    }

    /** Skip straight to an ending: 1 = the Usurper wins, 2 = the survivors win. */
    public static void devEnding(MinecraftServer s, int which) {
        RoaringData d = data(s);
        if (d.phase != RoaringData.Phase.ACTIVE) return;
        if (which == 2 && !d.transformed) {
            d.transformed = true;
            ServerPlayer u = usurperPlayer(s);
            if (u != null) applyForm(u, true);
        }
        startEnding(s, d, which);
    }

    /** Just the ending screen and credits song, for you only. */
    public static void devCredits(ServerPlayer p, boolean dark) {
        Net.toPlayer(p, new Net.RoaringCine(dark ? Net.RoaringCine.END_DARK : Net.RoaringCine.END_LIGHT,
                dark ? CREDITS_DARK_TICKS : CREDITS_LIGHT_TICKS, p.getGameProfile().getName()));
    }

    public static void devSpawn(ServerPlayer p, String what) {
        ServerLevel l = p.serverLevel();
        Mob m = switch (what) {
            case "wing" -> ModEntities.ROARING_WING.get().create(l);
            case "herald" -> ModEntities.TITANS_HERALD.get().create(l);
            default -> ModEntities.DARKNER_HUSK.get().create(l);
        };
        if (m == null) return;
        Vec3 at = p.position().add(p.getLookAngle().multiply(4, 0, 4)).add(0, what.equals("wing") ? 6 : 0, 0);
        m.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.COMMAND, null, null);
        l.addFreshEntity(m);
    }

    /** Back to nothing: no Usurper, no Roaring, normal sky (also clears a won world's corruption). */
    public static void reset(MinecraftServer s) {
        RoaringData d = data(s);
        ServerPlayer u = usurperPlayer(s);
        if (u != null) {
            applyForm(u, false);
            u.setShiftKeyDown(false);
        }
        killRoaringMobs(s);
        removeBars();
        rideHero = null;
        crackedFor = 0;
        revertT = -1;
        d.clear();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            p.refreshDisplayName();
            Net.toPlayer(p, new Net.RoaringCine(Net.RoaringCine.RESTORE, 0, ""));
        }
        sync(s);
    }
}
