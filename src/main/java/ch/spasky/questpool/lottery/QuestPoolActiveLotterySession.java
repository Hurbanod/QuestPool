package ch.spasky.questpool.lottery;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolActiveLotterySession {

    private QuestPoolLotteryDefinition definition;
    private final long endTimeMillis;
    private final Map<UUID, Integer> ticketsByPlayer = new HashMap<>();
    private final Map<UUID, Double> spentByPlayer = new HashMap<>();
    private final List<UUID> ticketPool = new ArrayList<>();
    private double totalPot;

    public QuestPoolActiveLotterySession(QuestPoolLotteryDefinition definition, long endTimeMillis) {
        this.definition = definition;
        this.endTimeMillis = endTimeMillis;
    }

    public QuestPoolLotteryDefinition getDefinition() {
        return definition;
    }

    public void setDefinition(QuestPoolLotteryDefinition definition) {
        if (definition != null) {
            this.definition = definition;
        }
    }

    public long getEndTimeMillis() {
        return endTimeMillis;
    }

    public boolean isOpen() {
        return System.currentTimeMillis() < endTimeMillis;
    }

    public long getRemainingSeconds() {
        return Math.max(0, (endTimeMillis - System.currentTimeMillis()) / 1000L);
    }

    public int getTickets(UUID playerId) {
        return ticketsByPlayer.getOrDefault(playerId, 0);
    }

    public double getSpent(UUID playerId) {
        return spentByPlayer.getOrDefault(playerId, 0.0);
    }

    public int getTotalTickets() {
        return ticketPool.size();
    }

    public double getTotalPot() {
        return totalPot;
    }

    public List<QuestPoolParticipant> getParticipants() {
        List<QuestPoolParticipant> participants = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : ticketsByPlayer.entrySet()) {
            UUID playerId = entry.getKey();
            int tickets = entry.getValue();
            if (tickets <= 0) {
                continue;
            }
            String name = Bukkit.getOfflinePlayer(playerId).getName();
            if (name == null) {
                name = playerId.toString();
            }
            participants.add(new QuestPoolParticipant(
                    playerId,
                    name,
                    tickets,
                    spentByPlayer.getOrDefault(playerId, 0.0)
            ));
        }
        return participants;
    }

    public int addTickets(Player player, int amount, double pricePerTicket) {
        UUID playerId = player.getUniqueId();
        int current = getTickets(playerId);
        int max = definition.getMaxTicketsPerPlayer();
        int allowed = Math.min(amount, max - current);
        if (allowed <= 0) {
            return 0;
        }

        ticketsByPlayer.put(playerId, current + allowed);
        spentByPlayer.merge(playerId, pricePerTicket * allowed, Double::sum);
        for (int i = 0; i < allowed; i++) {
            ticketPool.add(playerId);
        }
        totalPot += pricePerTicket * allowed;
        return allowed;
    }

    public UUID drawWinner() {
        if (ticketPool.isEmpty()) {
            return null;
        }
        int index = (int) (Math.random() * ticketPool.size());
        return ticketPool.get(index);
    }
}
