package ch.spasky.questpool.lottery;

public enum QuestPoolScheduleMode {
    REPEAT,
    ONETIME;

    public static QuestPoolScheduleMode fromString(String value) {
        if (value == null) {
            return REPEAT;
        }
        return switch (value.toLowerCase()) {
            case "onetime", "once", "one-time", "one_time" -> ONETIME;
            default -> REPEAT;
        };
    }

    public String configValue() {
        return this == ONETIME ? "onetime" : "repeat";
    }
}
