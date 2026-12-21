package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Incursion;
import io.recodex.bedwars.core.Match;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Creature;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;

/** Uses the existing arena update pass. Only tracks entities it owns. */
final class Incursions {
    private static final int GLOBAL_LIMIT=24;
    private static final int[][] OFFSETS={{0,0},{2,0},{-2,0},{0,2},{0,-2},{2,2},{-2,-2},{2,-2}};
    private final Method persistence;
    private int globalLimit=GLOBAL_LIMIT;
    private final Map<UUID,Tracked> entities=new HashMap<>();
    private final Map<Arena,Set<Tracked>> waves=new HashMap<>();
    private Location spawnAt;
    private EntityType spawnType;
    private Tracked forwarding;

    Incursions(){
        Method method;
        try{method=Entity.class.getMethod("setPersistent",boolean.class);}
        catch(NoSuchMethodException legacy){method=null;}
        persistence=method;
    }

    void configure(int limit){globalLimit=Math.max(1,Math.min(GLOBAL_LIMIT,limit));}
    boolean supported(){return persistence!=null;}
    boolean hasMobs(){return !entities.isEmpty();}
    boolean owns(Entity entity){return entity!=null&&entities.containsKey(entity.getUniqueId());}
    int size(Arena a){Set<Tracked> wave=waves.get(a);return wave==null?0:wave.size();}

    void tick(Arena a){
        if(a.incursion==null||a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)return;
        Incursion.Phase before=a.incursion.phase();
        a.incursion.tick(a.match.seconds(),a.match.duration()-120,
                supported()&&a.published&&!a.resetting&&a.match.state()==Match.State.LIVE&&!a.match.anchorsExpired());
        Incursion.Phase phase=a.incursion.phase();
        if(phase!=before){
            if(phase==Incursion.Phase.ACTIVE)spawn(a);
            else if(phase==Incursion.Phase.RETREAT||phase==Incursion.Phase.FINISHED)clear(a);
            signal(a);
        }
        Set<Tracked> wave=waves.get(a);
        if(wave==null)return;
        for(Tracked mob:new ArrayList<>(wave)){
            if(!mob.entity.isValid()||mob.entity.isDead()||!inZone(mob,mob.entity.getLocation()))remove(mob,true);
            else if(mob.entity.getTarget() instanceof Player&&!allowed(mob,(Player)mob.entity.getTarget()))
                mob.entity.setTarget(null);
        }
    }

