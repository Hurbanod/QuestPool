package ch.spasky.questpool.rewards;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.economy.QuestPoolEconomyService;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import ch.spasky.questpool.lottery.QuestPoolRaffleReward;
import ch.spasky.questpool.util.QuestPoolInventoryUtil;
import ch.spasky.questpool.util.QuestPoolItemCodec;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class QuestPoolPendingRewardManager {

    public enum ClaimResult {
        SUCCESS,
        NOT_FOUND,
        INVENTORY_FULL,
        ECONOMY_MISSING
    }

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final QuestPoolPlugin plugin;
    private final QuestPoolEconomyService economyService;
    private final File rewardsFile;
    private FileConfiguration rewardsConfig;

    public QuestPoolPendingRewardManager(QuestPoolPlugin plugin, QuestPoolEconomyService economyService) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.rewardsFile = new File(plugin.getDataFolder(), "pending-rewards.yml");
        load();
    }

    public void load() {
        if (!rewardsFile.exists()) {
            rewardsConfig = new YamlConfiguration();
            rewardsConfig.createSection("players");
            saveQuietly();
            return;
        }
        rewardsConfig = YamlConfiguration.loadConfiguration(rewardsFile);
        if (!rewardsConfig.isConfigurationSection("players")) {
            rewardsConfig.createSection("players");
        }
    }

    public void addLotteryReward(UUID playerId, QuestPoolLotteryDefinition definition, double prize) {
        if (prize <= 0) {
            return;
        }
        String rewardId = createRewardId();
        String base = playerPath(playerId) + "." + rewardId;
        rewardsConfig.set(base + ".type", QuestPoolPoolType.LOTTERY.configValue());
        rewardsConfig.set(base + ".pool-id", definition.getId());
        rewardsConfig.set(base + ".pool-display", definition.getDisplayName());
        rewardsConfig.set(base + ".date", LocalDateTime.now().format(DATE_FORMAT));
        rewardsConfig.set(base + ".money", prize);
        saveQuietly();
        plugin.getLogger().info("Recompensa de loteria pendiente para " + playerId + ": " + prize + "$");
    }

    public void addRaffleReward(UUID playerId, QuestPoolLotteryDefinition definition,
                                List<QuestPoolRaffleReward> rewards, String command) {
        if ((rewards == null || rewards.isEmpty()) && (command == null || command.isBlank())) {
            return;
        }

        String rewardId = createRewardId();
        String base = playerPath(playerId) + "." + rewardId;
        rewardsConfig.set(base + ".type", QuestPoolPoolType.RAFFLE.configValue());
        rewardsConfig.set(base + ".pool-id", definition.getId());
        rewardsConfig.set(base + ".pool-display", definition.getDisplayName());
        rewardsConfig.set(base + ".date", LocalDateTime.now().format(DATE_FORMAT));
        rewardsConfig.set(base + ".command", command != null ? command : "");

        if (rewards != null) {
            int index = 0;
            for (QuestPoolRaffleReward reward : rewards) {
                ItemStack item = reward.getItem();
                if (item == null || item.getType().isAir()) {
                    continue;
                }
                QuestPoolItemCodec.writeToSection(rewardsConfig, base + ".items." + index, item.clone());
                index++;
            }
        }
        saveQuietly();
        plugin.getLogger().info("Recompensa de rifa pendiente para " + playerId + " (" + definition.getId() + ")");
    }

    public List<QuestPoolPendingReward> getRewards(UUID playerId, QuestPoolPoolType type) {
        String path = playerPath(playerId);
        ConfigurationSection section = rewardsConfig.getConfigurationSection(path);
        if (section == null) {
            return List.of();
        }

        List<QuestPoolPendingReward> rewards = new ArrayList<>();
        for (String rewardId : section.getKeys(false)) {
            QuestPoolPendingReward reward = readReward(playerId, rewardId);
            if (reward != null && reward.getType() == type) {
                rewards.add(reward);
            }
        }
        return rewards;
    }

    public QuestPoolPendingReward getReward(UUID playerId, String rewardId) {
        return readReward(playerId, rewardId);
    }

    public ClaimResult claimReward(Player player, String rewardId) {
        QuestPoolPendingReward reward = getReward(player.getUniqueId(), rewardId);
        if (reward == null) {
            return ClaimResult.NOT_FOUND;
        }

        if (reward.getType() == QuestPoolPoolType.LOTTERY) {
            if (!economyService.isAvailable()) {
                return ClaimResult.ECONOMY_MISSING;
            }
            if (reward.getMoney() > 0) {
                economyService.deposit(player, reward.getMoney());
            }
            removeReward(player.getUniqueId(), rewardId);
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("reward-claimed-money"),
                    "%name%", QuestPoolPlugin.colorize(reward.getPoolDisplayName()),
                    "%prize%", String.valueOf(reward.getMoney())
            ));
            return ClaimResult.SUCCESS;
        }

        List<ItemStack> items = reward.getItems();
        if (!items.isEmpty() && !QuestPoolInventoryUtil.canFitItems(player, items)) {
            int needed = QuestPoolInventoryUtil.countRequiredSlots(items);
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("reward-inventory-full"),
                    "%slots%", String.valueOf(needed)
            ));
            return ClaimResult.INVENTORY_FULL;
        }

        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
            leftover.values().forEach(stack ->
                    player.getWorld().dropItemNaturally(player.getLocation(), stack));
        }

        if (reward.hasCommand()) {
            String parsed = reward.getCommand()
                    .replace("%player_name%", player.getName())
                    .replace("%player_uuid%", player.getUniqueId().toString());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }

        removeReward(player.getUniqueId(), rewardId);
        player.sendMessage(plugin.applyPlaceholders(
                plugin.msg("reward-claimed-raffle"),
                "%name%", QuestPoolPlugin.colorize(reward.getPoolDisplayName())
        ));
        return ClaimResult.SUCCESS;
    }

    public void removeReward(UUID playerId, String rewardId) {
        rewardsConfig.set(playerPath(playerId) + "." + rewardId, null);
        ConfigurationSection section = rewardsConfig.getConfigurationSection(playerPath(playerId));
        if (section == null || section.getKeys(false).isEmpty()) {
            rewardsConfig.set(playerPath(playerId), null);
        }
        saveQuietly();
    }

    private QuestPoolPendingReward readReward(UUID playerId, String rewardId) {
        String base = playerPath(playerId) + "." + rewardId;
        if (!rewardsConfig.contains(base + ".type")) {
            return null;
        }

        QuestPoolPoolType type = QuestPoolPoolType.fromString(rewardsConfig.getString(base + ".type"));
        String poolId = rewardsConfig.getString(base + ".pool-id", "?");
        String poolDisplay = rewardsConfig.getString(base + ".pool-display", poolId);
        String date = rewardsConfig.getString(base + ".date", "");
        double money = rewardsConfig.getDouble(base + ".money", 0.0);
        String command = rewardsConfig.getString(base + ".command", "");

        List<ItemStack> items = new ArrayList<>();
        ConfigurationSection itemsSection = rewardsConfig.getConfigurationSection(base + ".items");
        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ItemStack item = QuestPoolItemCodec.readFromSection(itemsSection, key);
                if (item != null && !item.getType().isAir()) {
                    items.add(item);
                }
            }
        }

        return new QuestPoolPendingReward(rewardId, type, poolId, poolDisplay, date, money, items, command);
    }

    private String playerPath(UUID playerId) {
        return "players." + playerId;
    }

    private String createRewardId() {
        return String.valueOf(System.currentTimeMillis());
    }

    private void saveQuietly() {
        try {
            rewardsConfig.save(rewardsFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar pending-rewards.yml", exception);
        }
    }
}
