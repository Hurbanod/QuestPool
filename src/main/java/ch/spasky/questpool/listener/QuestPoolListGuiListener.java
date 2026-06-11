package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.gui.QuestPoolListGui;
import ch.spasky.questpool.gui.QuestPoolListGui.QuestPoolListGuiHolder;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class QuestPoolListGuiListener implements Listener {

    private final QuestPoolPlugin plugin;
    private final QuestPoolLotteryManager lotteryManager;

    public QuestPoolListGuiListener(QuestPoolPlugin plugin, QuestPoolLotteryManager lotteryManager) {
        this.plugin = plugin;
        this.lotteryManager = lotteryManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        InventoryHolder holder = topInventory.getHolder();
        if (!(holder instanceof QuestPoolListGuiHolder listHolder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(listHolder.getViewerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != listHolder) {
            return;
        }

        QuestPoolActiveLotterySession session = lotteryManager.getActiveSession(listHolder.getPoolId());
        if (session == null || !session.isOpen()) {
            player.closeInventory();
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("buy-not-active"), "%name%", listHolder.getPoolId()));
            return;
        }

        int slot = event.getRawSlot();
        if (slot == QuestPoolListGui.SLOT_PREVIOUS && listHolder.getPage() > 0) {
            QuestPoolListGui.open(plugin, player, session, listHolder.getPage() - 1);
            return;
        }
        if (slot == QuestPoolListGui.SLOT_NEXT && listHolder.getPage() < listHolder.getMaxPage()) {
            QuestPoolListGui.open(plugin, player, session, listHolder.getPage() + 1);
        }
    }
}
