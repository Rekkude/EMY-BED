package io.recodex.bedwars.platform;
import java.lang.reflect.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
/** Optional modern BossBar, reflected once; missing API never prevents gameplay. */
final class CarrierFeedback {
    private static Method create,title,progress,add,removeAll,setColor,setStyle;
    private static Object color,styleSolid,styleSeg6,flags,colBlue,colYellow,colRed,colGreen,colPurple;
    private static final java.util.Map<java.util.UUID,Object> playerBars=new java.util.HashMap<>();
    static {
        try{
            Class<?> bar=Class.forName("org.bukkit.boss.BossBar"),c=Class.forName("org.bukkit.boss.BarColor"),s=Class.forName("org.bukkit.boss.BarStyle"),f=Class.forName("org.bukkit.boss.BarFlag");
            colPurple=c.getField("PURPLE").get(null);
            colBlue=c.getField("BLUE").get(null);
            colYellow=c.getField("YELLOW").get(null);
            colRed=c.getField("RED").get(null);
            colGreen=c.getField("GREEN").get(null);
            styleSolid=s.getField("SOLID").get(null);
            styleSeg6=s.getField("SEGMENTED_6").get(null);
            color=colBlue;flags=Array.newInstance(f,0);
            create=Bukkit.class.getMethod("createBossBar",String.class,c,s,flags.getClass());
            title=bar.getMethod("setTitle",String.class);progress=bar.getMethod("setProgress",double.class);add=bar.getMethod("addPlayer",Player.class);removeAll=bar.getMethod("removeAll");
            setColor=bar.getMethod("setColor",c);
            setStyle=bar.getMethod("setStyle",s);
        }catch(Exception|LinkageError e){create=null;}
    }
    private static Object pickColor(String label){
        if(label==null)return colPurple;
        if(label.contains("VICTORIA")||label.contains("EMPATE")||label.contains("ESMERALDA"))return colGreen;
        if(label.contains("CAMA DESTRUIDA")||label.contains("MUERTE")||label.contains("BORDE")||label.contains("SIN REAPARICI")||label.contains("Colapso")||label.contains("Incursion"))return colRed;
        if(label.contains("Inicio en")||label.contains("CAMAS EXPUESTAS"))return colYellow;
        return colBlue;
    }
    private static Object pickStyle(String label){
        if(label==null)return styleSolid;
        if(label.contains("DIAMANTE")||label.contains("ESMERALDA"))return styleSeg6;
        return styleSolid;
    }
    /** Disabled: all BossBars are unified through BossBarService + BossBarAdapter. */
    static void update(Arena a,String label,double fraction){
        clear(a);
    }
    static void clear(Arena a){
        if(a.carrierBar!=null){try{removeAll.invoke(a.carrierBar);}catch(Exception ignored){}a.carrierBar=null;}
        a.carrierBarLabel=null;a.carrierBarFraction=-1;
    }
    /** Disabled: lobby BossBars are unified through BossBarService + BossBarAdapter. */
    static void update(Player p,String label,double fraction){
        clear(p);
    }
    static void clear(Player p){
        Object bar=playerBars.remove(p.getUniqueId());
        if(bar!=null){try{removeAll.invoke(bar);}catch(Exception ignored){}}
    }
}
