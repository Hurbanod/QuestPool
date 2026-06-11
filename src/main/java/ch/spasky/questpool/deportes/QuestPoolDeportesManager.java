package ch.spasky.questpool.deportes;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.economy.QuestPoolEconomyService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

public class QuestPoolDeportesManager {

    public enum BetResult {
        SUCCESS,
        NOT_FOUND,
        NOT_OPEN,
        INCOMPLETE_DRAFT,
        INVALID_AMOUNT,
        NOT_ENOUGH_MONEY,
        ECONOMY_MISSING
    }

    public enum OpenResult {
        SUCCESS,
        NOT_FOUND,
        DISABLED,
        ALREADY_OPEN,
        NOT_ENOUGH_OPTIONS
    }

    public enum WinResult {
        SUCCESS,
        NOT_FOUND,
        NOT_CLOSED,
        INVALID_OPTION,
        INVALID_RESULTS,
        NO_BETS
    }

    private final QuestPoolPlugin plugin;
    private final QuestPoolEconomyService economyService;
    private final Map<String, QuestPoolDeportesDefinition> definitions = new HashMap<>();
    private final Map<String, QuestPoolDeportesSession> sessions = new HashMap<>();
    private final Map<String, Map<UUID, QuestPoolDeportesDraft>> drafts = new HashMap<>();

    public QuestPoolDeportesManager(QuestPoolPlugin plugin, QuestPoolEconomyService economyService) {
        this.plugin = plugin;
        this.economyService = economyService;
    }

    public void loadAll() {
        definitions.clear();
        sessions.clear();
        drafts.clear();
        loadFolder(new File(plugin.getDataFolder(), "deportes"));
        loadFolder(new File(plugin.getDataFolder(), "apuestas"));
    }

