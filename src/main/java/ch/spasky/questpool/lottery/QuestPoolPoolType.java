package ch.spasky.questpool.lottery;

public enum QuestPoolPoolType {
    LOTTERY,
    RAFFLE;

    public static QuestPoolPoolType fromString(String value) {
        if (value == null) {
            return LOTTERY;
        }
        return switch (value.toLowerCase()) {
            case "raffle", "rifa" -> RAFFLE;
            default -> LOTTERY;
        };
    }

    public String configValue() {
        return this == RAFFLE ? "raffle" : "lottery";
    }
}
