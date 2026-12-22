package qa;

import io.recodex.bedwars.core.Match;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;

/** Legacy (1.8.8 API) console probe for the isolated EMY-BED legacy lab. QA only. */
public final class LegacyProbe extends JavaPlugin implements Listener {
    public void onEnable() { }

    private Object plugin() { return Bukkit.getPluginManager().getPlugin("RECODEX_BedWars"); }

    private Object arena(Player p) throws Exception {
        Object x = plugin();
        Method m = x.getClass().getDeclaredMethod("arena", Player.class);
        m.setAccessible(true);
        return m.invoke(x, p);
    }

    @SuppressWarnings("unchecked")
    private Match match(Player p) throws Exception {
        Object a = arena(p);
        Field f = a.getClass().getDeclaredField("match");
        f.setAccessible(true);
        return (Match) f.get(a);
    }

    private void tp(Player p, Location l) throws Exception {
        Object x = plugin();
        Method m = x.getClass().getDeclaredMethod("teleport", Player.class, Location.class);
        m.setAccessible(true);
        m.invoke(x, p, l);
    }

    private void reply(Player p, String s) {
        p.sendMessage("QA_" + s);
        getLogger().info("QA_" + s);
    }

    public boolean onCommand(CommandSender sender, Command c, String label, String[] args) {
        if (!(sender instanceof org.bukkit.command.ConsoleCommandSender)) return true;
        try {
            if (args[0].equals("credits")) {
                Player p = Bukkit.getPlayerExact(args[1]);
                reply(p, "CREDITS_" + match(p).member(p.getUniqueId()).credits());
                return true;
            }
            if (args[0].equals("state")) {
                Player p = Bukkit.getPlayerExact(args[1]);
                Object a = arena(p);
                Match m = match(p);
                Field placed = a.getClass().getDeclaredField("placed");
                placed.setAccessible(true);
                int blocks = ((Set<?>) placed.get(a)).size();
                reply(p, "STATE_" + m.state() + "_" + m.seconds() + "_" + m.member(p.getUniqueId()).credits()
                        + "_" + blocks + "_" + m.team(0).anchor() + "_" + m.team(1).anchor());
                return true;
            }
            if (args[0].equals("checkblock")) {
                if (args.length != 6) throw new IllegalArgumentException("checkblock <world> <x> <y> <z> <MATERIAL>");
                org.bukkit.World world = Bukkit.getWorld(args[1]);
                org.bukkit.Material expected = org.bukkit.Material.matchMaterial(args[5]);
                org.bukkit.Material actual = world.getBlockAt(Integer.parseInt(args[2]),
                        Integer.parseInt(args[3]), Integer.parseInt(args[4])).getType();
                getLogger().info("QA_BLOCK_" + (actual == expected ? "OK " : "FAIL ") + actual);
                return true;
            }
            if (args[0].equals("anchors")) {
                Player p = Bukkit.getPlayerExact(args[1]);
                Object a = arena(p);
                Field anchor = a.getClass().getDeclaredField("anchor");
                anchor.setAccessible(true);
                Location[] anchors = (Location[]) anchor.get(a);
                Field spawn = a.getClass().getDeclaredField("spawn");
                spawn.setAccessible(true);
                Location[] spawns = (Location[]) spawn.get(a);
                int teams = m2teams(anchors);
                StringBuilder out = new StringBuilder("ANCHORS");
                for (int i = 0; i < teams; i++) {
                    out.append(' ').append(fmt(anchors[i]));
                    out.append(' ').append(fmt(spawns[i]));
                }
                reply(p, out.toString());
                return true;
            }
            Player p = Bukkit.getPlayerExact(args[1]);
            if (p == null) throw new IllegalArgumentException("missing player");
            if (args[0].equals("tp")) {
                if (args.length != 5) throw new IllegalArgumentException("tp <player> <x> <y> <z>");
                tp(p, new Location(p.getWorld(), Double.parseDouble(args[2]), Double.parseDouble(args[3]),
                        Double.parseDouble(args[4])));
                reply(p, "TP");
                return true;
            }
            if (args[0].equals("strike")) {
                if (args.length != 4) throw new IllegalArgumentException("strike <attacker> <victim> <amount>");
                Player victim = Bukkit.getPlayerExact(args[2]);
                if (victim == null || victim.equals(p) || arena(victim) != arena(p))
                    throw new IllegalArgumentException("victim missing or in another arena");
                victim.setNoDamageTicks(0);
                victim.damage(Double.parseDouble(args[3]), p);
                reply(p, "STRIKE");
                return true;
            }
            throw new IllegalArgumentException("unknown action");
        } catch (Throwable t) {
            getLogger().severe("QA_ERROR " + t);
            return true;
        }
    }

    private static String fmt(Location l) {
        return l == null ? "null" : l.getX() + "," + l.getY() + "," + l.getZ();
    }

    private static int m2teams(Location[] anchors) {
        for (int i = 0; i < anchors.length; i++) if (anchors[i] == null) return i;
        return anchors.length;
    }
}
