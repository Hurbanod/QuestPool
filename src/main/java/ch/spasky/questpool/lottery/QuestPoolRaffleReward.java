package ch.spasky.questpool.lottery;

import org.bukkit.inventory.ItemStack;

public class QuestPoolRaffleReward {

    private final ItemStack item;
    private final String displayName;

    public QuestPoolRaffleReward(ItemStack item, String displayName) {
        this.item = item;
        this.displayName = displayName;
    }

    public ItemStack getItem() {
        return item;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ItemStack toDisplayItem() {
        ItemStack copy = item.clone();
        if (displayName != null && !displayName.isBlank()) {
            var meta = copy.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(displayName);
                copy.setItemMeta(meta);
            }
        }
        return copy;
    }
}
