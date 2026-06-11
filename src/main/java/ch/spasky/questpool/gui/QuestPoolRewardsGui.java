package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import ch.spasky.questpool.rewards.QuestPoolPendingReward;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolRewardsGui {

    private QuestPoolRewardsGui() {
    }

    public static void open(QuestPoolPlugin plugin, Player player, List<QuestPoolPendingReward> rewards,
                            QuestPoolPoolType type) {
        if (rewards.isEmpty()) {
            player.sendMessage(plugin.msg(type == QuestPoolPoolType.RAFFLE
                    ? "rewards-empty-raffle" : "rewards-empty-lottery"));
            return;
        }

        Map<Integer, String> slotToRewardId = new HashMap<>();
        QuestPoolRewardsGuiHolder holder = new QuestPoolRewardsGuiHolder(player.getUniqueId(), type, slotToRewardId);

        String titleKey = type == QuestPoolPoolType.RAFFLE
                ? "rewards-gui.raffle.title" : "rewards-gui.lottery.title";
        String title = QuestPoolPlugin.colorize(plugin.getConfig().getString(titleKey, "&8Recompensas"));

        Inventory inventory = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inventory);

        int slot = 0;
        for (QuestPoolPendingReward reward : rewards) {
            if (slot >= 45) {
                break;
            }
            inventory.setItem(slot, buildRewardItem(plugin, reward));
            slotToRewardId.put(slot, reward.getId());
            slot++;
        }

        for (int filler = 45; filler < 54; filler++) {
            inventory.setItem(filler, QuestPoolGuiItemFactory.filler());
        }

        player.openInventory(inventory);
    }

    private static ItemStack buildRewardItem(QuestPoolPlugin plugin, QuestPoolPendingReward reward) {
        if (reward.getType() == QuestPoolPoolType.LOTTERY) {
            return buildLotteryRewardItem(plugin, reward);
        }
        return buildRaffleRewardItem(plugin, reward);
    }

    private static ItemStack buildLotteryRewardItem(QuestPoolPlugin plugin, QuestPoolPendingReward reward) {
        String materialName = plugin.getConfig().getString("rewards-gui.lottery.material", "GOLD_INGOT");
        Material material = Material.matchMaterial(materialName);
        if (material == null) {
            material = Material.GOLD_INGOT;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        String name = plugin.getConfig().getString("rewards-gui.lottery.name", "&6Premio: &e<name>");
        meta.setDisplayName(QuestPoolPlugin.colorize(applyRewardPlaceholders(name, reward)));

        List<String> lore = plugin.getConfig().getStringList("rewards-gui.lottery.lore");
        if (lore.isEmpty()) {
            lore = List.of(
                    "&7Loteria: &f<name>",
                    "&7Premio: &e<prize>$",
                    "&7Fecha: &f<date>",
                    "",
                    "&aClic para canjear"
            );
        }
        meta.setLore(colorizeLore(lore, reward));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildRaffleRewardItem(QuestPoolPlugin plugin, QuestPoolPendingReward reward) {
        List<ItemStack> items = reward.getItems();
        ItemStack display = items.isEmpty()
                ? new ItemStack(Material.CHEST)
                : items.get(0).clone();

        ItemMeta meta = display.getItemMeta();
        if (meta == null) {
            return display;
        }

        String name = plugin.getConfig().getString("rewards-gui.raffle.name", "&dPremio: &e<name>");
        meta.setDisplayName(QuestPoolPlugin.colorize(applyRewardPlaceholders(name, reward)));

        List<String> lore = plugin.getConfig().getStringList("rewards-gui.raffle.lore");
        if (lore.isEmpty()) {
            lore = List.of(
                    "&7Rifa: &f<name>",
                    "&7Items: &e<item_count>",
                    "&7Fecha: &f<date>",
                    "",
                    "&aClic para canjear"
            );
        }
        meta.setLore(colorizeLore(lore, reward));
        display.setItemMeta(meta);
        return display;
    }

    private static List<String> colorizeLore(List<String> lore, QuestPoolPendingReward reward) {
        List<String> parsed = new ArrayList<>();
        for (String line : lore) {
            parsed.add(QuestPoolPlugin.colorize(applyRewardPlaceholders(line, reward)));
        }
        return parsed;
    }

    private static String applyRewardPlaceholders(String text, QuestPoolPendingReward reward) {
        return text
                .replace("<name>", QuestPoolPlugin.colorize(reward.getPoolDisplayName()))
                .replace("<id>", reward.getPoolId())
                .replace("<prize>", String.valueOf(reward.getMoney()))
                .replace("<date>", reward.getDate())
                .replace("<item_count>", String.valueOf(reward.getItems().size()));
    }

    public static class QuestPoolRewardsGuiHolder implements InventoryHolder {

        private final UUID playerId;
        private final QuestPoolPoolType type;
        private final Map<Integer, String> slotToRewardId;
        private Inventory inventory;

        public QuestPoolRewardsGuiHolder(UUID playerId, QuestPoolPoolType type, Map<Integer, String> slotToRewardId) {
            this.playerId = playerId;
            this.type = type;
            this.slotToRewardId = slotToRewardId;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public QuestPoolPoolType getType() {
            return type;
        }

        public String getRewardId(int slot) {
            return slotToRewardId.get(slot);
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
