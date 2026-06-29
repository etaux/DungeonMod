package com.example.dungeonmod.network;

import com.example.dungeonmod.DungeonMod;
import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers DungeonMod network payloads. */
@EventBusSubscriber(modid = DungeonMod.MODID)
public final class DungeonNetwork {
    private DungeonNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        // S -> C : live info refresh for open GUIs (handled client-side only).
        registrar.playToClient(
                CoreInfoSyncPayload.TYPE,
                CoreInfoSyncPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        com.example.dungeonmod.client.LiveInfoClient.accept(payload)));

        // C -> S : set a reward-chest slot's drop chance.
        registrar.playToServer(
                SetDropChancePayload.TYPE,
                SetDropChancePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                        be.setDropChance(payload.slot(), payload.chance());
                        player.sendSystemMessage(Component.literal(
                                "§a[Donjon] Slot " + payload.slot() + " : " + payload.chance() + "%"));
                    }
                }));

        // C -> S : toggle the chest's objective lock.
        registrar.playToServer(
                ToggleChestLockPayload.TYPE,
                ToggleChestLockPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                        be.setLockedByObjective(payload.locked());
                        player.sendSystemMessage(Component.literal(payload.locked()
                                ? "§a[Donjon] Coffre VERROUILLÉ par l'objectif."
                                : "§a[Donjon] Coffre LIBRE (non lié à l'objectif)."));
                    }
                }));

        // C -> S : bind the chest to an objective id.
        registrar.playToServer(
                SetChestObjectivePayload.TYPE,
                SetChestObjectivePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                        be.setObjectiveId(payload.objectiveId());
                        player.sendSystemMessage(Component.literal(
                                payload.objectiveId().isBlank()
                                        ? "§a[Donjon] Coffre : aucun objectif spécifique (n'importe lequel)."
                                        : "§a[Donjon] Coffre lié à l'objectif/aux objectifs « " + payload.objectiveId() + " »."));
                    }
                }));

        // C -> S : set a reward chest's aura.
        registrar.playToServer(
                SetChestAuraPayload.TYPE,
                SetChestAuraPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return;
                    if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                        be.setAuraType(payload.aura());
                        String name = switch (payload.aura()) {
                            case 2 -> "§6dorée (boss)";
                            case 1 -> "§7argentée (normal)";
                            default -> "§8aucune";
                        };
                        player.sendSystemMessage(Component.literal("§a[Donjon] Aura du coffre : " + name + "§r."));
                    }
                }));

        // C -> S : reward-chest preset (copy/paste) actions.
        registrar.playToServer(
                ChestPresetPayload.TYPE,
                ChestPresetPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return;
                    var server = player.getServer();
                    var store = com.example.dungeonmod.data.ChestPresetData.get(server);
                    var registries = player.level().registryAccess();
                    String name = payload.presetName().trim();
                    switch (payload.action()) {
                        case ChestPresetPayload.SAVE -> {
                            if (name.isEmpty()) { player.sendSystemMessage(Component.literal("§cNom de preset vide.")); return; }
                            if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                                store.put(name, be.snapshotConfig(registries));
                                player.sendSystemMessage(Component.literal("§a[Donjon] Coffre sauvegardé sous « " + name + " »."));
                            }
                        }
                        case ChestPresetPayload.LOAD -> {
                            var snap = store.get(name);
                            if (snap == null) { player.sendSystemMessage(Component.literal("§cPreset introuvable : " + name)); return; }
                            if (player.level().getBlockEntity(payload.pos()) instanceof RewardChestBlockEntity be) {
                                be.applyConfig(snap.copy(), registries);
                                player.sendSystemMessage(Component.literal("§a[Donjon] Preset « " + name + " » appliqué au coffre."));
                            }
                        }
                        case ChestPresetPayload.DELETE -> {
                            player.sendSystemMessage(Component.literal(store.delete(name)
                                    ? "§a[Donjon] Preset supprimé : " + name
                                    : "§cPreset introuvable : " + name));
                        }
                        default -> {}
                    }
                }));

        // C -> S : invite a player to the party by name (from the invite GUI).
        registrar.playToServer(
                PartyInvitePayload.TYPE,
                PartyInvitePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    var server = player.getServer();
                    ServerPlayer target = server.getPlayerList().getPlayerByName(payload.targetName());
                    if (target == null) {
                        player.sendSystemMessage(Component.literal("§c[Groupe] Joueur introuvable : " + payload.targetName()));
                        return;
                    }
                    if (target.getUUID().equals(player.getUUID())) {
                        player.sendSystemMessage(Component.literal("§c[Groupe] Vous ne pouvez pas vous inviter."));
                        return;
                    }
                    player.sendSystemMessage(Component.literal(
                            com.example.dungeonmod.service.PartyManager.invite(player, target)));
                }));

        // C -> S (admin) : reset a selected player's dungeon instance.
        registrar.playToServer(
                ResetPlayerRunPayload.TYPE,
                ResetPlayerRunPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    var server = player.getServer();
                    ServerPlayer target = server.getPlayerList().getPlayerByName(payload.targetName());
                    if (target == null) {
                        player.sendSystemMessage(Component.literal("§c[Donjon] Joueur introuvable : " + payload.targetName()));
                        return;
                    }
                    boolean ok = com.example.dungeonmod.instance.ActiveInstanceManager
                            .resetPlayerInstance(server, target.getUUID());
                    player.sendSystemMessage(Component.literal(ok
                            ? "§a[Donjon] Run de " + payload.targetName() + " réinitialisé."
                            : "§e[Donjon] " + payload.targetName() + " n'a aucune instance active."));
                }));

        // C -> S : party kick-vote actions.
        registrar.playToServer(
                PartyKickPayload.TYPE,
                PartyKickPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    String msg = switch (payload.action()) {
                        case PartyKickPayload.START ->
                                com.example.dungeonmod.service.PartyManager.startKickVote(
                                        player, payload.targetName(), payload.reason());
                        case PartyKickPayload.YES ->
                                com.example.dungeonmod.service.PartyManager.castKickVote(player, true);
                        case PartyKickPayload.NO ->
                                com.example.dungeonmod.service.PartyManager.castKickVote(player, false);
                        default -> "§cAction inconnue.";
                    };
                    player.sendSystemMessage(Component.literal(msg));
                }));

        // C -> S : set a spawner's numeric config.
        registrar.playToServer(
                SetSpawnerConfigPayload.TYPE,
                SetSpawnerConfigPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    if (player.level().getBlockEntity(payload.pos())
                            instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity be) {
                        be.setMobsPerWave(payload.mobsPerWave());
                        be.setWaveCount(payload.waveCount());
                        be.setWaveIntervalTicks(payload.waveIntervalTicks());
                        be.setSpawnRange(payload.spawnRange());
                        player.sendSystemMessage(Component.literal("§a[Donjon] Config du spawner mise à jour."));
                    }
                }));

        // C -> S : add / remove a mob from a spawner.
        registrar.playToServer(
                SpawnerMobPayload.TYPE,
                SpawnerMobPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return; // admin only
                    if (player.level().getBlockEntity(payload.pos())
                            instanceof com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity be) {
                        if (payload.add()) {
                            if (!com.example.dungeonmod.blockentity.DungeonSpawnerBlockEntity.isValidMob(payload.mobId())) {
                                player.sendSystemMessage(Component.literal(
                                        "§c[Donjon] Entité inconnue : « " + payload.mobId() + " »."));
                                return;
                            }
                            be.addMob(payload.mobId());
                            player.sendSystemMessage(Component.literal("§a[Donjon] Mob ajouté : " + payload.mobId()));
                        } else {
                            be.removeMob(payload.mobId());
                            player.sendSystemMessage(Component.literal("§a[Donjon] Mob retiré : " + payload.mobId()));
                        }
                    }
                }));

        // C -> S : edit a dungeon's name + description (from the core block).
        registrar.playToServer(
                EditDungeonInfoPayload.TYPE,
                EditDungeonInfoPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return;
                    var dungeon = resolveDungeon(player, payload.corePos());
                    if (dungeon == null) {
                        player.sendSystemMessage(Component.literal("§c[Donjon] Aucun donjon lié à ce noyau."));
                        return;
                    }
                    if (!payload.name().isBlank()) dungeon.setName(payload.name().trim());
                    dungeon.setDescription(payload.desc());
                    com.example.dungeonmod.data.DungeonData.get(player.getServer()).markDirty();
                    player.sendSystemMessage(Component.literal("§a[Donjon] Informations mises à jour."));
                }));

        // C -> S : add / update / delete a dungeon objective (from the core block).
        registrar.playToServer(
                EditObjectivePayload.TYPE,
                EditObjectivePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return;
                    var dungeon = resolveDungeon(player, payload.corePos());
                    if (dungeon == null) {
                        player.sendSystemMessage(Component.literal("§c[Donjon] Aucun donjon lié à ce noyau."));
                        return;
                    }
                    com.example.dungeonmod.region.Objective.Type type;
                    try { type = com.example.dungeonmod.region.Objective.Type.valueOf(payload.objType()); }
                    catch (IllegalArgumentException e) { type = com.example.dungeonmod.region.Objective.Type.KILL_BOSS; }

                    switch (payload.action()) {
                        case EditObjectivePayload.ADD -> {
                            var o = dungeon.addObjective(payload.id(), payload.desc());
                            o.setType(type);
                            o.setTarget(payload.target());
                            o.setCount(payload.count());
                            player.sendSystemMessage(Component.literal("§a[Donjon] Objectif ajouté : " + o.id()));
                        }
                        case EditObjectivePayload.UPDATE -> {
                            var o = dungeon.objectiveById(payload.id());
                            if (o == null) { player.sendSystemMessage(Component.literal("§c[Donjon] Objectif introuvable.")); return; }
                            o.setDescription(payload.desc());
                            o.setType(type);
                            o.setTarget(payload.target());
                            o.setCount(payload.count());
                            player.sendSystemMessage(Component.literal("§a[Donjon] Objectif modifié : " + o.id()));
                        }
                        case EditObjectivePayload.DELETE -> {
                            boolean removed = dungeon.removeObjective(payload.id());
                            player.sendSystemMessage(Component.literal(removed
                                    ? "§a[Donjon] Objectif supprimé : " + payload.id()
                                    : "§c[Donjon] Objectif introuvable."));
                        }
                        default -> { return; }
                    }
                    com.example.dungeonmod.data.DungeonData.get(player.getServer()).markDirty();
                    // Reopen the editor so the client list refreshes.
                    com.example.dungeonmod.service.DungeonService.openObjectiveEditor(player, payload.corePos());
                }));

        // C -> S : per-dungeon config overrides (from the core block).
        registrar.playToServer(
                SetDungeonConfigPayload.TYPE,
                SetDungeonConfigPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (!(ctx.player() instanceof ServerPlayer player)) return;
                    if (!player.hasPermissions(2)) return;
                    var dungeon = resolveDungeon(player, payload.corePos());
                    if (dungeon == null) {
                        player.sendSystemMessage(Component.literal("§c[Donjon] Aucun donjon lié à ce noyau."));
                        return;
                    }
                    dungeon.setResetCooldownHours(Math.max(-1, payload.cooldownHours()));
                    int relock = payload.relock();
                    dungeon.setRelockOnResetOverride(relock < 0 ? -1 : (relock == 0 ? 0 : 1));
                    dungeon.setMaxRunSecondsOverride(Math.max(-1, payload.maxRunSeconds()));
                    dungeon.setMaxGroupSizeOverride(Math.max(-1, payload.maxGroupSize()));
                    dungeon.setInstanced(payload.instanced());
                    com.example.dungeonmod.data.DungeonData.get(player.getServer()).markDirty();
                    player.sendSystemMessage(Component.literal("§a[Donjon] Configuration du donjon enregistrée."));
                    // Reopen so the client reflects effective values.
                    com.example.dungeonmod.service.DungeonService.openDungeonConfig(player, payload.corePos());
                }));
    }

    @org.jetbrains.annotations.Nullable
    private static com.example.dungeonmod.region.Dungeon resolveDungeon(ServerPlayer player, net.minecraft.core.BlockPos corePos) {
        if (player.level().getBlockEntity(corePos)
                instanceof com.example.dungeonmod.blockentity.DungeonCoreBlockEntity core
                && core.getDungeonId() != null) {
            return com.example.dungeonmod.data.DungeonData.get(player.getServer()).byId(core.getDungeonId());
        }
        return null;
    }
}
