package ch.spasky.questpool.command;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.listener.QuestPoolRaffleSetupListener;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import ch.spasky.questpool.lottery.QuestPoolScheduleMode;
import ch.spasky.questpool.deportes.QuestPoolDeportesDefinition;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.deportes.QuestPoolDeportesOption;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class QuestPoolCommand implements CommandExecutor, TabCompleter {

    private final QuestPoolPlugin plugin;
    private final QuestPoolLotteryManager lotteryManager;
    private final QuestPoolDeportesManager deportesManager;

    public QuestPoolCommand(QuestPoolPlugin plugin, QuestPoolLotteryManager lotteryManager,
                            QuestPoolDeportesManager deportesManager) {
        this.plugin = plugin;
        this.lotteryManager = lotteryManager;
        this.deportesManager = deportesManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> sendHelp(sender);
            case "reload" -> handleReload(sender);
            case "announce" -> handleAnnounce(sender, args);
            case "enabled", "enable" -> handleEnabled(sender, args);
            case "disabled", "disable" -> handleDisabled(sender, args);
            case "activatenow" -> handleActivateNow(sender, args);
            case "lottery" -> handleLottery(sender, args);
            case "raffle" -> handleRaffle(sender, args);
            case "deportes" -> handleDeportes(sender, args);
            case "list" -> handleList(sender);
            case "info" -> handleInfo(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(QuestPoolPlugin.colorize("&6&lQuestPool &7- Comandos"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool lottery create <nombre> &7- Crear loteria (dinero)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool raffle create <nombre> &7- Crear rifa (item/comando)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/loteria buy &7- Comprar tickets (detecta la activa)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/loteria lista &7- Ver participantes"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/loteria recompensas &7- Canjear premios pendientes"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/rifa buy &7- Comprar tickets (detecta la activa)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/rifa lista &7- Ver participantes"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/rifa recompensas &7- Canjear premios pendientes"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool list &7- Listar loterias y rifas"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool info <nombre> &7- Ver estado de una loteria/rifa"));
        if (sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool reload &7- Recargar configuracion"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool announce <nombre> &7- Anunciar/iniciar loteria o rifa"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool enabled <nombre> &7- Activar loteria o rifa"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool disabled <nombre> &7- Desactivar loteria o rifa"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool activatenow <nombre> &7- Abrir onetime manualmente"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool deportes create <nombre> &7- Crear apuesta deportiva"));
            sender.sendMessage(QuestPoolPlugin.colorize("&e/questpool deportes open|close|win &7- Gestionar deportes"));
        }
        sender.sendMessage(QuestPoolPlugin.colorize("&e/deportes buy [nombre] &7- Apostar en deportes abierto"));
        sender.sendMessage(QuestPoolPlugin.colorize("&e/deportes list [nombre] &7- Ver participantes"));
    }

    private void handleDeportes(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize(
                    "&cUso: /questpool deportes create|open|close|win <nombre> [variable resultado ...]"));
            return;
        }
        String sub = args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> handleDeportesCreate(sender, args);
            case "open" -> handleDeportesOpen(sender, args);
            case "close" -> handleDeportesClose(sender, args);
            case "win" -> handleDeportesWin(sender, args);
            default -> sender.sendMessage(QuestPoolPlugin.colorize(
                    "&cUso: /questpool deportes create|open|close|win <nombre> [variable resultado ...]"));
        }
    }

    private void handleDeportesCreate(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.createlottery")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool deportes create <nombre>"));
            return;
        }
        String name = args[2].toLowerCase(Locale.ROOT);
        if (!isValidName(name)) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cNombre invalido."));
            return;
        }
        try {
            if (!deportesManager.create(name)) {
                sender.sendMessage(plugin.msg("already-exists"));
                return;
            }
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("deportes-created"), "%name%", name));
        } catch (IOException exception) {
            deportesManager.logError("Error al crear deportes " + name, exception);
            sender.sendMessage(QuestPoolPlugin.colorize("&cError al crear la apuesta deportiva."));
        }
    }

    private void handleDeportesOpen(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool deportes open <nombre>"));
            return;
        }
        String name = args[2].toLowerCase(Locale.ROOT);
        QuestPoolDeportesManager.OpenResult result = deportesManager.open(name);
        switch (result) {
            case SUCCESS -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("deportes-open-success"), "%name%", name));
            case DISABLED -> sender.sendMessage(plugin.msg("disabled-info"));
            case ALREADY_OPEN -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("deportes-already-open"), "%name%", name));
            case NOT_ENOUGH_OPTIONS -> sender.sendMessage(plugin.msg("deportes-not-enough-options"));
            default -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
        }
    }

    private void handleDeportesClose(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 3) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool deportes close <nombre>"));
            return;
        }
        if (deportesManager.close(args[2].toLowerCase(Locale.ROOT))) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("deportes-close-success"), "%name%", args[2]));
        } else {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", args[2]));
        }
    }

    private void handleDeportesWin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 4) {
            sender.sendMessage(QuestPoolPlugin.colorize(
                    "&cUso: /questpool deportes win <nombre> <ganador>"
                    + " &7| o con marcador: &e<var1> <resultado> <var2> <resultado> ..."));
            return;
        }

        String name = args[2].toLowerCase(Locale.ROOT);
        QuestPoolDeportesDefinition definition = deportesManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }

        Map<String, Integer> results;
        if (!definition.isScoreMode()) {
            if (args.length != 4) {
                sender.sendMessage(QuestPoolPlugin.colorize(
                        "&cEste deporte es solo ganador. Uso: /questpool deportes win <nombre> <variable>"));
                return;
            }
            String winnerId = args[3].toLowerCase(Locale.ROOT);
            if (definition.getOption(winnerId) == null) {
                sender.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("deportes-invalid-option"), "%option%", winnerId));
                return;
            }
            results = deportesManager.buildWinnerOnlyResults(definition, winnerId);
        } else {
            if (args.length < 5 || (args.length - 3) % 2 != 0) {
                sender.sendMessage(QuestPoolPlugin.colorize(
                        "&cUso: /questpool deportes win <nombre> <variable1> <resultado> <variable2> <resultado> ..."));
                return;
            }
            results = new LinkedHashMap<>();
            for (int i = 3; i < args.length; i += 2) {
                String optionId = args[i].toLowerCase(Locale.ROOT);
                if (definition.getOption(optionId) == null) {
                    sender.sendMessage(plugin.applyPlaceholders(
                            plugin.msg("deportes-invalid-option"), "%option%", optionId));
                    return;
                }
                try {
                    results.put(optionId, Integer.parseInt(args[i + 1]));
                } catch (NumberFormatException exception) {
                    sender.sendMessage(QuestPoolPlugin.colorize("&cResultado invalido: &e" + args[i + 1]));
                    return;
                }
            }
            if (results.size() != definition.getOptions().size()) {
                sender.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("deportes-invalid-results"),
                        "%expected%", String.valueOf(definition.getOptions().size()),
                        "%got%", String.valueOf(results.size())));
                return;
            }
        }

        QuestPoolDeportesManager.WinResult result = deportesManager.resolveWin(name, results);
        switch (result) {
            case SUCCESS -> sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("deportes-win-success"),
                    "%name%", definition.getColoredDisplayName(),
                    "%results%", deportesManager.formatPredictionSummary(definition, results)));
            case INVALID_OPTION -> sender.sendMessage(plugin.msg("deportes-invalid-option"));
            case INVALID_RESULTS -> sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("deportes-invalid-results"),
                    "%expected%", String.valueOf(definition.getOptions().size()),
                    "%got%", String.valueOf(results.size())));
            case NO_BETS -> sender.sendMessage(plugin.msg("deportes-no-bets"));
            case NOT_CLOSED -> sender.sendMessage(plugin.msg("deportes-not-closed"));
            default -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
        }
    }

    private void handleActivateNow(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool activatenow <nombre>"));
            return;
        }

        String name = args[1].toLowerCase(Locale.ROOT);
        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }

        QuestPoolLotteryManager.ActivateNowResult result = lotteryManager.activateNow(name);
        switch (result) {
            case SUCCESS -> sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("activatenow-success"), "%name%", definition.getColoredDisplayName()));
            case QUEUED -> {
                QuestPoolActiveLotterySession current = lotteryManager.getCurrentGlobalSession();
                String activeName = current != null
                        ? current.getDefinition().getColoredDisplayName() : "?";
                sender.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("activatenow-queued"),
                        "%name%", definition.getColoredDisplayName(),
                        "%active%", activeName,
                        "%cooldown%", String.valueOf(plugin.getConfig().getLong("global.queue-cooldown-seconds", 300))
                ));
            }
            case NOT_ONETIME -> sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("activatenow-not-onetime"), "%name%", definition.getColoredDisplayName()));
            case DISABLED -> sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("activatenow-disabled"), "%name%", definition.getColoredDisplayName()));
            case NOT_FOUND -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
        }
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        lotteryManager.reload();
        plugin.getRewardManager().load();
        deportesManager.loadAll();
        sender.sendMessage(plugin.msg("reloaded"));
    }

    private void handleEnabled(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool enabled <nombre>"));
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }
        QuestPoolLotteryManager.EnableResult result = lotteryManager.enableDefinition(name);
        switch (result) {
            case SUCCESS -> {
                String messageKey = definition.getScheduleMode() == QuestPoolScheduleMode.ONETIME
                        ? "enabled-success-onetime" : "enabled-success";
                sender.sendMessage(plugin.applyPlaceholders(
                        plugin.msg(messageKey),
                        "%name%", definition.getColoredDisplayName(),
                        "%id%", definition.getId()));
            }
            case QUEUED -> {
                QuestPoolActiveLotterySession current = lotteryManager.getCurrentGlobalSession();
                String activeName = current != null
                        ? current.getDefinition().getColoredDisplayName() : "?";
                sender.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("enabled-queued"),
                        "%name%", definition.getColoredDisplayName(),
                        "%active%", activeName,
                        "%cooldown%", String.valueOf(plugin.getConfig().getLong("global.queue-cooldown-seconds", 300))
                ));
            }
            case NOT_FOUND -> sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
        }
    }

    private void handleDisabled(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool disabled <nombre>"));
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }
        QuestPoolLotteryManager.DisableResult result = lotteryManager.disableDefinition(name);
        if (result == QuestPoolLotteryManager.DisableResult.SUCCESS) {
            sender.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("disabled-success"), "%name%", definition.getColoredDisplayName()));
        } else {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
        }
    }

    private void handleAnnounce(CommandSender sender, String[] args) {
        if (!sender.hasPermission("QuestPool.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool announce <nombre>"));
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }
        if (definition.isDisabled()) {
            sender.sendMessage(plugin.msg("disabled-info"));
            return;
        }
        if (!lotteryManager.announce(name)) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }
        sender.sendMessage(plugin.applyPlaceholders(plugin.msg("announce-success"), "%name%", definition.getColoredDisplayName()));
    }

    private void handleLottery(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("create")) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool lottery create <nombre>"));
            return;
        }
        if (!sender.hasPermission("QuestPool.createlottery")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }

        String name = args[2].toLowerCase(Locale.ROOT);
        if (!isValidName(name)) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cNombre invalido. Usa solo letras, numeros, _ y -."));
            return;
        }

        try {
            if (!lotteryManager.createLottery(name)) {
                sender.sendMessage(plugin.msg("already-exists"));
                return;
            }
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("lottery-created"), "%name%", name));
        } catch (IOException exception) {
            lotteryManager.logError("Error al crear loteria " + name, exception);
            sender.sendMessage(QuestPoolPlugin.colorize("&cError al crear la loteria. Revisa la consola."));
        }
    }

    private void handleRaffle(CommandSender sender, String[] args) {
        if (args.length < 3 || !args[1].equalsIgnoreCase("create")) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool raffle create <nombre>"));
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        if (!sender.hasPermission("QuestPool.createlottery")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }

        String name = args[2].toLowerCase(Locale.ROOT);
        if (!isValidName(name)) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cNombre invalido. Usa solo letras, numeros, _ y -."));
            return;
        }

        try {
            if (!lotteryManager.createRaffle(name)) {
                sender.sendMessage(plugin.msg("already-exists"));
                return;
            }
            player.openInventory(QuestPoolRaffleSetupListener.createSetupInventory(name));
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("raffle-created"), "%name%", name));
        } catch (IOException exception) {
            lotteryManager.logError("Error al crear rifa " + name, exception);
            sender.sendMessage(QuestPoolPlugin.colorize("&cError al crear la rifa. Revisa la consola."));
        }
    }

    private void handleList(CommandSender sender) {
        if (lotteryManager.getDefinitions().isEmpty()) {
            sender.sendMessage(QuestPoolPlugin.colorize("&7No hay loterias ni rifas creadas."));
            return;
        }
        sender.sendMessage(QuestPoolPlugin.colorize("&6&lQuestPool &7- Loterias y rifas"));
        for (QuestPoolLotteryDefinition definition : lotteryManager.getDefinitions()) {
            String status;
            if (definition.isDisabled()) {
                status = "&cdesactivada";
            } else if (definition.isCompleted()) {
                status = "&7onetime completada";
            } else {
                status = "&ahabilitada";
            }
            String active = lotteryManager.isSessionActive(definition.getId()) ? " &e[ABIERTA]" : "";
            sender.sendMessage(QuestPoolPlugin.colorize(
                    "&7- &f" + definition.getId()
                            + " &8(" + definition.getType().configValue() + ") "
                            + status + active
            ));
        }
    }

    private void handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(QuestPoolPlugin.colorize("&cUso: /questpool info <nombre>"));
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        QuestPoolLotteryDefinition definition = lotteryManager.getDefinition(name);
        if (definition == null) {
            sender.sendMessage(plugin.applyPlaceholders(plugin.msg("not-found"), "%name%", name));
            return;
        }

        sender.sendMessage(QuestPoolPlugin.colorize("&6&l" + definition.getColoredDisplayName()
                + " &7(&f" + definition.getId() + "&7)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&7Tipo: &f" + definition.getType().configValue()));
        sender.sendMessage(QuestPoolPlugin.colorize("&7Estado: " + (definition.isDisabled() ? "&cdesactivada"
                : definition.isCompleted() ? "&7onetime completada" : "&ahabilitada")));
        sender.sendMessage(QuestPoolPlugin.colorize("&7Modo: &f" + definition.getScheduleMode().configValue()));
        if (definition.getScheduleMode() == QuestPoolScheduleMode.REPEAT) {
            sender.sendMessage(QuestPoolPlugin.colorize("&7Intervalo entre ciclos: &f" + definition.getIntervalLabel()
                    + " &8(" + definition.getIntervalSeconds() + "s)"));
        }
        sender.sendMessage(QuestPoolPlugin.colorize("&7Duracion compra: &f" + definition.getPurchaseDurationLabel()
                + " &8(" + definition.getPurchaseDurationSeconds() + "s)"));
        sender.sendMessage(QuestPoolPlugin.colorize("&7Max tickets/jugador: &f" + definition.getMaxTicketsPerPlayer()));
        sender.sendMessage(QuestPoolPlugin.colorize("&7Precio ticket: &f" + definition.getTicketPrice() + "$"));
        if (definition.getType().name().equals("LOTTERY")) {
            sender.sendMessage(QuestPoolPlugin.colorize("&7Comision casa: &f" + definition.getHouseCommissionPercent() + "%"));
        } else {
            sender.sendMessage(QuestPoolPlugin.colorize("&7Dar item: &f" + definition.isGiveRewardItem()));
            String rewardCommand = definition.getRewardCommand();
            if (rewardCommand != null && !rewardCommand.isBlank()) {
                sender.sendMessage(QuestPoolPlugin.colorize("&7Comando: &f" + rewardCommand));
            }
        }

        QuestPoolActiveLotterySession session = lotteryManager.getActiveSession(name);
        if (session != null && session.isOpen()) {
            sender.sendMessage(QuestPoolPlugin.colorize("&aCompras abiertas: &f" + session.getRemainingSeconds() + "s restantes"));
            sender.sendMessage(QuestPoolPlugin.colorize("&7Tickets vendidos: &f" + session.getTotalTickets()));
            if (definition.getType().name().equals("LOTTERY")) {
                sender.sendMessage(QuestPoolPlugin.colorize("&7Bote actual: &f" + session.getTotalPot() + "$"));
            }
        }
    }

    private boolean isValidName(String name) {
        return name.matches("[a-z0-9_-]+");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filterStartsWith(Arrays.asList("help", "lottery", "raffle", "deportes", "list", "info", "reload",
                    "announce", "activatenow", "enabled", "enable", "disabled", "disable"), args[0]);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            return switch (sub) {
                case "lottery", "raffle" -> filterStartsWith(List.of("create"), args[1]);
                case "deportes" -> filterStartsWith(List.of("create", "open", "close", "win"), args[1]);
                case "info", "announce", "enabled", "enable", "disabled", "disable" ->
                        filterStartsWith(getDefinitionNames(), args[1]);
                case "activatenow" -> filterStartsWith(getOnetimeDefinitionNames(), args[1]);
                default -> List.of();
            };
        }

        if (args.length == 3) {
            if ((sub.equals("lottery") || sub.equals("raffle") || sub.equals("deportes"))
                    && (args[1].equalsIgnoreCase("create") || args[1].equalsIgnoreCase("open")
                    || args[1].equalsIgnoreCase("close") || args[1].equalsIgnoreCase("win"))) {
                if (sub.equals("deportes") && args[1].equalsIgnoreCase("win")) {
                    return filterStartsWith(getClosedDeportesNames(), args[2]);
                }
                return List.of("<nombre>");
            }
        }

        if (sub.equals("deportes") && args[1].equalsIgnoreCase("win") && args.length >= 3) {
            String poolId = args[2].toLowerCase(Locale.ROOT);
            QuestPoolDeportesDefinition definition = deportesManager.getDefinition(poolId);
            if (definition == null) {
                return List.of();
            }
            if (!definition.isScoreMode()) {
                if (args.length == 4) {
                    return filterStartsWith(getDeportesOptionIds(definition), args[3]);
                }
                return List.of();
            }
            int position = args.length - 4;
            if (position % 2 == 0) {
                return filterStartsWith(getDeportesOptionIds(definition), args[args.length - 1]);
            }
            return filterStartsWith(List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), args[args.length - 1]);
        }

        return List.of();
    }

    private List<String> getClosedDeportesNames() {
        return deportesManager.getDefinitions().stream()
                .filter(def -> def.getStatus() == QuestPoolDeportesDefinition.Status.CLOSED)
                .map(QuestPoolDeportesDefinition::getId)
                .collect(Collectors.toList());
    }

    private List<String> getDeportesOptionIds(QuestPoolDeportesDefinition definition) {
        return definition.getOptions().values().stream()
                .map(QuestPoolDeportesOption::getId)
                .collect(Collectors.toList());
    }

    private List<String> getDefinitionNames() {
        return lotteryManager.getDefinitions().stream()
                .map(QuestPoolLotteryDefinition::getId)
                .collect(Collectors.toList());
    }

    private List<String> getOnetimeDefinitionNames() {
        return lotteryManager.getDefinitions().stream()
                .filter(definition -> definition.getScheduleMode() == QuestPoolScheduleMode.ONETIME)
                .map(QuestPoolLotteryDefinition::getId)
                .collect(Collectors.toList());
    }

    private List<String> filterStartsWith(List<String> options, String input) {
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
