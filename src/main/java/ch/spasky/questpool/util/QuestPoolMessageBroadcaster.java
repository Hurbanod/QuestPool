package ch.spasky.questpool.util;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolParticipant;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class QuestPoolMessageBroadcaster {

    private QuestPoolMessageBroadcaster() {
    }

    public static void notifyStart(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                   QuestPoolActiveLotterySession session) {
        List<String> lines = resolveToAllMessage(plugin, definition);
        Map<String, String> placeholders = buildPlaceholders(definition, session);
        sendToPoolAudience(plugin, definition, session, lines, placeholders);
    }

    public static void notifyWinner(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                    QuestPoolActiveLotterySession session, Map<String, String> placeholders,
                                    String fallbackMessageKey) {
        List<String> custom = definition.getWinnerMessage();
        if (custom != null && !custom.isEmpty()) {
            List<String> parsed = new ArrayList<>();
            for (String line : custom) {
                parsed.add(applyWinnerPlaceholders(line, placeholders));
            }
            sendToPoolAudience(plugin, definition, session, parsed, Map.of());
            return;
        }

        String fallback = plugin.applyPlaceholders(
                plugin.msgRaw(fallbackMessageKey),
                "%name%", placeholders.getOrDefault("%name%", ""),
                "%winner%", placeholders.getOrDefault("%winner%", ""),
                "%prize%", placeholders.getOrDefault("%prize%", "0"),
                "%commission%", placeholders.getOrDefault("%commission%", "0")
        );
        sendToPoolAudience(plugin, definition, session, List.of(fallback), Map.of());
    }

    private static void sendToPoolAudience(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition,
                                           QuestPoolActiveLotterySession session, List<String> lines,
                                           Map<String, String> placeholders) {
        Set<UUID> recipients = new HashSet<>();
        if (session != null) {
            for (QuestPoolParticipant participant : session.getParticipants()) {
                recipients.add(participant.getPlayerId());
            }
        }

        if (recipients.isEmpty() && !definition.isNotifyParticipantsOnly()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (player.hasPermission("QuestPool.buy")) {
                    recipients.add(player.getUniqueId());
                }
            }
        }

        for (UUID playerId : recipients) {
            Player player = Bukkit.getPlayer(playerId);
            if (player == null || !player.isOnline()) {
                continue;
            }
            for (String line : lines) {
                player.sendMessage(QuestPoolPlugin.colorize(applyPlaceholders(line, placeholders)));
            }
        }
    }

    private static String applyWinnerPlaceholders(String line, Map<String, String> placeholders) {
        String result = line;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue() != null ? entry.getValue() : "");
        }
        return result;
    }

    private static List<String> resolveToAllMessage(QuestPoolPlugin plugin, QuestPoolLotteryDefinition definition) {
        List<String> custom = definition.getToAllMessage();
        if (custom != null && !custom.isEmpty()) {
            return custom;
        }

        FileConfiguration config = plugin.getConfig();
        String defaultsKey = definition.getType() == QuestPoolPoolType.RAFFLE
                ? "defaults.raffle-toallmessage"
                : "defaults.lottery-toallmessage";
        List<String> defaults = config.getStringList(defaultsKey);
        if (defaults.isEmpty()) {
            defaults = config.getStringList("defaults.toallmessage");
        }
        return defaults;
    }

    private static Map<String, String> buildPlaceholders(QuestPoolLotteryDefinition definition,
                                                         QuestPoolActiveLotterySession session) {
        long remainingSeconds = session != null && session.isOpen()
                ? session.getRemainingSeconds()
                : definition.getPurchaseDurationSeconds();
        String remainingLabel = QuestPoolTimeFormatter.formatSeconds(remainingSeconds);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("<name>", definition.getColoredDisplayName());
        placeholders.put("<id>", definition.getId());
        placeholders.put("<time>", remainingLabel);
        placeholders.put("<time_seconds>", String.valueOf(remainingSeconds));
        placeholders.put("<time_remaining>", remainingLabel);
        placeholders.put("<time_total>", definition.getPurchaseDurationLabel());
        placeholders.put("<price>", String.valueOf(definition.getTicketPrice()));
        placeholders.put("<max_tickets>", String.valueOf(definition.getMaxTicketsPerPlayer()));
        placeholders.put("<buy_command>", definition.getType() == QuestPoolPoolType.RAFFLE ? "/rifa buy" : "/loteria buy");
        return placeholders;
    }

    public static String applyPlaceholders(String text, Map<String, String> placeholders) {
        if (text == null) {
            return "";
        }
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return result;
    }

    public static List<String> applyPlaceholders(List<String> lines, Map<String, String> placeholders) {
        List<String> result = new ArrayList<>();
        for (String line : lines) {
            result.add(applyPlaceholders(line, placeholders));
        }
        return result;
    }
}
