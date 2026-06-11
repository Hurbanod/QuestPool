package ch.spasky.questpool.command;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.deportes.QuestPoolDeportesDefinition;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.deportes.QuestPoolDeportesSession;
import ch.spasky.questpool.gui.QuestPoolDeportesGui;
import ch.spasky.questpool.gui.QuestPoolDeportesListGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class QuestPoolDeportesCommand implements CommandExecutor, TabCompleter {

    private final QuestPoolPlugin plugin;
    private final QuestPoolDeportesManager deportesManager;

    public QuestPoolDeportesCommand(QuestPoolPlugin plugin, QuestPoolDeportesManager deportesManager) {
        this.plugin = plugin;
        this.deportesManager = deportesManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return true;
        }

        if (args.length == 0) {
            sendUsage(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "buy" -> handleBuy(player, args);
            case "list", "lista" -> handleList(player, args);
            default -> {
                sendUsage(player);
                yield true;
            }
        };
    }

    private void sendUsage(Player player) {
        player.sendMessage(QuestPoolPlugin.colorize("&cUso: /deportes buy [nombre] | /deportes list [nombre]"));
    }

    private boolean handleBuy(Player player, String[] args) {
        if (!player.hasPermission("QuestPool.buy")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }

        if (args.length < 2) {
            List<QuestPoolDeportesDefinition> open = deportesManager.getOpenDefinitions();
            if (open.size() == 1) {
                openBuyGui(player, open.get(0));
                return true;
            }
            if (open.isEmpty()) {
                player.sendMessage(plugin.msg("deportes-no-active"));
                return true;
            }
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("deportes-multiple-active"),
                    "%names%", String.join(", ", open.stream().map(QuestPoolDeportesDefinition::getId).toList()),
                    "%command%", "/deportes buy"
            ));
            return true;
        }

        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(args[1].toLowerCase(Locale.ROOT));
        if (definition == null) {
            player.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", args[1]));
            return true;
        }
        openBuyGui(player, definition);
        return true;
    }

    private void openBuyGui(Player player, QuestPoolDeportesDefinition definition) {
        if (definition.getStatus() != QuestPoolDeportesDefinition.Status.OPEN) {
            player.sendMessage(plugin.msg("deportes-not-open"));
            return;
        }
        QuestPoolDeportesGui.openVariables(plugin, deportesManager, player, definition);
    }

    private boolean handleList(Player player, String[] args) {
        if (!player.hasPermission("QuestPool.list")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }

        if (args.length < 2) {
            List<QuestPoolDeportesDefinition> open = deportesManager.getOpenDefinitions();
            if (open.size() == 1) {
                openListGui(player, open.get(0));
                return true;
            }
            if (open.isEmpty()) {
                player.sendMessage(plugin.msg("deportes-no-active"));
                return true;
            }
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("deportes-multiple-active"),
                    "%names%", String.join(", ", open.stream().map(QuestPoolDeportesDefinition::getId).toList()),
                    "%command%", "/deportes list"
            ));
            return true;
        }

        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(args[1].toLowerCase(Locale.ROOT));
        if (definition == null) {
            player.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", args[1]));
            return true;
        }
        openListGui(player, definition);
        return true;
    }

    private void openListGui(Player player, QuestPoolDeportesDefinition definition) {
        QuestPoolDeportesSession session = deportesManager.getSession(definition.getId());
        if (session == null || session.getBets().isEmpty()) {
            player.sendMessage(plugin.msg("deportes-list-empty"));
            return;
        }
        QuestPoolDeportesListGui.open(plugin, deportesManager, player, definition, session);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("buy", "list"), args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("buy") || args[0].equalsIgnoreCase("list")
                || args[0].equalsIgnoreCase("lista"))) {
            List<String> names = deportesManager.getOpenDefinitions().stream()
                    .map(QuestPoolDeportesDefinition::getId)
                    .toList();
            return filter(names, args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
