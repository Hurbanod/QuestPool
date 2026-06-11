package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.gui.QuestPoolBuyGui;
import ch.spasky.questpool.gui.QuestPoolRaffleInspectGui;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public class QuestPoolRaffleInspectListener implements Listener {

    private final QuestPoolPlugin plugin;
    private final QuestPoolLotteryManager lotteryManager;

    public QuestPoolRaffleInspectListener(QuestPoolPlugin plugin, QuestPoolLotteryManager lotteryManager) {
        this.plugin = plugin;
        this.lotteryManager = lotteryManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();
        if (!(holder instanceof QuestPoolRaffleInspectGui.QuestPoolRaffleInspectHolder inspectHolder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(inspectHolder.getViewerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != inspectHolder) {
            return;
        }

        if (event.getRawSlot() == QuestPoolRaffleInspectGui.SLOT_BACK && inspectHolder.returnsToBuy()) {
            QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(inspectHolder.getPoolId());
            if (definition == null || !lotteryManager.isSessionActive(inspectHolder.getPoolId())) {
                player.closeInventory();
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("buy-not-active"), "%name%", inspectHolder.getPoolId()));
                return;
            }
            int owned = lotteryManager.getOwnedTickets(player, inspectHolder.getPoolId());
            QuestPoolBuyGui.openWithAmount(plugin, player, definition, owned, inspectHolder.getReturnAmount());
        }
    }
}
