package ch.spasky.questpool.deportes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolDeportesSession {

    private final QuestPoolDeportesDefinition definition;
    private final List<QuestPoolDeportesBet> bets = new ArrayList<>();
    private final Map<UUID, Double> totalSpentByPlayer = new HashMap<>();

    public QuestPoolDeportesSession(QuestPoolDeportesDefinition definition) {
        this.definition = definition;
    }

    public QuestPoolDeportesDefinition getDefinition() {
        return definition;
    }

    public void addBet(QuestPoolDeportesBet bet) {
        bets.add(bet);
        totalSpentByPlayer.merge(bet.getPlayerId(), bet.getAmount(), Double::sum);
    }

    public List<QuestPoolDeportesBet> getBets() {
        return List.copyOf(bets);
    }

    public List<QuestPoolDeportesBet> getBetsByPlayer(UUID playerId) {
        return bets.stream().filter(bet -> bet.getPlayerId().equals(playerId)).toList();
    }

    public double getTotalPool() {
        return bets.stream().mapToDouble(QuestPoolDeportesBet::getAmount).sum();
    }

    public double getPlayerTotalSpent(UUID playerId) {
        return totalSpentByPlayer.getOrDefault(playerId, 0.0);
    }

    public int getParticipantCount() {
        return totalSpentByPlayer.size();
    }
}
