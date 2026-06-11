package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolRaffleReward;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.UUID;

public class QuestPoolRaffleInspectGui {

    private QuestPoolRaffleInspectGui() {
    }

    public static final int SLOT_BACK = 49;

    public static void open(QuestPoolPlugin plugin, Player player, QuestPoolLotteryDefinition definition) {
        open(plugin, player, definition, -1);
    }

    public static void openFromBuy(QuestPoolPlugin plugin, Player player, QuestPoolLotteryDefinition definition,
                                   int returnAmount) {
        open(plugin, player, definition, returnAmount);
    }

    private static void open(QuestPoolPlugin plugin, Player player, QuestPoolLotteryDefinition definition,
                             int returnAmount) {
        List<QuestPoolRaffleReward> rewards = definition.getRewardItems();
        if (rewards.isEmpty()) {
            player.sendMessage(plugin.msg("inspect-no-items"));
            return;
        }

        int size = Math.max(54, ((rewards.size() + 8) / 9) * 9);
        String title = QuestPoolPlugin.colorize(plugin.getConfig().getString(
                "buy-gui.raffle.inspect-title",
                "&dPremios: &e<name>"
        ).replace("<name>", definition.getColoredDisplayName()));

        QuestPoolRaffleInspectHolder holder = new QuestPoolRaffleInspectHolder(
                player.getUniqueId(), definition.getId(), returnAmount);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inventory);

        for (int i = 0; i < rewards.size() && i < SLOT_BACK; i++) {
            inventory.setItem(i, rewards.get(i).toDisplayItem());
        }

        if (returnAmount > 0) {
            inventory.setItem(SLOT_BACK, backButton(plugin));
        }

        for (int i = rewards.size(); i < size; i++) {
            if (i == SLOT_BACK && returnAmount > 0) {
                continue;
            }
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, QuestPoolGuiItemFactory.filler());
            }
        }

        player.openInventory(inventory);
    }

    public static ItemStack backButton(QuestPoolPlugin plugin) {
        Material material = Material.matchMaterial(
                plugin.getConfig().getString("buy-gui.buttons.back.material", "ARROW"));
        if (material == null) {
            material = Material.ARROW;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(QuestPoolPlugin.colorize(
                    plugin.getConfig().getString("buy-gui.buttons.back.name", "&cVolver a comprar")));
            List<String> lore = plugin.getConfig().getStringList("buy-gui.buttons.back.lore");
            if (!lore.isEmpty()) {
                meta.setLore(lore.stream().map(QuestPoolPlugin::colorize).toList());
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack inspectButton(QuestPoolPlugin plugin) {
        Material material = Material.matchMaterial(
                plugin.getConfig().getString("buy-gui.buttons.inspect.material", "CHEST"));
        if (material == null) {
            material = Material.CHEST;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(QuestPoolPlugin.colorize(
                    plugin.getConfig().getString("buy-gui.buttons.inspect.name", "&bInspeccionar premios")));
            List<String> lore = plugin.getConfig().getStringList("buy-gui.buttons.inspect.lore");
            if (!lore.isEmpty()) {
                meta.setLore(lore.stream().map(QuestPoolPlugin::colorize).toList());
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static class QuestPoolRaffleInspectHolder implements InventoryHolder {

        private final UUID viewerId;
        private final String poolId;
        private final int returnAmount;
        private Inventory inventory;

        public QuestPoolRaffleInspectHolder(UUID viewerId, String poolId, int returnAmount) {
            this.viewerId = viewerId;
            this.poolId = poolId;
            this.returnAmount = returnAmount;
        }

        public UUID getViewerId() {
            return viewerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public int getReturnAmount() {
            return returnAmount;
        }

        public boolean returnsToBuy() {
            return returnAmount > 0;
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
