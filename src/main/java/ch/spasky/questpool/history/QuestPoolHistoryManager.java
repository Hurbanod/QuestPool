package ch.spasky.questpool.history;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolParticipant;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public class QuestPoolHistoryManager {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final QuestPoolPlugin plugin;
    private final File historyFile;
    private FileConfiguration historyConfig;

    public QuestPoolHistoryManager(QuestPoolPlugin plugin) {
        this.plugin = plugin;
        this.historyFile = new File(plugin.getDataFolder(), "history.yml");
        load();
    }

    public void load() {
        if (!historyFile.exists()) {
            historyConfig = new YamlConfiguration();
            historyConfig.set("entries", List.of());
            saveQuietly();
            return;
        }
        historyConfig = YamlConfiguration.loadConfiguration(historyFile);
    }

    public void recordCompletion(QuestPoolLotteryDefinition definition, QuestPoolActiveLotterySession session,
                                 UUID winnerId, String winnerName) {
        String path = "entries." + System.currentTimeMillis();
        historyConfig.set(path + ".lottery", definition.getId());
        historyConfig.set(path + ".display-name", definition.getDisplayName());
        historyConfig.set(path + ".type", definition.getType().configValue());
        historyConfig.set(path + ".date", LocalDateTime.now().format(DATE_FORMAT));
        historyConfig.set(path + ".winner.name", winnerName);
        historyConfig.set(path + ".winner.uuid", winnerId.toString());

        List<QuestPoolParticipant> participants = session.getParticipants();
        for (int i = 0; i < participants.size(); i++) {
            QuestPoolParticipant participant = participants.get(i);
            String base = path + ".participants." + i;
            historyConfig.set(base + ".name", participant.getPlayerName());
            historyConfig.set(base + ".uuid", participant.getPlayerId().toString());
            historyConfig.set(base + ".tickets", participant.getTickets());
            historyConfig.set(base + ".spent", participant.getSpent());
        }

        saveQuietly();
        plugin.getLogger().info("Historial guardado para " + definition.getId() + " | ganador: " + winnerName);
    }

    private void saveQuietly() {
        try {
            historyConfig.save(historyFile);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "No se pudo guardar history.yml", exception);
        }
    }
}
