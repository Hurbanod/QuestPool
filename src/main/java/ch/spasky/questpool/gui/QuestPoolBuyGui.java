package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

public class QuestPoolBuyGui {

    public static final int SLOT_MINUS = 11;
    public static final int SLOT_DISPLAY = 13;
    public static final int SLOT_PLUS = 15;
    public static final int SLOT_INSPECT = 16;
    public static final int SLOT_CONFIRM = 22;

    private QuestPoolBuyGui() {
    }

    public static void open(QuestPoolPlugin plugin, Player player, QuestPoolLotteryDefinition definition,
                            int ownedTickets) {
        openWithAmount(plugin, player, definition, ownedTickets, 1);
    }

    public static void openWithAmount(QuestPoolPlugin plugin, Player player, QuestPoolLotteryDefinition definition,
                                      int ownedTickets, int initialAmount) {
        int maxAmount = Math.max(0, definition.getMaxTicketsPerPlayer() - ownedTickets);
        if (maxAmount <= 0) {
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("buy-max-reached"),
                    "%max%", String.valueOf(definition.getMaxTicketsPerPlayer())
            ));
            return;
        }

        QuestPoolBuyGuiHolder holder = new QuestPoolBuyGuiHolder(
                player.getUniqueId(),
                definition.getId(),
                Math.max(1, Math.min(maxAmount, initialAmount)),
                maxAmount
        );

        String titleKey = definition.getType() == QuestPoolPoolType.RAFFLE
                ? "buy-gui.raffle.title" : "buy-gui.lottery.title";
        String title = QuestPoolPlugin.colorize(plugin.getConfig().getString(
                titleKey, "&8Comprar tickets"
        ).replace("<name>", definition.getColoredDisplayName()));

        Inventory inventory = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inventory);
        refresh(plugin, inventory, holder, definition);
        player.openInventory(inventory);
    }

    public static void refresh(QuestPoolPlugin plugin, Inventory inventory, QuestPoolBuyGuiHolder holder,
                               QuestPoolLotteryDefinition definition) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, QuestPoolGuiItemFactory.filler());
        }

        int amount = holder.getSelectedAmount();
        int maxAmount = holder.getMaxAmount();

        inventory.setItem(SLOT_MINUS, QuestPoolGuiItemFactory.minusButton(plugin, definition, amount, maxAmount));
        inventory.setItem(SLOT_DISPLAY, QuestPoolGuiItemFactory.ticketDisplay(plugin, definition, amount, maxAmount));
        inventory.setItem(SLOT_PLUS, QuestPoolGuiItemFactory.plusButton(plugin, definition, amount, maxAmount));
        inventory.setItem(SLOT_CONFIRM, QuestPoolGuiItemFactory.confirmButton(plugin, definition, amount, maxAmount));

        if (definition.getType() == QuestPoolPoolType.RAFFLE) {
            inventory.setItem(SLOT_INSPECT, QuestPoolRaffleInspectGui.inspectButton(plugin));
        }
    }

    public static class QuestPoolBuyGuiHolder implements InventoryHolder {

        private final UUID playerId;
        private final String poolId;
        private int selectedAmount;
        private final int maxAmount;
        private Inventory inventory;

        public QuestPoolBuyGuiHolder(UUID playerId, String poolId, int selectedAmount, int maxAmount) {
            this.playerId = playerId;
            this.poolId = poolId;
            this.selectedAmount = selectedAmount;
            this.maxAmount = maxAmount;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public int getSelectedAmount() {
            return selectedAmount;
        }

        public void setSelectedAmount(int selectedAmount) {
            this.selectedAmount = Math.max(1, Math.min(maxAmount, selectedAmount));
        }

        public int getMaxAmount() {
            return maxAmount;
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
