package com.example.utilitypack.module;

import com.example.utilitypack.net.Net;
import com.example.utilitypack.module.Bully;
import com.example.utilitypack.module.Cyberware;
import com.example.utilitypack.module.Juggernaut;
import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.item.SandevistanItem;
import com.example.utilitypack.registry.ModItems;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * /sandy give [player] [grade]     - the implant (the ONLY way to get one)
 * /sandy syringe [player] [count]  - syringes (also craftable)
 * /sandy toggle | status
 * /jarona [player]                 - Jarona (command only)
 * /holomessage <targets> <from> <message>  - Cyberpunk holo message popup
 * All operator-only.
 */
public class ModCommands {
    private static final int OP = 2;
    private static final ResourceLocation SYRINGE_RECIPE = new ResourceLocation(UtilityPack.MODID, "suspicious_syringe");

    @SubscribeEvent
    public void onRegister(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        // every command is operators only (permission level 2)
        d.register(Commands.literal("sandy")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("give")
                        .executes(c -> giveImplant(c, c.getSource().getPlayerOrException(), 3))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> giveImplant(c, EntityArgument.getPlayer(c, "player"), 3))
                                .then(Commands.argument("grade", IntegerArgumentType.integer(Grades.MIN_GRADE, Grades.MAX_GRADE))
                                        .executes(c -> giveImplant(c, EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "grade"))))))
                .then(Commands.literal("syringe")
                        .executes(c -> giveSyringe(c, c.getSource().getPlayerOrException(), 1))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> giveSyringe(c, EntityArgument.getPlayer(c, "player"), 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 64))
                                        .executes(c -> giveSyringe(c, EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "count"))))))
                .then(Commands.literal("toggle")
                        .executes(c -> {
                            Overclock.toggle(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                .then(Commands.literal("status")
                        .executes(c -> {
                            String text = Overclock.status(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> Component.literal(text), false);
                            return 1;
                        })));
        d.register(Commands.literal("holomessage")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("from", StringArgumentType.string())
                                .then(Commands.argument("message", StringArgumentType.greedyString())
                                        .executes(c -> holo(c, EntityArgument.getPlayers(c, "targets"),
                                                StringArgumentType.getString(c, "from"),
                                                StringArgumentType.getString(c, "message")))))));
        d.register(Commands.literal("bully")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("gui").executes(c -> {
                    Bully.openEditor(c.getSource().getPlayerOrException());
                    return 1;
                })));
        d.register(Commands.literal("evilmessage")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(c -> {
                                    String t = StringArgumentType.getString(c, "text").trim();
                                    if (t.length() >= 2 && t.startsWith("\"") && t.endsWith("\"")) t = t.substring(1, t.length() - 1);
                                    if (t.length() > 300) t = t.substring(0, 300);
                                    Collection<ServerPlayer> targets = EntityArgument.getPlayers(c, "targets");
                                    for (ServerPlayer p : targets) Net.toPlayer(p, new Net.Evil(t));
                                    c.getSource().sendSuccess(() -> Component.literal("Evil message sent to " + targets.size()), true);
                                    return targets.size();
                                }))));
        d.register(Commands.literal("bossmusic")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("on").executes(c -> {
                    com.example.utilitypack.UtilityConfig.setBossMusicOn(true);
                    BossMusic.syncAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Boss music on"), true);
                    return 1;
                }))
                .then(Commands.literal("off").executes(c -> {
                    com.example.utilitypack.UtilityConfig.setBossMusicOn(false);
                    BossMusic.syncAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("Boss music off"), true);
                    return 1;
                }))
                .then(Commands.argument("boss", StringArgumentType.word())
                        .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(new String[]{"dragon", "wither"}, b))
                        .then(Commands.argument("song", StringArgumentType.greedyString())
                                .suggests((ctx, b) -> {
                                    java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of("none"));
                                    for (com.example.utilitypack.core.Songs.Entry e : com.example.utilitypack.core.Songs.ALL) if (!e.id().isEmpty()) ids.add(e.id());
                                    return net.minecraft.commands.SharedSuggestionProvider.suggest(ids, b);
                                })
                                .executes(c -> {
                                    String boss = StringArgumentType.getString(c, "boss");
                                    String song = StringArgumentType.getString(c, "song").trim();
                                    if (song.equals("none")) song = "";
                                    if (!com.example.utilitypack.core.Songs.valid(song)) {
                                        c.getSource().sendFailure(Component.literal("Unknown song. Use the suggestions."));
                                        return 0;
                                    }
                                    if (boss.equals("dragon")) com.example.utilitypack.UtilityConfig.setDragonMusic(song);
                                    else if (boss.equals("wither")) com.example.utilitypack.UtilityConfig.setWitherMusic(song);
                                    else {
                                        c.getSource().sendFailure(Component.literal("Boss must be dragon or wither."));
                                        return 0;
                                    }
                                    BossMusic.syncAll(c.getSource().getServer());
                                    String label = com.example.utilitypack.core.Songs.ALL.get(com.example.utilitypack.core.Songs.indexOf(song)).label();
                                    c.getSource().sendSuccess(() -> Component.literal(boss + " music: " + label), true);
                                    return 1;
                                }))));
        d.register(Commands.literal("howcute")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.argument("first", EntityArgument.player())
                        .then(Commands.argument("second", EntityArgument.player())
                                .executes(c -> {
                                    ServerPlayer a = EntityArgument.getPlayer(c, "first");
                                    ServerPlayer b = EntityArgument.getPlayer(c, "second");
                                    HowCute.start(a, b);
                                    c.getSource().sendSuccess(() -> Component.literal("How cute."), true);
                                    return 1;
                                }))));
        d.register(Commands.literal("cyberware")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("list").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    StringBuilder sb = new StringBuilder(p.getGameProfile().getName() + ": ");
                    boolean any = false;
                    for (String id : Cyberware.ALL) if (Cyberware.installed(p, id)) { sb.append(any ? ", " : "").append(Cyberware.label(id)); any = true; }
                    if (!any) sb.append("nothing installed");
                    String text = sb.toString();
                    c.getSource().sendSuccess(() -> Component.literal(text), false);
                    return 1;
                })))
                .then(Commands.literal("remove").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("part", StringArgumentType.word())
                                .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.stream.Stream.concat(java.util.stream.Stream.of("all"), java.util.Arrays.stream(Cyberware.ALL)), b))
                                .executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    String part = StringArgumentType.getString(c, "part");
                                    int n = 0;
                                    for (String id : Cyberware.ALL) if ((part.equals("all") || part.equals(id)) && Cyberware.remove(p, id)) n++;
                                    int fn = n;
                                    c.getSource().sendSuccess(() -> Component.literal("Removed " + fn + " piece(s) of cyberware"), true);
                                    return n;
                                })))));
        d.register(Commands.literal("roaring")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("offer").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    com.example.utilitypack.roaring.Roaring.offer(p, c.getSource().getPlayer());
                    c.getSource().sendSuccess(() -> Component.literal("Offered the Usurper role to " + p.getGameProfile().getName() + " (only they see it)."), false);
                    return 1;
                })))
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(com.example.utilitypack.roaring.Roaring.status(c.getSource().getServer())), false);
                    return 1;
                }))
                .then(Commands.literal("progress").then(Commands.argument("percent", IntegerArgumentType.integer(0, 99)).executes(c -> {
                    com.example.utilitypack.roaring.Roaring.setProgress(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "percent"));
                    c.getSource().sendSuccess(() -> Component.literal("Roaring progress set."), false);
                    return 1;
                })))
                .then(Commands.literal("dev")
                        .then(Commands.literal("become").executes(c -> {
                            com.example.utilitypack.roaring.Roaring.devBecome(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> Component.literal("You're the secret Usurper now."), false);
                            return 1;
                        }))
                        .then(Commands.literal("items").executes(c -> {
                            com.example.utilitypack.roaring.Roaring.devItems(c.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("start").executes(c -> {
                            com.example.utilitypack.roaring.Roaring.devStart(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> Component.literal("The Roaring started with you as the Usurper."), false);
                            return 1;
                        }))
                        .then(Commands.literal("stage").then(Commands.argument("stage", IntegerArgumentType.integer(1, 4)).executes(c -> {
                            com.example.utilitypack.roaring.Roaring.devStage(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "stage"));
                            return 1;
                        })))
                        .then(Commands.literal("ending")
                                .then(Commands.literal("usurper").executes(c -> {
                                    com.example.utilitypack.roaring.Roaring.devEnding(c.getSource().getServer(), 1);
                                    return 1;
                                }))
                                .then(Commands.literal("survivors").executes(c -> {
                                    com.example.utilitypack.roaring.Roaring.devEnding(c.getSource().getServer(), 2);
                                    return 1;
                                })))
                        .then(Commands.literal("credits")
                                .then(Commands.literal("dark").executes(c -> {
                                    com.example.utilitypack.roaring.Roaring.devCredits(c.getSource().getPlayerOrException(), true);
                                    return 1;
                                }))
                                .then(Commands.literal("light").executes(c -> {
                                    com.example.utilitypack.roaring.Roaring.devCredits(c.getSource().getPlayerOrException(), false);
                                    return 1;
                                })))
                        .then(Commands.literal("spawn").then(Commands.argument("what", StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(List.of("husk", "wing", "herald"), b))
                                .executes(c -> {
                                    com.example.utilitypack.roaring.Roaring.devSpawn(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"));
                                    return 1;
                                })))
                        .then(Commands.literal("pause").executes(c -> {
                            com.example.utilitypack.roaring.Roaring.paused = !com.example.utilitypack.roaring.Roaring.paused;
                            c.getSource().sendSuccess(() -> Component.literal("Roaring clock " + (com.example.utilitypack.roaring.Roaring.paused ? "paused" : "running")), false);
                            return 1;
                        })))
                .then(Commands.literal("reset").executes(c -> {
                    com.example.utilitypack.roaring.Roaring.reset(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Component.literal("The Roaring was reset."), true);
                    return 1;
                })));
        d.register(Commands.literal("mimic")
                .requires(s -> s.hasPermission(OP))
                .then(Commands.literal("summon").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    boolean ok = MimicKnights.summon(p) != null;
                    c.getSource().sendSuccess(() -> Component.literal(ok ? "A Mimic Knight hunts " + p.getGameProfile().getName() : "Couldn't summon it"), true);
                    return ok ? 1 : 0;
                }))));
        d.register(Commands.literal("juggernaut")
                .requires(s -> s.hasPermission(OP))
                .executes(c -> {
                    Juggernaut.open(c.getSource().getPlayerOrException());
                    return 1;
                }));
        d.register(Commands.literal("jarona")
                .requires(s -> s.hasPermission(OP))
                .executes(c -> giveJarona(c, c.getSource().getPlayerOrException()))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> giveJarona(c, EntityArgument.getPlayer(c, "player")))));
    }

    private static int giveImplant(CommandContext<CommandSourceStack> c, ServerPlayer target, int grade) {
        give(target, SandevistanItem.create(grade));
        c.getSource().sendSuccess(() -> Component.literal("Gave " + target.getGameProfile().getName()
                + " a Sandevistan " + Grades.of(grade).label()), true);
        return 1;
    }

    private static int giveSyringe(CommandContext<CommandSourceStack> c, ServerPlayer target, int count) {
        give(target, new ItemStack(ModItems.SUSPICIOUS_SYRINGE.get(), count));
        c.getSource().sendSuccess(() -> Component.literal("Gave " + target.getGameProfile().getName()
                + " " + count + " Suspicious Syringe" + (count == 1 ? "" : "s")), true);
        return 1;
    }

    private static int giveJarona(CommandContext<CommandSourceStack> c, ServerPlayer target) {
        give(target, new ItemStack(ModItems.JARONA.get()));
        c.getSource().sendSuccess(() -> Component.literal("Gave " + target.getGameProfile().getName() + " Jarona"), true);
        return 1;
    }

    private static int holo(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets, String from, String message) {
        String f = from.length() > 48 ? from.substring(0, 48) : from;
        String m = message.length() > 512 ? message.substring(0, 512) : message;
        for (ServerPlayer p : targets) Net.toPlayer(p, new Net.Holo(f, m));
        c.getSource().sendSuccess(() -> Component.literal("Holo message sent to " + targets.size() + " player" + (targets.size() == 1 ? "" : "s")), true);
        return targets.size();
    }

    private static void give(ServerPlayer target, ItemStack stack) {
        if (!target.getInventory().add(stack)) target.drop(stack, false);
    }

    /**
     * The syringe recipe has no advancement, so it never shows in the recipe book. Crafting it once
     * would normally add it to the book; take it straight back out so it stays secret.
     */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (p.tickCount % 20 != 0 || !p.getRecipeBook().contains(SYRINGE_RECIPE)) return;
        Optional<? extends Recipe<?>> recipe = p.server.getRecipeManager().byKey(SYRINGE_RECIPE);
        recipe.ifPresent(r -> p.resetRecipes(List.of(r)));
    }
}
