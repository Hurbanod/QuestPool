package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.gui.QuestPoolRewardsGui;
import ch.spasky.questpool.gui.QuestPoolRewardsGui.QuestPoolRewardsGuiHolder;
import ch.spasky.questpool.rewards.QuestPoolPendingReward;
import ch.spasky.questpool.rewards.QuestPoolPendingRewardManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

public class QuestPoolRewardsGuiListener implements Listener {

    private final QuestPoolPlugin plugin;
    private final QuestPoolPendingRewardManager rewardManager;

    public QuestPoolRewardsGuiListener(QuestPoolPlugin plugin, QuestPoolPendingRewardManager rewardManager) {
        this.plugin = plugin;
        this.rewardManager = rewardManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        InventoryHolder holder = topInventory.getHolder();
        if (!(holder instanceof QuestPoolRewardsGuiHolder rewardsHolder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(rewardsHolder.getPlayerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != rewardsHolder) {
            return;
        }

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= 45) {
            return;
        }

        String rewardId = rewardsHolder.getRewardId(slot);
        if (rewardId == null) {
            return;
        }

        QuestPoolPendingRewardManager.ClaimResult result = rewardManager.claimReward(player, rewardId);
        if (result == QuestPoolPendingRewardManager.ClaimResult.SUCCESS) {
            List<QuestPoolPendingReward> remaining = rewardManager.getRewards(
                    player.getUniqueId(), rewardsHolder.getType());
            if (remaining.isEmpty()) {
                player.closeInventory();
            } else {
                QuestPoolRewardsGui.open(plugin, player, remaining, rewardsHolder.getType());
            }
        }
    }
}
