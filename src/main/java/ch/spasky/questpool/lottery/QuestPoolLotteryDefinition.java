package ch.spasky.questpool.lottery;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.util.QuestPoolItemCodec;
import ch.spasky.questpool.util.QuestPoolTimeFormatter;
import ch.spasky.questpool.util.QuestPoolYamlWriter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class QuestPoolLotteryDefinition {

    private final JavaPlugin plugin;
    private final String id;
    private final File file;
    private FileConfiguration config;

    public QuestPoolLotteryDefinition(JavaPlugin plugin, String id, File file) {
        this.plugin = plugin;
        this.id = id;
        this.file = file;
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public static QuestPoolLotteryDefinition createLottery(JavaPlugin plugin, String id, int creationOrder)
            throws IOException {
        File folder = new File(plugin.getDataFolder(), "loterias");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta loterias");
        }

        File file = new File(folder, id + ".yml");
        if (file.exists()) {
            return null;
        }

        QuestPoolYamlWriter.writeNewDefinition(file.toPath(), id, QuestPoolPoolType.LOTTERY, plugin.getConfig(),
                creationOrder);
        return new QuestPoolLotteryDefinition(plugin, id, file);
    }

    public static QuestPoolLotteryDefinition createRaffle(JavaPlugin plugin, String id, int creationOrder)
            throws IOException {
        File folder = new File(plugin.getDataFolder(), "loterias");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta loterias");
        }

        File file = new File(folder, id + ".yml");
        if (file.exists()) {
            return null;
        }

        QuestPoolYamlWriter.writeNewDefinition(file.toPath(), id, QuestPoolPoolType.RAFFLE, plugin.getConfig(),
                creationOrder);
        return new QuestPoolLotteryDefinition(plugin, id, file);
    }

    public void reload() {
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public void saveRaffleItems(List<ItemStack> items) throws IOException {
        config.set("rewards.items", null);
        int index = 0;
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            String base = "rewards.items." + index;
            QuestPoolItemCodec.writeToSection(config, base + ".item", item);
            String defaultName = "";
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                defaultName = meta.getDisplayName();
            }
            config.set(base + ".display-name", defaultName);
            index++;
        }
        if (!config.contains("rewards.give-items")) {
            config.set("rewards.give-items", true);
        }
        if (!config.contains("rewards.command")) {
            config.set("rewards.command", "");
        }
        config.save(file);
        reload();
    }

    public void markCompleted() throws IOException {
        config.set("schedule.completed", true);
        config.save(file);
        reload();
    }

    public void resetCompleted() throws IOException {
        if (!isCompleted()) {
            return;
        }
        config.set("schedule.completed", false);
        config.save(file);
        reload();
    }

    public void setDisabled(boolean disabled) throws IOException {
        config.set("disabled", disabled);
        config.save(file);
        reload();
    }

    public int getCreationOrder() {
        return config.getInt("creation-order", Integer.MAX_VALUE);
    }

    public void ensureCreationOrder(int order) throws IOException {
        if (config.contains("creation-order")) {
            return;
        }
        config.set("creation-order", order);
        config.save(file);
        reload();
    }

    public String getId() {
        return id;
    }

    public File getFile() {
        return file;
    }

    public String getDisplayName() {
        return config.getString("display-name", id);
    }

    public String getColoredDisplayName() {
        return QuestPoolPlugin.colorize(getDisplayName());
    }

    public boolean isDisabled() {
        return config.getBoolean("disabled", true);
    }

    public boolean isSchedulable() {
        return !isDisabled() && !(getScheduleMode() == QuestPoolScheduleMode.ONETIME && isCompleted());
    }

    public QuestPoolPoolType getType() {
        return QuestPoolPoolType.fromString(config.getString("type", "lottery"));
    }

    public QuestPoolScheduleMode getScheduleMode() {
        return QuestPoolScheduleMode.fromString(config.getString("schedule.mode", "repeat"));
    }

    public boolean isCompleted() {
        return config.getBoolean("schedule.completed", false);
    }

    public long getIntervalSeconds() {
        if (config.contains("schedule.interval-seconds")) {
            return config.getLong("schedule.interval-seconds");
        }
        if (config.contains("interval-hours")) {
            return (long) (config.getDouble("interval-hours") * 3600);
        }
        return plugin.getConfig().getLong("defaults.schedule.interval-seconds", 86400);
    }

    public long getInitialDelaySeconds() {
        if (config.contains("schedule.initial-delay-seconds")) {
            return config.getLong("schedule.initial-delay-seconds");
        }
        return plugin.getConfig().getLong("defaults.schedule.initial-delay-seconds", 0);
    }

    public long getPurchaseDurationSeconds() {
        if (config.contains("schedule.purchase-duration-seconds")) {
            return config.getLong("schedule.purchase-duration-seconds");
        }
        if (config.contains("purchase-duration-minutes")) {
            return config.getInt("purchase-duration-minutes") * 60L;
        }
        return plugin.getConfig().getLong("defaults.schedule.purchase-duration-seconds", 600);
    }

    public long getNextCycleAtMillis() {
        return config.getLong("schedule.next-cycle-at", 0L);
    }

    public void setNextCycleAt(long millis) throws IOException {
        config.set("schedule.next-cycle-at", millis);
        config.save(file);
        reload();
    }

    public long getIntervalTicks() {
        return QuestPoolTimeFormatter.secondsToTicks(getIntervalSeconds());
    }

    public long getInitialDelayTicks() {
        return QuestPoolTimeFormatter.secondsToTicks(getInitialDelaySeconds());
    }

    public long getPurchaseDurationTicks() {
        return QuestPoolTimeFormatter.secondsToTicks(getPurchaseDurationSeconds());
    }

    public String getPurchaseDurationLabel() {
        return QuestPoolTimeFormatter.formatSeconds(getPurchaseDurationSeconds());
    }

    public String getIntervalLabel() {
        return QuestPoolTimeFormatter.formatSeconds(getIntervalSeconds());
    }

    public int getMaxTicketsPerPlayer() {
        return config.getInt("max-tickets-per-player", 5);
    }

    public double getTicketPrice() {
        return config.getDouble("ticket-price", 2000.0);
    }

    public double getHouseCommissionPercent() {
        return config.getDouble("house-commission-percent", 30.0);
    }

    public boolean isGiveRewardItem() {
        return config.getBoolean("rewards.give-items", config.getBoolean("rewards.give-item", true));
    }

    public String getRewardCommand() {
        return config.getString("rewards.command", "");
    }

    @Deprecated
    public ItemStack getRewardItem() {
        List<QuestPoolRaffleReward> items = getRewardItems();
        return items.isEmpty() ? null : items.get(0).getItem();
    }

    public List<QuestPoolRaffleReward> getRewardItems() {
        List<QuestPoolRaffleReward> rewards = new ArrayList<>();

        ConfigurationSection itemsSection = config.getConfigurationSection("rewards.items");
        if (itemsSection != null) {
            for (String key : itemsSection.getKeys(false)) {
                ConfigurationSection entry = itemsSection.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                ItemStack item = QuestPoolItemCodec.readFromSection(entry, "item");
                if (item == null || item.getType().isAir()) {
                    continue;
                }
                String displayName = entry.getString("display-name", "");
                if (displayName.isBlank()) {
                    ItemMeta meta = item.getItemMeta();
                    if (meta != null && meta.hasDisplayName()) {
                        displayName = meta.getDisplayName();
                    }
                } else {
                    displayName = QuestPoolPlugin.colorize(displayName);
                }
                rewards.add(new QuestPoolRaffleReward(item.clone(), displayName));
            }
            return rewards;
        }

        ItemStack legacy = QuestPoolItemCodec.readFromSection(config, "rewards.item");
        if (legacy != null && !legacy.getType().isAir()) {
            String displayName = config.getString("rewards.display-name", "");
            if (displayName.isBlank()) {
                ItemMeta meta = legacy.getItemMeta();
                if (meta != null && meta.hasDisplayName()) {
                    displayName = meta.getDisplayName();
                }
            } else {
                displayName = QuestPoolPlugin.colorize(displayName);
            }
            rewards.add(new QuestPoolRaffleReward(legacy.clone(), displayName));
        }
        return rewards;
    }

    public List<String> getToAllMessage() {
        return config.getStringList("toallmessage");
    }

    public List<String> getWinnerMessage() {
        return config.getStringList("winner-message");
    }

    public boolean isNotifyParticipantsOnly() {
        return config.getBoolean("notify-participants-only", true);
    }

    public boolean hasBuyGuiOverride() {
        return config.isConfigurationSection("buy-gui");
    }

    public String getBuyGuiMaterial() {
        return config.getString("buy-gui.material");
    }

    public String getBuyGuiName() {
        return config.getString("buy-gui.name");
    }

    public List<String> getBuyGuiLore() {
        return config.getStringList("buy-gui.lore");
    }

    public Integer getBuyGuiCustomModelData() {
        if (!config.contains("buy-gui.custom-model-data")) {
            return null;
        }
        return config.getInt("buy-gui.custom-model-data");
    }
}
