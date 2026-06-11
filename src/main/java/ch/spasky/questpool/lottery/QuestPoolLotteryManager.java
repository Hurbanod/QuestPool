package ch.spasky.questpool.lottery;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.economy.QuestPoolEconomyService;
import ch.spasky.questpool.history.QuestPoolHistoryManager;
import ch.spasky.questpool.rewards.QuestPoolPendingRewardManager;
import ch.spasky.questpool.util.QuestPoolInventoryUtil;
import ch.spasky.questpool.util.QuestPoolMessageBroadcaster;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.UUID;
import java.util.logging.Level;

public class QuestPoolLotteryManager {

    private final QuestPoolPlugin plugin;
    private final QuestPoolEconomyService economyService;
    private final QuestPoolHistoryManager historyManager;
    private final QuestPoolPendingRewardManager rewardManager;
    private final Map<String, QuestPoolLotteryDefinition> definitions = new HashMap<>();
    private final Map<String, QuestPoolActiveLotterySession> activeSessions = new HashMap<>();
    private final Map<String, BukkitTask> intervalTasks = new HashMap<>();
    private final Map<String, BukkitTask> closeTasks = new HashMap<>();
    private final Map<String, BukkitTask> nextCycleTasks = new HashMap<>();
    private final Queue<String> pendingQueue = new PriorityQueue<>(this::compareQueueOrder);
    private BukkitTask queueCooldownTask;
    private int nextCreationOrder;

    public enum EnableResult {
        SUCCESS,
        QUEUED,
        NOT_FOUND
    }

    public enum DisableResult {
        SUCCESS,
        NOT_FOUND
    }

    public enum ActivateNowResult {
        SUCCESS,
        QUEUED,
        NOT_FOUND,
        NOT_ONETIME,
        DISABLED
    }

    public QuestPoolLotteryManager(QuestPoolPlugin plugin, QuestPoolEconomyService economyService,
                                   QuestPoolHistoryManager historyManager,
                                   QuestPoolPendingRewardManager rewardManager) {
        this.plugin = plugin;
        this.economyService = economyService;
        this.historyManager = historyManager;
        this.rewardManager = rewardManager;
    }

