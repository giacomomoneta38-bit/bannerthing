package com.example.utilitypack.module;

import com.example.utilitypack.UtilityConfig;
import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.core.Grades;
import com.example.utilitypack.item.SandevistanItem;
import com.example.utilitypack.registry.ModItems;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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

import java.util.List;
import java.util.Optional;

/**
 * /sandy give [player] [grade]     - the implant (the ONLY way to get one)
 * /sandy syringe [player] [count]  - syringes (also craftable)
 * /sandy toggle | status
 * /jarona [player]                 - Jarona (command only)
 */
public class ModCommands {
    private static final ResourceLocation SYRINGE_RECIPE = new ResourceLocation(UtilityPack.MODID, "suspicious_syringe");

    @SubscribeEvent
    public void onRegister(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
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
                            String text = Overclock.status(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> Component.literal(text), false);
                            return 1;
                        })));
        d.register(Commands.literal("jarona")
                .requires(s -> s.hasPermission(UtilityConfig.giveLevel()))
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
