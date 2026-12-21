package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumSet;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

final class ShopProfile {
    enum Category { ALL, GEAR, SUPPLIES, FAVORITES }
    enum Product {
        PHASE(4, Category.SUPPLIES), WOOL(10, Category.SUPPLIES), SWORD(12, Category.GEAR),
        ARMOR(14, Category.GEAR), APPLE(16, Category.SUPPLIES);
        final int slot;
        final Category category;
        Product(int slot, Category category) { this.slot=slot; this.category=category; }
    }

    final Path file;
    final EnumSet<Product> favorites = EnumSet.noneOf(Product.class);
    Category category = Category.ALL;

    ShopProfile(Path file) { this.file = file; }

    void load() throws IOException, InvalidConfigurationException {
        if (!Files.isRegularFile(file)) return;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file.toFile());
        try { category = Category.valueOf(yaml.getString("category", "ALL")); }
        catch (IllegalArgumentException unknown) { category = Category.ALL; }
        for (String name : yaml.getStringList("favorites")) {
            try { favorites.add(Product.valueOf(name)); }
            catch (IllegalArgumentException unknown) { /* Ignore obsolete catalog IDs. */ }
        }
    }

    void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "shop-", ".tmp");
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("category", category.name());
            java.util.List<String> ids = new java.util.ArrayList<>();
            for (Product favorite : favorites) ids.add(favorite.name());
            yaml.set("favorites", ids);
            yaml.save(temporary.toFile());
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
