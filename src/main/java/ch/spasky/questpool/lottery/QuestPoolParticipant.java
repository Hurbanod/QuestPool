package ch.spasky.questpool.lottery;

import java.util.UUID;

public class QuestPoolParticipant {

    private final UUID playerId;
    private final String playerName;
    private final int tickets;
    private final double spent;

    public QuestPoolParticipant(UUID playerId, String playerName, int tickets, double spent) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.tickets = tickets;
        this.spent = spent;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public int getTickets() {
        return tickets;
    }

    public double getSpent() {
        return spent;
    }
}
