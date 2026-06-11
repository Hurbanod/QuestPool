package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.deportes.QuestPoolDeportesDefinition;
import ch.spasky.questpool.deportes.QuestPoolDeportesDraft;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.deportes.QuestPoolDeportesOption;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolDeportesGui {

    public static final int SLOT_BACK = 18;
    public static final int SLOT_CONFIRM = 22;
    public static final int SLOT_MINUS = 11;
    public static final int SLOT_DISPLAY = 13;
    public static final int SLOT_PLUS = 15;
    public static final int SLOT_BUY = 49;

    private QuestPoolDeportesGui() {
    }

    public static void openVariables(QuestPoolPlugin plugin, QuestPoolDeportesManager manager,
                                     Player player, QuestPoolDeportesDefinition definition) {
        QuestPoolDeportesDraft draft = manager.getDraft(definition.getId(), player.getUniqueId());
        VariableHolder holder = new VariableHolder(player.getUniqueId(), definition.getId());
        String title = applyGuiText(plugin, definition, null, 0,
                plugin.getConfig().getString("deportes-gui.variables-title", "&8Deportes: &e<name>"));

        Inventory inventory = Bukkit.createInventory(holder, 54, title);
        holder.setInventory(inventory);

        int slot = 10;
        for (QuestPoolDeportesOption option : definition.getOptions().values()) {
            if (slot > 43) {
                break;
            }
            inventory.setItem(slot, buildVariableItem(plugin, definition, option, draft));
            holder.getOptionSlots().put(slot, option.getId());
            slot++;
            if (slot % 9 == 8) {
                slot += 2;
            }
        }

        inventory.setItem(SLOT_BUY, buyButton(plugin, definition, draft.isComplete(definition)));
        fillEmpty(inventory);
        player.openInventory(inventory);
    }

    public static void openScore(QuestPoolPlugin plugin, Player player, QuestPoolDeportesDefinition definition,
                                 String optionId, int currentScore) {
        ScoreHolder holder = new ScoreHolder(player.getUniqueId(), definition.getId(), optionId, currentScore);
        QuestPoolDeportesOption option = definition.getOption(optionId);
        String title = applyGuiText(plugin, definition, optionId, 0,
                plugin.getConfig().getString("deportes-gui.score-title", "&8<score_label>: &e<name>"));

        Inventory inventory = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inventory);
        refreshScore(plugin, inventory, holder, definition);
        player.openInventory(inventory);
    }

    public static void refreshScore(QuestPoolPlugin plugin, Inventory inventory, ScoreHolder holder,
                                    QuestPoolDeportesDefinition definition) {
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, QuestPoolGuiItemFactory.filler());
        }
        String minusLore = applyGuiText(plugin, definition, holder.getOptionId(), holder.getScore(),
                plugin.getConfig().getString("deportes-gui.score-minus-lore", "&7Restar <score_label>"));
        String plusLore = applyGuiText(plugin, definition, holder.getOptionId(), holder.getScore(),
                plugin.getConfig().getString("deportes-gui.score-plus-lore", "&7Sumar <score_label>"));
        String displayName = applyGuiText(plugin, definition, holder.getOptionId(), holder.getScore(),
                plugin.getConfig().getString("deportes-gui.score-display", "&e<score> &7<score_label>"));
        List<String> displayLore = plugin.getConfig().getStringList("deportes-gui.score-display-lore");
        if (displayLore.isEmpty()) {
            displayLore = List.of("&7Define los &f<score_label> &7de &e<name>");
        }
        inventory.setItem(SLOT_MINUS, button(Material.RED_STAINED_GLASS_PANE, "&c-1", List.of(minusLore)));
        inventory.setItem(SLOT_PLUS, button(Material.LIME_STAINED_GLASS_PANE, "&a+1", List.of(plusLore)));
        inventory.setItem(SLOT_DISPLAY, button(Material.PAPER, displayName,
                displayLore.stream()
                        .map(line -> applyGuiText(plugin, definition, holder.getOptionId(), holder.getScore(), line))
                        .toList()));
        inventory.setItem(SLOT_BACK, button(Material.ARROW, "&cVolver",
                List.of("&7Regresar al menu de variables")));
        inventory.setItem(SLOT_CONFIRM, button(Material.EMERALD, "&aConfirmar",
                List.of("&7Guardar y volver")));
    }

    public static void openAmount(QuestPoolPlugin plugin, Player player, QuestPoolDeportesDefinition definition,
                                  QuestPoolDeportesDraft draft) {
        AmountHolder holder = new AmountHolder(
                player.getUniqueId(),
                definition.getId(),
                definition.getMinBet(),
                definition.getMinBet(),
                definition.getMaxBet()
        );
        String title = QuestPoolPlugin.colorize(plugin.getConfig().getString(
                "deportes-gui.amount-title", "&8Apostar: &e<name>"
        ).replace("<name>", definition.getColoredDisplayName()));

        Inventory inventory = Bukkit.createInventory(holder, 27, title);
        holder.setInventory(inventory);
        refreshAmount(plugin, inventory, holder, definition, draft);
        player.openInventory(inventory);
    }

    public static void refreshAmount(QuestPoolPlugin plugin, Inventory inventory, AmountHolder holder,
                                     QuestPoolDeportesDefinition definition, QuestPoolDeportesDraft draft) {
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, QuestPoolGuiItemFactory.filler());
        }
        inventory.setItem(SLOT_MINUS, button(Material.RED_STAINED_GLASS_PANE, "&c-",
                List.of("&7Reducir apuesta")));
        inventory.setItem(SLOT_PLUS, button(Material.LIME_STAINED_GLASS_PANE, "&a+",
                List.of("&7Aumentar apuesta")));
        inventory.setItem(SLOT_DISPLAY, button(Material.GOLD_NUGGET, "&e" + (int) holder.getAmount() + "$",
                List.of("&7Min: &f" + (int) holder.getMinBet() + "$",
                        "&7Max: &f" + (int) holder.getMaxBet() + "$")));
        inventory.setItem(SLOT_BACK, button(Material.ARROW, "&cVolver",
                List.of("&7Editar variables")));
        inventory.setItem(SLOT_CONFIRM, button(Material.EMERALD, "&aComprar ticket",
                List.of("&7Confirmar apuesta")));
    }

    private static ItemStack buildVariableItem(QuestPoolPlugin plugin, QuestPoolDeportesDefinition definition,
                                               QuestPoolDeportesOption option,
                                               QuestPoolDeportesDraft draft) {
        List<String> lore = new ArrayList<>();
        Integer score = draft.getScore(option.getId());
        if (definition.isScoreMode()) {
            if (score != null) {
                lore.add(applyGuiText(plugin, definition, option.getId(), score,
                        plugin.getConfig().getString("deportes-gui.variable-score-set", "&a<score_label>: &e<score>")));
            } else {
                lore.add(applyGuiText(plugin, definition, option.getId(), 0,
                        plugin.getConfig().getString("deportes-gui.variable-score-empty", "&7Sin definir")));
            }
            lore.add(applyGuiText(plugin, definition, option.getId(), score != null ? score : 0,
                    plugin.getConfig().getString("deportes-gui.variable-click-score",
                            "&eClick para definir <score_label>")));
        } else {
            Integer picked = draft.getScore(option.getId());
            if (picked != null && picked > 0) {
                lore.add(applyGuiText(plugin, definition, option.getId(), 0,
                        plugin.getConfig().getString("deportes-gui.variable-selected", "&aElegido")));
            } else {
                lore.add(applyGuiText(plugin, definition, option.getId(), 0,
                        plugin.getConfig().getString("deportes-gui.variable-click-winner",
                                "&eClick para elegir ganador")));
            }
        }
        return option.createDisplayItem(lore);
    }

    private static ItemStack buyButton(QuestPoolPlugin plugin, QuestPoolDeportesDefinition definition, boolean ready) {
        Material material = ready ? Material.EMERALD : Material.GRAY_DYE;
        String nameKey = ready ? "deportes-gui.buy-ready-name" : "deportes-gui.buy-pending-name";
        String defaultName = ready ? "&aComprar ticket" : "&7Completa todas las variables";
        String name = applyGuiText(plugin, definition, null, 0,
                plugin.getConfig().getString(nameKey, defaultName));
        List<String> lore = plugin.getConfig().getStringList("deportes-gui.buy-lore");
        if (lore.isEmpty()) {
            lore = List.of("&7Define cada variable y luego compra");
        }
        return button(material, name, lore.stream()
                .map(line -> applyGuiText(plugin, definition, null, 0, line))
                .toList());
    }

    private static String applyGuiText(QuestPoolPlugin plugin, QuestPoolDeportesDefinition definition,
                                       String optionId, int score, String text) {
        if (text == null) {
            return "";
        }
        QuestPoolDeportesOption option = optionId != null ? definition.getOption(optionId) : null;
        String scoreLabel = optionId != null ? definition.getScoreLabelFor(optionId) : definition.getScoreLabel();
        String result = text
                .replace("<name>", definition.getColoredDisplayName())
                .replace("<score>", String.valueOf(score))
                .replace("<score_label>", scoreLabel);
        if (option != null) {
            result = result.replace("<variable>", option.getColoredDisplayName());
        }
        return QuestPoolPlugin.colorize(result);
    }

    private static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(QuestPoolPlugin.colorize(name));
            meta.setLore(lore.stream().map(QuestPoolPlugin::colorize).toList());
            item.setItemMeta(meta);
        }
        return item;
    }

    private static void fillEmpty(Inventory inventory) {
        for (int i = 0; i < inventory.getSize(); i++) {
            if (inventory.getItem(i) == null) {
                inventory.setItem(i, QuestPoolGuiItemFactory.filler());
            }
        }
    }

    public static class VariableHolder implements InventoryHolder {
        private final UUID playerId;
        private final String poolId;
        private final Map<Integer, String> optionSlots = new java.util.HashMap<>();
        private Inventory inventory;

        public VariableHolder(UUID playerId, String poolId) {
            this.playerId = playerId;
            this.poolId = poolId;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public Map<Integer, String> getOptionSlots() {
            return optionSlots;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static class ScoreHolder implements InventoryHolder {
        private final UUID playerId;
        private final String poolId;
        private final String optionId;
        private int score;
        private Inventory inventory;

        public ScoreHolder(UUID playerId, String poolId, String optionId, int score) {
            this.playerId = playerId;
            this.poolId = poolId;
            this.optionId = optionId;
            this.score = score;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public String getOptionId() {
            return optionId;
        }

        public int getScore() {
            return score;
        }

        public void adjust(int delta) {
            score = Math.max(0, score + delta);
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public static class AmountHolder implements InventoryHolder {
        private final UUID playerId;
        private final String poolId;
        private double amount;
        private final double minBet;
        private final double maxBet;
        private final double step;
        private Inventory inventory;

        public AmountHolder(UUID playerId, String poolId, double amount, double minBet, double maxBet) {
            this.playerId = playerId;
            this.poolId = poolId;
            this.amount = amount;
            this.minBet = minBet;
            this.maxBet = maxBet;
            this.step = minBet;
        }

        public UUID getPlayerId() {
            return playerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public double getAmount() {
            return amount;
        }

        public double getMinBet() {
            return minBet;
        }

        public double getMaxBet() {
            return maxBet;
        }

        public void adjust(double delta) {
            amount = Math.max(minBet, Math.min(maxBet, amount + delta * step));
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
