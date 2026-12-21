package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Incursion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

final class IncursionRules {
    static final int MAX_ZONES=4;
    static final int PROTECTION=12;
    final List<Location> zones;
    final int startsAt, duration, mobBudget, rewardBudget, radius;
    final double riftlingDamage, revenantDamage;

    private IncursionRules(List<Location> zones,int startsAt,int duration,int mobBudget,int rewardBudget,int radius,
                           double riftlingDamage,double revenantDamage){
        this.zones=Collections.unmodifiableList(zones);
        this.startsAt=startsAt;this.duration=duration;this.mobBudget=mobBudget;this.rewardBudget=rewardBudget;this.radius=radius;
        this.riftlingDamage=riftlingDamage;this.revenantDamage=revenantDamage;
    }
    Incursion create(){return new Incursion(startsAt,duration,rewardBudget);}

    static IncursionRules load(Arena arena,YamlConfiguration yaml){
        if(!yaml.getBoolean("incursion.enabled",false))return null;
        List<?> markers=yaml.getList("incursion.zones",Collections.emptyList());
        if(markers.isEmpty()||markers.size()>MAX_ZONES)throw new IllegalArgumentException("Incursion requires 1-4 zones");
        List<Location> zones=new ArrayList<>();
        for(Object marker:markers){
            if(!(marker instanceof List)||((List<?>)marker).size()!=3)throw new IllegalArgumentException("Invalid incursion zone");
            List<?> coords=(List<?>)marker;
            double[] xyz=new double[3];
            for(int axis=0;axis<3;axis++){
                if(!(coords.get(axis) instanceof Number))throw new IllegalArgumentException("Invalid incursion coordinate");
                xyz[axis]=((Number)coords.get(axis)).doubleValue();
                if(!Double.isFinite(xyz[axis]))throw new IllegalArgumentException("Invalid incursion coordinate");
            }
            Location zone=new Location(arena.world,xyz[0],xyz[1],xyz[2]);
            if(!neutral(arena,zone))throw new IllegalArgumentException("Incursion zone overlaps a base or arena boundary");
            zones.add(zone);
        }
        return new IncursionRules(zones,limit(yaml.getInt("incursion.start",45),1,240),
                limit(yaml.getInt("incursion.duration",30),5,60),limit(yaml.getInt("incursion.entities",4),2,8),
                limit(yaml.getInt("incursion.rewards",12),0,64),limit(yaml.getInt("incursion.radius",10),4,16),
                damage(yaml.getDouble("incursion.riftling-damage",2)),damage(yaml.getDouble("incursion.revenant-damage",4)));
    }
    void save(YamlConfiguration yaml){
        yaml.set("incursion.enabled",true);yaml.set("incursion.start",startsAt);yaml.set("incursion.duration",duration);
        yaml.set("incursion.entities",mobBudget);yaml.set("incursion.rewards",rewardBudget);yaml.set("incursion.radius",radius);
        yaml.set("incursion.riftling-damage",riftlingDamage);yaml.set("incursion.revenant-damage",revenantDamage);
        List<List<Double>> markers=new ArrayList<>();
        for(Location zone:zones)markers.add(java.util.Arrays.asList(zone.getX(),zone.getY(),zone.getZ()));
        yaml.set("incursion.zones",markers);
    }
    static boolean neutral(Arena a,Location at){
        if(!a.inside(at))return false;
        for(int i=0;i<a.spawn.length;i++)
            if(near(at,a.spawn[i],PROTECTION)||near(at,a.anchor[i],PROTECTION)||near(at,a.generator[i],PROTECTION))return false;
        return true;
    }
    static boolean near(Location a,Location b,int radius){
        if(a==null||b==null||!a.getWorld().equals(b.getWorld()))return false;
        double dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();
        return dx*dx+dz*dz<=radius*radius;
    }
    private static int limit(int value,int min,int max){return Math.max(min,Math.min(max,value));}
    private static double damage(double value){return Double.isFinite(value)?Math.max(0.5,Math.min(8,value)):2;}
}