    public void loadAll() {
        definitions.clear();
        File folder = new File(plugin.getDataFolder(), "loterias");
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("No se pudo crear la carpeta loterias.");
            return;
        }

        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        int order = 0;
        int maxOrder = -1;
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4);
            QuestPoolLotteryDefinition definition = new QuestPoolLotteryDefinition(plugin, id, file);
            try {
                definition.ensureCreationOrder(order++);
            } catch (IOException exception) {
                logError("Error al asignar creation-order a " + id, exception);
            }
            maxOrder = Math.max(maxOrder, definition.getCreationOrder());
            definitions.put(id.toLowerCase(), definition);
            plugin.getLogger().info("Cargada " + definition.getType().configValue() + ": " + id
                    + (definition.isDisabled() ? " (desactivada)"
                    : definition.isCompleted() ? " (onetime completada)"
                    : " (habilitada)"));
        }
        nextCreationOrder = maxOrder + 1;
    }

    public void startSchedulersOnEnable() {
        startSchedulers(true);
    }

    public void startSchedulersAfterReload() {
        startSchedulers(false);
    }

    private void startSchedulers(boolean serverEnable) {
        cancelSchedulerTasksOnly();
        for (QuestPoolLotteryDefinition definition : definitions.values()) {
            if (!definition.isSchedulable()) {
                continue;
            }
            if (definition.getScheduleMode() == QuestPoolScheduleMode.ONETIME) {
                continue;
            }
            if (isSessionActive(definition.getId())) {
                continue;
            }
            scheduleDefinition(definition, serverEnable);
        }
    }

    public void shutdown() {
        cancelSchedulerTasksOnly();
        pendingQueue.clear();
        activeSessions.clear();
    }

    private long getQueueCooldownTicks() {
        long seconds = plugin.getConfig().getLong("global.queue-cooldown-seconds", 300);
        return Math.max(1L, seconds * 20L);
    }

    public QuestPoolActiveLotterySession getCurrentGlobalSession() {
        for (QuestPoolActiveLotterySession session : activeSessions.values()) {
            if (session.isOpen()) {
                return session;
            }
        }
        return null;
    }

    public List<QuestPoolActiveLotterySession> getOpenSessions() {
        List<QuestPoolActiveLotterySession> open = new ArrayList<>();
        for (QuestPoolActiveLotterySession session : activeSessions.values()) {
            if (session.isOpen()) {
                open.add(session);
            }
        }
        return open;
    }

    private boolean isPurchaseSlotOccupiedByOther(String id) {
        String key = id.toLowerCase();
        for (Map.Entry<String, QuestPoolActiveLotterySession> entry : activeSessions.entrySet()) {
            if (!entry.getKey().equals(key) && entry.getValue().isOpen()) {
                return true;
            }
        }
        return false;
    }

    private int compareQueueOrder(String leftId, String rightId) {
        QuestPoolLotteryDefinition left = getDefinition(leftId);
        QuestPoolLotteryDefinition right = getDefinition(rightId);
        int leftOrder = left != null ? left.getCreationOrder() : Integer.MAX_VALUE;
        int rightOrder = right != null ? right.getCreationOrder() : Integer.MAX_VALUE;
        if (leftOrder != rightOrder) {
            return Integer.compare(leftOrder, rightOrder);
        }
        return leftId.compareToIgnoreCase(rightId);
    }

    private void enqueuePending(String id) {
        String key = id.toLowerCase();
        if (pendingQueue.contains(key) || isSessionActive(id)) {
            return;
        }
        pendingQueue.offer(key);
        QuestPoolLotteryDefinition definition = getDefinition(key);
        int order = definition != null ? definition.getCreationOrder() : -1;
        plugin.getLogger().info("QuestPool: " + id + " en cola por coincidencia de horario (orden " + order + ").");
    }

    private void startQueueCooldown() {
        if (queueCooldownTask != null) {
            queueCooldownTask.cancel();
        }
        queueCooldownTask = Bukkit.getScheduler().runTaskLater(plugin, this::processPendingQueue, getQueueCooldownTicks());
    }

    private void processPendingQueue() {
        queueCooldownTask = null;
        if (pendingQueue.isEmpty() || getCurrentGlobalSession() != null) {
            return;
        }

        String nextId = pendingQueue.poll();
        QuestPoolLotteryDefinition definition = getDefinition(nextId);
        if (definition == null || definition.isDisabled() || !definition.isSchedulable()) {
            processPendingQueue();
            return;
        }
        if (!tryOpenSession(definition, true)) {
            pendingQueue.offer(nextId);
        }
    }

    private void onSessionEnded(QuestPoolLotteryDefinition definition) {
        scheduleNextCycle(definition);
        if (!pendingQueue.isEmpty()) {
            startQueueCooldown();
        }
    }

    private void cancelSchedulerTasksOnly() {
        intervalTasks.values().forEach(BukkitTask::cancel);
        closeTasks.values().forEach(BukkitTask::cancel);
        nextCycleTasks.values().forEach(BukkitTask::cancel);
        if (queueCooldownTask != null) {
            queueCooldownTask.cancel();
            queueCooldownTask = null;
        }
        intervalTasks.clear();
        closeTasks.clear();
        nextCycleTasks.clear();
    }

    private void scheduleDefinition(QuestPoolLotteryDefinition definition, boolean serverEnable) {
        String key = definition.getId().toLowerCase();
        cancelCycleTasks(key);

        long delayTicks = computeNextCycleDelay(definition, serverEnable);
        if (delayTicks < 0) {
            return;
        }

        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> beginCycle(definition), delayTicks);
        intervalTasks.put(key, task);
    }

    private long computeNextCycleDelay(QuestPoolLotteryDefinition definition, boolean serverEnable) {
        if (serverEnable) {
            return definition.getInitialDelayTicks();
        }

        long nextAt = definition.getNextCycleAtMillis();
        long now = System.currentTimeMillis();
        if (nextAt > now) {
            return Math.max(1L, (nextAt - now) / 50L);
        }
        if (nextAt > 0) {
            return definition.getIntervalTicks();
        }
        return -1L;
    }

    private void rescheduleCloseTask(String key, QuestPoolActiveLotterySession session) {
        BukkitTask existing = closeTasks.remove(key);
        if (existing != null) {
            existing.cancel();
        }
        long remainingTicks = Math.max(1L, session.getRemainingSeconds() * 20L);
        BukkitTask closeTask = Bukkit.getScheduler().runTaskLater(plugin, () -> closeSession(key), remainingTicks);
        closeTasks.put(key, closeTask);
    }

    private void cancelCycleTasks(String key) {
        BukkitTask initialTask = intervalTasks.remove(key);
        if (initialTask != null) {
            initialTask.cancel();
        }
        BukkitTask nextTask = nextCycleTasks.remove(key);
        if (nextTask != null) {
            nextTask.cancel();
        }
    }

    private void beginCycle(QuestPoolLotteryDefinition definition) {
        if (!definition.isSchedulable()) {
            return;
        }
        requestOpenSession(definition, true);
    }

    private void requestOpenSession(QuestPoolLotteryDefinition definition, boolean broadcast) {
        if (!tryOpenSession(definition, broadcast)) {
            enqueuePending(definition.getId());
        }
    }

    public void openSession(QuestPoolLotteryDefinition definition) {
        requestOpenSession(definition, true);
    }

    public void openSession(QuestPoolLotteryDefinition definition, boolean broadcast) {
        requestOpenSession(definition, broadcast);
    }

    private boolean tryOpenSession(QuestPoolLotteryDefinition definition, boolean broadcast) {
        if (!definition.isSchedulable() || definition.isDisabled()) {
            return false;
        }

        String key = definition.getId().toLowerCase();
        QuestPoolActiveLotterySession existing = activeSessions.get(key);
        if (existing != null && existing.isOpen()) {
            if (broadcast) {
                broadcastStart(definition);
            }
            return true;
        }

        if (isPurchaseSlotOccupiedByOther(key)) {
            return false;
        }

        long durationTicks = definition.getPurchaseDurationTicks();
        long endTime = System.currentTimeMillis() + (durationTicks * 50L);
        QuestPoolActiveLotterySession session = new QuestPoolActiveLotterySession(definition, endTime);
        activeSessions.put(key, session);

        if (broadcast) {
            broadcastStart(definition);
        }

        BukkitTask closeTask = Bukkit.getScheduler().runTaskLater(plugin, () -> closeSession(key), durationTicks);
        closeTasks.put(key, closeTask);
        return true;
    }

    public boolean announce(String id) {
        QuestPoolLotteryDefinition definition = getDefinition(id);
        if (definition == null || definition.isDisabled()) {
            return false;
        }
        if (isSessionActive(id)) {
            broadcastStart(definition);
            return true;
        }
        if (tryOpenSession(definition, true)) {
            return true;
        }
        enqueuePending(id);
        return true;
    }

    private void broadcastStart(QuestPoolLotteryDefinition definition) {
        QuestPoolActiveLotterySession session = getActiveSession(definition.getId());
        QuestPoolMessageBroadcaster.notifyStart(plugin, definition, session);
    }

    public void closeSession(String id) {
        String key = id.toLowerCase();
        QuestPoolActiveLotterySession session = activeSessions.remove(key);
        BukkitTask closeTask = closeTasks.remove(key);
        if (closeTask != null) {
            closeTask.cancel();
        }
        if (session == null) {
            return;
        }

        QuestPoolLotteryDefinition definition = session.getDefinition();
        List<QuestPoolParticipant> participants = session.getParticipants();

        if (participants.isEmpty()) {
            String messageKey = definition.getType() == QuestPoolPoolType.RAFFLE
                    ? "raffle-ended-no-tickets" : "lottery-ended-no-tickets";
            Bukkit.broadcastMessage(plugin.applyPlaceholders(
                    plugin.msgRaw(messageKey), "%name%", definition.getColoredDisplayName()));
            onSessionEnded(definition);
            return;
        }

        if (participants.size() == 1) {
            refundSingleParticipant(definition, participants.get(0));
            onSessionEnded(definition);
            return;
        }

        UUID winnerId = session.drawWinner();

        OfflinePlayer winner = Bukkit.getOfflinePlayer(winnerId);
        String winnerName = winner.getName() != null ? winner.getName() : winnerId.toString();

        if (definition.getType() == QuestPoolPoolType.LOTTERY) {
            finishMoneyLottery(definition, session, winner, winnerName);
        } else {
            finishRaffle(definition, session, winner, winnerName);
        }

        historyManager.recordCompletion(definition, session, winnerId, winnerName);
        onSessionEnded(definition);
    }

    private void refundSingleParticipant(QuestPoolLotteryDefinition definition, QuestPoolParticipant participant) {
        double refund = participant.getSpent();
        if (economyService.isAvailable() && refund > 0) {
            economyService.deposit(Bukkit.getOfflinePlayer(participant.getPlayerId()), refund);
        }
        String message = plugin.applyPlaceholders(
                plugin.msgRaw("single-player-refund"),
                "%name%", definition.getColoredDisplayName(),
                "%player%", participant.getPlayerName(),
                "%refund%", String.valueOf(refund)
        );
        Bukkit.broadcastMessage(message);
    }

    private void scheduleNextCycle(QuestPoolLotteryDefinition definition) {
        String key = definition.getId().toLowerCase();

        if (definition.getScheduleMode() == QuestPoolScheduleMode.ONETIME) {
            try {
                definition.markCompleted();
                plugin.getLogger().info("Loteria/rifa onetime completada: " + definition.getId());
            } catch (IOException exception) {
                logError("Error al marcar onetime completada: " + definition.getId(), exception);
            }
            return;
        }

        long intervalTicks = definition.getIntervalTicks();
        if (intervalTicks <= 0) {
            plugin.getLogger().warning("Intervalo invalido para " + definition.getId() + ". No se programara otro ciclo.");
            return;
        }

        long nextAt = System.currentTimeMillis() + (definition.getIntervalSeconds() * 1000L);
        try {
            definition.setNextCycleAt(nextAt);
        } catch (IOException exception) {
            logError("Error al guardar next-cycle-at: " + definition.getId(), exception);
        }

        BukkitTask nextTask = Bukkit.getScheduler().runTaskLater(plugin, () -> beginCycle(definition), intervalTicks);
        nextCycleTasks.put(key, nextTask);
    }

    private void finishMoneyLottery(QuestPoolLotteryDefinition definition, QuestPoolActiveLotterySession session,
                                    OfflinePlayer winner, String winnerName) {
        double totalPot = session.getTotalPot();
        double commission = totalPot * (definition.getHouseCommissionPercent() / 100.0);
        double prize = totalPot - commission;

        Player onlineWinner = winner.getPlayer();
        boolean delivered = false;
        if (onlineWinner != null && onlineWinner.isOnline() && economyService.isAvailable() && prize > 0) {
            economyService.deposit(onlineWinner, prize);
            delivered = true;
            onlineWinner.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("reward-delivered-money"),
                    "%name%", definition.getColoredDisplayName(),
                    "%prize%", String.valueOf(prize)
            ));
        } else if (prize > 0) {
            rewardManager.addLotteryReward(winner.getUniqueId(), definition, prize);
        }

        notifyWinner(definition, session, delivered, winnerName, prize, commission);
    }

    private void finishRaffle(QuestPoolLotteryDefinition definition, QuestPoolActiveLotterySession session,
                              OfflinePlayer winner, String winnerName) {
        Player onlineWinner = winner.getPlayer();
        List<QuestPoolRaffleReward> rewardItems = definition.isGiveRewardItem()
                ? definition.getRewardItems() : List.of();
        String command = definition.getRewardCommand();

        boolean hasRewards = !rewardItems.isEmpty() || (command != null && !command.isBlank());
        if (!hasRewards) {
            broadcastRaffleWinner(definition, session, winnerName, false);
            return;
        }

        boolean online = onlineWinner != null && onlineWinner.isOnline();
        List<ItemStack> itemStacks = rewardItems.stream()
                .map(reward -> reward.getItem().clone())
                .toList();

        if (online && QuestPoolInventoryUtil.canFitItems(onlineWinner, itemStacks)) {
            deliverRaffleRewardsOnline(onlineWinner, definition, rewardItems, command, winnerName);
            broadcastRaffleWinner(definition, session, winnerName, true);
            return;
        }

        if (online) {
            int needed = QuestPoolInventoryUtil.countRequiredSlots(itemStacks);
            onlineWinner.sendMessage(plugin.applyPlaceholders(
                    plugin.msg("reward-inventory-full"),
                    "%slots%", String.valueOf(needed)
            ));
            onlineWinner.sendMessage(plugin.msg("reward-stored-pending"));
        }

        rewardManager.addRaffleReward(winner.getUniqueId(), definition, rewardItems, command);
        broadcastRaffleWinner(definition, session, winnerName, false);
    }

    private void deliverRaffleRewardsOnline(Player player, QuestPoolLotteryDefinition definition,
                                            List<QuestPoolRaffleReward> rewardItems, String command,
                                            String winnerName) {
        if (definition.isGiveRewardItem()) {
            for (QuestPoolRaffleReward reward : rewardItems) {
                ItemStack copy = reward.getItem().clone();
                Map<Integer, ItemStack> leftover = player.getInventory().addItem(copy);
                leftover.values().forEach(item ->
                        player.getWorld().dropItemNaturally(player.getLocation(), item));
            }
        }

        if (command != null && !command.isBlank()) {
            String parsed = command
                    .replace("%player_name%", winnerName)
                    .replace("%player_uuid%", player.getUniqueId().toString());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    private void broadcastRaffleWinner(QuestPoolLotteryDefinition definition, QuestPoolActiveLotterySession session,
                                     String winnerName, boolean delivered) {
        notifyWinner(definition, session, delivered, winnerName, 0, 0);
    }

    private void notifyWinner(QuestPoolLotteryDefinition definition, QuestPoolActiveLotterySession session,
                              boolean delivered, String winnerName, double prize, double commission) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%name%", definition.getColoredDisplayName());
        placeholders.put("%winner%", winnerName);
        placeholders.put("%prize%", String.valueOf(prize));
        placeholders.put("%commission%", String.valueOf(commission));
        placeholders.put("<name>", definition.getColoredDisplayName());
        placeholders.put("<winner>", winnerName);
        placeholders.put("<prize>", String.valueOf(prize));
        placeholders.put("<commission>", String.valueOf(commission));

        String fallbackKey = definition.getType() == QuestPoolPoolType.RAFFLE
                ? (delivered ? "raffle-winner" : "raffle-winner-pending")
                : (delivered ? "lottery-winner" : "lottery-winner-pending");

        QuestPoolMessageBroadcaster.notifyWinner(plugin, definition, session, placeholders, fallbackKey);
    }

    public boolean createLottery(String id) throws IOException {
        if (definitions.containsKey(id.toLowerCase())) {
            return false;
        }
        QuestPoolLotteryDefinition definition = QuestPoolLotteryDefinition.createLottery(plugin, id, nextCreationOrder++);
        if (definition == null) {
            return false;
        }
        definitions.put(id.toLowerCase(), definition);
        return true;
    }

    public boolean createRaffle(String id) throws IOException {
        if (definitions.containsKey(id.toLowerCase())) {
            return false;
        }
        QuestPoolLotteryDefinition definition = QuestPoolLotteryDefinition.createRaffle(plugin, id, nextCreationOrder++);
        if (definition == null) {
            return false;
        }
        definitions.put(id.toLowerCase(), definition);
        return true;
    }

    public QuestPoolLotteryDefinition getDefinition(String id) {
        return definitions.get(id.toLowerCase());
    }

    public Collection<QuestPoolLotteryDefinition> getDefinitions() {
        return definitions.values();
    }

    public QuestPoolActiveLotterySession getActiveSession(String id) {
        return activeSessions.get(id.toLowerCase());
    }

    public boolean isSessionActive(String id) {
        QuestPoolActiveLotterySession session = getActiveSession(id);
        return session != null && session.isOpen();
    }

    public List<QuestPoolActiveLotterySession> getActiveSessionsByType(QuestPoolPoolType type) {
        List<QuestPoolActiveLotterySession> sessions = new ArrayList<>();
        for (QuestPoolActiveLotterySession session : activeSessions.values()) {
            if (session.isOpen() && session.getDefinition().getType() == type) {
                sessions.add(session);
            }
        }
        return sessions;
    }

    public EnableResult enableDefinition(String id) {
        QuestPoolLotteryDefinition definition = getDefinition(id);
        if (definition == null) {
            return EnableResult.NOT_FOUND;
        }
        try {
            definition.setDisabled(false);
            String key = definition.getId().toLowerCase();
            cancelCycleTasks(key);

            if (definition.getScheduleMode() == QuestPoolScheduleMode.ONETIME) {
                return EnableResult.SUCCESS;
            }

            if (isSessionActive(id)) {
                broadcastStart(definition);
                return EnableResult.SUCCESS;
            }

            if (tryOpenSession(definition, true)) {
                return EnableResult.SUCCESS;
            }

            if (isPurchaseSlotOccupiedByOther(key)) {
                enqueuePending(id);
                scheduleDefinition(definition, false);
                return EnableResult.QUEUED;
            }

            scheduleDefinition(definition, false);
            return EnableResult.SUCCESS;
        } catch (IOException exception) {
            logError("Error al activar " + id, exception);
            return EnableResult.NOT_FOUND;
        }
    }

    public ActivateNowResult activateNow(String id) {
        QuestPoolLotteryDefinition definition = getDefinition(id);
        if (definition == null) {
            return ActivateNowResult.NOT_FOUND;
        }
        if (definition.getScheduleMode() != QuestPoolScheduleMode.ONETIME) {
            return ActivateNowResult.NOT_ONETIME;
        }
        if (definition.isDisabled()) {
            return ActivateNowResult.DISABLED;
        }

        try {
            definition.resetCompleted();
            String key = definition.getId().toLowerCase();
            cancelCycleTasks(key);

            if (isSessionActive(id)) {
                broadcastStart(definition);
                return ActivateNowResult.SUCCESS;
            }

            if (tryOpenSession(definition, true)) {
                return ActivateNowResult.SUCCESS;
            }

            enqueuePending(id);
            return ActivateNowResult.QUEUED;
        } catch (IOException exception) {
            logError("Error al activar onetime " + id, exception);
            return ActivateNowResult.NOT_FOUND;
        }
    }

    public DisableResult disableDefinition(String id) {
        QuestPoolLotteryDefinition definition = getDefinition(id);
        if (definition == null) {
            return DisableResult.NOT_FOUND;
        }
        try {
            definition.setDisabled(true);
            cancelCycleTasks(id.toLowerCase());
            pendingQueue.remove(id.toLowerCase());
            if (isSessionActive(id)) {
                closeSession(id);
            }
            return DisableResult.SUCCESS;
        } catch (IOException exception) {
            logError("Error al desactivar " + id, exception);
            return DisableResult.NOT_FOUND;
        }
    }

    public String getActiveSessionDescription() {
        QuestPoolActiveLotterySession session = getCurrentGlobalSession();
        if (session == null) {
            return null;
        }
        QuestPoolLotteryDefinition definition = session.getDefinition();
        return definition.getColoredDisplayName() + " &7(" + definition.getType().configValue() + ")";
    }

    public void saveRaffleRewards(String id, List<ItemStack> items) throws IOException {
        QuestPoolLotteryDefinition definition = getDefinition(id);
        if (definition == null) {
            return;
        }
        definition.saveRaffleItems(items);
    }

    public enum BuyResult {
        SUCCESS,
        NOT_ACTIVE,
        MAX_REACHED,
        NOT_ENOUGH_MONEY,
        INVALID_AMOUNT,
        ECONOMY_MISSING
    }

    public static final class BuyOutcome {
        private final BuyResult result;
        private final int ticketsBought;
        private final double costPaid;

        public BuyOutcome(BuyResult result, int ticketsBought, double costPaid) {
            this.result = result;
            this.ticketsBought = ticketsBought;
            this.costPaid = costPaid;
        }

        public BuyResult getResult() {
            return result;
        }

        public int getTicketsBought() {
            return ticketsBought;
        }

        public double getCostPaid() {
            return costPaid;
        }
    }

    public BuyOutcome buyTickets(Player player, String id, int amount) {
        if (amount < 1) {
            return new BuyOutcome(BuyResult.INVALID_AMOUNT, 0, 0);
        }

        QuestPoolActiveLotterySession session = getActiveSession(id);
        if (session == null || !session.isOpen()) {
            return new BuyOutcome(BuyResult.NOT_ACTIVE, 0, 0);
        }

        QuestPoolLotteryDefinition definition = session.getDefinition();
        int current = session.getTickets(player.getUniqueId());
        int max = definition.getMaxTicketsPerPlayer();
        if (current >= max) {
            return new BuyOutcome(BuyResult.MAX_REACHED, 0, 0);
        }

        int requested = Math.min(amount, max - current);
        double cost = definition.getTicketPrice() * requested;

        if (!economyService.isAvailable()) {
            return new BuyOutcome(BuyResult.ECONOMY_MISSING, 0, 0);
        }
        if (!economyService.has(player, cost)) {
            return new BuyOutcome(BuyResult.NOT_ENOUGH_MONEY, 0, cost);
        }
        if (!economyService.withdraw(player, cost)) {
            return new BuyOutcome(BuyResult.NOT_ENOUGH_MONEY, 0, cost);
        }

        int bought = session.addTickets(player, requested, definition.getTicketPrice());
        if (bought == 0) {
            economyService.deposit(player, cost);
            return new BuyOutcome(BuyResult.MAX_REACHED, 0, 0);
        }

        if (bought < requested) {
            double refund = definition.getTicketPrice() * (requested - bought);
            economyService.deposit(player, refund);
            cost -= refund;
        }

        return new BuyOutcome(BuyResult.SUCCESS, bought, cost);
    }

    public int getOwnedTickets(Player player, String id) {
        QuestPoolActiveLotterySession session = getActiveSession(id);
        if (session == null) {
            return 0;
        }
        return session.getTickets(player.getUniqueId());
    }

    public void reload() {
        List<String> queueSnapshot = new ArrayList<>(pendingQueue);
        cancelSchedulerTasksOnly();

        loadAll();

        activeSessions.entrySet().removeIf(entry -> {
            QuestPoolActiveLotterySession session = entry.getValue();
            if (!session.isOpen()) {
                return true;
            }
            QuestPoolLotteryDefinition fresh = getDefinition(entry.getKey());
            if (fresh == null || fresh.isDisabled()) {
                return true;
            }
            session.setDefinition(fresh);
            rescheduleCloseTask(entry.getKey(), session);
            return false;
        });

        pendingQueue.clear();
        pendingQueue.addAll(queueSnapshot);

        startSchedulersAfterReload();
    }

    public void logError(String message, Exception exception) {
        plugin.getLogger().log(Level.SEVERE, message, exception);
    }
}
