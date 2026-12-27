package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;

final class Sessions {
    private final File dir;
    private final Map<UUID,Scoreboard> boards=new HashMap<>();
    Sessions(File dir){this.dir=dir;dir.mkdirs();}
    File file(Player p){return new File(dir,p.getUniqueId()+".yml");}
    boolean pending(Player p){return file(p).isFile();}
    void discard(Player p){
        if(p==null)return;
        boards.remove(p.getUniqueId());
        File f=file(p);
        if(f.isFile()){try{Files.deleteIfExists(f.toPath());}catch(IOException ignored){}}
    }
    void capture(Player p)throws IOException{
        File f=file(p);if(f.exists())throw new IOException("Existe una sesion pendiente; recuperala primero");
        YamlConfiguration y=new YamlConfiguration();Location l=p.getLocation();
        y.set("world",l.getWorld().getName());y.set("xyz",Arrays.asList(l.getX(),l.getY(),l.getZ(),(double)l.getYaw(),(double)l.getPitch()));
        y.set("inv",Arrays.asList(p.getInventory().getContents()));y.set("armor",Arrays.asList(p.getInventory().getArmorContents()));
        y.set("mode",p.getGameMode().name());y.set("health",p.getHealth());y.set("food",p.getFoodLevel());y.set("saturation",p.getSaturation());y.set("level",p.getLevel());y.set("exp",p.getExp());y.set("flight",p.getAllowFlight());y.set("flying",p.isFlying());y.set("fire",p.getFireTicks());
        y.set("held-slot",p.getInventory().getHeldItemSlot());y.set("total-exp",p.getTotalExperience());y.set("exhaustion",p.getExhaustion());
        y.set("effects",new ArrayList<>(p.getActivePotionEffects()));
        File tmp=new File(dir,f.getName()+".tmp");y.save(tmp);
        try(java.nio.channels.FileChannel channel=java.nio.channels.FileChannel.open(tmp.toPath(),StandardOpenOption.WRITE)){
            channel.force(true);
        }
        try{Files.move(tmp.toPath(),f.toPath(),StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),f.toPath());}
        boards.put(p.getUniqueId(),p.getScoreboard());
    }
    boolean restore(Player p)throws IOException{
        File f=file(p);if(!f.isFile())return true;
        YamlConfiguration y=YamlConfiguration.loadConfiguration(f);List<Double> xyz=y.getDoubleList("xyz");
        World w=Bukkit.getWorld(y.getString("world",""));if(w==null||xyz.size()!=5)throw new IOException("Mundo original no disponible; snapshot preservado");
        ItemStack[] inv=items(y.getList("inv")),armor=items(y.getList("armor"));
        if(inv.length!=p.getInventory().getContents().length||armor.length!=4)throw new IOException("Inventario de otra version; snapshot preservado");
        p.closeInventory();
        if(!p.teleport(new Location(w,xyz.get(0),xyz.get(1),xyz.get(2),xyz.get(3).floatValue(),xyz.get(4).floatValue())))return false;
        p.getInventory().setContents(inv);p.getInventory().setArmorContents(armor);
        p.getInventory().setHeldItemSlot(y.getInt("held-slot",0));p.setTotalExperience(y.getInt("total-exp",0));p.setExhaustion((float)y.getDouble("exhaustion",0));
        p.setGameMode(GameMode.valueOf(y.getString("mode")));p.setAllowFlight(y.getBoolean("flight"));p.setFlying(y.getBoolean("flight")&&y.getBoolean("flying"));
        p.setHealth(Math.min(p.getMaxHealth(),Math.max(1,y.getDouble("health",20))));p.setFoodLevel(y.getInt("food",20));p.setSaturation((float)y.getDouble("saturation",5));p.setLevel(y.getInt("level"));p.setExp((float)y.getDouble("exp"));p.setFireTicks(y.getInt("fire"));
        for(PotionEffect e:p.getActivePotionEffects())p.removePotionEffect(e.getType());
        List<?> effects=y.getList("effects");if(effects!=null)for(Object e:effects)if(e instanceof PotionEffect)p.addPotionEffect((PotionEffect)e);
        Scoreboard original=boards.remove(p.getUniqueId());p.setScoreboard(original==null?Bukkit.getScoreboardManager().getMainScoreboard():original);
        // Persist restored player data before retiring the only recovery record.
        p.saveData();
        Files.delete(f.toPath());return true;
    }
    private static ItemStack[] items(List<?> raw)throws IOException{
        if(raw==null)throw new IOException("Snapshot invalido");
        ItemStack[] out=new ItemStack[raw.size()];for(int i=0;i<out.length;i++){Object v=raw.get(i);if(v!=null&&!(v instanceof ItemStack))throw new IOException("Item invalido");out[i]=(ItemStack)v;}return out;
    }
    static void clear(Player p){
        p.closeInventory();p.getInventory().clear();p.getInventory().setArmorContents(new ItemStack[4]);
        p.setGameMode(GameMode.SURVIVAL);p.setAllowFlight(false);p.setFlying(false);p.setHealth(p.getMaxHealth());p.setFoodLevel(20);p.setSaturation(10);p.setLevel(0);p.setExp(0);p.setFireTicks(0);p.setFallDistance(0);p.setVelocity(new org.bukkit.util.Vector());p.setExhaustion(0);
        for(PotionEffect e:p.getActivePotionEffects())p.removePotionEffect(e.getType());
    }
}
