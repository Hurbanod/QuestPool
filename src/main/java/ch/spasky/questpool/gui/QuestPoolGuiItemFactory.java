package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import ch.spasky.questpool.util.QuestPoolMessageBroadcaster;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class QuestPoolGuiItemFactory {

    private QuestPoolGuiItemFactory() {
    }

    public static ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack ticketDisplay(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                          int amount, int maxAmount) {
        Map<String, String> placeholders = buildGuiPlaceholders(definition, amount, maxAmount);
        ItemStack item = buildFromSources(plugin, definition, "ticket", placeholders);
        item.setAmount(Math.max(1, Math.min(64, amount)));
        return item;
    }

    public static ItemStack minusButton(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                        int amount, int maxAmount) {
        Map<String, String> placeholders = buildGuiPlaceholders(definition, amount, maxAmount);
        return buildFromSources(plugin, definition, "minus", placeholders);
    }

    public static ItemStack plusButton(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                       int amount, int maxAmount) {
        Map<String, String> placeholders = buildGuiPlaceholders(definition, amount, maxAmount);
        return buildFromSources(plugin, definition, "plus", placeholders);
    }

    public static ItemStack confirmButton(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                          int amount, int maxAmount) {
        Map<String, String> placeholders = buildGuiPlaceholders(definition, amount, maxAmount);
        return buildFromSources(plugin, definition, "confirm", placeholders);
    }

    private static Map<String, String> buildGuiPlaceholders(QuestPoolLotteryDefinition definition,
                                                            int amount, int maxAmount) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("<name>", definition.getColoredDisplayName());
        placeholders.put("<id>", definition.getId());
        placeholders.put("<amount>", String.valueOf(amount));
        placeholders.put("<max>", String.valueOf(maxAmount));
        placeholders.put("<price>", String.valueOf(definition.getTicketPrice()));
        placeholders.put("<total>", String.valueOf(definition.getTicketPrice() * amount));
        placeholders.put("<time>", definition.getPurchaseDurationLabel());
        return placeholders;
    }

    private static ItemStack buildFromSources(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                              String buttonKey, Map<String, String> placeholders) {
        FileConfiguration pluginConfig = plugin.getConfig();
        String typeKey = definition.getType() == QuestPoolPoolType.RAFFLE ? "raffle" : "lottery";
        String globalPath = "buy-gui." + typeKey;
        if (!buttonKey.equals("ticket")) {
            globalPath = "buy-gui.buttons." + buttonKey;
        }

        String materialName;
        String name;
        List<String> lore;
        Integer customModelData;

        if (buttonKey.equals("ticket")) {
            materialName = resolveString(definition.getBuyGuiMaterial(),
                    pluginConfig.getString(globalPath + ".material", "PAPER"), definition.hasBuyGuiOverride());
            name = resolveString(definition.getBuyGuiName(),
                    pluginConfig.getString(globalPath + ".name", "&eTicket"), definition.hasBuyGuiOverride());
            lore = definition.hasBuyGuiOverride() && !definition.getBuyGuiLore().isEmpty()
                    ? definition.getBuyGuiLore() : pluginConfig.getStringList(globalPath + ".lore");
            customModelData = resolveCustomModelData(definition, pluginConfig, globalPath);
        } else {
            materialName = pluginConfig.getString(globalPath + ".material", defaultButtonMaterial(buttonKey));
            name = pluginConfig.getString(globalPath + ".name", defaultButtonName(buttonKey));
            lore = pluginConfig.getStringList(globalPath + ".lore");
            if (lore.isEmpty()) {
                lore = defaultButtonLore(buttonKey);
            }
            customModelData = pluginConfig.contains(globalPath + ".custom-model-data")
                    ? pluginConfig.getInt(globalPath + ".custom-model-data") : null;
        }

        return buildItem(materialName, name, lore, customModelData, placeholders);
    }

    private static ItemStack buildItem(String materialName, String name, List<String> lore,
                                       Integer customModelData, Map<String, String> placeholders) {
        Material material = Material.matchMaterial(materialName != null ? materialName : "PAPER");
        if (material == null) {
            material = Material.PAPER;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        meta.setDisplayName(QuestPoolPlugin.colorize(
                QuestPoolMessageBroadcaster.applyPlaceholders(name != null ? name : "", placeholders)));

        List<String> parsedLore = new ArrayList<>();
        for (String line : lore) {
            parsedLore.add(QuestPoolPlugin.colorize(
                    QuestPoolMessageBroadcaster.applyPlaceholders(line, placeholders)));
        }
        meta.setLore(parsedLore);

        if (customModelData != null && customModelData > 0) {
            meta.setCustomModelData(customModelData);
        }

        item.setItemMeta(meta);
        return item;
    }

    private static String defaultButtonMaterial(String buttonKey) {
        return switch (buttonKey) {
            case "minus" -> "RED_STAINED_GLASS_PANE";
            case "plus" -> "LIME_STAINED_GLASS_PANE";
            case "confirm" -> "EMERALD";
            default -> "PAPER";
        };
    }

    private static String defaultButtonName(String buttonKey) {
        return switch (buttonKey) {
            case "minus" -> "&c-1";
            case "plus" -> "&a+1";
            case "confirm" -> "&aConfirmar compra";
            default -> "&eTicket";
        };
    }

    private static List<String> defaultButtonLore(String buttonKey) {
        if ("confirm".equals(buttonKey)) {
            return List.of("&7Total: &e<total>$", "&7Cantidad: &e<amount>");
        }
        return List.of();
    }

    private static String resolveString(String override, String fallback, boolean hasOverride) {
        if (hasOverride && override != null && !override.isBlank()) {
            return override;
        }
        return fallback;
    }

    private static Integer resolveCustomModelData(QuestPoolLotteryDefinition definition,
                                                  FileConfiguration pluginConfig, String globalPath) {
        if (definition.hasBuyGuiOverride() && definition.getBuyGuiCustomModelData() != null) {
            int value = definition.getBuyGuiCustomModelData();
            return value > 0 ? value : null;
        }
        if (pluginConfig.contains(globalPath + ".custom-model-data")) {
            int value = pluginConfig.getInt(globalPath + ".custom-model-data");
            return value > 0 ? value : null;
        }
        return null;
    }
}
