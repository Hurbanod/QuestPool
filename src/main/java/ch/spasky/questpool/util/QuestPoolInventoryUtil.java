package ch.spasky.questpool.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;

public final class QuestPoolInventoryUtil {

    private QuestPoolInventoryUtil() {
    }

    public static boolean canFitItems(Player player, List<ItemStack> items) {
        if (items == null || items.isEmpty()) {
            return true;
        }

        Inventory simulation = Bukkit.createInventory(null, 36);
        ItemStack[] storage = player.getInventory().getStorageContents();
        for (int i = 0; i < storage.length; i++) {
            ItemStack stack = storage[i];
            if (stack != null && !stack.getType().isAir()) {
                simulation.setItem(i, stack.clone());
            }
        }

        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            HashMap<Integer, ItemStack> leftover = simulation.addItem(item.clone());
            if (!leftover.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static int countRequiredSlots(List<ItemStack> items) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        int slots = 0;
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            int maxStack = item.getMaxStackSize();
            slots += (int) Math.ceil((double) item.getAmount() / maxStack);
        }
        return slots;
    }
}