    private void spawn(Arena a){
        IncursionRules rules=a.incursionRules;
        int limit=Math.min(rules.mobBudget,globalLimit-entities.size());
        for(int i=0;i<limit;i++){
            Location center=rules.zones.get(i%rules.zones.size());
            int[] offset=OFFSETS[i/rules.zones.size()];
            Location at=new Location(a.world,center.getBlockX()+.5+offset[0],center.getBlockY(),center.getBlockZ()+.5+offset[1]);
            if(!a.world.isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)||!IncursionRules.neutral(a,at)
                    ||!at.getBlock().isEmpty()||!at.clone().add(0,1,0).getBlock().isEmpty()
                    ||!at.clone().add(0,-1,0).getBlock().getType().isSolid())continue;
            boolean revenant=i%2==1;
            EntityType type=EntityType.valueOf(revenant?"WITHER_SKELETON":"SILVERFISH");
            Entity entity=null;
            spawnAt=at;
            spawnType=type;
            try{
                entity=a.world.spawnEntity(at,type);
                if(!(entity instanceof Creature)||!entity.isValid())continue;
                persistence.invoke(entity,false);
                Creature creature=(Creature)entity;
                creature.setCustomName(revenant?"Revenant":"Riftling");
                creature.setRemoveWhenFarAway(true);
                Tracked mob=new Tracked(a,center,creature,revenant?rules.revenantDamage:rules.riftlingDamage,revenant?5:3);
                entities.put(entity.getUniqueId(),mob);
                waves.computeIfAbsent(a,key->new LinkedHashSet<>()).add(mob);
            }catch(ReflectiveOperationException|RuntimeException failure){
                if(entity!=null)entity.remove();
                clear(a);
                a.incursion.finish();
                return;
            }finally{spawnAt=null;spawnType=null;}
        }
    }

    boolean permitSpawn(CreatureSpawnEvent event){
        if(spawnAt==null||event.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.CUSTOM
                ||event.getEntityType()!=spawnType||!spawnAt.equals(event.getLocation()))return false;
        spawnAt=null;
        return true;
    }
    void target(EntityTargetEvent event){
        Tracked mob=entities.get(event.getEntity().getUniqueId());
        if(mob==null||event.getTarget()==null)return;
        if(!(event.getTarget() instanceof Player)||!allowed(mob,(Player)event.getTarget()))event.setCancelled(true);
    }
    /** True when the caller must stop handling the original event. */
    boolean damage(EntityDamageEvent event,Entity source,Player attacker){
        Tracked victim=entities.get(event.getEntity().getUniqueId());
        if(victim!=null){
            if(attacker==null||!allowed(victim,attacker)||!inZone(victim,victim.entity.getLocation()))event.setCancelled(true);
            return true;
        }
        Tracked mob=source==null?null:entities.get(source.getUniqueId());
        if(mob==null)return false;
        if(!(event.getEntity() instanceof Player)||!allowed(mob,(Player)event.getEntity())
                ||!inZone(mob,mob.entity.getLocation())){
            event.setCancelled(true);
            return true;
        }
        if(forwarding==mob){event.setDamage(mob.damage);return false;}
        // A cancelled native attack cannot apply the Wither Skeleton's on-hit wither effect.
        // The replacement goes through the normal player damage and defeat handlers.
        event.setCancelled(true);
        Tracked previous=forwarding;
        forwarding=mob;
        try{((Player)event.getEntity()).damage(mob.damage,mob.entity);}
        finally{forwarding=previous;}
        return true;
    }
    void death(EntityDeathEvent event){
        Tracked mob=entities.get(event.getEntity().getUniqueId());
        if(mob==null)return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        remove(mob,false);
        Player killer=event.getEntity().getKiller();
        if(killer==null||!allowed(mob,killer)||!inZone(mob,event.getEntity().getLocation()))return;
        int credited=mob.arena.match.rewardIncursion(killer.getUniqueId(),mob.arena.incursion.reward(mob.reward));
        if(credited>0)killer.sendMessage("Incursion: +"+credited+" creditos.");
    }

    void finish(Arena a){
        if(a.incursion==null)return;
        boolean changed=a.incursion.phase()!=Incursion.Phase.FINISHED;
        a.incursion.finish();
        clear(a);
        if(changed)signal(a);
    }
    private void signal(Arena a){
        org.bukkit.Bukkit.getPluginManager().callEvent(new IncursionPhaseEvent(a.id,a.incursion.phase(),size(a)));
    }
    private void clear(Arena a){
        Set<Tracked> wave=waves.remove(a);
        if(wave!=null)for(Tracked mob:wave){
            entities.remove(mob.entity.getUniqueId());
            mob.entity.remove();
        }
    }
    private void remove(Tracked mob,boolean despawn){
        entities.remove(mob.entity.getUniqueId());
        Set<Tracked> wave=waves.get(mob.arena);
        if(wave!=null){
            wave.remove(mob);
            if(wave.isEmpty())waves.remove(mob.arena);
        }
        if(despawn)mob.entity.remove();
    }
    private boolean allowed(Tracked mob,Player player){
        Arena a=mob.arena;
        Match.Member member=a.match.member(player.getUniqueId());
        return a.match.state()==Match.State.LIVE&&!a.match.anchorsExpired()
                &&a.incursion.phase()==Incursion.Phase.ACTIVE&&player.isOnline()&&member!=null&&member.active()
                &&inZone(mob,player.getLocation());
    }
    private boolean inZone(Tracked mob,Location at){
        return IncursionRules.neutral(mob.arena,at)&&IncursionRules.near(at,mob.center,mob.arena.incursionRules.radius)
                &&Math.abs(at.getY()-mob.center.getY())<=6;
    }
    private static final class Tracked {
        final Arena arena;
        final Location center;
        final Creature entity;
        final double damage;
        final int reward;
        Tracked(Arena arena,Location center,Creature entity,double damage,int reward){
            this.arena=arena;this.center=center;this.entity=entity;this.damage=damage;this.reward=reward;
        }
    }
}
