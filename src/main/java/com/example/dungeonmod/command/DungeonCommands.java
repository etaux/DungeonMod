package com.example.dungeonmod.command;

import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.WandSelection;
import com.example.dungeonmod.service.InstanceManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Minimal commands — most actions are done through the Dungeon Core GUI.
 *
 *  /dungeon pos1 | pos2      (admin) set selection corners (wand alternative)
 *  /dungeon list            list dungeons
 *  /dungeon reset <name>    (admin) reset a dungeon run
 *  /dungeon setobjtarget <name> <entityId>  (admin) set the boss/mob target id
 *  /dungeon setobjcount  <name> <n>         (admin) set the kill count
 */
public final class DungeonCommands {
    private DungeonCommands() {}

    private static final int OP = 2;

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("dungeon")
                .then(Commands.literal("pos1").executes(c -> setPos(c, true)))
                .then(Commands.literal("pos2").executes(c -> setPos(c, false)))
                .then(Commands.literal("list").executes(DungeonCommands::list))
                .then(Commands.literal("reset")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(DungeonCommands::reset)))
                .then(Commands.literal("delete")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(DungeonCommands::delete)))
                .then(Commands.literal("setobjtarget")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("entityId", StringArgumentType.string())
                                        .executes(DungeonCommands::setObjTarget))))
                .then(Commands.literal("setobjcount")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                        .executes(DungeonCommands::setObjCount))))
                .then(Commands.literal("chestchance")
                        .then(Commands.argument("slot", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 26))
                                .then(Commands.argument("percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 100))
                                        .executes(DungeonCommands::chestChance))))
                .then(Commands.literal("chestlock")
                        .then(Commands.argument("locked", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                                .executes(DungeonCommands::chestLock)))
                // ---- Name / description ----
                .then(Commands.literal("setname")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("newName", StringArgumentType.string())
                                        .executes(DungeonCommands::setName))))
                .then(Commands.literal("setdesc")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("desc", StringArgumentType.greedyString())
                                        .executes(DungeonCommands::setDesc))))
                // ---- Objectives (multi, independent) ----
                .then(Commands.literal("objlist")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(DungeonCommands::objList)))
                .then(Commands.literal("objadd")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .then(Commands.argument("desc", StringArgumentType.greedyString())
                                                .executes(DungeonCommands::objAdd)))))
                .then(Commands.literal("objremove")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .executes(DungeonCommands::objRemove))))
                .then(Commands.literal("objdesc")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .then(Commands.argument("desc", StringArgumentType.greedyString())
                                                .executes(DungeonCommands::objDesc)))))
                .then(Commands.literal("objtype")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .then(Commands.argument("type", StringArgumentType.word())
                                                .executes(DungeonCommands::objType)))))
                .then(Commands.literal("objtarget")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .then(Commands.argument("entityId", StringArgumentType.string())
                                                .executes(DungeonCommands::objTarget)))))
                .then(Commands.literal("objcount")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("objId", StringArgumentType.word())
                                        .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                                .executes(DungeonCommands::objCount)))))
                // ---- Auto-reset cooldown (per-dungeon override; -1 = use server default) ----
                .then(Commands.literal("resetcooldown")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("hours", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1, 24 * 365))
                                        .executes(DungeonCommands::resetCooldown))))
                // ---- Party (group) management (everyone) ----
                .then(Commands.literal("party")
                        .then(Commands.literal("create").executes(DungeonCommands::partyCreate))
                        .then(Commands.literal("accept").executes(DungeonCommands::partyAccept))
                        .then(Commands.literal("leave").executes(DungeonCommands::partyLeave))
                        .then(Commands.literal("info").executes(DungeonCommands::partyInfo))
                        .then(Commands.literal("invite")
                                .then(Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player())
                                        .executes(DungeonCommands::partyInvite))))
                // ---- Instances dimension ----
                .then(Commands.literal("instances")
                        .then(Commands.literal("status").executes(DungeonCommands::instancesStatus))
                        .then(Commands.literal("tp").executes(DungeonCommands::instancesTp))
                        .then(Commands.literal("copy")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(DungeonCommands::instancesCopy)))
                        .then(Commands.literal("list").executes(DungeonCommands::instancesList))
                        .then(Commands.literal("closeall").executes(DungeonCommands::instancesCloseAll)))
        );
    }

    /* ---- Instances dimension (E1) ---- */
    private static int instancesStatus(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        var server = c.getSource().getServer();
        var level = com.example.dungeonmod.instance.InstanceDimension.level(server);
        if (level == null) {
            fail(c, "§cDimension d'instances NON chargée (datapack manquant ?).");
            return 0;
        }
        ok(c, "§aDimension d'instances chargée : " + com.example.dungeonmod.instance.InstanceDimension.ID);
        return 1;
    }

    private static int instancesTp(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        var level = com.example.dungeonmod.instance.InstanceDimension.level(c.getSource().getServer());
        if (level == null) { fail(c, "§cDimension d'instances non chargée."); return 0; }
        p.teleportTo(level, 0.5, 101.0, 0.5, p.getYRot(), p.getXRot());
        ok(c, "§aTéléporté dans la dimension d'instances (0, 101, 0).");
        return 1;
    }

    /** E2 test: copy a dungeon's box to (0,100,0) in the instances dimension, then TP there. */
    private static int instancesCopy(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        var server = c.getSource().getServer();
        Dungeon d = DungeonData.get(server).byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }

        net.minecraft.server.level.ServerLevel srcLevel = server.getLevel(d.dimension());
        net.minecraft.server.level.ServerLevel dstLevel =
                com.example.dungeonmod.instance.InstanceDimension.level(server);
        if (srcLevel == null) { fail(c, "Dimension source du donjon introuvable."); return 0; }
        if (dstLevel == null) { fail(c, "§cDimension d'instances non chargée."); return 0; }

        net.minecraft.core.BlockPos dstMin = new net.minecraft.core.BlockPos(0, 100, 0);
        var job = new com.example.dungeonmod.instance.CopyJob(
                srcLevel, d.min(), d.max(), dstLevel, dstMin);
        long total = job.totalBlocks();
        // On completion, TP the admin into the copy.
        net.minecraft.core.BlockPos dstMaxCenterX = dstMin.offset(job.sizeX / 2, 1, job.sizeZ / 2);
        job.onComplete = () -> {
            p.teleportTo(dstLevel, dstMaxCenterX.getX() + 0.5, dstMin.getY() + 2.0,
                    dstMaxCenterX.getZ() + 0.5, p.getYRot(), p.getXRot());
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "§a[Donjon] Copie terminée (" + total + " blocs). Vous y êtes téléporté."));
        };
        com.example.dungeonmod.instance.InstanceCopyService.enqueue(job);
        ok(c, "§aCopie de « " + d.name() + " » lancée (" + total
                + " blocs) vers la dimension d'instances. Patientez…");
        return 1;
    }

    private static int instancesList(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        var server = c.getSource().getServer();
        var all = com.example.dungeonmod.instance.ActiveInstanceManager.all();
        if (all.isEmpty()) { ok(c, "§7Aucune instance active."); return 1; }
        ok(c, "§6Instances actives (" + all.size() + ") :");
        for (var ai : all) {
            Dungeon t = DungeonData.get(server).byId(ai.templateDungeonId);
            String name = t != null ? t.name() : ai.templateDungeonId.toString().substring(0, 8);
            ok(c, "§7- §f" + name + " §7slot " + ai.slot + (ai.copying ? " §e(copie…)" : "")
                    + " §8@" + ai.min.toShortString());
        }
        return 1;
    }

    private static int instancesCloseAll(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        int n = com.example.dungeonmod.instance.ActiveInstanceManager.closeAll(c.getSource().getServer());
        // Also rescue anyone still inside the instances dimension.
        com.example.dungeonmod.instance.ActiveInstanceManager.rescueStrandedPlayers(c.getSource().getServer());
        ok(c, "§a" + n + " instance(s) fermée(s) et nettoyée(s).");
        return 1;
    }

    /* ---- Party commands ---- */
    private static int partyCreate(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        ok(c, com.example.dungeonmod.service.PartyManager.createParty(p));
        return 1;
    }

    private static int partyAccept(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        ok(c, com.example.dungeonmod.service.PartyManager.accept(p));
        return 1;
    }

    private static int partyLeave(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        ok(c, com.example.dungeonmod.service.PartyManager.leave(p));
        return 1;
    }

    private static int partyInfo(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        ok(c, "§dGroupe : §r" + com.example.dungeonmod.service.PartyManager.describe(p.getServer(), p.getUUID()));
        return 1;
    }

    private static int partyInvite(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) { fail(c, "Joueur uniquement."); return 0; }
        try {
            ServerPlayer target = net.minecraft.commands.arguments.EntityArgument.getPlayer(c, "player");
            if (target.getUUID().equals(p.getUUID())) { fail(c, "Vous ne pouvez pas vous inviter vous-même."); return 0; }
            ok(c, com.example.dungeonmod.service.PartyManager.invite(p, target));
            return 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            fail(c, "Joueur introuvable.");
            return 0;
        }
    }

    private static int resetCooldown(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        int hours = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "hours");
        d.setResetCooldownHours(hours);
        DungeonData.get(c.getSource().getServer()).markDirty();
        if (hours < 0) {
            ok(c, "Cooldown de reset : §fpar défaut serveur (" + com.example.dungeonmod.config.DungeonConfig.AUTO_RESET_COOLDOWN_HOURS.get() + "h)");
        } else if (hours == 0) {
            ok(c, "Cooldown de reset : §fdésactivé (pas d'auto-reset)");
        } else {
            ok(c, "Cooldown de reset : §f" + hours + "h");
        }
        return 1;
    }

    /* ---- Name / description ---- */
    private static int setName(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        d.setName(StringArgumentType.getString(c, "newName"));
        data.markDirty();
        ok(c, "Nom du donjon : " + d.name());
        return 1;
    }

    private static int setDesc(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        d.setDescription(StringArgumentType.getString(c, "desc"));
        data.markDirty();
        ok(c, "Description : " + d.description());
        return 1;
    }

    /* ---- Objectives ---- */
    @org.jetbrains.annotations.Nullable
    private static Dungeon dgn(CommandContext<CommandSourceStack> c) {
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return null; }
        return d;
    }

    private static int objList(CommandContext<CommandSourceStack> c) {
        Dungeon d = dgn(c); if (d == null) return 0;
        ok(c, "§6Objectifs de « " + d.name() + " » (" + d.objectives().size() + ") :");
        for (com.example.dungeonmod.region.Objective o : d.objectives()) {
            ok(c, "§7- §e" + o.id() + " §7: §f" + o.description() + " §8(" + o.summary()
                    + (o.done() ? " §a✔" : "") + "§8)");
        }
        return 1;
    }

    private static int objAdd(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        com.example.dungeonmod.region.Objective o =
                d.addObjective(StringArgumentType.getString(c, "objId"), StringArgumentType.getString(c, "desc"));
        DungeonData.get(c.getSource().getServer()).markDirty();
        ok(c, "Objectif ajouté : §e" + o.id() + " §7(" + o.description() + ")");
        return 1;
    }

    private static int objRemove(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        boolean removed = d.removeObjective(StringArgumentType.getString(c, "objId"));
        DungeonData.get(c.getSource().getServer()).markDirty();
        if (removed) ok(c, "Objectif supprimé.");
        else fail(c, "Objectif introuvable.");
        return removed ? 1 : 0;
    }

    private static int objDesc(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        com.example.dungeonmod.region.Objective o = d.objectiveById(StringArgumentType.getString(c, "objId"));
        if (o == null) { fail(c, "Objectif introuvable."); return 0; }
        o.setDescription(StringArgumentType.getString(c, "desc"));
        DungeonData.get(c.getSource().getServer()).markDirty();
        ok(c, "Description de « " + o.id() + " » : " + o.description());
        return 1;
    }

    private static int objType(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        com.example.dungeonmod.region.Objective o = d.objectiveById(StringArgumentType.getString(c, "objId"));
        if (o == null) { fail(c, "Objectif introuvable."); return 0; }
        try {
            o.setType(com.example.dungeonmod.region.Objective.Type.valueOf(
                    StringArgumentType.getString(c, "type").toUpperCase()));
        } catch (IllegalArgumentException e) {
            fail(c, "Type invalide. Utilisez KILL_BOSS, KILL_COUNT ou MANUAL.");
            return 0;
        }
        DungeonData.get(c.getSource().getServer()).markDirty();
        ok(c, "Type de « " + o.id() + " » : " + o.summary());
        return 1;
    }

    private static int objTarget(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        com.example.dungeonmod.region.Objective o = d.objectiveById(StringArgumentType.getString(c, "objId"));
        if (o == null) { fail(c, "Objectif introuvable."); return 0; }
        o.setTarget(StringArgumentType.getString(c, "entityId"));
        DungeonData.get(c.getSource().getServer()).markDirty();
        ok(c, "Cible de « " + o.id() + " » : " + o.target());
        return 1;
    }

    private static int objCount(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        Dungeon d = dgn(c); if (d == null) return 0;
        com.example.dungeonmod.region.Objective o = d.objectiveById(StringArgumentType.getString(c, "objId"));
        if (o == null) { fail(c, "Objectif introuvable."); return 0; }
        o.setCount(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "count"));
        DungeonData.get(c.getSource().getServer()).markDirty();
        ok(c, "Nombre à tuer pour « " + o.id() + " » : " + o.count());
        return 1;
    }

    private static int setPos(CommandContext<CommandSourceStack> c, boolean first) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return 0;
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        var pos = p.blockPosition();
        if (first) WandSelection.setPos1(p.getUUID(), pos); else WandSelection.setPos2(p.getUUID(), pos);
        ok(c, "Coin " + (first ? "1" : "2") + " : " + pos.toShortString());
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        DungeonData data = DungeonData.get(c.getSource().getServer());
        if (data.all().isEmpty()) { fail(c, "Aucun donjon."); return 0; }
        ok(c, "§6Donjons (" + data.all().size() + ") :");
        for (Dungeon d : data.all()) {
            ok(c, "§7- §f" + d.name() + " §7[" + com.example.dungeonmod.service.DungeonService.statusText(d)
                    + "] coffres=" + d.rewardChests().size());
        }
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        int n = com.example.dungeonmod.instance.ActiveInstanceManager
                .resetTemplateInstances(c.getSource().getServer(), d.id());
        ok(c, n > 0 ? n + " instance(s) réinitialisée(s)." : "Aucune instance active.");
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        var server = c.getSource().getServer();
        DungeonData data = DungeonData.get(server);
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        java.util.UUID id = d.id();
        String name = d.name();
        com.example.dungeonmod.instance.ActiveInstanceManager.onTemplateDeleted(server, id);
        data.remove(id);
        ok(c, "Donjon « " + name + " » supprimé.");
        return 1;
    }

    private static int setObjTarget(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        if (d.objectives().isEmpty()) d.addObjective("principal", "Objectif principal");
        com.example.dungeonmod.region.Objective o = d.objectives().get(0);
        o.setTarget(StringArgumentType.getString(c, "entityId"));
        data.markDirty();
        ok(c, "Cible d'objectif « " + o.id() + " » : " + o.target());
        return 1;
    }

    private static int setObjCount(CommandContext<CommandSourceStack> c) {
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        DungeonData data = DungeonData.get(c.getSource().getServer());
        Dungeon d = data.byName(StringArgumentType.getString(c, "name"));
        if (d == null) { fail(c, "Donjon introuvable."); return 0; }
        if (d.objectives().isEmpty()) d.addObjective("principal", "Objectif principal");
        com.example.dungeonmod.region.Objective o = d.objectives().get(0);
        o.setCount(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "count"));
        data.markDirty();
        ok(c, "Nombre à tuer « " + o.id() + " » : " + o.count());
        return 1;
    }

    /** Set the drop chance of a reward-chest template slot. Aim at the chest you look at. */
    private static int chestChance(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return 0;
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        int slot = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "slot");
        int percent = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "percent");

        var hit = p.pick(10.0D, 1.0F, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult bhr)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            fail(c, "Visez un Coffre de Récompense."); return 0;
        }
        if (!(p.level().getBlockEntity(bhr.getBlockPos())
                instanceof com.example.dungeonmod.blockentity.RewardChestBlockEntity be)) {
            fail(c, "Le bloc visé n'est pas un Coffre de Récompense."); return 0;
        }
        be.setDropChance(slot, percent);
        ok(c, "Slot " + slot + " : " + percent + "% de chance de drop.");
        return 1;
    }

    /** Toggle whether the looked-at reward chest is locked by the dungeon objective. */
    private static int chestLock(CommandContext<CommandSourceStack> c) {
        ServerPlayer p = c.getSource().getPlayer();
        if (p == null) return 0;
        if (!c.getSource().hasPermission(OP)) { fail(c, "Réservé aux admins."); return 0; }
        boolean locked = com.mojang.brigadier.arguments.BoolArgumentType.getBool(c, "locked");
        var hit = p.pick(10.0D, 1.0F, false);
        if (!(hit instanceof net.minecraft.world.phys.BlockHitResult bhr)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            fail(c, "Visez un Coffre de Récompense."); return 0;
        }
        if (!(p.level().getBlockEntity(bhr.getBlockPos())
                instanceof com.example.dungeonmod.blockentity.RewardChestBlockEntity be)) {
            fail(c, "Le bloc visé n'est pas un Coffre de Récompense."); return 0;
        }
        be.setLockedByObjective(locked);
        ok(c, "Coffre " + (locked ? "VERROUILLÉ par l'objectif." : "LIBRE (non lié à l'objectif)."));
        return 1;
    }

    private static void ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSuccess(() -> Component.literal("§a[Donjon] " + s), false);
    }
    private static int fail(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendFailure(Component.literal("§c[Donjon] " + s));
        return 0;
    }
}
