package ch.spasky.questpool;

import ch.spasky.questpool.command.QuestPoolCommand;
import ch.spasky.questpool.command.QuestPoolDeportesCommand;
import ch.spasky.questpool.command.QuestPoolPoolCommand;
import ch.spasky.questpool.deportes.QuestPoolDeportesManager;
import ch.spasky.questpool.economy.QuestPoolEconomyService;
import ch.spasky.questpool.history.QuestPoolHistoryManager;
import ch.spasky.questpool.listener.QuestPoolRewardsGuiListener;
import ch.spasky.questpool.rewards.QuestPoolPendingRewardManager;
import ch.spasky.questpool.listener.QuestPoolBuyGuiListener;
import ch.spasky.questpool.listener.QuestPoolDeportesGuiListener;
import ch.spasky.questpool.listener.QuestPoolListGuiListener;
import ch.spasky.questpool.listener.QuestPoolRaffleInspectListener;
import ch.spasky.questpool.listener.QuestPoolRaffleSetupListener;
import ch.spasky.questpool.lottery.QuestPoolLotteryManager;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class QuestPoolPlugin extends JavaPlugin {

    private QuestPoolEconomyService economyService;
    private QuestPoolHistoryManager historyManager;
    private QuestPoolPendingRewardManager rewardManager;
    private QuestPoolLotteryManager lotteryManager;
    private QuestPoolDeportesManager deportesManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.economyService = new QuestPoolEconomyService(this);
        if (!economyService.setup()) {
            getLogger().warning("Vault no detectado. Las loterias de dinero no funcionaran hasta instalar Vault.");
        }

        this.historyManager = new QuestPoolHistoryManager(this);
        this.rewardManager = new QuestPoolPendingRewardManager(this, economyService);
        this.lotteryManager = new QuestPoolLotteryManager(this, economyService, historyManager, rewardManager);
        this.deportesManager = new QuestPoolDeportesManager(this, economyService);
        this.lotteryManager.loadAll();
        this.deportesManager.loadAll();
        this.lotteryManager.startSchedulersOnEnable();

        QuestPoolCommand command = new QuestPoolCommand(this, lotteryManager, deportesManager);
        registerCommand("questpool", command, command);

        QuestPoolPoolCommand lotteryCommand = new QuestPoolPoolCommand(
                this, lotteryManager, rewardManager, QuestPoolPoolType.LOTTERY);
        registerCommand("loteria", lotteryCommand, lotteryCommand);

        QuestPoolPoolCommand raffleCommand = new QuestPoolPoolCommand(
                this, lotteryManager, rewardManager, QuestPoolPoolType.RAFFLE);
        registerCommand("rifa", raffleCommand, raffleCommand);

        QuestPoolDeportesCommand deportesCommand = new QuestPoolDeportesCommand(this, deportesManager);
        registerCommand("deportes", deportesCommand, deportesCommand);

        getServer().getPluginManager().registerEvents(new QuestPoolRaffleSetupListener(lotteryManager), this);
        getServer().getPluginManager().registerEvents(new QuestPoolDeportesGuiListener(this, deportesManager), this);
        getServer().getPluginManager().registerEvents(new QuestPoolBuyGuiListener(this, lotteryManager), this);
        getServer().getPluginManager().registerEvents(new QuestPoolListGuiListener(this, lotteryManager), this);
        getServer().getPluginManager().registerEvents(new QuestPoolRaffleInspectListener(this, lotteryManager), this);
        getServer().getPluginManager().registerEvents(new QuestPoolRewardsGuiListener(this, rewardManager), this);

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            getLogger().info("PlaceholderAPI detectado. Tags en /loteria lista y /rifa lista activos.");
        }

        getLogger().info("QuestPool habilitado correctamente.");
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor,
                                   org.bukkit.command.TabCompleter tabCompleter) {
        PluginCommand pluginCommand = getCommand(name);
        if (pluginCommand != null) {
            pluginCommand.setExecutor(executor);
            pluginCommand.setTabCompleter(tabCompleter);
        } else {
            getLogger().severe("No se pudo registrar /" + name + ". Revisa plugin.yml.");
        }
    }

    @Override
    public void onDisable() {
        if (lotteryManager != null) {
            lotteryManager.shutdown();
        }
    }

    public QuestPoolEconomyService getEconomyService() {
        return economyService;
    }

    public QuestPoolHistoryManager getHistoryManager() {
        return historyManager;
    }

    public QuestPoolLotteryManager getLotteryManager() {
        return lotteryManager;
    }

    public QuestPoolPendingRewardManager getRewardManager() {
        return rewardManager;
    }

    public QuestPoolDeportesManager getDeportesManager() {
        return deportesManager;
    }

    public String msg(String path) {
        String prefix = getConfig().getString("prefix", "&6[QuestPool] &r");
        String message = getConfig().getString("messages." + path, "&cMensaje no encontrado: " + path);
        return colorize(prefix + message);
    }

    public String msgRaw(String path) {
        return colorize(getConfig().getString("messages." + path, "&cMensaje no encontrado: " + path));
    }

    public static String colorize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace('&', '\u00A7');
    }

    public String applyPlaceholders(String message, String... pairs) {
        if (pairs.length % 2 != 0) {
            return message;
        }
        String result = message;
        for (int i = 0; i < pairs.length; i += 2) {
            result = result.replace(pairs[i], pairs[i + 1] != null ? pairs[i + 1] : "");
        }
        return result;
    }
}
