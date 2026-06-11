package ch.spasky.questpool.util;

import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class QuestPoolYamlWriter {

    private QuestPoolYamlWriter() {
    }

    public static void writeNewDefinition(Path file, String id, QuestPoolPoolType type, FileConfiguration defaults,
                                          int creationOrder) throws IOException {
        Files.writeString(file, buildTemplate(id, type, defaults, creationOrder), StandardCharsets.UTF_8);
    }

    private static String buildTemplate(String id, QuestPoolPoolType type, FileConfiguration defaults,
                                        int creationOrder) {
        String mode = defaults.getString("defaults.schedule.mode", "repeat");
        long interval = defaults.getLong("defaults.schedule.interval-seconds", 86400);
        long initialDelay = defaults.getLong("defaults.schedule.initial-delay-seconds", 0);
        long purchaseDuration = defaults.getLong("defaults.schedule.purchase-duration-seconds", 600);
        int maxTickets = defaults.getInt("defaults.max-tickets-per-player", 5);
        double ticketPrice = defaults.getDouble("defaults.ticket-price", 2000.0);
        double commission = defaults.getDouble("defaults.house-commission-percent", 30.0);

        StringBuilder builder = new StringBuilder();
        builder.append("# QuestPool - Configuracion de ").append(type == QuestPoolPoolType.RAFFLE ? "rifa" : "loteria").append("\n");
        builder.append("# El id interno es el nombre del archivo (").append(id).append(".yml)\n\n");

        builder.append("# Nombre interno (no cambiar salvo que sepas lo que haces)\n");
        builder.append("name: ").append(id).append("\n\n");

        builder.append("# Nombre visible en mensajes, GUIs y anuncios. Soporta colores con &\n");
        builder.append("display-name: \"&e").append(id).append("\"\n\n");

        builder.append("# lottery = premio en dinero | raffle = premio en items/comando\n");
        builder.append("type: ").append(type.configValue()).append("\n\n");

        builder.append("# true = desactivada | false = habilitada (abre compras al iniciar/reload o con /questpool enabled)\n");
        builder.append("disabled: true\n\n");

        builder.append("# Orden de prioridad en cola si coincide con otra al mismo tiempo (no editar)\n");
        builder.append("creation-order: ").append(creationOrder).append("\n\n");

        builder.append("# Horarios y repeticion\n");
        builder.append("schedule:\n");
        builder.append("  # repeat = se repite automaticamente | onetime = el admin abre con /questpool activatenow\n");
        builder.append("  mode: ").append(mode).append("\n");
        builder.append("  # Segundos entre ciclos (86400 = 24 horas)\n");
        builder.append("  interval-seconds: ").append(interval).append("\n");
        builder.append("  # Espera antes del primer ciclo al iniciar el servidor (0 = inmediato)\n");
        builder.append("  initial-delay-seconds: ").append(initialDelay).append("\n");
        builder.append("  # Segundos que los jugadores tienen para comprar tickets\n");
        builder.append("  purchase-duration-seconds: ").append(purchaseDuration).append("\n");
        builder.append("  # El plugin marca true al completar un onetime. No editar manualmente\n");
        builder.append("  completed: false\n");
        builder.append("  # Proximo ciclo (ms). Lo guarda el plugin. No editar manualmente\n");
        builder.append("  next-cycle-at: 0\n\n");

        builder.append("# Maximo de tickets por jugador en cada ciclo\n");
        builder.append("max-tickets-per-player: ").append(maxTickets).append("\n\n");
        builder.append("# Precio de cada ticket (economia Vault)\n");
        builder.append("ticket-price: ").append(ticketPrice).append("\n\n");
        builder.append("# Porcentaje que retiene la casa en loterias de dinero\n");
        builder.append("house-commission-percent: ").append(commission).append("\n\n");

        builder.append("# Anuncio al abrir compras. Placeholders: <name> <time> <time_total> <price> <max_tickets> <buy_command>\n");
        String toAllKey = type == QuestPoolPoolType.RAFFLE
                ? "defaults.raffle-toallmessage" : "defaults.lottery-toallmessage";
        List<String> toAllFallback = type == QuestPoolPoolType.RAFFLE
                ? List.of(
                "&8&m--------------------",
                "&d&lLa rifa ha comenzado!",
                "&fTienes &e<time> &fpara comprar tus tickets",
                "&7Precio: &e<price>$ &7| Max: &e<max_tickets> &7por jugador",
                "&7Usa el comando &e/rifa buy &7para comprarlos",
                "&8&m--------------------")
                : List.of(
                "&8&m--------------------",
                "&a&lLa loteria de dinero ha comenzado!",
                "&fTienes &e<time> &fpara comprar tus tickets",
                "&7Precio: &e<price>$ &7| Max: &e<max_tickets> &7por jugador",
                "&7Usa el comando &e/loteria buy &7para comprarlos",
                "&8&m--------------------");
        QuestPoolYamlListWriter.appendList(builder, "toallmessage",
                QuestPoolYamlListWriter.resolveList(defaults, toAllKey, toAllFallback));
        builder.append("\n");

        builder.append("# Mensaje al ganador (participantes). Placeholders: <name> <winner> <prize> <commission>\n");
        String winnerKey = type == QuestPoolPoolType.RAFFLE
                ? "defaults.raffle-winner-message" : "defaults.lottery-winner-message";
        List<String> winnerFallback = type == QuestPoolPoolType.RAFFLE
                ? List.of("&d&l<name> &a| Ganador: &e<winner>")
                : List.of(
                "&6&l<name> &a| Ganador: &e<winner>",
                "&7Premio: &e<prize>$ &7| Comision casa: &f<commission>$");
        QuestPoolYamlListWriter.appendList(builder, "winner-message",
                QuestPoolYamlListWriter.resolveList(defaults, winnerKey, winnerFallback));
        builder.append("\n");

        builder.append("# true = anuncios solo a participantes | false = tambien a jugadores con QuestPool.buy\n");
        builder.append("notify-participants-only: true\n\n");

        builder.append("# Personalizar item del cofre de compra (opcional)\n");
        builder.append("# buy-gui:\n");
        builder.append("#   material: PAPER\n");
        builder.append("#   name: \"&eTicket\"\n");
        builder.append("#   lore:\n");
        builder.append("#     - \"&7Cantidad: &e<amount>\"\n");
        builder.append("#   custom-model-data: 0\n\n");

        if (type == QuestPoolPoolType.RAFFLE) {
            builder.append("# Recompensas de la rifa\n");
            builder.append("rewards:\n");
            builder.append("  # true = entrega los items al ganador | false = solo ejecuta comando\n");
            builder.append("  give-items: true\n");
            builder.append("  # Comando al ganar. Placeholders: %player_name% %player_uuid%\n");
            builder.append("  command: \"\"\n");
            builder.append("  # Items de la rifa (se llenan al crear con /questpool raffle create)\n");
            builder.append("  # Puedes añadir mas items editando este YML o recreando la rifa\n");
            builder.append("  items:\n");
            builder.append("    # 0:\n");
            builder.append("    #   display-name: \"&6Premio Especial\"  # vacio = usa nombre del item\n");
            builder.append("    #   item: \"<base64>\"\n");
        }

        return builder.toString();
    }
}
