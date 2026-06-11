package ch.spasky.questpool.listener;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.deportes.QuestPoolDeportesDefinition;
import ch.spasky.questpool.deportes.QuestPoolDeportesDraft;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.gui.QuestPoolDeportesGui;
import ch.spasky.questpool.gui.QuestPoolDeportesListGui;
import ch.spasky.questpool.gui.QuestPoolDeportesGui.AmountHolder;
import ch.spasky.questpool.gui.QuestPoolDeportesGui.ScoreHolder;
import ch.spasky.questpool.gui.QuestPoolDeportesGui.VariableHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class QuestPoolDeportesGuiListener implements Listener {

    private final QuestPoolPlugin plugin;
    private final QuestPoolDeportesManager deportesManager;

    public QuestPoolDeportesGuiListener(QuestPoolPlugin plugin, QuestPoolDeportesManager deportesManager) {
        this.plugin = plugin;
        this.deportesManager = deportesManager;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();

        if (holder instanceof VariableHolder variableHolder) {
            handleVariables(event, variableHolder);
        } else if (holder instanceof ScoreHolder scoreHolder) {
            handleScore(event, scoreHolder);
        } else if (holder instanceof AmountHolder amountHolder) {
            handleAmount(event, amountHolder);
        } else if (holder instanceof QuestPoolDeportesListGui.ListHolder) {
            event.setCancelled(true);
        }
    }

    private void handleVariables(InventoryClickEvent event, VariableHolder holder) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(holder.getPlayerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != holder) {
            return;
        }

        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(holder.getPoolId());
        if (definition == null || definition.getStatus() != QuestPoolDeportesDefinition.Status.OPEN) {
            player.closeInventory();
            player.sendMessage(plugin.msg("deportes-not-open"));
            return;
        }

        int slot = event.getRawSlot();
        if (slot == QuestPoolDeportesGui.SLOT_BUY) {
            QuestPoolDeportesDraft draft = deportesManager.getDraft(holder.getPoolId(), player.getUniqueId());
            if (!draft.isComplete(definition)) {
                player.sendMessage(plugin.msg("deportes-incomplete-draft"));
                return;
            }
            QuestPoolDeportesGui.openAmount(plugin, player, definition, draft);
            return;
        }

        String optionId = holder.getOptionSlots().get(slot);
        if (optionId == null) {
            return;
        }

        QuestPoolDeportesDraft draft = deportesManager.getDraft(holder.getPoolId(), player.getUniqueId());
        if (definition.isScoreMode()) {
            int current = draft.getScore(optionId) != null ? draft.getScore(optionId) : 0;
            QuestPoolDeportesGui.openScore(plugin, player, definition, optionId, current);
        } else {
            draft.clear();
            draft.setScore(optionId, 1);
            QuestPoolDeportesGui.openVariables(plugin, deportesManager, player, definition);
        }
    }

    private void handleScore(InventoryClickEvent event, ScoreHolder holder) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(holder.getPlayerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != holder) {
            return;
        }

        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(holder.getPoolId());
        if (definition == null) {
            player.closeInventory();
            return;
        }

        int slot = event.getRawSlot();
        if (slot == QuestPoolDeportesGui.SLOT_MINUS) {
            holder.adjust(-1);
            QuestPoolDeportesGui.refreshScore(plugin, event.getView().getTopInventory(), holder, definition);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_PLUS) {
            holder.adjust(1);
            QuestPoolDeportesGui.refreshScore(plugin, event.getView().getTopInventory(), holder, definition);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_BACK) {
            QuestPoolDeportesGui.openVariables(plugin, deportesManager, player, definition);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_CONFIRM) {
            QuestPoolDeportesDraft draft = deportesManager.getDraft(holder.getPoolId(), player.getUniqueId());
            draft.setScore(holder.getOptionId(), holder.getScore());
            QuestPoolDeportesGui.openVariables(plugin, deportesManager, player, definition);
        }
    }

    private void handleAmount(InventoryClickEvent event, AmountHolder holder) {
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!player.getUniqueId().equals(holder.getPlayerId())) {
            return;
        }
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != holder) {
            return;
        }

        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(holder.getPoolId());
        if (definition == null) {
            player.closeInventory();
            return;
        }

        QuestPoolDeportesDraft draft = deportesManager.getDraft(holder.getPoolId(), player.getUniqueId());
        int slot = event.getRawSlot();
        if (slot == QuestPoolDeportesGui.SLOT_MINUS) {
            holder.adjust(-1);
            QuestPoolDeportesGui.refreshAmount(plugin, event.getView().getTopInventory(), holder, definition, draft);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_PLUS) {
            holder.adjust(1);
            QuestPoolDeportesGui.refreshAmount(plugin, event.getView().getTopInventory(), holder, definition, draft);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_BACK) {
            QuestPoolDeportesGui.openVariables(plugin, deportesManager, player, definition);
            return;
        }
        if (slot == QuestPoolDeportesGui.SLOT_CONFIRM) {
            confirmBet(player, holder, definition, draft);
        }
    }

    private void confirmBet(Player player, AmountHolder holder, QuestPoolDeportesDefinition definition,
                            QuestPoolDeportesDraft draft) {
        String summary = deportesManager.formatPredictionSummary(definition, draft.getPredictions());
        QuestPoolDeportesManager.BetResult result = deportesManager.placeBet(
                player, holder.getPoolId(), draft, holder.getAmount());
        switch (result) {
            case SUCCESS -> {
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("deportes-bet-success"),
                        "%name%", definition.getColoredDisplayName(),
                        "%prediction%", summary,
                        "%amount%", String.valueOf((int) holder.getAmount())
                ));
                player.closeInventory();
            }
            case NOT_OPEN -> player.sendMessage(plugin.msg("deportes-not-open"));
            case INCOMPLETE_DRAFT -> player.sendMessage(plugin.msg("deportes-incomplete-draft"));
            case INVALID_AMOUNT -> player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("deportes-invalid-amount"),
                    "%min%", String.valueOf((int) definition.getMinBet()),
                    "%max%", String.valueOf((int) definition.getMaxBet())
            ));
            case NOT_ENOUGH_MONEY -> player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("buy-not-enough-money"), "%cost%", String.valueOf((int) holder.getAmount())));
            case ECONOMY_MISSING -> player.sendMessage(plugin.msg("economy-missing"));
            default -> player.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", holder.getPoolId()));
        }
    }
}