    private void loadFolder(File folder) {
        if (!folder.exists() && folder.getName().equals("deportes") && !folder.mkdirs()) {
            return;
        }
        if (!folder.exists()) {
            return;
        }
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            if (definitions.containsKey(id.toLowerCase())) {
                continue;
            }
            QuestPoolDeportesDefinition definition = new QuestPoolDeportesDefinition(plugin, id, file);
            definitions.put(id.toLowerCase(), definition);
            if (definition.getStatus() == QuestPoolDeportesDefinition.Status.OPEN) {
                sessions.put(id.toLowerCase(), new QuestPoolDeportesSession(definition));
            }
        }
    }

    public boolean create(String id) throws IOException {
        if (definitions.containsKey(id.toLowerCase())) {
            return false;
        }
        QuestPoolDeportesDefinition definition = QuestPoolDeportesDefinition.create(plugin, id);
        if (definition == null) {
            return false;
        }
        definitions.put(id.toLowerCase(), definition);
        return true;
    }

    public QuestPoolDeportesDefinition getDefinition(String id) {
        return definitions.get(id.toLowerCase());
    }

    public Collection<QuestPoolDeportesDefinition> getDefinitions() {
        return definitions.values();
    }

    public QuestPoolDeportesSession getSession(String id) {
        return sessions.get(id.toLowerCase());
    }

    public List<QuestPoolDeportesDefinition> getOpenDefinitions() {
        return definitions.values().stream()
                .filter(def -> def.getStatus() == QuestPoolDeportesDefinition.Status.OPEN)
                .toList();
    }

    public QuestPoolDeportesDraft getDraft(String poolId, UUID playerId) {
        return drafts.computeIfAbsent(poolId.toLowerCase(), key -> new HashMap<>())
                .computeIfAbsent(playerId, key -> new QuestPoolDeportesDraft());
    }

    public void clearDraft(String poolId, UUID playerId) {
        Map<UUID, QuestPoolDeportesDraft> poolDrafts = drafts.get(poolId.toLowerCase());
        if (poolDrafts != null) {
            poolDrafts.remove(playerId);
        }
    }

    public OpenResult open(String id) {
        QuestPoolDeportesDefinition definition = getDefinition(id);
        if (definition == null) {
            return OpenResult.NOT_FOUND;
        }
        if (definition.isDisabled()) {
            return OpenResult.DISABLED;
        }
        if (definition.getStatus() == QuestPoolDeportesDefinition.Status.OPEN) {
            return OpenResult.ALREADY_OPEN;
        }
        if (definition.getOptions().size() < 2) {
            return OpenResult.NOT_ENOUGH_OPTIONS;
        }
        try {
            definition.setStatus(QuestPoolDeportesDefinition.Status.OPEN);
            definition.saveResults(Map.of());
            sessions.put(id.toLowerCase(), new QuestPoolDeportesSession(definition));
            notifyOpen(definition);
            return OpenResult.SUCCESS;
        } catch (IOException exception) {
            logError("Error al abrir deportes " + id, exception);
            return OpenResult.NOT_FOUND;
        }
    }

    public boolean close(String id) {
        QuestPoolDeportesDefinition definition = getDefinition(id);
        if (definition == null || definition.getStatus() != QuestPoolDeportesDefinition.Status.OPEN) {
            return false;
        }
        try {
            definition.setStatus(QuestPoolDeportesDefinition.Status.CLOSED);
            return true;
        } catch (IOException exception) {
            logError("Error al cerrar deportes " + id, exception);
            return false;
        }
    }

    public WinResult resolveWin(String id, Map<String, Integer> actualResults) {
        QuestPoolDeportesDefinition definition = getDefinition(id);
        if (definition == null) {
            return WinResult.NOT_FOUND;
        }
        if (definition.getStatus() != QuestPoolDeportesDefinition.Status.CLOSED) {
            return WinResult.NOT_CLOSED;
        }
        for (String optionId : actualResults.keySet()) {
            if (definition.getOption(optionId) == null) {
                return WinResult.INVALID_OPTION;
            }
        }
        actualResults = normalizeResults(definition, actualResults);
        if (actualResults.size() != definition.getOptions().size()) {
            return WinResult.INVALID_RESULTS;
        }

        QuestPoolDeportesSession session = sessions.get(id.toLowerCase());
        if (session == null || session.getBets().isEmpty()) {
            return WinResult.NO_BETS;
        }

        String actualWinner = findWinnerOption(actualResults);
        double payoutPool = session.getTotalPool() * (1.0 - definition.getHouseCommissionPercent() / 100.0);
        double bonusPercent = definition.isScoreMode() ? definition.getExactScoreBonusPercent() / 100.0 : 0.0;

        double totalWeight = 0.0;
        Map<QuestPoolDeportesBet, Double> weights = new HashMap<>();
        for (QuestPoolDeportesBet bet : session.getBets()) {
            double weight = calculateWeight(bet, actualResults, actualWinner, bonusPercent, definition.isScoreMode());
            if (weight > 0) {
                weights.put(bet, weight);
                totalWeight += weight;
            }
        }

        if (totalWeight <= 0) {
            return WinResult.NO_BETS;
        }

        for (Map.Entry<QuestPoolDeportesBet, Double> entry : weights.entrySet()) {
            QuestPoolDeportesBet bet = entry.getKey();
            double payout = (entry.getValue() / totalWeight) * payoutPool;
            if (payout > 0 && economyService.isAvailable()) {
                economyService.deposit(Bukkit.getOfflinePlayer(bet.getPlayerId()), payout);
                Player online = Bukkit.getPlayer(bet.getPlayerId());
                if (online != null) {
                    online.sendMessage(plugin.applyPlaceholders(
                            plugin.msg("deportes-bet-won"),
                            "%name%", definition.getColoredDisplayName(),
                            "%payout%", String.valueOf(payout)
                    ));
                }
            }
        }

        try {
            definition.saveResults(actualResults);
            definition.setStatus(QuestPoolDeportesDefinition.Status.RESOLVED);
            sessions.remove(id.toLowerCase());
            drafts.remove(id.toLowerCase());
            notifyResolved(definition, formatResults(definition, actualResults));
            return WinResult.SUCCESS;
        } catch (IOException exception) {
            logError("Error al resolver deportes " + id, exception);
            return WinResult.NOT_FOUND;
        }
    }

    private double calculateWeight(QuestPoolDeportesBet bet, Map<String, Integer> actualResults,
                                   String actualWinner, double bonusPercent, boolean scoreMode) {
        if (!actualWinner.equalsIgnoreCase(bet.getPredictedWinnerOptionId())) {
            return 0.0;
        }
        if (!scoreMode) {
            return bet.getAmount();
        }
        boolean exact = true;
        for (Map.Entry<String, Integer> entry : actualResults.entrySet()) {
            if (bet.getPredictedScore(entry.getKey()) != entry.getValue()) {
                exact = false;
                break;
            }
        }
        double multiplier = exact ? (1.0 + bonusPercent) : 1.0;
        return bet.getAmount() * multiplier;
    }

    public Map<String, Integer> buildWinnerOnlyResults(QuestPoolDeportesDefinition definition, String winnerOptionId) {
        Map<String, Integer> results = new LinkedHashMap<>();
        String winner = winnerOptionId.toLowerCase(Locale.ROOT);
        for (String optionId : definition.getOptions().keySet()) {
            results.put(optionId, optionId.equals(winner) ? 1 : 0);
        }
        return results;
    }

    private Map<String, Integer> normalizeResults(QuestPoolDeportesDefinition definition,
                                                  Map<String, Integer> actualResults) {
        if (definition.isScoreMode() || actualResults.size() != 1) {
            return actualResults;
        }
        String winnerId = actualResults.keySet().iterator().next();
        return buildWinnerOnlyResults(definition, winnerId);
    }

    private String findWinnerOption(Map<String, Integer> results) {
        String winner = null;
        int max = Integer.MIN_VALUE;
        for (Map.Entry<String, Integer> entry : results.entrySet()) {
            if (entry.getValue() > max) {
                max = entry.getValue();
                winner = entry.getKey();
            }
        }
        return winner != null ? winner : "";
    }

    public BetResult placeBet(Player player, String id, QuestPoolDeportesDraft draft, double amount) {
        QuestPoolDeportesDefinition definition = getDefinition(id);
        if (definition == null) {
            return BetResult.NOT_FOUND;
        }
        if (definition.getStatus() != QuestPoolDeportesDefinition.Status.OPEN) {
            return BetResult.NOT_OPEN;
        }
        if (!draft.isComplete(definition)) {
            return BetResult.INCOMPLETE_DRAFT;
        }
        if (amount < definition.getMinBet() || amount > definition.getMaxBet()) {
            return BetResult.INVALID_AMOUNT;
        }
        if (!economyService.isAvailable()) {
            return BetResult.ECONOMY_MISSING;
        }
        if (!economyService.has(player, amount) || !economyService.withdraw(player, amount)) {
            return BetResult.NOT_ENOUGH_MONEY;
        }

        QuestPoolDeportesSession session = sessions.computeIfAbsent(id.toLowerCase(),
                key -> new QuestPoolDeportesSession(definition));
        session.addBet(new QuestPoolDeportesBet(
                player.getUniqueId(),
                player.getName(),
                amount,
                draft.getPredictions()
        ));
        clearDraft(id, player.getUniqueId());
        return BetResult.SUCCESS;
    }

    public String formatPredictionSummary(QuestPoolDeportesDefinition definition, Map<String, Integer> predictions) {
        if (!definition.isScoreMode()) {
            for (QuestPoolDeportesOption option : definition.getOptions().values()) {
                Integer score = predictions.get(option.getId());
                if (score != null && score > 0) {
                    return stripColor(option.getDisplayName());
                }
            }
            return "";
        }
        List<String> parts = new ArrayList<>();
        for (QuestPoolDeportesOption option : definition.getOptions().values()) {
            Integer score = predictions.get(option.getId());
            if (score != null) {
                String label = definition.getScoreLabelFor(option.getId());
                parts.add(stripColor(option.getDisplayName()) + " " + score
                        + (label.isBlank() ? "" : " " + label));
            }
        }
        return String.join(", ", parts);
    }

    private String stripColor(String text) {
        return QuestPoolPlugin.colorize(text).replaceAll("§.", "");
    }

    private String formatResults(QuestPoolDeportesDefinition definition, Map<String, Integer> results) {
        if (!definition.isScoreMode()) {
            String winnerId = findWinnerOption(results);
            QuestPoolDeportesOption winner = definition.getOption(winnerId);
            return winner != null ? stripColor(winner.getDisplayName()) : winnerId;
        }
        List<String> parts = new ArrayList<>();
        for (QuestPoolDeportesOption option : definition.getOptions().values()) {
            String label = definition.getScoreLabelFor(option.getId());
            parts.add(stripColor(option.getDisplayName()) + " " + results.getOrDefault(option.getId(), 0)
                    + (label.isBlank() ? "" : " " + label));
        }
        return String.join(", ", parts);
    }

    private void notifyOpen(QuestPoolDeportesDefinition definition) {
        List<String> lines = definition.getOpenMessage();
        if (lines.isEmpty()) {
            lines = plugin.getConfig().getStringList("defaults.deportes.open-message");
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("QuestPool.buy")) {
                continue;
            }
            for (String line : lines) {
                player.sendMessage(QuestPoolPlugin.colorize(line
                        .replace("<name>", definition.getColoredDisplayName())
                        .replace("<buy_command>", "/deportes buy " + definition.getId())));
            }
        }
    }

    private void notifyResolved(QuestPoolDeportesDefinition definition, String resultsText) {
        List<String> lines = definition.getWinnerMessage();
        if (lines.isEmpty()) {
            lines = plugin.getConfig().getStringList("defaults.deportes.winner-message");
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.hasPermission("QuestPool.buy")) {
                continue;
            }
            for (String line : lines) {
                player.sendMessage(QuestPoolPlugin.colorize(line
                        .replace("<name>", definition.getColoredDisplayName())
                        .replace("<results>", resultsText)));
            }
        }
    }

    public void logError(String message, Exception exception) {
        plugin.getLogger().log(Level.SEVERE, message, exception);
    }
}
