package ch.spasky.questpool.util;

import org.bukkit.configuration.file.FileConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class QuestPoolDeportesYamlWriter {

    private QuestPoolDeportesYamlWriter() {
    }

    public static void writeNew(Path file, String id, FileConfiguration defaults) throws IOException {
        double commission = defaults.getDouble("defaults.house-commission-percent", 10.0);
        double minBet = defaults.getDouble("defaults.deportes.min-bet", 100.0);
        double maxBet = defaults.getDouble("defaults.deportes.max-bet", 10000.0);
        double exactBonus = defaults.getDouble("defaults.deportes.exact-score-bonus-percent", 25.0);

        StringBuilder builder = new StringBuilder();
        builder.append("# QuestPool - Apuesta deportiva parametrica\n");
        builder.append("# /questpool deportes open|close|win | /deportes buy | /deportes list\n\n");
        builder.append("display-name: \"&e").append(id).append("\"\n");
        builder.append("disabled: true\n");
        builder.append("status: closed\n\n");
        builder.append("min-bet: ").append(minBet).append("\n");
        builder.append("max-bet: ").append(maxBet).append("\n");
        builder.append("house-commission-percent: ").append(commission).append("\n");
        builder.append("# Bonus extra si acierta marcador exacto de todas las variables\n");
        builder.append("exact-score-bonus-percent: ").append(exactBonus).append("\n");
        builder.append("# Nombre del marcador (goles, puntos, carambolas, etc.)\n");
        builder.append("score-label: \"goles\"\n");
        builder.append("# true = marcador por variable (mexico 2, argentina 1)\n");
        builder.append("# false = solo elegir ganador entre variables (jugador1, jugador2, ...)\n");
        builder.append("score-mode: true\n");
        builder.append("# Mostrar predicciones en /deportes list\n");
        builder.append("show-predictions-in-list: true\n\n");

        List<String> openMessage = QuestPoolYamlListWriter.resolveList(defaults, "defaults.deportes.open-message", List.of(
                "&8&m--------------------",
                "&6&lDeportes: &e<name>",
                "&7Usa &e<buy_command> &7para apostar",
                "&8&m--------------------"
        ));
        builder.append("# Anuncio al abrir. Placeholders: <name> <buy_command>\n");
        QuestPoolYamlListWriter.appendList(builder, "open-message", openMessage);
        builder.append("\n");

        List<String> winnerMessage = QuestPoolYamlListWriter.resolveList(defaults, "defaults.deportes.winner-message", List.of(
                "&6&l<name> &7| Resultado registrado"
        ));
        builder.append("# Mensaje al resolver. Placeholders: <name> <results>\n");
        QuestPoolYamlListWriter.appendList(builder, "winner-message", winnerMessage);
        builder.append("\n");

        builder.append("# Variables de apuesta (2 o mas: equipos, jugadores, etc.)\n");
        builder.append("options:\n");
        builder.append("  mexico:\n");
        builder.append("    display-name: \"&aMexico\"\n");
        builder.append("    # score-label: \"goles\"  # opcional, sobreescribe el del deporte\n");
        builder.append("    material: LIME_WOOL\n");
        builder.append("    custom-model-data: 0\n");
        builder.append("  argentina:\n");
        builder.append("    display-name: \"&bArgentina\"\n");
        builder.append("    material: LIGHT_BLUE_WOOL\n");
        builder.append("    custom-model-data: 0\n");

        Files.writeString(file, builder.toString(), StandardCharsets.UTF_8);
    }
}
