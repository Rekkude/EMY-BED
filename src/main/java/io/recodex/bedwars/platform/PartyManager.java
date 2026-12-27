package io.recodex.bedwars.platform;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Self-contained /party system with 27-slot GUI ("EMY · Fiesta"),
 * 20s chat invite prompts, clickable [Aceptar] invites (dual 1.8.8 / 1.21.4),
 * max 5 members, /party warp, and /pc party chat.
 */
public final class PartyManager {
    public static final int MAX_MEMBERS = 5;
    public static final String GUI_TITLE = "\u00a76EMY \u00a78\u00b7 \u00a7fFiesta";
    public static final String HOTBAR_NAME = "\u00a7eFiesta \u00a78(\u00a77Clic der.\u00a78)";
    private static final long INVITE_TTL_MS = 60_000L;
    private static final long PROMPT_TTL_MS = 20_000L;

    public static final class Party {
        public UUID leader;
        public final LinkedHashSet<UUID> members = new LinkedHashSet<>();
        Party(UUID leader) {
            this.leader = leader;
            this.members.add(leader);
        }
    }

    private static final class Invite {
        final UUID from;
        final String fromName;
        final long expiresAt;
        Invite(UUID from, String fromName, long expiresAt) {
            this.from = from;
            this.fromName = fromName;
            this.expiresAt = expiresAt;
        }
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Party> byMember = new HashMap<>();
    private final Map<UUID, Map<UUID, Invite>> invites = new HashMap<>();
    private final Map<UUID, Long> invitePrompts = new HashMap<>();

    public PartyManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public Party partyOf(UUID id) {
        return id == null ? null : byMember.get(id);
    }

    public boolean hasInvitePrompt(UUID id) {
        Long until = invitePrompts.get(id);
        if (until == null) return false;
        if (System.currentTimeMillis() > until) {
            invitePrompts.remove(id);
            return false;
        }
        return true;
    }

    public void clearInvitePrompt(UUID id) {
        invitePrompts.remove(id);
    }

    public void startInvitePrompt(Player p) {
        invitePrompts.put(p.getUniqueId(), System.currentTimeMillis() + PROMPT_TTL_MS);
        p.closeInventory();
        p.sendMessage(pref("\u00a7fEscribe en chat el \u00a7enick \u00a7fque quieres invitar (o \u00a7ccancelar\u00a7f). \u00a77(20s)"));
    }

    public boolean handleChatPrompt(Player p, String message) {
        if (!hasInvitePrompt(p.getUniqueId())) return false;
        invitePrompts.remove(p.getUniqueId());
        String trimmed = message == null ? "" : message.trim();
        if (trimmed.equalsIgnoreCase("cancelar") || trimmed.equalsIgnoreCase("cancel")) {
            p.sendMessage(pref("\u00a77Invitaci\u00f3n cancelada."));
            return true;
        }
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            p.sendMessage(pref("\u00a7cNick inv\u00e1lido."));
            return true;
        }
        String nick = parts[0];
        Bukkit.getScheduler().runTask(plugin, () -> invite(p, nick));
        return true;
    }

    public Party create(Player leader) {
        Party existing = byMember.get(leader.getUniqueId());
        if (existing != null) return existing;
        Party p = new Party(leader.getUniqueId());
        byMember.put(leader.getUniqueId(), p);
        leader.sendMessage(pref("\u00a7a\u2713 Fiesta creada (\u00a7f1/" + MAX_MEMBERS + "\u00a7a)."));
        return p;
    }

