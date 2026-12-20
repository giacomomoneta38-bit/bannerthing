package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.core.Trigger;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /sandy give [player] [grade]        - implant (the only way to get one)
 * /sandy syringe [player] [count]     - syringes, for testing (they are craftable too)
 * /sandy toggle | status | trigger <swap|sneak|command>   - for the player themself
 */
final class OverclockCommands {
    private OverclockCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("sandy")
                .then(Commands.literal("give")
                        .requires(s -> s.hasPermission(UtilityConfig.giveLevel()))
                        .executes(c -> giveImplant(c, c.getSource().getPlayerOrException(), 3))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> giveImplant(c, EntityArgument.getPlayer(c, "player"), 3))
                                .then(Commands.argument("grade", IntegerArgumentType.integer(Grades.MIN_GRADE, Grades.MAX_GRADE))
                                        .executes(c -> giveImplant(c, EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "grade"))))))
                .then(Commands.literal("syringe")
                        .requires(s -> s.hasPermission(UtilityConfig.giveLevel()))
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
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            String text = Overclock.status(p);
                            c.getSource().sendSuccess(() -> Component.literal(text), false);
                            return 1;
                        }))
                .then(Commands.literal("trigger")
                        .executes(c -> showTrigger(c))
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                        new String[]{"swap", "sneak", "command"}, b))
                                .executes(c -> setTrigger(c, StringArgumentType.getString(c, "type"))))));
    }

    private static int giveImplant(CommandContext<CommandSourceStack> c, ServerPlayer target, int grade) {
        give(target, OverclockItems.implant(grade));
        c.getSource().sendSuccess(() -> Component.literal("Gave " + target.getGameProfile().getName()
                + " a Sandevistan " + Grades.of(grade).label()), true);
        return 1;
    }

    private static int giveSyringe(CommandContext<CommandSourceStack> c, ServerPlayer target, int count) {
        give(target, OverclockItems.syringe(count));
        c.getSource().sendSuccess(() -> Component.literal("Gave " + target.getGameProfile().getName()
                + " " + count + " Suspicious Syringe" + (count == 1 ? "" : "s")), true);
        return 1;
    }

    private static void give(ServerPlayer target, ItemStack stack) {
        if (!target.getInventory().add(stack)) {
            target.drop(stack, false);
        }
    }

    private static int showTrigger(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Trigger t = Overclock.triggerOf(p);
        c.getSource().sendSuccess(() -> Component.literal("Trigger: " + t.id + " (" + t.description + ")"
                + "  |  options: swap, sneak, command"), false);
        return 1;
    }

    private static int setTrigger(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Trigger t = Trigger.parse(name);
        if (t == null) {
            c.getSource().sendFailure(Component.literal("Unknown trigger. Use swap, sneak or command."));
            return 0;
        }
        Overclock.setTrigger(p, t);
        c.getSource().sendSuccess(() -> Component.literal("Trigger set: " + t.description), false);
        return 1;
    }
}
