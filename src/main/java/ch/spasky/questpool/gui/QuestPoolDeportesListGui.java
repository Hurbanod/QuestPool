package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.deportes.QuestPoolDeportesBet;
import ch.spasky.questpool.deportes.QuestPoolDeportesDefinition;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.deportes.QuestPoolDeportesSession;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolDeportesListGui {

    public static final int SIZE = 54;

    private QuestPoolDeportesListGui() {
    }

    public static void open(QuestPoolPlugin plugin, QuestPoolDeportesManager manager, Player viewer,
                            QuestPoolDeportesDefinition definition, QuestPoolDeportesSession session) {
        Map<UUID, List<QuestPoolDeportesBet>> byPlayer = new HashMap<>();
        for (QuestPoolDeportesBet bet : session.getBets()) {
            byPlayer.computeIfAbsent(bet.getPlayerId(), key -> new ArrayList<>()).add(bet);
        }
        if (byPlayer.isEmpty()) {
            viewer.sendMessage(plugin.msg("deportes-list-empty"));
            return;
        }

        List<UUID> players = new ArrayList<>(byPlayer.keySet());
        players.sort(Comparator.comparingDouble((UUID id) -> session.getPlayerTotalSpent(id)).reversed());

        String title = QuestPoolPlugin.colorize(plugin.getConfig().getString(
                "deportes-gui.list-title", "&8Deportes &e<name>"
        ).replace("<name>", definition.getColoredDisplayName()));

        ListHolder holder = new ListHolder(viewer.getUniqueId(), definition.getId());
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inventory);

        int slot = 0;
        for (UUID playerId : players) {
            if (slot >= 45) {
                break;
            }
            inventory.setItem(slot, buildHead(plugin, manager, definition, byPlayer.get(playerId), playerId));
            slot++;
        }

        for (int i = slot; i < SIZE; i++) {
            inventory.setItem(i, QuestPoolGuiItemFactory.filler());
        }

        viewer.openInventory(inventory);
    }

    private static ItemStack buildHead(QuestPoolPlugin plugin, QuestPoolDeportesManager manager,
                                       QuestPoolDeportesDefinition definition,
                                       List<QuestPoolDeportesBet> bets, UUID playerId) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta == null) {
            return head;
        }

        OfflinePlayer owner = Bukkit.getOfflinePlayer(playerId);
        meta.setOwningPlayer(owner);
        String name = bets.get(0).getPlayerName();
        meta.setDisplayName(QuestPoolPlugin.colorize("&f" + name));

        List<String> lore = new ArrayList<>();
        double total = bets.stream().mapToDouble(QuestPoolDeportesBet::getAmount).sum();
        lore.add(QuestPoolPlugin.colorize("&7Total apostado: &a" + total + "$"));

        if (definition.isShowPredictionsInList()) {
            for (QuestPoolDeportesBet bet : bets) {
                String summary = manager.formatPredictionSummary(definition, bet.getPredictions());
                lore.add(QuestPoolPlugin.colorize("&7" + summary + ": &e" + (int) bet.getAmount() + "$"));
            }
        }

        meta.setLore(lore);
        head.setItemMeta(meta);
        return head;
    }

    public static class ListHolder implements InventoryHolder {
        private final UUID viewerId;
        private final String poolId;
        private Inventory inventory;

        public ListHolder(UUID viewerId, String poolId) {
            this.viewerId = viewerId;
            this.poolId = poolId;
        }

        public UUID getViewerId() {
            return viewerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
