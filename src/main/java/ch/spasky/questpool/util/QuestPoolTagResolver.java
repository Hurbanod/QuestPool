package ch.spasky.questpool.util;

import ch.spasky.questpool.QuestPoolPlugin;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

public final class QuestPoolTagResolver {

    private QuestPoolTagResolver() {
    }

    public static String resolveTag(QuestPoolPlugin plugin, OfflinePlayer player) {
        if (player == null) {
            return "";
        }

        String playerName = player.getName() != null ? player.getName() : player.getUniqueId().toString();
        String placeholder = plugin.getConfig().getString("list-gui.tag-placeholder", "%tag_globaltag%");

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            String tag = PlaceholderAPI.setPlaceholders(player, placeholder);
            if (tag != null && !tag.isBlank()) {
                return tag;
            }
        }

        return playerName;
    }
}
