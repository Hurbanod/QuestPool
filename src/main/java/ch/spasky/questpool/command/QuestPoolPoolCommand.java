package ch.spasky.questpool.command;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.gui.QuestPoolBuyGui;
import ch.spasky.questpool.gui.QuestPoolListGui;
import ch.spasky.questpool.gui.QuestPoolRaffleInspectGui;
import ch.spasky.questpool.gui.QuestPoolRewardsGui;
import ch.spasky.questpool.rewards.QuestPoolPendingReward;
import ch.spasky.questpool.rewards.QuestPoolPendingRewardManager;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolLotteryDefinition;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class QuestPoolPoolCommand implements CommandExecutor, TabCompleter {

    private final QuestPoolPlugin plugin;
    private final QuestPoolLotteryManager lotteryManager;
    private final QuestPoolPendingRewardManager rewardManager;
    private final QuestPoolPoolType poolType;

    public QuestPoolPoolCommand(QuestPoolPlugin plugin, QuestPoolLotteryManager lotteryManager,
                                QuestPoolPendingRewardManager rewardManager, QuestPoolPoolType poolType) {
        this.plugin = plugin;
        this.lotteryManager = lotteryManager;
        this.rewardManager = rewardManager;
        this.poolType = poolType;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return true;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "buy" -> handleBuy(player, args);
            case "lista" -> handleLista(player, args);
            case "inspeccionar", "inspect" -> handleInspeccionar(player, args);
            case "recompensas", "rewards" -> handleRecompensas(player);
            default -> {
                sendUsage(sender);
                yield true;
            }
        };
    }

    private void sendUsage(CommandSender sender) {
        if (poolType == QuestPoolPoolType.RAFFLE) {
            sender.sendMessage(QuestPoolPlugin.colorize(
                    "&cUso: /rifa buy | /rifa lista | /rifa inspeccionar | /rifa recompensas"));
        } else {
            sender.sendMessage(QuestPoolPlugin.colorize(
                    "&cUso: /loteria buy | /loteria lista | /loteria recompensas"));
        }
    }

    private boolean handleRecompensas(Player player) {
        if (!player.hasPermission("QuestPool.rewards")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }

        List<QuestPoolPendingReward> rewards = rewardManager.getRewards(player.getUniqueId(), poolType);
        QuestPoolRewardsGui.open(plugin, player, rewards, poolType);
        return true;
    }

    private boolean handleBuy(Player player, String[] args) {
        if (!player.hasPermission("QuestPool.buy")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }

        QuestPoolActiveLotterySession session = resolveSession(player, args);
        if (session == null) {
            return true;
        }

        QuestPoolLotteryDefinition definition = session.getDefinition();
        int owned = session.getTickets(player.getUniqueId());
        QuestPoolBuyGui.open(plugin, player, definition, owned);
        return true;
    }

    private boolean handleLista(Player player, String[] args) {
        if (!player.hasPermission("QuestPool.list")) {
            player.sendMessage(plugin.msg("no-permission"));
            return true;
        }

        QuestPoolActiveLotterySession session = resolveSession(player, args);
        if (session == null) {
            return true;
        }

        QuestPoolListGui.open(plugin, player, session, 0);
        return true;
    }

    private boolean handleInspeccionar(Player player, String[] args) {
        if (poolType != QuestPoolPoolType.RAFFLE) {
            sendUsage(player);
            return true;
        }

        QuestPoolActiveLotterySession session = resolveSession(player, args);
        if (session == null) {
            return true;
        }

        QuestPoolRaffleInspectGui.open(plugin, player, session.getDefinition());
        return true;
    }

    private QuestPoolActiveLotterySession resolveSession(Player player, String[] args) {
        List<QuestPoolActiveLotterySession> openSessions = lotteryManager.getActiveSessionsByType(poolType);
        if (openSessions.isEmpty()) {
            QuestPoolActiveLotterySession other = lotteryManager.getCurrentGlobalSession();
            if (other != null && other.getDefinition().getType() != poolType) {
                QuestPoolLotteryDefinition active = other.getDefinition();
                String command = active.getType() == QuestPoolPoolType.RAFFLE ? "/rifa buy" : "/loteria buy";
                player.sendMessage(plugin.applyPlaceholders(
                        plugin.msg("buy-wrong-type"),
                        "%type%", active.getType().configValue(),
                        "%name%", active.getColoredDisplayName(),
                        "%command%", command
                ));
                return null;
            }
            player.sendMessage(plugin.msg(poolType == QuestPoolPoolType.RAFFLE
                    ? "buy-no-active-raffle" : "buy-no-active-lottery"));
            return null;
        }

        if (args.length >= 2) {
            String name = args[1].toLowerCase(Locale.ROOT);
            for (QuestPoolActiveLotterySession session : openSessions) {
                if (session.getDefinition().getId().equalsIgnoreCase(name)) {
                    return session;
                }
            }
            player.sendMessage(plugin.applyPlaceholders(plugin.msg("buy-not-active"), "%name%", name));
            return null;
        }

        if (openSessions.size() > 1) {
            String names = String.join(", ", openSessions.stream()
                    .map(s -> s.getDefinition().getId())
                    .toList());
            String command = poolType == QuestPoolPoolType.RAFFLE ? "/rifa buy" : "/loteria buy";
            player.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("buy-multiple-active"),
                    "%names%", names,
                    "%command%", command
            ));
            return null;
        }

        return openSessions.get(0);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("buy", "lista", "recompensas"));
            if (poolType == QuestPoolPoolType.RAFFLE) {
                options.add("inspeccionar");
            }
            return filterStartsWith(options, args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("buy") || sub.equals("lista") || sub.equals("inspeccionar") || sub.equals("inspect")) {
                List<String> ids = lotteryManager.getActiveSessionsByType(poolType).stream()
                        .map(s -> s.getDefinition().getId())
                        .toList();
                return filterStartsWith(ids, args[1]);
            }
        }
        return List.of();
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
