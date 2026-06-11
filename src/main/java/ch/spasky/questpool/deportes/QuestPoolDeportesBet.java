package ch.spasky.questpool.deportes;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class QuestPoolDeportesBet {

    private final UUID playerId;
    private final String playerName;
    private final double amount;
    private final Map<String, Integer> predictions;

    public QuestPoolDeportesBet(UUID playerId, String playerName, double amount, Map<String, Integer> predictions) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.amount = amount;
        this.predictions = new LinkedHashMap<>(predictions);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public double getAmount() {
        return amount;
    }

    public Map<String, Integer> getPredictions() {
        return Map.copyOf(predictions);
    }

    public int getPredictedScore(String optionId) {
        return predictions.getOrDefault(optionId.toLowerCase(), 0);
    }

    public String getPredictedWinnerOptionId() {
        String winner = null;
        int max = Integer.MIN_VALUE;
        for (Map.Entry<String, Integer> entry : predictions.entrySet()) {
            if (entry.getValue() > max) {
                max = entry.getValue();
                winner = entry.getKey();
            }
        }
        return winner;
    }
}
