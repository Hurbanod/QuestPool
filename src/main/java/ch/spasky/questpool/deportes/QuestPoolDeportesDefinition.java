package ch.spasky.questpool.deportes;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.util.QuestPoolDeportesYamlWriter;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class QuestPoolDeportesDefinition {

    public enum Status {
        OPEN,
        CLOSED,
        RESOLVED;

        public static Status fromString(String value) {
            if (value == null) {
                return CLOSED;
            }
            return switch (value.toLowerCase()) {
                case "open", "abierta" -> OPEN;
                case "resolved", "resuelta" -> RESOLVED;
                default -> CLOSED;
            };
        }

        public String configValue() {
            return name().toLowerCase();
        }
    }

    private final JavaPlugin plugin;
    private final String id;
    private final File file;
    private FileConfiguration config;

    public QuestPoolDeportesDefinition(JavaPlugin plugin, String id, File file) {
        this.plugin = plugin;
        this.id = id;
        this.file = file;
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public static QuestPoolDeportesDefinition create(JavaPlugin plugin, String id) throws IOException {
        File folder = new File(plugin.getDataFolder(), "deportes");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta deportes");
        }
        File file = new File(folder, id + ".yml");
        if (file.exists()) {
            return null;
        }
        QuestPoolDeportesYamlWriter.writeNew(file.toPath(), id, plugin.getConfig());
        return new QuestPoolDeportesDefinition(plugin, id, file);
    }

    public void reload() {
        this.config = YamlConfiguration.loadConfiguration(file);
    }

    public String getId() {
        return id;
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

    public void setDisabled(boolean disabled) throws IOException {
        config.set("disabled", disabled);
        config.save(file);
        reload();
    }

    public Status getStatus() {
        return Status.fromString(config.getString("status", "closed"));
    }

    public void setStatus(Status status) throws IOException {
        config.set("status", status.configValue());
        config.save(file);
        reload();
    }

    public void saveResults(Map<String, Integer> results) throws IOException {
        config.set("results", null);
        for (Map.Entry<String, Integer> entry : results.entrySet()) {
            config.set("results." + entry.getKey(), entry.getValue());
        }
        config.save(file);
        reload();
    }

    public Map<String, Integer> getSavedResults() {
        Map<String, Integer> results = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("results");
        if (section == null) {
            return results;
        }
        for (String key : section.getKeys(false)) {
            results.put(key.toLowerCase(), section.getInt(key));
        }
        return results;
    }

    public double getHouseCommissionPercent() {
        return config.getDouble("house-commission-percent",
                plugin.getConfig().getDouble("defaults.house-commission-percent", 10.0));
    }

    public double getMinBet() {
        return config.getDouble("min-bet", plugin.getConfig().getDouble("defaults.deportes.min-bet", 100.0));
    }

    public double getMaxBet() {
        return config.getDouble("max-bet", plugin.getConfig().getDouble("defaults.deportes.max-bet", 10000.0));
    }

    public double getExactScoreBonusPercent() {
        return config.getDouble("exact-score-bonus-percent",
                plugin.getConfig().getDouble("defaults.deportes.exact-score-bonus-percent", 25.0));
    }

    public boolean isScoreMode() {
        return config.getBoolean("score-mode", true);
    }

    public String getScoreLabel() {
        return config.getString("score-label",
                plugin.getConfig().getString("defaults.deportes.score-label", "puntos"));
    }

    public String getScoreLabelFor(String optionId) {
        QuestPoolDeportesOption option = getOption(optionId);
        if (option != null && option.getScoreLabel() != null && !option.getScoreLabel().isBlank()) {
            return option.getScoreLabel();
        }
        return getScoreLabel();
    }

    public boolean isShowPredictionsInList() {
        return config.getBoolean("show-predictions-in-list", true);
    }

    public List<String> getOpenMessage() {
        return config.getStringList("open-message");
    }

    public List<String> getWinnerMessage() {
        return config.getStringList("winner-message");
    }

    public Map<String, QuestPoolDeportesOption> getOptions() {
        Map<String, QuestPoolDeportesOption> options = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("options");
        if (section == null) {
            return options;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (entry == null) {
                continue;
            }
            Material material = Material.matchMaterial(entry.getString("material", "PAPER"));
            if (material == null) {
                material = Material.PAPER;
            }
            Integer cmd = entry.contains("custom-model-data") ? entry.getInt("custom-model-data") : null;
            String optionScoreLabel = entry.getString("score-label");
            options.put(key.toLowerCase(), new QuestPoolDeportesOption(
                    key.toLowerCase(),
                    entry.getString("display-name", key),
                    optionScoreLabel,
                    material,
                    cmd
            ));
        }
        return options;
    }

    public QuestPoolDeportesOption getOption(String optionId) {
        return getOptions().get(optionId.toLowerCase());
    }
}
