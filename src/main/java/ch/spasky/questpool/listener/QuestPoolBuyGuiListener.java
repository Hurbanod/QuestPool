package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.gui.QuestPoolBuyGui;
import ch.spasky.questpool.gui.QuestPoolBuyGui.QuestPoolBuyGuiHolder;
import ch.spasky.questpool.gui.QuestPoolRaffleInspectGui;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class QuestPoolBuyGuiListener implements Listener {

    private final QuestPoolPlugin plugin;
    private final QuestPoolLotteryManager lotteryManager;

    public QuestPoolBuyGuiListener(QuestPoolPlugin plugin, QuestPoolLotteryManager lotteryManager) {
        this.plugin = plugin;
        this.lotteryManager = lotteryManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory clickedInventory = event.getClickedInventory();
        Inventory topInventory = event.getView().getTopInventory();
        InventoryHolder holder = topInventory.getHolder();

        if (!(holder instanceof QuestPoolBuyGuiHolder buyHolder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(buyHolder.getPlayerId())) {
            return;
        }
        if (clickedInventory == null || clickedInventory.getHolder() != buyHolder) {
            return;
        }

        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(buyHolder.getPoolId());
        if (definition == null || !lotteryManager.isSessionActive(buyHolder.getPoolId())) {
            player.closeInventory();
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("buy-not-active"), "%name%", buyHolder.getPoolId()));
            return;
        }

        int slot = event.getRawSlot();
        if (slot == QuestPoolBuyGui.SLOT_MINUS) {
            buyHolder.setSelectedAmount(buyHolder.getSelectedAmount() - 1);
            QuestPoolBuyGui.refresh(plugin, topInventory, buyHolder, definition);
            return;
        }
        if (slot == QuestPoolBuyGui.SLOT_PLUS) {
            buyHolder.setSelectedAmount(buyHolder.getSelectedAmount() + 1);
            QuestPoolBuyGui.refresh(plugin, topInventory, buyHolder, definition);
            return;
        }
        if (slot == QuestPoolBuyGui.SLOT_INSPECT) {
            QuestPoolRaffleInspectGui.openFromBuy(plugin, player, definition, buyHolder.getSelectedAmount());
            return;
        }
        if (slot == QuestPoolBuyGui.SLOT_CONFIRM) {
            confirmPurchase(player, buyHolder);
        }
    }

    private void confirmPurchase(Player player, QuestPoolBuyGuiHolder buyHolder) {
        String poolId = buyHolder.getPoolId();
        int amount = buyHolder.getSelectedAmount();

        QuestPoolLotteryManager.BuyOutcome outcome = lotteryManager.buyTickets(player, poolId, amount);
        switch (outcome.getResult()) {
            case SUCCESS -> {
                QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(poolId);
                int owned = lotteryManager.getOwnedTickets(player, poolId);
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("buy-success"),
                        "%amount%", String.valueOf(outcome.getTicketsBought()),
                        "%name%", poolId,
                        "%cost%", String.valueOf(outcome.getCostPaid()),
                        "%owned%", String.valueOf(owned),
                        "%max%", String.valueOf(definition.getMaxTicketsPerPlayer())
                ));
                player.closeInventory();
            }
            case NOT_ACTIVE -> {
                player.closeInventory();
                player.sendMessage(plugin.applyPlaceholders(plugin.msg("buy-not-active"), "%name%", poolId));
            }
            case MAX_REACHED -> {
                player.closeInventory();
                QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(poolId);
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("buy-max-reached"),
                        "%max%", definition != null ? String.valueOf(definition.getMaxTicketsPerPlayer()) : "?"
                ));
            }
            case NOT_ENOUGH_MONEY -> {
                QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(poolId);
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("buy-not-enough-money"),
                        "%cost%", String.valueOf(outcome.getCostPaid())
                ));
                if (definition != null) {
                    QuestPoolBuyGui.refresh(plugin, buyHolder.getInventory(), buyHolder, definition);
                }
            }
            case INVALID_AMOUNT -> player.sendMessage(plugin.msg("buy-invalid-amount"));
            case ECONOMY_MISSING -> {
                player.closeInventory();
                player.sendMessage(plugin.msg("economy-missing"));
            }
        }
    }
}
