package com.example.utilitypack.party;

import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Parties (just for fun, visual only): members see each other's health, armor and hunger on the right
 * side of the screen. Anyone can make one, invite people and ask to join; the leader approves requests.
 * Operators get /party dev (force join, disband, kick...).
 */
public class Parties {
    private static final int OP = 2;
    /** invitee -> party name */
    private static final Map<UUID, String> INVITES = new HashMap<>();
    /** requester -> party name */
    private static final Map<UUID, String> REQUESTS = new HashMap<>();

    private static final SuggestionProvider<CommandSourceStack> PARTY_NAMES = (c, b) ->
            SharedSuggestionProvider.suggest(PartyData.get(c.getSource().getServer()).all().stream().map(p -> quote(p.name)), b);

    private static String quote(String s) {
        return s.matches("[A-Za-z0-9_.+-]+") ? s : "\"" + s.replace("\"", "") + "\"";
    }

    // ------------------------------------------------------------------ messages

    private static MutableComponent tag() {
        return Component.literal("[Party] ").withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    private static void say(ServerPlayer p, String msg) {
        p.sendSystemMessage(tag().append(Component.literal(msg).withStyle(ChatFormatting.GRAY)));
    }

    private static MutableComponent button(String label, String command, ChatFormatting color) {
        return Component.literal("[" + label + "]").withStyle(s -> s.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    /** The little Deltarune text box above the hotbar, for everyone in the party. */
    private static void box(MinecraftServer s, PartyData.Party p, String text, SoundEvent sound) {
        for (UUID id : p.members) {
            ServerPlayer m = s.getPlayerList().getPlayer(id);
            if (m == null) continue;
            Net.toPlayer(m, new Net.PartyTextBox(text));
            if (sound != null) m.playNotifySound(sound, SoundSource.MASTER, 1f, 1f);
        }
    }

    // ------------------------------------------------------------------ actions

    private static void join(ServerPlayer p, PartyData.Party party, boolean forced) {
        MinecraftServer s = p.server;
        PartyData d = PartyData.get(s);
        PartyData.Party old = d.partyOf(p.getUUID());
        if (old == party) return;
        if (old != null) {
            d.remove(p.getUUID());
            box(s, old, p.getGameProfile().getName() + " left the party.", null);
        }
        party.members.add(p.getUUID());
        d.setDirty();
        INVITES.remove(p.getUUID());
        REQUESTS.remove(p.getUUID());
        box(s, party, p.getGameProfile().getName() + " joined your party.", forced ? ModSounds.MEWJOIN.get() : ModSounds.PARTYJOIN.get());
        syncAll(s);
    }

    private static void leave(ServerPlayer p) {
        PartyData d = PartyData.get(p.server);
        PartyData.Party party = d.partyOf(p.getUUID());
        if (party == null) {
            say(p, "You're not in a party.");
            return;
        }
        boolean wasLeader = p.getUUID().equals(party.leader);
        d.remove(p.getUUID());
        say(p, "You left " + party.name + ".");
        if (!party.members.isEmpty()) {
            box(p.server, party, p.getGameProfile().getName() + " left the party.", null);
            if (wasLeader) box(p.server, party, d.name(party.leader) + " is the new leader.", null);
        }
        syncAll(p.server);
    }

    private static PartyData.Party ensureParty(ServerPlayer p) {
        PartyData d = PartyData.get(p.server);
        PartyData.Party party = d.partyOf(p.getUUID());
        if (party != null) return party;
        String base = p.getGameProfile().getName() + "'s party", name = base;
        for (int i = 2; d.find(name) != null; i++) name = base + " " + i;
        party = d.create(name, p.getUUID());
        say(p, "Made a new party: " + name);
        return party;
    }

    // ------------------------------------------------------------------ commands

    @SubscribeEvent
    public void onRegister(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("party")
                .then(Commands.literal("create").then(Commands.argument("name", StringArgumentType.string()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String name = StringArgumentType.getString(c, "name").trim();
                    PartyData d = PartyData.get(p.server);
                    if (name.isEmpty() || name.length() > 24) return fail(p, "Party names are 1 to 24 characters.");
                    if (d.partyOf(p.getUUID()) != null) return fail(p, "Leave your party first (/party leave).");
                    if (d.find(name) != null) return fail(p, "There's already a party called " + name + ".");
                    d.create(name, p.getUUID());
                    say(p, "Made " + name + ". Invite people with /party invite <player>.");
                    syncAll(p.server);
                    return 1;
                })))
                .then(Commands.literal("invite").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                    if (t == p) return fail(p, "You're already in your own party.");
                    PartyData.Party party = ensureParty(p);
                    if (party.members.contains(t.getUUID())) return fail(p, t.getGameProfile().getName() + " is already in your party.");
                    INVITES.put(t.getUUID(), party.name);
                    say(p, "Invited " + t.getGameProfile().getName() + ".");
                    t.sendSystemMessage(tag().append(Component.literal(p.getGameProfile().getName() + " invited you to " + party.name + ". ").withStyle(ChatFormatting.WHITE))
                            .append(button("Join", "/party accept", ChatFormatting.GREEN)).append(" ")
                            .append(button("No thanks", "/party decline", ChatFormatting.RED)));
                    syncAll(p.server);
                    return 1;
                })))
                .then(Commands.literal("accept").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    String name = INVITES.remove(p.getUUID());
                    PartyData.Party party = name == null ? null : PartyData.get(p.server).find(name);
                    if (party == null) return fail(p, "You don't have an invite (or that party is gone).");
                    join(p, party, false);
                    return 1;
                }))
                .then(Commands.literal("decline").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (INVITES.remove(p.getUUID()) != null) say(p, "Invite declined.");
                    return 1;
                }))
                .then(Commands.literal("leave").executes(c -> {
                    leave(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("kick").then(Commands.argument("player", StringArgumentType.word()).suggests(this::memberNames).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    PartyData d = PartyData.get(p.server);
                    PartyData.Party party = d.partyOf(p.getUUID());
                    if (party == null || !p.getUUID().equals(party.leader)) return fail(p, "Only the party leader can kick.");
                    UUID who = byName(d, party, StringArgumentType.getString(c, "player"));
                    if (who == null || who.equals(p.getUUID())) return fail(p, "They're not in your party.");
                    d.remove(who);
                    box(p.server, party, d.name(who) + " was removed from the party.", null);
                    ServerPlayer k = p.server.getPlayerList().getPlayer(who);
                    if (k != null) say(k, "You were removed from " + party.name + ".");
                    syncAll(p.server);
                    return 1;
                })))
                .then(Commands.literal("menu").executes(c -> {
                    openMenu(c.getSource().getPlayerOrException(), false);
                    return 1;
                }))
                .then(Commands.literal("approve").then(Commands.argument("player", StringArgumentType.word()).executes(c -> answerRequest(c, true))))
                .then(Commands.literal("deny").then(Commands.argument("player", StringArgumentType.word()).executes(c -> answerRequest(c, false))))
                .then(Commands.literal("info").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    PartyData d = PartyData.get(p.server);
                    PartyData.Party party = d.partyOf(p.getUUID());
                    if (party == null) return fail(p, "You're not in a party. /party create <name>, or /party menu to find one.");
                    say(p, party.name + ":");
                    for (UUID id : party.members) {
                        boolean on = p.server.getPlayerList().getPlayer(id) != null;
                        p.sendSystemMessage(Component.literal("  " + (id.equals(party.leader) ? "\u2605 " : "- ") + d.name(id))
                                .withStyle(on ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
                    }
                    return 1;
                }))
                .then(Commands.literal("hud").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    boolean off = !p.getPersistentData().getBoolean("utilitypack_party_hud_off");
                    p.getPersistentData().putBoolean("utilitypack_party_hud_off", off);
                    say(p, "Party bars " + (off ? "hidden." : "shown."));
                    sync(p);
                    return 1;
                }))
                .then(dev());
        event.getDispatcher().register(root);
    }

    private LiteralArgumentBuilder<CommandSourceStack> dev() {
        return Commands.literal("dev").requires(s -> s.hasPermission(OP))
                .then(Commands.literal("forcejoin")
                        .then(Commands.literal("menu").executes(c -> {
                            openMenu(c.getSource().getPlayerOrException(), true);
                            return 1;
                        }))
                        .then(Commands.argument("party", StringArgumentType.string()).suggests(PARTY_NAMES).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            PartyData.Party party = PartyData.get(p.server).find(StringArgumentType.getString(c, "party"));
                            if (party == null) return fail(p, "No party called that.");
                            join(p, party, true);
                            return 1;
                        })))
                .then(Commands.literal("list").executes(c -> {
                    CommandSourceStack src = c.getSource();
                    PartyData d = PartyData.get(src.getServer());
                    if (d.parties.isEmpty()) src.sendSuccess(() -> Component.literal("No parties."), false);
                    for (PartyData.Party p : d.all()) {
                        List<String> n = new ArrayList<>();
                        for (UUID id : p.members) n.add((id.equals(p.leader) ? "\u2605" : "") + d.name(id));
                        src.sendSuccess(() -> Component.literal(p.name + " (" + p.members.size() + "): " + String.join(", ", n)), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("disband").then(Commands.argument("party", StringArgumentType.string()).suggests(PARTY_NAMES).executes(c -> {
                    MinecraftServer s = c.getSource().getServer();
                    PartyData d = PartyData.get(s);
                    PartyData.Party party = d.find(StringArgumentType.getString(c, "party"));
                    if (party == null) throw err("No party called that");
                    box(s, party, "The party was disbanded.", null);
                    d.parties.remove(party.name.toLowerCase());
                    d.setDirty();
                    syncAll(s);
                    c.getSource().sendSuccess(() -> Component.literal("Disbanded " + party.name), true);
                    return 1;
                })))
                .then(Commands.literal("kick").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                    PartyData d = PartyData.get(t.server);
                    PartyData.Party party = d.partyOf(t.getUUID());
                    if (party == null) throw err("They're not in a party");
                    d.remove(t.getUUID());
                    box(t.server, party, t.getGameProfile().getName() + " was removed from the party.", null);
                    syncAll(t.server);
                    return 1;
                })))
                .then(Commands.literal("setleader").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer t = EntityArgument.getPlayer(c, "player");
                    PartyData d = PartyData.get(t.server);
                    PartyData.Party party = d.partyOf(t.getUUID());
                    if (party == null) throw err("They're not in a party");
                    party.leader = t.getUUID();
                    d.setDirty();
                    box(t.server, party, t.getGameProfile().getName() + " is the new leader.", null);
                    syncAll(t.server);
                    return 1;
                })))
                .then(Commands.literal("rename").then(Commands.argument("party", StringArgumentType.string()).suggests(PARTY_NAMES)
                        .then(Commands.argument("name", StringArgumentType.string()).executes(c -> {
                            MinecraftServer s = c.getSource().getServer();
                            PartyData d = PartyData.get(s);
                            PartyData.Party party = d.find(StringArgumentType.getString(c, "party"));
                            String name = StringArgumentType.getString(c, "name").trim();
                            if (party == null || name.isEmpty() || d.find(name) != null) throw err("Can't rename that");
                            d.parties.remove(party.name.toLowerCase());
                            party.name = name;
                            d.parties.put(name.toLowerCase(), party);
                            d.setDirty();
                            syncAll(s);
                            return 1;
                        }))))
                .then(Commands.literal("textbox").then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> {
                    Net.toPlayer(c.getSource().getPlayerOrException(), new Net.PartyTextBox(StringArgumentType.getString(c, "text")));
                    return 1;
                })));
    }

    private static CommandSyntaxException err(String msg) {
        return new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal(msg)).create();
    }

    private static int fail(ServerPlayer p, String msg) {
        p.sendSystemMessage(tag().append(Component.literal(msg).withStyle(ChatFormatting.RED)));
        return 0;
    }

    private java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> memberNames(
            CommandContext<CommandSourceStack> c, com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        PartyData d = PartyData.get(c.getSource().getServer());
        ServerPlayer p = c.getSource().getPlayer();
        PartyData.Party party = p == null ? null : d.partyOf(p.getUUID());
        List<String> n = new ArrayList<>();
        if (party != null) for (UUID id : party.members) n.add(d.name(id));
        return SharedSuggestionProvider.suggest(n, b);
    }

    private static UUID byName(PartyData d, PartyData.Party party, String name) {
        for (UUID id : party.members) if (d.name(id).equalsIgnoreCase(name)) return id;
        return null;
    }

    private static int answerRequest(CommandContext<CommandSourceStack> c, boolean yes) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        PartyData d = PartyData.get(p.server);
        PartyData.Party party = d.partyOf(p.getUUID());
        if (party == null || !p.getUUID().equals(party.leader)) return fail(p, "Only the party leader can answer requests.");
        String name = StringArgumentType.getString(c, "player");
        ServerPlayer t = p.server.getPlayerList().getPlayerByName(name);
        if (t == null || !party.name.equals(REQUESTS.get(t.getUUID()))) return fail(p, "No request from " + name + " (or they went offline).");
        REQUESTS.remove(t.getUUID());
        if (yes) join(t, party, false);
        else {
            say(p, "Request denied.");
            say(t, party.name + " didn't accept your request.");
        }
        return 1;
    }

    // ------------------------------------------------------------------ the menu

    public static void openMenu(ServerPlayer p, boolean force) {
        PartyData d = PartyData.get(p.server);
        PartyData.Party mine = d.partyOf(p.getUUID());
        List<Net.PartyList.Entry> list = new ArrayList<>();
        for (PartyData.Party party : d.all()) {
            List<String> n = new ArrayList<>();
            for (UUID id : party.members) n.add(d.name(id));
            list.add(new Net.PartyList.Entry(party.name, d.name(party.leader), String.join(", ", n), party == mine,
                    party.name.equals(REQUESTS.get(p.getUUID()))));
        }
        Net.toPlayer(p, new Net.PartyList(force, list));
    }

    /** A click in the menu: ask to join, or (operators, force mode) just join. */
    public static void menuAction(ServerPlayer p, boolean force, String name) {
        PartyData d = PartyData.get(p.server);
        PartyData.Party party = d.find(name);
        if (party == null) {
            fail(p, "That party is gone.");
            return;
        }
        if (force) {
            if (p.hasPermissions(OP)) join(p, party, true);
            return;
        }
        if (party.members.contains(p.getUUID())) return;
        if (d.partyOf(p.getUUID()) != null) {
            fail(p, "Leave your party first (/party leave).");
            return;
        }
        REQUESTS.put(p.getUUID(), party.name);
        say(p, "Asked to join " + party.name + ". The leader has to accept.");
        ServerPlayer leader = p.server.getPlayerList().getPlayer(party.leader);
        if (leader != null) {
            String who = p.getGameProfile().getName();
            leader.sendSystemMessage(tag().append(Component.literal(who + " wants to join your party. ").withStyle(ChatFormatting.WHITE))
                    .append(button("Accept", "/party approve " + who, ChatFormatting.GREEN)).append(" ")
                    .append(button("Deny", "/party deny " + who, ChatFormatting.RED)));
        } else say(p, "The leader is offline right now; they'll see it when they're back.");
    }

    // ------------------------------------------------------------------ keeping everyone's bars fresh

    public static void sync(ServerPlayer p) {
        PartyData d = PartyData.get(p.server);
        PartyData.Party party = d.partyOf(p.getUUID());
        boolean hud = !p.getPersistentData().getBoolean("utilitypack_party_hud_off");
        if (party == null) {
            Net.toPlayer(p, new Net.PartyState("", "", hud, List.of()));
            return;
        }
        List<Net.PartyState.Member> ms = new ArrayList<>();
        for (UUID id : party.members) {
            ServerPlayer m = p.server.getPlayerList().getPlayer(id);
            if (m == null) ms.add(new Net.PartyState.Member(id, d.name(id), false, 0, 20, 0, 0, 0));
            else ms.add(new Net.PartyState.Member(id, m.getGameProfile().getName(), true, m.getHealth(), m.getMaxHealth(),
                    m.getArmorValue(), m.getFoodData().getFoodLevel(), m.getAbsorptionAmount()));
        }
        Net.toPlayer(p, new Net.PartyState(party.name, party.leader.toString(), hud, ms));
    }

    public static void syncAll(MinecraftServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) sync(p);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer s = event.getServer();
        if (s.getTickCount() % 10 != 0) return;
        PartyData d = PartyData.get(s);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (d.partyOf(p.getUUID()) != null) sync(p);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        PartyData d = PartyData.get(p.server);
        String name = p.getGameProfile().getName();
        if (!name.equals(d.names.get(p.getUUID()))) {
            d.names.put(p.getUUID(), name);
            d.setDirty();
        }
        syncAll(p.server);
        // pending join requests for a leader coming back online
        PartyData.Party party = d.partyOf(p.getUUID());
        if (party != null && p.getUUID().equals(party.leader)) {
            for (Map.Entry<UUID, String> r : REQUESTS.entrySet()) {
                ServerPlayer t = p.server.getPlayerList().getPlayer(r.getKey());
                if (t != null && r.getValue().equals(party.name)) {
                    String who = t.getGameProfile().getName();
                    p.sendSystemMessage(tag().append(Component.literal(who + " wants to join your party. ").withStyle(ChatFormatting.WHITE))
                            .append(button("Accept", "/party approve " + who, ChatFormatting.GREEN)).append(" ")
                            .append(button("Deny", "/party deny " + who, ChatFormatting.RED)));
                }
            }
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            INVITES.remove(p.getUUID());
            p.server.execute(() -> syncAll(p.server));
        }
    }
}