    public void invite(Player sender, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null || !target.isOnline()) target = Bukkit.getPlayer(targetName);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(pref("\u00a7cJugador no encontrado o desconectado: \u00a7f" + targetName));
            return;
        }
        if (target.getUniqueId().equals(sender.getUniqueId())) {
            sender.sendMessage(pref("\u00a7cNo puedes invitarte a ti mismo."));
            return;
        }
        Party party = byMember.get(sender.getUniqueId());
        if (party == null) {
            party = create(sender);
        } else if (!party.leader.equals(sender.getUniqueId())) {
            sender.sendMessage(pref("\u00a7cSolo el l\u00edder puede invitar jugadores."));
            return;
        }
        if (party.members.size() >= MAX_MEMBERS) {
            sender.sendMessage(pref("\u00a7cTu fiesta ya est\u00e1 llena (\u00a7f" + MAX_MEMBERS + "/" + MAX_MEMBERS + "\u00a7c)."));
            return;
        }
        if (party.members.contains(target.getUniqueId())) {
            sender.sendMessage(pref("\u00a7e" + target.getName() + " ya est\u00e1 en tu fiesta."));
            return;
        }
        Map<UUID, Invite> map = invites.computeIfAbsent(target.getUniqueId(), k -> new HashMap<>());
        map.put(sender.getUniqueId(), new Invite(sender.getUniqueId(), sender.getName(), System.currentTimeMillis() + INVITE_TTL_MS));
        sender.sendMessage(pref("\u00a7a\u2713 Invitaci\u00f3n enviada a \u00a7f" + target.getName() + "\u00a7a."));
        sendClickableInvite(target, sender.getName());
    }

    private void sendClickableInvite(Player target, String fromName) {
        String plain = pref("\u00a7e" + fromName + " \u00a7fte invit\u00f3 a su fiesta. Usa \u00a7a/party accept " + fromName);
        try {
            Class<?> textCompCls = Class.forName("net.md_5.bungee.api.chat.TextComponent");
            Class<?> baseCompCls = Class.forName("net.md_5.bungee.api.chat.BaseComponent");
            Class<?> clickCls = Class.forName("net.md_5.bungee.api.chat.ClickEvent");
            Class<?> clickActionCls = Class.forName("net.md_5.bungee.api.chat.ClickEvent$Action");
            Class<?> hoverCls = Class.forName("net.md_5.bungee.api.chat.HoverEvent");
            Class<?> hoverActionCls = Class.forName("net.md_5.bungee.api.chat.HoverEvent$Action");
            Object main = textCompCls.getConstructor(String.class).newInstance(pref("\u00a7e" + fromName + " \u00a7fte invit\u00f3 a su fiesta "));
            Object btn = textCompCls.getConstructor(String.class).newInstance("\u00a7a\u00a7l[Aceptar]");
            Object runCmd = Enum.valueOf((Class<Enum>) clickActionCls.asSubclass(Enum.class), "RUN_COMMAND");
            Object clickEv = clickCls.getConstructor(clickActionCls, String.class).newInstance(runCmd, "/party accept " + fromName);
            textCompCls.getMethod("setClickEvent", clickCls).invoke(btn, clickEv);
            Object showText = Enum.valueOf((Class<Enum>) hoverActionCls.asSubclass(Enum.class), "SHOW_TEXT");
            Object hoverArr = java.lang.reflect.Array.newInstance(baseCompCls, 1);
            java.lang.reflect.Array.set(hoverArr, 0, textCompCls.getConstructor(String.class).newInstance("\u00a7aClic para unirte a la fiesta de " + fromName));
            Object hoverEv = hoverCls.getConstructor(hoverActionCls, hoverArr.getClass()).newInstance(showText, hoverArr);
            textCompCls.getMethod("setHoverEvent", hoverCls).invoke(btn, hoverEv);
            textCompCls.getMethod("addExtra", baseCompCls).invoke(main, btn);
            Object spigot = target.getClass().getMethod("spigot").invoke(target);
            spigot.getClass().getMethod("sendMessage", baseCompCls).invoke(spigot, main);
            return;
        } catch (Throwable ignored) {}
        target.sendMessage(plain);
    }

    public void accept(Player player, String fromName) {
        Map<UUID, Invite> map = invites.get(player.getUniqueId());
        if (map == null || map.isEmpty()) {
            player.sendMessage(pref("\u00a7cNo tienes invitaciones pendientes."));
            return;
        }
        long now = System.currentTimeMillis();
        map.entrySet().removeIf(e -> e.getValue().expiresAt < now);
        Invite chosen = null;
        if (fromName != null && !fromName.isEmpty()) {
            for (Invite inv : map.values()) {
                if (inv.fromName.equalsIgnoreCase(fromName)) { chosen = inv; break; }
            }
        } else {
            chosen = map.values().iterator().next();
        }
        if (chosen == null) {
            player.sendMessage(pref("\u00a7cNo tienes invitaci\u00f3n activa de \u00a7f" + fromName + "\u00a7c."));
            return;
        }
        if (byMember.containsKey(player.getUniqueId())) {
            player.sendMessage(pref("\u00a7cYa est\u00e1s en una fiesta. Usa \u00a7e/party leave \u00a7cprimero."));
            return;
        }
        Party party = byMember.get(chosen.from);
        if (party == null) {
            player.sendMessage(pref("\u00a7cLa fiesta ya no existe."));
            map.remove(chosen.from);
            return;
        }
        if (party.members.size() >= MAX_MEMBERS) {
            player.sendMessage(pref("\u00a7cLa fiesta est\u00e1 llena (\u00a7f" + MAX_MEMBERS + "/" + MAX_MEMBERS + "\u00a7c)."));
            map.remove(chosen.from);
            return;
        }
        map.remove(chosen.from);
        party.members.add(player.getUniqueId());
        byMember.put(player.getUniqueId(), party);
        broadcast(party, "\u00a7a+ \u00a7f" + player.getName() + " \u00a77se uni\u00f3 a la fiesta (\u00a7e" + party.members.size() + "/" + MAX_MEMBERS + "\u00a77).");
    }

    public void leave(Player player) {
        Party party = byMember.remove(player.getUniqueId());
        if (party == null) {
            player.sendMessage(pref("\u00a77No est\u00e1s en ninguna fiesta."));
            return;
        }
        party.members.remove(player.getUniqueId());
        player.sendMessage(pref("\u00a77Saliste de la fiesta."));
        if (party.members.isEmpty()) return;
        if (party.leader.equals(player.getUniqueId())) {
            party.leader = party.members.iterator().next();
            Player newLeader = Bukkit.getPlayer(party.leader);
            String ln = newLeader != null ? newLeader.getName() : "Jugador";
            broadcast(party, "\u00a7e\u2605 \u00a7f" + ln + " \u00a77ahora es el l\u00edder de la fiesta.");
        } else {
            broadcast(party, "\u00a7c- \u00a7f" + player.getName() + " \u00a77sali\u00f3 de la fiesta.");
        }
    }

    public void disband(Player leader) {
        Party party = byMember.get(leader.getUniqueId());
        if (party == null) {
            leader.sendMessage(pref("\u00a77No est\u00e1s en ninguna fiesta."));
            return;
        }
        if (!party.leader.equals(leader.getUniqueId())) {
            leave(leader);
            return;
        }
        broadcast(party, "\u00a7cLa fiesta fue disuelta por el l\u00edder.");
        for (UUID id : new ArrayList<>(party.members)) byMember.remove(id);
        party.members.clear();
    }

    public void kick(Player leader, String targetName) {
        Party party = byMember.get(leader.getUniqueId());
        if (party == null || !party.leader.equals(leader.getUniqueId())) {
            leader.sendMessage(pref("\u00a7cSolo el l\u00edder puede expulsar miembros."));
            return;
        }
        UUID found = null;
        for (UUID id : party.members) {
            OfflinePlayer op = Bukkit.getOfflinePlayer(id);
            if (op.getName() != null && op.getName().equalsIgnoreCase(targetName)) {
                found = id;
                break;
            }
        }
        if (found == null) {
            leader.sendMessage(pref("\u00a7cNo se encontr\u00f3 a \u00a7f" + targetName + " \u00a7cen tu fiesta."));
            return;
        }
        if (found.equals(leader.getUniqueId())) {
            leader.sendMessage(pref("\u00a7cUsa \u00a7e/party leave \u00a7cpara salir o disolver."));
            return;
        }
        party.members.remove(found);
        byMember.remove(found);
        Player kp = Bukkit.getPlayer(found);
        if (kp != null) kp.sendMessage(pref("\u00a7cFuiste expulsado de la fiesta."));
        broadcast(party, "\u00a7e" + targetName + " \u00a77fue expulsado de la fiesta.");
    }

    public void list(Player p) {
        Party party = byMember.get(p.getUniqueId());
        if (party == null) {
            p.sendMessage(pref("\u00a77No est\u00e1s en ninguna fiesta. Usa \u00a7e/party invite <nick>\u00a77 o el \u00edtem \u00a7eFiesta\u00a77."));
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (UUID id : party.members) {
            if (sb.length() > 0) sb.append("\u00a78, ");
            OfflinePlayer op = Bukkit.getOfflinePlayer(id);
            String n = op.getName() != null ? op.getName() : id.toString().substring(0, 6);
            boolean online = Bukkit.getPlayer(id) != null;
            if (party.leader.equals(id)) sb.append("\u00a7e\u2605 ");
            sb.append(online ? "\u00a7f" : "\u00a78").append(n);
        }
        p.sendMessage(pref("\u00a76Fiesta \u00a77(" + party.members.size() + "/" + MAX_MEMBERS + "): " + sb));
    }

    public void chat(Player p, String msg) {
        Party party = byMember.get(p.getUniqueId());
        if (party == null) {
            p.sendMessage(pref("\u00a7cNo est\u00e1s en ninguna fiesta."));
            return;
        }
        if (msg == null || msg.trim().isEmpty()) {
            p.sendMessage(pref("Uso: \u00a7e/pc <mensaje>"));
            return;
        }
        String line = "\u00a7d[PARTY] \u00a7f" + p.getName() + " \u00a78\u25b8 \u00a7f" + msg.trim();
        for (UUID id : party.members) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline()) pl.sendMessage(line);
        }
    }

    public void warp(Player leader, Location dest) {
        Party party = byMember.get(leader.getUniqueId());
        if (party == null || !party.leader.equals(leader.getUniqueId())) {
            leader.sendMessage(pref("\u00a7cSolo el l\u00edder puede usar \u00a7e/party warp\u00a7c."));
            return;
        }
        if (dest == null || dest.getWorld() == null) return;
        int moved = 0;
        for (UUID id : party.members) {
            if (id.equals(leader.getUniqueId())) continue;
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline()) {
                pl.teleport(dest);
                pl.sendMessage(pref("\u00a7eEl l\u00edder te trajo a su ubicaci\u00f3n."));
                moved++;
            }
        }
        leader.sendMessage(pref("\u00a7a\u2713 Teletransportados \u00a7f" + moved + " \u00a7amiembros de la fiesta."));
    }

    public void openGui(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, GUI_TITLE);
        ItemStack pane = makeGlass();
        for (int i = 0; i < 27; i++) inv.setItem(i, pane);
        Party party = byMember.get(p.getUniqueId());
        if (party == null) {
            inv.setItem(13, makeItem(Material.NETHER_STAR, "\u00a7a\u00a7lCrear Fiesta",
                "\u00a77Juega en grupo hasta \u00a7e" + MAX_MEMBERS + " jugadores\u00a77.",
                "\u00a7eClic para crear"));
            Map<UUID, Invite> pending = invites.get(p.getUniqueId());
            if (pending != null) {
                long now = System.currentTimeMillis();
                pending.entrySet().removeIf(e -> e.getValue().expiresAt < now);
                int slot = 19;
                for (Invite iv : pending.values()) {
                    if (slot > 25) break;
                    inv.setItem(slot++, makeItem(Material.PAPER, "\u00a7eInvitaci\u00f3n de \u00a7f" + iv.fromName,
                        "\u00a7aClic para aceptar"));
                }
            }
        } else {
            List<String> lore = new ArrayList<>();
            for (UUID id : party.members) {
                OfflinePlayer op = Bukkit.getOfflinePlayer(id);
                String n = op.getName() != null ? op.getName() : id.toString().substring(0, 6);
                boolean online = Bukkit.getPlayer(id) != null;
                lore.add((party.leader.equals(id) ? "\u00a7e\u2605 " : "\u00a77- ") + (online ? "\u00a7f" : "\u00a78") + n);
            }
            inv.setItem(10, makeItem(Material.PAPER, "\u00a7eMiembros \u00a7f" + party.members.size() + "/" + MAX_MEMBERS, lore.toArray(new String[0])));
            inv.setItem(12, makeItem(Studio.material("NAME_TAG", "ENDER_CHEST"), "\u00a7aInvitar jugador",
                "\u00a77Escribe el nick en chat (20s)"));
            inv.setItem(14, makeItem(Material.COMPASS, "\u00a7bJugar juntos",
                "\u00a77Abre el selector de BedWars",
                "\u00a77y lleva a tu fiesta si hay espacio."));
            boolean isLeader = party.leader.equals(p.getUniqueId());
            inv.setItem(16, makeItem(isLeader ? Material.TNT : Material.REDSTONE,
                isLeader ? "\u00a7cDisolver fiesta" : "\u00a7cSalir de la fiesta",
                "\u00a77Clic para confirmar"));
        }
        p.openInventory(inv);
    }

    public static ItemStack createHotbarItem() {
        return makeItem(Studio.material("CAKE", "CAKE"), HOTBAR_NAME, "\u00a77Crea o gestiona tu grupo");
    }

    private static ItemStack makeGlass() {
        ItemStack is;
        try {
            Material m = Studio.material("GRAY_STAINED_GLASS_PANE", "STAINED_GLASS_PANE");
            is = m.name().equals("STAINED_GLASS_PANE") ? new ItemStack(m, 1, (short) 7) : new ItemStack(m, 1);
        } catch (Throwable ignored) {
            is = new ItemStack(Material.GLASS, 1);
        }
        ItemMeta meta = is.getItemMeta();
        if (meta != null) { meta.setDisplayName(" "); is.setItemMeta(meta); }
        return is;
    }

    private static ItemStack makeItem(Material mat, String name, String... lore) {
        ItemStack is = new ItemStack(mat != null ? mat : Material.PAPER, 1);
        ItemMeta meta = is.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore != null && lore.length > 0) meta.setLore(Arrays.asList(lore));
            is.setItemMeta(meta);
        }
        return is;
    }

    private void broadcast(Party party, String msg) {
        if (party == null) return;
        String line = pref(msg);
        for (UUID id : party.members) {
            Player pl = Bukkit.getPlayer(id);
            if (pl != null && pl.isOnline()) pl.sendMessage(line);
        }
    }

    private static String pref(String s) {
        return "\u00a76EMY \u00a78\u25b8 " + s;
    }

    public void clearAll() {
        byMember.clear();
        invites.clear();
        invitePrompts.clear();
    }
}
