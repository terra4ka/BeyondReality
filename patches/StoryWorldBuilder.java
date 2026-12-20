package com.beyondreality.world;

import com.beyondreality.cinematic.CinematicManager;
import com.beyondreality.progression.ProgressionManager;
import com.beyondreality.quest.QuestManager;
import com.beyondreality.npc.StoryNpcEntity;
import com.beyondreality.save.StorySaveData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Creates the curated Chapter 1 map inside a fresh, dedicated Minecraft save.
 * The map is intentionally built around fixed coordinates so its authored
 * locations and quest triggers stay deterministic.
 */
public final class StoryWorldBuilder {
    private static final String WORLD_FLAG = "story_world_created";
    private static final String QUEST_ID = "beyondreality:chapter1_awakening";

    private static final List<String> BUILD_COMMANDS = List.of(
        // Clear the authored play space above the new ground plane.
        "fill -40 65 -40 40 67 40 air",
        "fill -40 68 -40 40 70 40 air",
        "fill -40 71 -40 40 73 40 air",
        "fill -40 74 -40 40 76 40 air",
        "fill -40 77 -40 40 79 40 air",
        "fill -40 80 -40 40 82 40 air",
        "fill -40 83 -40 40 85 40 air",
        "fill -40 86 -40 40 88 40 air",
        "fill -40 89 -40 40 91 40 air",

        // Stable terrain base and grass surface.
        "fill -40 60 -40 40 60 40 deepslate",
        "fill -40 61 -40 40 61 40 stone",
        "fill -40 62 -40 40 62 40 dirt",
        "fill -40 63 -40 40 63 40 dirt",
        "fill -40 64 -40 40 64 40 grass_block",

        // Broken perimeter wall.
        "fill -40 65 -40 40 70 -39 deepslate_bricks",
        "fill -40 65 39 40 70 40 deepslate_bricks",
        "fill -40 65 -38 -39 70 38 deepslate_bricks",
        "fill 39 65 -38 40 70 38 deepslate_bricks",
        "fill -40 68 -39 -34 71 -39 cracked_deepslate_bricks",
        "fill 34 68 39 40 71 39 mossy_stone_bricks",
        "fill -39 65 -39 -36 67 -36 mossy_cobblestone",
        "fill 36 65 36 39 68 39 mossy_cobblestone",

        // Worn trail from the camp to the rift.
        "fill -3 64 4 3 64 29 gravel",
        "fill -2 64 -8 2 64 4 coarse_dirt",
        "fill -1 64 -18 1 64 -8 gravel",
        "setblock -4 64 20 stone_bricks",
        "setblock 4 64 8 mossy_stone_bricks",

        // Starting camp and shelter.
        "fill -10 64 27 10 64 40 coarse_dirt",
        "fill -7 64 29 7 64 38 spruce_planks",
        "fill -6 65 29 -6 67 29 spruce_log",
        "fill 6 65 29 6 67 29 spruce_log",
        "fill -6 65 38 -6 67 38 spruce_log",
        "fill 6 65 38 6 67 38 spruce_log",
        "fill -6 67 29 6 67 38 gray_wool",
        "fill -5 68 29 5 68 38 gray_wool",
        "fill -4 69 30 4 69 37 gray_wool",
        "fill -5 65 30 5 66 37 air",
        "fill -2 65 38 2 66 38 air",
        "setblock -8 65 31 lantern",
        "setblock 8 65 31 lantern",
        "setblock -8 65 37 lantern",
        "setblock 8 65 37 lantern",
        "setblock -4 65 34 barrel",
        "setblock 4 65 34 chest",
        "setblock 0 65 25 campfire[lit=true]",
        "setblock -3 65 25 spruce_fence",
        "setblock -3 66 25 lantern",
        "setblock 3 65 25 spruce_fence",
        "setblock 3 66 25 lantern",

        // Fractured beacon crater and its three interactive signal anchors.
        "fill -10 64 -10 10 64 10 polished_blackstone_bricks",
        "fill -7 60 -7 7 64 7 air",
        "fill -7 59 -7 7 59 7 crying_obsidian",
        "fill -5 59 -5 5 59 5 amethyst_block",
        "fill -2 59 -2 2 59 2 crying_obsidian",
        "fill -1 65 -8 1 72 -8 crying_obsidian",
        "fill -1 65 8 1 70 8 crying_obsidian",
        "fill -8 65 -1 -8 70 1 crying_obsidian",
        "fill 8 65 -1 8 72 1 crying_obsidian",
        "setblock 0 63 0 end_rod",
        "setblock 0 62 0 end_rod",
        "setblock 0 61 0 end_rod",
        "setblock -8 64 0 crying_obsidian",
        "setblock 8 64 0 amethyst_block",
        "setblock 0 64 -8 calcite",
        "setblock -8 65 0 polished_blackstone_button[face=floor,facing=north]",
        "setblock 8 65 0 polished_blackstone_button[face=floor,facing=south]",
        "setblock 0 65 -8 polished_blackstone_button[face=floor,facing=east]",
        "setblock -9 65 0 soul_lantern",
        "setblock 9 65 0 soul_lantern",
        "setblock 0 65 -9 soul_lantern",
        "setblock 0 65 9 soul_lantern",
        "setblock -8 65 -8 amethyst_block",
        "setblock 8 65 -8 amethyst_block",
        "setblock -8 65 8 amethyst_block",
        "setblock 8 65 8 amethyst_block",

        // Abandoned research station north of the rift.
        "fill -14 64 -39 14 64 -20 polished_deepslate",
        "fill -14 65 -39 -13 72 -20 deepslate_bricks",
        "fill 13 65 -39 14 72 -20 deepslate_bricks",
        "fill -13 65 -39 13 72 -38 deepslate_bricks",
        "fill -13 65 -21 -4 72 -20 deepslate_bricks",
        "fill 4 65 -21 13 72 -20 deepslate_bricks",
        "fill -13 73 -38 -6 73 -21 deepslate_tiles",
        "fill 4 73 -38 13 73 -21 deepslate_tiles",
        "fill -14 68 -33 -14 70 -28 tinted_glass",
        "fill 14 68 -33 14 70 -28 tinted_glass",
        "fill -3 65 -34 3 65 -34 polished_blackstone",
        "setblock -7 65 -30 smithing_table",
        "setblock 7 65 -30 lectern",
        "setblock 8 65 -30 polished_blackstone_button[face=floor,facing=west]",
        "setblock 0 65 -35 beacon",
        "setblock 0 66 -35 lightning_rod",
        "setblock -9 65 -24 barrel",
        "setblock 9 65 -24 chest",
        "setblock -10 66 -37 lantern",
        "setblock 10 66 -37 soul_lantern",
        "fill 10 65 -27 14 68 -24 air",
        "fill -2 73 -30 2 73 -24 air",

        // Damaged observation tower on the eastern ridge.
        "fill 23 64 -7 35 64 7 andesite",
        "fill 23 65 -7 24 78 7 stone_bricks",
        "fill 34 65 -7 35 78 7 stone_bricks",
        "fill 25 65 -7 33 78 -6 stone_bricks",
        "fill 25 65 6 33 78 7 stone_bricks",
        "fill 25 65 -5 33 77 5 air",
        "fill 25 78 -7 33 78 7 polished_blackstone_bricks",
        "fill 23 65 -1 23 68 1 air",
        "fill 23 70 -4 23 72 -2 tinted_glass",
        "fill 35 70 2 35 72 4 tinted_glass",
        "fill 27 79 -7 31 79 7 cracked_stone_bricks",
        "setblock 29 79 0 end_rod",
        "setblock 26 65 0 ladder[facing=west]",
        "setblock 29 65 -3 lantern",
        "setblock 29 65 3 lantern",

        // Collapsed structures and debris to the west.
        "fill -36 64 -8 -20 64 8 mossy_stone_bricks",
        "fill -36 65 -8 -35 68 8 mossy_stone_bricks",
        "fill -36 65 -8 -20 67 -7 cracked_stone_bricks",
        "fill -22 65 0 -20 70 2 stone_bricks",
        "fill -34 65 6 -29 66 8 cobblestone",
        "fill -31 65 -1 -29 69 1 stone_bricks",
        "fill -27 65 -7 -25 67 -5 mossy_cobblestone",
        "setblock -30 68 -1 chain",
        "setblock -26 65 4 lantern",
        "setblock -34 65 2 chest",

        // Sparse, overgrown edge of the map.
        "fill -34 65 24 -34 70 24 dark_oak_log",
        "fill -36 68 22 -32 71 26 dark_oak_leaves[persistent=true]",
        "fill 34 65 24 34 71 24 spruce_log",
        "fill 32 69 22 36 72 26 spruce_leaves[persistent=true]",
        "fill -34 65 -25 -34 71 -25 spruce_log",
        "fill -36 69 -27 -32 72 -23 spruce_leaves[persistent=true]",
        "fill 34 65 -26 34 70 -26 dark_oak_log",
        "fill 32 68 -28 36 71 -24 dark_oak_leaves[persistent=true]",
        "setblock -20 65 19 moss_block",
        "setblock 20 65 20 moss_block",
        "setblock -18 65 -16 mossy_cobblestone",
        "setblock 18 65 -17 mossy_cobblestone"
    );

