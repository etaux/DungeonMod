package com.example.dungeonmod.service;

import com.example.dungeonmod.blockentity.DungeonCoreBlockEntity;
import com.example.dungeonmod.data.DungeonData;
import com.example.dungeonmod.menu.DungeonCoreMenu;
import com.example.dungeonmod.region.Dungeon;
import com.example.dungeonmod.region.WandSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.UUID;

/** Business logic for the Dungeon Core GUI buttons and dungeon state text. */
public final class DungeonService {
    private DungeonService() {}

    public static String statusText(Dungeon d) {
        if (!d.isReserved()) return "Disponible";
        if (d.allObjectivesDone()) return "Objectifs accomplis";
        return "En cours";
    }

    /** One-line summary of the dungeon's objectives (count + done). */
    public static String objectiveText(Dungeon d) {
        int total = d.objectives().size();
        if (total == 0) return "Aucun objectif";
        int done = 0;
        for (com.example.dungeonmod.region.Objective o : d.objectives()) if (o.done()) done++;
        if (total == 1) {
            return d.objectives().get(0).summary();
        }
        return total + " objectifs (" + done + " accompli" + (done > 1 ? "s" : "") + ")";
    }

    /**
     * Handle a button press from the Dungeon Core menu.
     * @return a user-facing message (or null).
     */
    public static String handleCoreButton(ServerPlayer player, BlockPos corePos, int buttonId) {
        MinecraftServer server = player.getServer();
        DungeonData data = DungeonData.get(server);
        if (!(player.level().getBlockEntity(corePos) instanceof DungeonCoreBlockEntity core)) {
            return "§c[Donjon] Noyau introuvable.";
        }
        UUID did = core.getDungeonId();
        Dungeon dungeon = did != null ? data.byId(did) : null;
        boolean admin = player.hasPermissions(2);

        switch (buttonId) {
            case DungeonCoreMenu.BTN_START -> {
                if (dungeon == null) return "§c[Donjon] Ce noyau n'est lié à aucun donjon.";
                // All dungeons are instanced (the on-site mode was removed).
                return com.example.dungeonmod.instance.ActiveInstanceManager.launch(player, dungeon);
            }
            case DungeonCoreMenu.BTN_PARTY_CREATE -> {
                return PartyManager.createParty(player);
            }
            case DungeonCoreMenu.BTN_PARTY_LEAVE -> {
                return PartyManager.leave(player);
            }
            case DungeonCoreMenu.BTN_PARTY_ACCEPT -> {
                return PartyManager.accept(player);
            }
            case DungeonCoreMenu.BTN_LINK -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (!WandSelection.hasBoth(player.getUUID())) {
                    return "§e[Donjon] Sélectionnez d'abord 2 coins avec la Baguette d'Architecte.";
                }
                BlockPos a = WandSelection.getPos1(player.getUUID());
                BlockPos b = WandSelection.getPos2(player.getUUID());
                Dungeon nd = new Dungeon(UUID.randomUUID(),
                        "Donjon-" + Integer.toHexString((int) (System.nanoTime() & 0xFFFF)),
                        player.level().dimension(), a, b);
                nd.setCorePos(corePos);
                data.add(nd);
                core.setDungeonId(nd.id());
                WandSelection.clear(player.getUUID());
                return "§a[Donjon] Noyau lié à un nouveau donjon « " + nd.name() + " ».";
            }
            case DungeonCoreMenu.BTN_ENTRANCE -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Liez d'abord un donjon.";
                BlockPos look = lookedAt(player);
                if (look == null) return "§e[Donjon] Visez un bloc pour définir l'entrée.";
                dungeon.setEntrance(look.above());
                data.markDirty();
                return "§a[Donjon] Entrée définie à " + look.above().toShortString() + ".";
            }
            case DungeonCoreMenu.BTN_ADD_CHEST -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Liez d'abord un donjon.";
                BlockPos look = lookedAt(player);
                if (look == null) return "§e[Donjon] Visez un coffre à ajouter.";
                if (!dungeon.contains(player.level().dimension(), look)) {
                    return "§c[Donjon] Ce bloc n'est pas dans la zone du donjon.";
                }
                dungeon.addRewardChest(look);
                data.markDirty();
                return "§a[Donjon] Coffre de récompense ajouté (" + dungeon.rewardChests().size() + " au total).";
            }
            case DungeonCoreMenu.BTN_CYCLE_OBJ -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Liez d'abord un donjon.";
                if (dungeon.objectives().isEmpty()) {
                    dungeon.addObjective("principal", "Objectif principal");
                }
                // Cycle the FIRST objective's type (full per-objective editing is via /dungeon).
                com.example.dungeonmod.region.Objective first = dungeon.objectives().get(0);
                com.example.dungeonmod.region.Objective.Type[] vals =
                        com.example.dungeonmod.region.Objective.Type.values();
                int next = (first.type().ordinal() + 1) % vals.length;
                first.setType(vals[next]);
                data.markDirty();
                return "§a[Donjon] Objectif « " + first.id() + " » : " + first.summary();
            }
            case DungeonCoreMenu.BTN_EDIT_OBJECTIVES -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Liez d'abord un donjon.";
                openObjectiveEditor(player, corePos);
                return null;
            }
            case DungeonCoreMenu.BTN_CONFIG -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Liez d'abord un donjon.";
                openDungeonConfig(player, corePos);
                return null;
            }
            case DungeonCoreMenu.BTN_DELETE -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Aucun donjon lié.";
                java.util.UUID id = dungeon.id();
                String dname = dungeon.name();
                // Close any live instances of this template first.
                com.example.dungeonmod.instance.ActiveInstanceManager.onTemplateDeleted(server, id);
                // Unlink the core block and delete the template.
                core.setDungeonId(null);
                data.remove(id);
                return "§a[Donjon] Donjon « " + dname + " » supprimé. Le noyau est délié.";
            }
            case DungeonCoreMenu.BTN_RESET -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Aucun donjon lié.";
                int n = com.example.dungeonmod.instance.ActiveInstanceManager
                        .resetTemplateInstances(server, dungeon.id());
                return n > 0
                        ? "§a[Donjon] " + n + " instance(s) de ce donjon réinitialisée(s)."
                        : "§e[Donjon] Aucune instance active de ce donjon.";
            }
            case DungeonCoreMenu.BTN_CLEAR_CHESTS -> {
                if (!admin) return "§c[Donjon] Réservé aux admins.";
                if (dungeon == null) return "§c[Donjon] Aucun donjon lié.";
                dungeon.rewardChests().clear();
                data.markDirty();
                return "§a[Donjon] Liste des coffres de récompense vidée.";
            }
            default -> { return "§c[Donjon] Action inconnue."; }
        }
    }

    @org.jetbrains.annotations.Nullable
    /**
     * Human-readable cooldown status for the Core GUI:
     *  - "" if no run / no cooldown pending,
     *  - paused (a participant is inside) → shows remaining time + "(en pause)",
     *  - running → shows remaining time counting down.
     */
    public static String cooldownText(MinecraftServer server, Dungeon d) {
        if (!d.isReserved()) return "";
        long remaining = d.cooldownRemainingTicks();
        if (remaining < 0) return ""; // cooldown not started (run still active, everyone inside)

        // Is any participant currently inside? (then the cooldown is frozen/paused)
        boolean participantInside = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (d.isParticipant(p.getUUID())
                    && p.level().dimension().equals(d.dimension())
                    && d.contains(d.dimension(), p.blockPosition())) {
                participantInside = true;
                break;
            }
        }
        String time = InstanceManager.describeDuration(Math.max(0, remaining));
        return participantInside
                ? "§b⏸ En pause §7(" + time + " restant)"
                : "§e⏳ Reset dans §f" + time;
    }

    /** Opens (or refreshes) the objective editor screen for the given core. */
    public static void openObjectiveEditor(ServerPlayer player, BlockPos corePos) {
        player.openMenu(new net.minecraft.world.MenuProvider() {
            @Override public net.minecraft.network.chat.Component getDisplayName() {
                return net.minecraft.network.chat.Component.literal("Objectifs du donjon");
            }
            @org.jetbrains.annotations.Nullable
            @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                    int id, net.minecraft.world.entity.player.Inventory inv,
                    net.minecraft.world.entity.player.Player p) {
                return new com.example.dungeonmod.menu.ObjectiveEditMenu(id, inv, corePos);
            }
        }, buf -> new com.example.dungeonmod.menu.ObjectiveEditMenu(0, player.getInventory(), corePos).writeToBuffer(buf));
    }

    /** Opens (or refreshes) the per-dungeon configuration screen for the given core. */
    public static void openDungeonConfig(ServerPlayer player, BlockPos corePos) {
        player.openMenu(new net.minecraft.world.MenuProvider() {
            @Override public net.minecraft.network.chat.Component getDisplayName() {
                return net.minecraft.network.chat.Component.literal("Configuration du donjon");
            }
            @org.jetbrains.annotations.Nullable
            @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(
                    int id, net.minecraft.world.entity.player.Inventory inv,
                    net.minecraft.world.entity.player.Player p) {
                return new com.example.dungeonmod.menu.DungeonConfigMenu(id, inv, corePos);
            }
        }, buf -> new com.example.dungeonmod.menu.DungeonConfigMenu(0, player.getInventory(), corePos).writeToBuffer(buf));
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos lookedAt(ServerPlayer player) {
        HitResult hit = player.pick(10.0D, 1.0F, false);
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            return bhr.getBlockPos();
        }
        return null;
    }
}
