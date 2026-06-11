package ch.spasky.questpool.util;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

public final class QuestPoolItemCodec {

    private QuestPoolItemCodec() {
    }

    public static String encode(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            try (BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream)) {
                dataOutput.writeObject(item);
            }
            return Base64.getEncoder().encodeToString(outputStream.toByteArray());
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo serializar el item", exception);
        }
    }

    public static ItemStack decode(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            try (BukkitObjectInputStream dataInput = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
                return (ItemStack) dataInput.readObject();
            }
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo deserializar el item", exception);
        }
    }

    public static void writeToSection(ConfigurationSection section, String key, ItemStack item) {
        if (item == null || item.getType().isAir()) {
            section.set(key, null);
            return;
        }
        section.set(key, encode(item));
    }

    public static ItemStack readFromSection(ConfigurationSection section, String key) {
        String encoded = section.getString(key);
        if (encoded == null || encoded.isBlank()) {
            return null;
        }
        return decode(encoded);
    }
}