    private StoryWorldBuilder() {
    }

    public static void registerInteractionEvents() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
                || !(player instanceof ServerPlayer serverPlayer)
                || !(entity instanceof StoryNpcEntity npc)
                || !"beyondreality:observer".equals(npc.getProfileId())) {
                return InteractionResult.PASS;
            }

            StorySaveData save = StorySaveData.get(serverPlayer.serverLevel().getServer());
            if (save.isQuestActive(QUEST_ID) && save.hasFlagValue("beacon_reactivated", "true")) {
                QuestManager.advanceObjective(serverPlayer, QUEST_ID, "return_to_observer", 1);
            }
            return InteractionResult.PASS;
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }

            BlockPos pos = hitResult.getBlockPos();
            StorySaveData storySave = StorySaveData.get(serverPlayer.serverLevel().getServer());
            if (pos.getX() == 8 && pos.getY() == 65 && pos.getZ() == -30) {
                if (storySave.isQuestActive("beyondreality:side_echo_signal")
                    && storySave.hasFlagValue("station_investigation_started", "true")
                    && !storySave.hasFlagValue("echo_decoded", "true")) {
                    ProgressionManager.setStoryFlag(serverPlayer, "echo_decoded", "true");
                    serverPlayer.sendSystemMessage(Component.literal("Запись расшифрована. В архиве обнаружена передача после закрытия эксперимента."));
                }
                return InteractionResult.PASS;
            }

            String flag = null;
            String label = null;
            if (pos.getX() == -8 && pos.getY() == 65 && pos.getZ() == 0) {
                flag = "signal_anchor_1";
                label = "Западный узел синхронизирован.";
            } else if (pos.getX() == 8 && pos.getY() == 65 && pos.getZ() == 0) {
                flag = "signal_anchor_2";
                label = "Восточный узел синхронизирован.";
            } else if (pos.getX() == 0 && pos.getY() == 65 && pos.getZ() == -8) {
                flag = "signal_anchor_3";
                label = "Северный узел синхронизирован.";
            }

            if (flag == null) {
                return InteractionResult.PASS;
            }

            StorySaveData save = storySave;
            if (!save.isQuestActive(QUEST_ID) || save.hasFlagValue(flag, "true")) {
                return InteractionResult.PASS;
            }

            ProgressionManager.setStoryFlag(serverPlayer, flag, "true");
            serverPlayer.sendSystemMessage(Component.literal(label));
            if (save.hasFlagValue("signal_anchor_1", "true")
                && save.hasFlagValue("signal_anchor_2", "true")
                && save.hasFlagValue("signal_anchor_3", "true")) {
                ProgressionManager.setStoryFlag(serverPlayer, "beacon_reactivated", "true");
                serverPlayer.sendSystemMessage(Component.literal("Маяк ожил. Вернись к Наблюдателю."));
            }
            return InteractionResult.PASS;
        });
    }

    public static int start(
        CommandDispatcher<CommandSourceStack> dispatcher,
        CommandContext<CommandSourceStack> context
    ) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        StorySaveData save = StorySaveData.get(player.serverLevel().getServer());

        if (save.hasFlagValue(WORLD_FLAG, "true")) {
            context.getSource().sendSuccess(
                () -> Component.literal("Сюжетная карта уже создана в этом сохранении. Создай новое сохранение для нового прохождения."),
                false
            );
            return 0;
        }

        for (String command : BUILD_COMMANDS) {
            dispatcher.execute(command, context.getSource());
        }

        dispatcher.execute("setworldspawn 0 65 36", context.getSource());
        dispatcher.execute("spawnpoint @s 0 65 36", context.getSource());
        dispatcher.execute("tp @s 0.5 65 36.5 180 0", context.getSource());
        dispatcher.execute(
            "summon beyondreality:story_npc 3.5 65 34.5 {ProfileId:\"beyondreality:observer\"}",
            context.getSource()
        );
        dispatcher.execute("give @s compass 1", context.getSource());
        dispatcher.execute("give @s torch 8", context.getSource());
        dispatcher.execute("give @s cooked_beef 6", context.getSource());
        dispatcher.execute("time set midnight", context.getSource());
        dispatcher.execute("weather rain 1000000", context.getSource());
        dispatcher.execute("gamerule doDaylightCycle false", context.getSource());
        dispatcher.execute("gamerule doWeatherCycle false", context.getSource());
        dispatcher.execute("gamerule doFireTick false", context.getSource());
        dispatcher.execute("title @s times 20 90 30", context.getSource());
        dispatcher.execute(
            "title @s title {\"text\":\"ЗА ГРАНЬЮ РЕАЛЬНОСТИ\",\"color\":\"dark_purple\",\"bold\":true}",
            context.getSource()
        );
        dispatcher.execute(
            "title @s subtitle {\"text\":\"Глава I — Пробуждение за гранью\",\"color\":\"gray\"}",
            context.getSource()
        );
        dispatcher.execute(
            "playsound minecraft:ambient.cave ambient @s 0 65 36 0.8 0.65",
            context.getSource()
        );
        dispatcher.execute(
            "playsound minecraft:block.beacon.ambient ambient @s 0 65 0 0.65 0.7",
            context.getSource()
        );
        dispatcher.execute(
            "particle minecraft:reverse_portal 0 66 0 2 2 2 0.08 120 force",
            context.getSource()
        );

        save.setFlag(WORLD_FLAG, "true");
        save.setFlag("chapter1_started", "true");
        CinematicManager.startScene(player, "beyondreality:chapter1_intro");

        context.getSource().sendSuccess(
            () -> Component.literal("Глава 1 запущена. После вступительной сцены поговори с Наблюдателем у лагеря."),
            false
        );
        return 1;
    }
}
