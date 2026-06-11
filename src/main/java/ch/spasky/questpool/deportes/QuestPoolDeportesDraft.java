package ch.spasky.questpool.deportes;

import java.util.LinkedHashMap;
import java.util.Map;

public class QuestPoolDeportesDraft {

    private final Map<String, Integer> predictions = new LinkedHashMap<>();

    public void setScore(String optionId, int score) {
        predictions.put(optionId.toLowerCase(), Math.max(0, score));
    }

    public Integer getScore(String optionId) {
        return predictions.get(optionId.toLowerCase());
    }

    public Map<String, Integer> getPredictions() {
        return Map.copyOf(predictions);
    }

    public boolean isComplete(QuestPoolDeportesDefinition definition) {
        if (definition.isScoreMode()) {
            for (String optionId : definition.getOptions().keySet()) {
                if (!predictions.containsKey(optionId)) {
                    return false;
                }
            }
            return !definition.getOptions().isEmpty();
        }
        return predictions.size() == 1;
    }

    public void clear() {
        predictions.clear();
    }
}
