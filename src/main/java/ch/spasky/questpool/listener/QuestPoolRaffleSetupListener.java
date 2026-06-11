package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class QuestPoolRaffleSetupListener implements Listener {

    public static final int SETUP_SIZE = 54;

    private final QuestPoolLotteryManager lotteryManager;

    public QuestPoolRaffleSetupListener(QuestPoolLotteryManager lotteryManager) {
        this.lotteryManager = lotteryManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof QuestPoolRaffleSetupHolder)) {
            return;
        }

        if (event.getClickedInventory() == null) {
            event.setCancelled(true);
            return;
        }

        if (!(event.getClickedInventory().getHolder() instanceof QuestPoolRaffleSetupHolder)) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof QuestPoolRaffleSetupHolder setupHolder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        QuestPoolPlugin plugin = (QuestPoolPlugin) Bukkit.getPluginManager().getPlugin("QuestPool");
        if (plugin == null) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < event.getInventory().getSize(); slot++) {
            ItemStack item = event.getInventory().getItem(slot);
            if (item != null && !item.getType().isAir()) {
                items.add(item.clone());
                event.getInventory().setItem(slot, null);
            }
        }

        if (items.isEmpty()) {
            player.sendMessage(plugin.msg("raffle-cancelled"));
            return;
        }

        try {
            lotteryManager.saveRaffleRewards(setupHolder.getRaffleId(), items);
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("raffle-saved"),
                    "%name%", setupHolder.getRaffleId(),
                    "%amount%", String.valueOf(items.size())
            ));
        } catch (IOException exception) {
            lotteryManager.logError("Error al guardar rifa " + setupHolder.getRaffleId(), exception);
            player.sendMessage(QuestPoolPlugin.colorize("&cError al guardar la rifa. Revisa la consola."));
            items.forEach(item -> player.getInventory().addItem(item).values()
                    .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover)));
        }
    }

    public static Inventory createSetupInventory(String raffleId) {
        QuestPoolRaffleSetupHolder holder = new QuestPoolRaffleSetupHolder(raffleId);
        Inventory inventory = Bukkit.createInventory(holder, SETUP_SIZE,
                QuestPoolPlugin.colorize("&dQuestPool Rifa: &e" + raffleId));
        return inventory;
    }

    public static class QuestPoolRaffleSetupHolder implements InventoryHolder {

        private final String raffleId;

        public QuestPoolRaffleSetupHolder(String raffleId) {
            this.raffleId = raffleId;
        }

        public String getRaffleId() {
            return raffleId;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}
