package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Plans payment and delivery together in the 36 storage slots. Main thread only. */
final class ShopPurchase {
    enum Result { BOUGHT, FUNDS, SPACE, UNAVAILABLE }
    static final int STORAGE = 36;
    static final int BULK = 4;

    private ShopPurchase() {}

    static int available(PlayerInventory inventory, Material material) {
        int count = 0;
        for (int slot = 0; slot < STORAGE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != null && stack.getType() == material) count += stack.getAmount();
        }
        return count;
    }

    static Result buy(PlayerInventory inventory, Match match, UUID buyer, ItemStack product,
                      int quantity, int credits, ClassicEconomy.Price price) {
        Match.Member member = match.member(buyer);
        if (match.state() != Match.State.LIVE || member == null || !member.active()
                || (quantity != 1 && quantity != BULK) || empty(product)
                || (price == null && credits <= 0)) return Result.UNAVAILABLE;
        int unit = price == null ? credits : price.amount;
        if (unit > Integer.MAX_VALUE / quantity || product.getAmount() > product.getMaxStackSize())
            return Result.UNAVAILABLE;
        int cost = unit * quantity;
        if (price == null ? member.credits() < cost : available(inventory, price.material) < cost)
            return Result.FUNDS;

        ItemStack[] before = new ItemStack[STORAGE];
        ItemStack[] after = new ItemStack[STORAGE];
        for (int slot = 0; slot < STORAGE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!empty(stack)) before[slot] = stack.clone();
            if (before[slot] != null) after[slot] = before[slot].clone();
        }

        if (price != null) {
            int remaining = cost;
            for (int slot = 0; slot < STORAGE && remaining > 0; slot++) {
                ItemStack stack = after[slot];
                if (stack == null || stack.getType() != price.material) continue;
                int taken = Math.min(remaining, stack.getAmount());
                remaining -= taken;
                if (taken == stack.getAmount()) after[slot] = null;
                else stack.setAmount(stack.getAmount() - taken);
            }
        }
        int remaining = product.getAmount() * quantity;
        int limit = Math.min(inventory.getMaxStackSize(), product.getMaxStackSize());
        for (ItemStack stack : after) {
            if (stack == null || !stack.isSimilar(product) || stack.getAmount() >= limit) continue;
            int added = Math.min(remaining, limit - stack.getAmount());
            stack.setAmount(stack.getAmount() + added);
            remaining -= added;
            if (remaining == 0) break;
        }
        for (int slot = 0; slot < STORAGE && remaining > 0; slot++) {
            if (after[slot] != null) continue;
            ItemStack stack = product.clone();
            stack.setAmount(Math.min(remaining, limit));
            remaining -= stack.getAmount();
            after[slot] = stack;
        }
        if (remaining != 0) return Result.SPACE;

        try {
            write(inventory, before, after);
            if (price != null || match.spend(buyer, cost)) return Result.BOUGHT;
        } catch (RuntimeException failure) {
            write(inventory, after, before);
            throw failure;
        }
        write(inventory, after, before);
        return Result.UNAVAILABLE;
    }

    private static boolean empty(ItemStack stack) {
        return stack == null || stack.getType() == Material.AIR || stack.getAmount() <= 0;
    }

    private static void write(PlayerInventory inventory, ItemStack[] before, ItemStack[] after) {
        for (int slot = 0; slot < STORAGE; slot++)
            if (!Objects.equals(before[slot], after[slot])) inventory.setItem(slot, after[slot]);
    }
}
