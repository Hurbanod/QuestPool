package ch.spasky.questpool.rewards;

import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class QuestPoolPendingReward {

    private final String id;
    private final QuestPoolPoolType type;
    private final String poolId;
    private final String poolDisplayName;
    private final String date;
    private final double money;
    private final List<ItemStack> items;
    private final String command;

    public QuestPoolPendingReward(String id, QuestPoolPoolType type, String poolId, String poolDisplayName,
                                  String date, double money, List<ItemStack> items, String command) {
        this.id = id;
        this.type = type;
        this.poolId = poolId;
        this.poolDisplayName = poolDisplayName;
        this.date = date;
        this.money = money;
        this.items = items != null ? items : List.of();
        this.command = command != null ? command : "";
    }

    public String getId() {
        return id;
    }

    public QuestPoolPoolType getType() {
        return type;
    }

    public String getPoolId() {
        return poolId;
    }

    public String getPoolDisplayName() {
        return poolDisplayName;
    }

    public String getDate() {
        return date;
    }

    public double getMoney() {
        return money;
    }

    public List<ItemStack> getItems() {
        return new ArrayList<>(items);
    }

    public String getCommand() {
        return command;
    }

    public boolean hasCommand() {
        return command != null && !command.isBlank();
    }
}
