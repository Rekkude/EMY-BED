package io.recodex.bedwars.platform;
import java.lang.reflect.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
/** Optional modern BossBar, reflected once; missing API never prevents gameplay. */
final class CarrierFeedback {
    private static Method create,title,progress,add,removeAll;
    private static Object color,style,flags;
    static {
        try{
            Class<?> bar=Class.forName("org.bukkit.boss.BossBar"),c=Class.forName("org.bukkit.boss.BarColor"),s=Class.forName("org.bukkit.boss.BarStyle"),f=Class.forName("org.bukkit.boss.BarFlag");
            color=c.getField("PURPLE").get(null);style=s.getField("SOLID").get(null);flags=Array.newInstance(f,0);
            create=Bukkit.class.getMethod("createBossBar",String.class,c,s,flags.getClass());
            title=bar.getMethod("setTitle",String.class);progress=bar.getMethod("setProgress",double.class);add=bar.getMethod("addPlayer",Player.class);removeAll=bar.getMethod("removeAll");
        }catch(Exception|LinkageError e){create=null;}
    }
    /** Idempotent: identical title/progress does not resend BossBar packets. */
    static void update(Arena a,String label,double fraction){
        if(create==null)return;
        fraction=Math.max(0,Math.min(1,fraction));
        if(a.carrierBar!=null&&label.equals(a.carrierBarLabel)&&Math.abs(fraction-a.carrierBarFraction)<1e-6)return;
        try{
            if(a.carrierBar==null){
                a.carrierBar=create.invoke(null,label,color,style,flags);
                for(io.recodex.bedwars.core.Match.Member m:a.match.members()){Player p=Bukkit.getPlayer(m.id);if(p!=null)add.invoke(a.carrierBar,p);}
            }else title.invoke(a.carrierBar,label);
            progress.invoke(a.carrierBar,fraction);
            a.carrierBarLabel=label;a.carrierBarFraction=fraction;
        }catch(Exception|LinkageError ignored){clear(a);}
    }
    static void clear(Arena a){
        if(a.carrierBar!=null){try{removeAll.invoke(a.carrierBar);}catch(Exception ignored){}a.carrierBar=null;}
        a.carrierBarLabel=null;a.carrierBarFraction=-1;
    }
}
