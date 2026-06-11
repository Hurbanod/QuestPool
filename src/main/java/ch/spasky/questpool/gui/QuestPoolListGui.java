package ch.spasky.questpool.gui;

import ch.spasky.questpool.QuestPoolPlugin;
import ch.spasky.questpool.lottery.QuestPoolActiveLotterySession;
import ch.spasky.questpool.lottery.QuestPoolParticipant;
import ch.spasky.questpool.lottery.QuestPoolPoolType;
import ch.spasky.questpool.util.QuestPoolMessageBroadcaster;
import ch.spasky.questpool.util.QuestPoolTagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QuestPoolListGui {

    public static final int ROWS = 6;
    public static final int SIZE = ROWS * 9;
    public static final int CONTENT_SLOTS = 45;
    public static final int SLOT_PREVIOUS = 45;
    public static final int SLOT_INFO = 49;
    public static final int SLOT_NEXT = 53;

    private QuestPoolListGui() {
    }

    public static void open(QuestPoolPlugin plugin, Player viewer, QuestPoolActiveLotterySession session, int page) {
        List<QuestPoolParticipant> participants = new ArrayList<>(session.getParticipants());
        participants.sort(Comparator.comparingInt(QuestPoolParticipant::getTickets).reversed()
                .thenComparing(QuestPoolParticipant::getPlayerName, String.CASE_INSENSITIVE_ORDER));

        if (participants.isEmpty()) {
            viewer.sendMessage(plugin.msg("list-no-participants"));
            return;
        }

        int itemsPerPage = plugin.getConfig().getInt("list-gui.items-per-page", CONTENT_SLOTS);
        int maxPage = Math.max(0, (int) Math.ceil((double) participants.size() / itemsPerPage) - 1);
        int safePage = Math.max(0, Math.min(page, maxPage));

        QuestPoolPoolType type = session.getDefinition().getType();
        String titleKey = type == QuestPoolPoolType.RAFFLE ? "list-gui.raffle.title" : "list-gui.lottery.title";
        String titleTemplate = plugin.getConfig().getString(titleKey, "&8Participantes: &e<name>");
        Map<String, String> titlePlaceholders = new HashMap<>();
        titlePlaceholders.put("<name>", session.getDefinition().getId());
        titlePlaceholders.put("<page>", String.valueOf(safePage + 1));
        titlePlaceholders.put("<max_page>", String.valueOf(maxPage + 1));
        String title = QuestPoolPlugin.colorize(QuestPoolMessageBroadcaster.applyPlaceholders(titleTemplate, titlePlaceholders));

        QuestPoolListGuiHolder holder = new QuestPoolListGuiHolder(
                viewer.getUniqueId(),
                session.getDefinition().getId(),
                safePage,
                maxPage,
                type
        );

        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inventory);
        render(plugin, inventory, holder, session, participants, itemsPerPage);
        viewer.openInventory(inventory);
    }

    public static void render(QuestPoolPlugin plugin, Inventory inventory, QuestPoolListGuiHolder holder,
                              QuestPoolActiveLotterySession session, List<QuestPoolParticipant> participants,
                              int itemsPerPage) {
        for (int slot = 0; slot < SIZE; slot++) {
            inventory.setItem(slot, filler(plugin));
        }

        int start = holder.getPage() * itemsPerPage;
        int end = Math.min(start + itemsPerPage, participants.size());
        for (int index = start; index < end; index++) {
            QuestPoolParticipant participant = participants.get(index);
            inventory.setItem(index - start, participantHead(plugin, participant));
        }

        if (holder.getPage() > 0) {
            inventory.setItem(SLOT_PREVIOUS, navigationItem(plugin, "previous-page", holder));
        }
        inventory.setItem(SLOT_INFO, infoItem(plugin, holder, session, participants.size()));
        if (holder.getPage() < holder.getMaxPage()) {
            inventory.setItem(SLOT_NEXT, navigationItem(plugin, "next-page", holder));
        }
    }

    public static void render(QuestPoolPlugin plugin, Inventory inventory, QuestPoolListGuiHolder holder,
                              QuestPoolActiveLotterySession session) {
        List<QuestPoolParticipant> participants = new ArrayList<>(session.getParticipants());
        participants.sort(Comparator.comparingInt(QuestPoolParticipant::getTickets).reversed()
                .thenComparing(QuestPoolParticipant::getPlayerName, String.CASE_INSENSITIVE_ORDER));
        int itemsPerPage = plugin.getConfig().getInt("list-gui.items-per-page", CONTENT_SLOTS);
        render(plugin, inventory, holder, session, participants, itemsPerPage);
    }

    private static ItemStack participantHead(QuestPoolPlugin plugin, QuestPoolParticipant participant) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta == null) {
            return head;
        }

        OfflinePlayer owner = Bukkit.getOfflinePlayer(participant.getPlayerId());
        meta.setOwningPlayer(owner);

        String tag = QuestPoolTagResolver.resolveTag(plugin, owner);
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("<tag>", tag);
        placeholders.put("<player>", participant.getPlayerName());
        placeholders.put("<tickets>", String.valueOf(participant.getTickets()));
        placeholders.put("<spent>", String.valueOf(participant.getSpent()));

        String namePath = plugin.getConfig().getString("list-gui.head-name", "<tag> &7| &e<tickets> tickets &7| &a<spent>$");
        meta.setDisplayName(QuestPoolPlugin.colorize(
                QuestPoolMessageBroadcaster.applyPlaceholders(namePath, placeholders)));

        List<String> loreLines = plugin.getConfig().getStringList("list-gui.head-lore");
        if (!loreLines.isEmpty()) {
            List<String> lore = new ArrayList<>();
            for (String line : loreLines) {
                lore.add(QuestPoolPlugin.colorize(QuestPoolMessageBroadcaster.applyPlaceholders(line, placeholders)));
            }
            meta.setLore(lore);
        }

        head.setItemMeta(meta);
        return head;
    }

    private static ItemStack navigationItem(QuestPoolPlugin plugin, String key, QuestPoolListGuiHolder holder) {
        FileConfiguration config = plugin.getConfig();
        Material material = Material.matchMaterial(config.getString("list-gui." + key + ".material", "ARROW"));
        if (material == null) {
            material = Material.ARROW;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(QuestPoolPlugin.colorize(config.getString("list-gui." + key + ".name", "&ePagina")));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack infoItem(QuestPoolPlugin plugin, QuestPoolListGuiHolder holder,
                                      QuestPoolActiveLotterySession session, int totalParticipants) {
        Material material = Material.matchMaterial(plugin.getConfig().getString("list-gui.page-info.material", "BOOK"));
        if (material == null) {
            material = Material.BOOK;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("<name>", session.getDefinition().getId());
            placeholders.put("<page>", String.valueOf(holder.getPage() + 1));
            placeholders.put("<max_page>", String.valueOf(holder.getMaxPage() + 1));
            placeholders.put("<total>", String.valueOf(totalParticipants));
            placeholders.put("<tickets>", String.valueOf(session.getTotalTickets()));

            String name = plugin.getConfig().getString("list-gui.page-info.name", "&ePagina <page>/<max_page>");
            meta.setDisplayName(QuestPoolPlugin.colorize(
                    QuestPoolMessageBroadcaster.applyPlaceholders(name, placeholders)));

            List<String> lore = new ArrayList<>();
            for (String line : plugin.getConfig().getStringList("list-gui.page-info.lore")) {
                lore.add(QuestPoolPlugin.colorize(QuestPoolMessageBroadcaster.applyPlaceholders(line, placeholders)));
            }
            if (!lore.isEmpty()) {
                meta.setLore(lore);
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack filler(QuestPoolPlugin plugin) {
        Material material = Material.matchMaterial(
                plugin.getConfig().getString("list-gui.filler.material", "GRAY_STAINED_GLASS_PANE"));
        if (material == null) {
            material = Material.GRAY_STAINED_GLASS_PANE;
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            item.setItemMeta(meta);
        }
        return item;
    }

    public static class QuestPoolListGuiHolder implements InventoryHolder {

        private final UUID viewerId;
        private final String poolId;
        private final int page;
        private final int maxPage;
        private final QuestPoolPoolType poolType;
        private Inventory inventory;

        public QuestPoolListGuiHolder(UUID viewerId, String poolId, int page, int maxPage, QuestPoolPoolType poolType) {
            this.viewerId = viewerId;
            this.poolId = poolId;
            this.page = page;
            this.maxPage = maxPage;
            this.poolType = poolType;
        }

        public UUID getViewerId() {
            return viewerId;
        }

        public String getPoolId() {
            return poolId;
        }

        public int getPage() {
            return page;
        }

        public int getMaxPage() {
            return maxPage;
        }

        public QuestPoolPoolType getPoolType() {
            return poolType;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
