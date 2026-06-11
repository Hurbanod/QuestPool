package ch.spasky.questpool.util;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

public final class QuestPoolYamlListWriter {

    private QuestPoolYamlListWriter() {
    }

    public static void appendList(StringBuilder builder, String key, List<String> lines) {
        builder.append(key).append(":\n");
        if (lines == null || lines.isEmpty()) {
            builder.append("  []\n");
            return;
        }
        for (String line : lines) {
            builder.append("  - \"").append(escape(line)).append("\"\n");
        }
    }

    public static List<String> resolveList(FileConfiguration config, String path, List<String> fallback) {
        List<String> lines = config.getStringList(path);
        return lines.isEmpty() ? fallback : lines;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
