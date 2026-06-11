package ch.spasky.questpool.deportes;

import ch.spasky.questpool.QuestPoolPlugin;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class QuestPoolDeportesOption {

    private final String id;
    private final String displayName;
    private final String scoreLabel;
    private final Material material;
    private final Integer customModelData;

    public QuestPoolDeportesOption(String id, String displayName, String scoreLabel,
                                   Material material, Integer customModelData) {
        this.id = id;
        this.displayName = displayName;
        this.scoreLabel = scoreLabel;
        this.material = material;
        this.customModelData = customModelData;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColoredDisplayName() {
        return QuestPoolPlugin.colorize(displayName);
    }

    public String getScoreLabel() {
        return scoreLabel;
    }

    public ItemStack createDisplayItem(List<String> extraLore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(getColoredDisplayName());
        if (extraLore != null && !extraLore.isEmpty()) {
            List<String> lore = new ArrayList<>();
            for (String line : extraLore) {
                lore.add(QuestPoolPlugin.colorize(line));
            }
            meta.setLore(lore);
        }
        if (customModelData != null && customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }
        item.setItemMeta(meta);
        return item;
    }
}
