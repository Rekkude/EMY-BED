package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.*;
import io.recodex.bedwars.platform.hud.VisualProfile;
import io.recodex.bedwars.platform.lens.CameraPath;
import io.recodex.bedwars.platform.lens.CameraPoint;
import io.recodex.bedwars.platform.lens.LensSession;
import java.util.function.IntConsumer;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.scoreboard.*;

public final class RecodexPlugin extends JavaPlugin implements Listener,TabCompleter {
    private final Map<String,Arena> arenas=new LinkedHashMap<>();
    private final Map<World,Arena> worlds=new HashMap<>();
    private final Map<UUID,Arena> players=new HashMap<>();
    private final io.recodex.bedwars.platform.shop.PlayerLoadout.Registry loadouts=new io.recodex.bedwars.platform.shop.PlayerLoadout.Registry();
    private final Map<UUID,Long> magicMilkUntil=new HashMap<>();
    private final Map<UUID,UUID> lastDamager=new HashMap<>();
    private final Map<UUID,Long> lastDamagerTick=new HashMap<>();
    private final Map<UUID,Long> fireballCooldownMs=new HashMap<>();
    private final Map<UUID,String> lastClassicOffer=new HashMap<>();
    private final Map<UUID,Set<String>> classicQuickFavs=new HashMap<>();
    private final Map<Arena,Set<Entity>> arenaUtilities=new HashMap<>();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.SiegePulseCooldown siegePulse=new io.recodex.bedwars.platform.shop.ClassicMechanics.SiegePulseCooldown();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker bounties=new io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker();
    private final io.recodex.bedwars.platform.shop.AlmaEmy.TeamPing teamPings=new io.recodex.bedwars.platform.shop.AlmaEmy.TeamPing();
    private final io.recodex.bedwars.platform.shop.AlmaEmy.MatchAwardsTracker awardsTracker=new io.recodex.bedwars.platform.shop.AlmaEmy.MatchAwardsTracker();
    private final io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial spectatorSocial=new io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial();
    private final Map<UUID,UUID> spectatorTargets=new HashMap<>();
    private final Map<UUID,Long> recallCooldownMs=new HashMap<>();
    private final Map<UUID,Long> decoyCooldownMs=new HashMap<>();
    private final Map<UUID,Long> fallImmuneUntil=new HashMap<>();
    private final Set<String> firstBloodDone=new HashSet<>();
    private final Set<String> firstBedDone=new HashSet<>();
    private final Map<Arena.Cell,Integer> slimePadOwners=new HashMap<>();
    private final Map<Arena.Cell,ArmorStand> slimePadHolos=new HashMap<>();
    private final Set<Arena.Cell> bridgeAnchors=new HashSet<>();
    private final Map<String,Integer> teamBridgeAnchors=new HashMap<>();
    private static final class ActiveTrapWeb {
        final Arena arena; final int team; final List<Arena.Cell> cells; final long endMs;
        ActiveTrapWeb(Arena arena,int team,List<Arena.Cell> cells,long endMs){this.arena=arena;this.team=team;this.cells=cells;this.endMs=endMs;}
    }
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker trapWebTracker=new io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.DeathDropGuard deathDropGuard=new io.recodex.bedwars.platform.shop.ClassicMechanics.DeathDropGuard();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.EpicMessages epicMessages=new io.recodex.bedwars.platform.shop.ClassicMechanics.EpicMessages();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService teamPingService=new io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.ClutchPulseTracker clutchPulse=new io.recodex.bedwars.platform.shop.ClassicMechanics.ClutchPulseTracker();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.UnderdogBalancePolicy underdogBalance=new io.recodex.bedwars.platform.shop.ClassicMechanics.UnderdogBalancePolicy();
    private final io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService cameraService=new io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService();
    private final io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzState blitzState=new io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzState();
    private final Map<UUID,Location> cameraReturnLoc=new HashMap<>();
    private final ActionBarRouter actionBarRouter=new ActionBarRouter();
    private final TacticalEmyRules tacticalEmyRules=new TacticalEmyRules();
    private final java.util.Queue<Arena> worldResetQueue=new java.util.ArrayDeque<>();
    private boolean worldResetBusy=false;
    private final Map<UUID,Long> pulseCaptureStart=new HashMap<>();
    private final Set<String> pulseClaimed=new HashSet<>();
    private final Map<UUID,Long> activeRecallStart=new HashMap<>();
    private final Map<UUID,Integer> tacticalKills=new HashMap<>();
    private final Map<UUID,Integer> tacticalFinals=new HashMap<>();
    private final Map<String,BlitzMiniEvents.MiniEvent> blitzActiveMiniEvent=new HashMap<>();
    private final Blitz2Rules blitz2Rules=new Blitz2Rules();
    private final BlitzBank blitzBank=new BlitzBank();
    private final RadialRadiation radialRadiation=new RadialRadiation();
    private final BlitzMillionaire blitzMillionaire=new BlitzMillionaire();
    private final BedAdminGui bedAdminGui=new BedAdminGui();
    private final EconomyStatsGui economyStatsGui=new EconomyStatsGui();
    private final Map<String,Long> blitzMiniEventEndsMs=new HashMap<>();
    private final Map<String,BlitzMiniEvents.MiniEvent> blitzLastCommonEvent=new HashMap<>();
    private final Set<String> blitzNightGoldUsed=new HashSet<>();
    private final Set<String> blitzWindowTriggered=new HashSet<>();
    private static final Set<UUID> introActivePlayers=new HashSet<>();
    private final Set<String> introAlreadyPlayed=new HashSet<>();
    private final Set<UUID> victoryFireworkIds=new HashSet<>();
    private final Map<String,List<org.bukkit.scheduler.BukkitTask>> victoryTasks=new HashMap<>();
    private final Map<String,org.bukkit.scheduler.BukkitTask> activeIntroTasks=new HashMap<>();
    private org.bukkit.scoreboard.Scoreboard blankScoreboard=null;
    private final Map<UUID,org.bukkit.scoreboard.Scoreboard> savedIntroBoards=new HashMap<>();
    private final Set<UUID> activeLobbyPlayers=new HashSet<>();
    private final Set<UUID> hubHiddenPlayers=new HashSet<>();
    private final Set<UUID> hubMusicOff=new HashSet<>();
    private final Set<UUID> hubSnowOff=new HashSet<>();
    private final Set<String> drainingArenas=new HashSet<>();
    private final AdminArenaManager adminArenaManager=new AdminArenaManager();
    private final LobbyAnnouncer lobbyAnnouncer=new LobbyAnnouncer();
    private org.bukkit.scheduler.BukkitTask lobbyAnnouncerTask;
    private static final FractureEvents fractureEvents=new FractureEvents();
    private final FractureCards fractureCards=new FractureCards();
    private static final VoidGuard voidGuard=new VoidGuard();
    private static PassiveRiftCards passiveRiftCards=new PassiveRiftCards();
    private static final String RIFT_DECK_TITLE="\u00a7d\u2726 \u00a7lMazo de Cartas";
    private static final BlitzAbilityVote blitzAbilityVote=new BlitzAbilityVote();
    private static final class BlitzAbilityVoteMenu implements InventoryHolder {
        final Arena arena; final UUID owner; Inventory inv;
        BlitzAbilityVoteMenu(Arena arena,UUID owner){this.arena=arena;this.owner=owner;}
        @Override public Inventory getInventory(){return inv;}
    }
    private static BlitzChests blitzChests=new BlitzChests();
    private static final String BLITZ_CHESTS_TITLE="\u00a76\u2726 \u00a7lCajas Fuertes";
    private final Map<String,List<ArmorStand>> blitzChestHolos=new HashMap<>();
    private final Map<String,Integer> blitzChestOwners=new HashMap<>();
    private final Set<String> suddenDeathAnnounced=new HashSet<>();
    private final Set<String> grandFinalAnnounced=new HashSet<>();
    private final Map<String,String> tieBreakReason=new HashMap<>();
    private final EndgameAndTieBreak.OutsideZoneTracker outsideZoneTracker=new EndgameAndTieBreak.OutsideZoneTracker();
    private final Map<String,List<ArmorStand>> prelobbyHolos=new HashMap<>();
    private final Map<UUID,Long> parkourCooldownMs=new HashMap<>();
    private final NemesisAndEpicFeed nemesisFeed=new NemesisAndEpicFeed();
    private static VictoryAnimationRegistry victoryAnims=new VictoryAnimationRegistry();
    private final VaultActivitiesRules vaultRules=new VaultActivitiesRules();
    private final Map<String,List<Item>> vaultGoldItems=new HashMap<>();
    private final Map<String,List<Entity>> victoryTempEntities=new HashMap<>();
    private final Map<String,List<Item>> fractureShardItems=new HashMap<>();
    private final Random fractureRng=new Random();
    private final Map<UUID,Integer> adminGuiPage=new HashMap<>();
    private final Map<UUID,String> adminGuiFilter=new HashMap<>();
    private final Map<UUID,List<String>> adminGuiSlots=new HashMap<>();
    private int hubMusicStep=0;
    private final io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker golemCooldowns=new io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker(io.recodex.bedwars.platform.shop.AlmaEmy.GOLEM_COOLDOWN_MS);
    private final io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker silverfishCooldowns=new io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker(io.recodex.bedwars.platform.shop.AlmaEmy.SILVERFISH_COOLDOWN_MS);
    private final io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker slimePadCooldowns=new io.recodex.bedwars.platform.shop.AlmaEmy.CooldownTracker(io.recodex.bedwars.platform.shop.AlmaEmy.SLIMEPAD_COOLDOWN_MS);
    private final Map<String,ArmorStand> bedHolos=new HashMap<>();
    private final Map<String,Integer> bedDefenseCount=new HashMap<>();
    private final List<ActiveTrapWeb> activeTrapWebs=new ArrayList<>();
    private final Set<Arena.Cell> trapWebCells=new HashSet<>();
    private final Map<UUID,int[]> trapWebProjectiles=new HashMap<>(); // projectile UUID -> [team]
    private final Map<UUID,Arena> trapWebArenas=new HashMap<>();
    private org.bukkit.scheduler.BukkitTask trapWebTask;
    private void startTrapWebTask(){
        if(trapWebTask!=null)return;
        trapWebTask=getServer().getScheduler().runTaskTimer(this,()->{
            long now=System.currentTimeMillis();
            Iterator<ActiveTrapWeb> it=activeTrapWebs.iterator();
            Material webMat=resolveMat("COBWEB","WEB");
            Sound pop=resolveSound("ENTITY_ITEM_PICKUP","ITEM_PICKUP");
            while(it.hasNext()){
                ActiveTrapWeb tw=it.next();
                if(now>=tw.endMs||!tw.arena.published||tw.arena.world==null){
                    for(Arena.Cell cell:tw.cells){
                        Block b=cell.block(tw.arena.world);
                        if(b.getType()==webMat)b.setType(Material.AIR,false);
                        trapWebCells.remove(cell);
                    }
                    if(pop!=null&&!tw.cells.isEmpty()&&tw.arena.world!=null){
                        tw.arena.world.playSound(tw.cells.get(0).block(tw.arena.world).getLocation(),pop,0.4f,1.4f);
                    }
                    it.remove();
                }
            }
            if(activeTrapWebs.isEmpty()&&trapWebTask!=null){trapWebTask.cancel();trapWebTask=null;}
        },5L,5L);
    }
    private void clearArenaTrapWebs(Arena a){
        Material webMat=resolveMat("COBWEB","WEB");
        Iterator<ActiveTrapWeb> it=activeTrapWebs.iterator();
        while(it.hasNext()){
            ActiveTrapWeb tw=it.next();
            if(a==null||tw.arena==a){
                for(Arena.Cell cell:tw.cells){
                    if(tw.arena.world!=null){Block b=cell.block(tw.arena.world);if(b.getType()==webMat)b.setType(Material.AIR,false);}
                    trapWebCells.remove(cell);
                }
                it.remove();
            }
        }
        trapWebArenas.entrySet().removeIf(en->{if(a==null||en.getValue()==a){trapWebProjectiles.remove(en.getKey());return true;}return false;});
        if(activeTrapWebs.isEmpty()&&trapWebTask!=null){trapWebTask.cancel();trapWebTask=null;}
    }
    private boolean isProtectedTrapWebSpot(Arena a,Block b){
        if(a==null||b==null||b.getType()!=Material.AIR)return true;
        Arena.Cell cell=new Arena.Cell(b);
        if(a.bedSpace(cell)||isBoundChestBlock(a,b))return true;
        Location loc=b.getLocation();
        for(Location s:a.spawn)if(s!=null&&s.getWorld().equals(a.world)&&s.distanceSquared(loc)<=2.25)return true;
        for(Location g:a.generator)if(g!=null&&g.getWorld().equals(a.world)&&g.distanceSquared(loc)<=2.25)return true;
        if(a.diamonds!=null)for(Location d:a.diamonds)if(d!=null&&d.getWorld().equals(a.world)&&d.distanceSquared(loc)<=2.25)return true;
        for(Location an:a.anchor)if(an!=null&&an.getWorld().equals(a.world)&&an.distanceSquared(loc)<=2.25)return true;
        return false;
    }
    private void deployTrapWeb(Arena a,int team,Location impact){
        int cur=0;for(ActiveTrapWeb tw:activeTrapWebs)if(tw.arena==a&&tw.team==team)cur++;
        if(cur>=io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker.MAX_ACTIVE_PER_TEAM)return;
        Material webMat=resolveMat("COBWEB","WEB");
        List<Arena.Cell> placed=new ArrayList<>();
        Block base=impact.getBlock();
        for(int[] off:io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker.candidateOffsets()){
            if(placed.size()>=io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker.MAX_WEBS)break;
            Block nb=base.getRelative(off[0],off[1],off[2]);
            if(isProtectedTrapWebSpot(a,nb))continue;
            nb.setType(webMat,false);
            Arena.Cell cell=new Arena.Cell(nb);
            trapWebCells.add(cell);
            placed.add(cell);
        }
        if(!placed.isEmpty()){
            activeTrapWebs.add(new ActiveTrapWeb(a,team,placed,System.currentTimeMillis()+io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker.DURATION_MS));
            startTrapWebTask();
        }
    }
    private void triggerClutchPad(Player p,Arena a){
        Location base=p.getLocation();
        int placed=0;
        List<Arena.Cell> created=new ArrayList<>();
        int[] yOffsets={-1,0};
        for(int dy:yOffsets){
            for(int[] off:io.recodex.bedwars.platform.shop.ClassicMechanics.clutchPadOffsets()){
                Block b=base.getWorld().getBlockAt(base.getBlockX()+off[0],base.getBlockY()+off[1]+(dy+1),base.getBlockZ()+off[2]);
                if(!a.inside(b.getLocation())||b.getType()!=Material.AIR)continue;
                Arena.Cell cell=new Arena.Cell(b);
                if(a.bedSpace(cell))continue;
                b.setType(Material.GLASS,false);
                a.placed.add(cell);
                created.add(cell);
                placed++;
            }
            if(placed>0)break;
        }
        if(placed>0){
            org.bukkit.util.Vector vel=p.getVelocity();
            if(vel.getY()<0.0)p.setVelocity(new org.bukkit.util.Vector(vel.getX(),0.05,vel.getZ()));
            Sound glassPlace=resolveSound("BLOCK_GLASS_PLACE","STEP_GLASS");
            Sound glassBreak=resolveSound("BLOCK_GLASS_BREAK","GLASS");
            if(glassPlace!=null)p.playSound(base,glassPlace,0.85f,1.2f);
            getServer().getScheduler().runTaskLater(this,()->{
                if(a.world!=null&&glassBreak!=null)p.playSound(p.getLocation(),glassBreak,0.4f,1.6f);
            },50L);
            getServer().getScheduler().runTaskLater(this,()->{
                if(a.world==null)return;
                for(Arena.Cell cell:created){
                    Block bl=cell.block(a.world);
                    if(bl.getType()==Material.GLASS)bl.setType(Material.AIR,false);
                    a.placed.remove(cell);
                }
                if(glassBreak!=null)p.playSound(p.getLocation(),glassBreak,0.7f,1.0f);
            },70L);
        }
        MatchFeedback.action(p,ChatColor.AQUA+"\u2713 Cristal de Emergencia ("+placed+")");
    }
    private boolean tryPlaceSlimePad(Player p,Arena a,Block target){
        if(target==null||!a.inside(target.getLocation())||target.getType()!=Material.AIR)return false;
        Arena.Cell cell=new Arena.Cell(target);
        if(a.bedSpace(cell))return false;
        int team=a.match.member(p.getUniqueId()).team;
        String k=tKey(a,team);
        int cur=teamSlimePads.getOrDefault(k,0);
        if(!io.recodex.bedwars.platform.shop.AlmaEmy.canSpawnForTeam(cur,io.recodex.bedwars.platform.shop.AlmaEmy.MAX_SLIMEPAD_PER_TEAM)){
            MatchFeedback.action(p,ChatColor.RED+"\u2717 L\u00edmite Slime Pad ("+cur+"/2)");return false;
        }
        long spNow=System.currentTimeMillis();
        if(!slimePadCooldowns.allow(p.getUniqueId(),spNow)){
            MatchFeedback.action(p,"\u00a7eSlime Pad recargando ("+slimePadCooldowns.remainingSec(p.getUniqueId(),spNow)+"s)");return false;
        }
        target.setType(Material.SLIME_BLOCK,false);
        a.placed.add(cell);
        slimePadOwners.put(cell,team);
        teamSlimePads.put(k,cur+1);
        spawningPluginEntity=true;
        try{
            ArmorStand holo=spawnMemorialLine(target.getLocation().add(0.5,1.25,0.5),ChatColor.GREEN+""+ChatColor.BOLD+"\u25b2 SALTO");
            if(holo!=null)slimePadHolos.put(cell,holo);
        }finally{spawningPluginEntity=false;}
        getServer().getScheduler().runTaskLater(this,()->removeSlimePad(a,cell,k),io.recodex.bedwars.platform.shop.AlmaEmy.SLIMEPAD_TTL_SEC*20L);
        MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Slime Pad colocado (15s)");
        return true;
    }
    private void removeSlimePad(Arena a,Arena.Cell cell,String teamKey){
        Integer removed=slimePadOwners.remove(cell);
        ArmorStand holo=slimePadHolos.remove(cell);
        if(holo!=null&&holo.isValid())holo.remove();
        if(removed!=null){
            if(a.world!=null){Block b=cell.block(a.world);if(b.getType()==Material.SLIME_BLOCK)b.setType(Material.AIR,false);}
            a.placed.remove(cell);
            int now=teamSlimePads.getOrDefault(teamKey,1)-1;
            if(now<=0)teamSlimePads.remove(teamKey);else teamSlimePads.put(teamKey,now);
        }
    }
    private final Map<String,List<Entity>> teamAllies=new HashMap<>();
    private final Map<UUID,Integer> allyTeam=new HashMap<>();
    private final Set<UUID> invisHidden=new HashSet<>();
    private final Map<String,Integer> teamSlimePads=new HashMap<>();
    private final Map<UUID,Long> npcReactionMs=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.PrelobbyState> prelobbies=new HashMap<>();
    private final Map<String,List<Arena.Cell>> activePrelobbyCells=new HashMap<>();
    private final Map<UUID,Long> prelobbyRescueCooldownMs=new HashMap<>();
    private final FalloutIntroCamera falloutIntroCamera=new FalloutIntroCamera();
    private final Map<String,List<StudioBlueprint.BlockEntry>> prelobbyCache=new HashMap<>();
    private final Map<String,CustomIntroConfig> customIntroCache=new HashMap<>();
    private final BossBarService bossBarService=new BossBarService();
    private HallOfLegendsManager hallOfLegends;
    private final ZentexIsolation.ActionRateLimiter actionLimiter=new ZentexIsolation.ActionRateLimiter(ZentexIsolation.DEFAULT_RATE_LIMIT_MS);
    private boolean isStandaloneLobby(){return getConfig().getBoolean("standalone-lobby",false);}
    private boolean isDebug(){return getConfig().getBoolean("debug",false);}
    private boolean isUnloadIdleArenas(){return getConfig().getBoolean("unload-idle-arenas",true);}
    private boolean isBedWarsWorld(World w){
        if(w==null)return false;
        if(worlds.containsKey(w))return true;
        Set<String> names=new HashSet<>();
        for(World mw:worlds.keySet())if(mw!=null)names.add(mw.getName());
        return ZentexIsolation.isBedWarsWorld(w.getName(),names,getConfig().getStringList("allowed-worlds"));
    }
    private boolean isInBedWarsSession(Player p){
        return p!=null&&(arena(p)!=null||studioProRegistry.isEditing(p.getUniqueId()));
    }
    private static java.lang.reflect.Method bukkitGetEntity;
    static {
        try{bukkitGetEntity=Bukkit.class.getMethod("getEntity",UUID.class);}catch(Throwable ignored){bukkitGetEntity=null;}
    }
    private final Map<String,io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile> activeMatchMode=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile> activeMatchCombat=new HashMap<>();
    private final Map<UUID,String> lastPlayedArena=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme> teamShopTheme=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme> teamUpgradeTheme=new HashMap<>();
    private final Map<UUID,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme> playerShopThemePref=new HashMap<>();
    private final Map<UUID,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme> playerUpgradeThemePref=new HashMap<>();
    private io.recodex.bedwars.platform.shop.PrelobbyState prelobbyFor(Arena a){
        return prelobbies.computeIfAbsent(a.id,k->new io.recodex.bedwars.platform.shop.PrelobbyState(a.spawn.length,a.capacity));
    }
    private io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile effectiveMode(Arena a){
        io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile ov=a==null?null:activeMatchMode.get(a.id);
        return ov!=null?ov:classicProfile();
    }
    private io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile effectiveCombat(Arena a){
        io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile ov=a==null?null:activeMatchCombat.get(a.id);
        return ov!=null?ov:combatProfile();
    }
    private static int playerPingMs(Player p){
        if(p==null)return 0;
        try{return (Integer)p.getClass().getMethod("getPing").invoke(p);}catch(Throwable ignored){}
        try{Object h=p.getClass().getMethod("getHandle").invoke(p);return h.getClass().getField("ping").getInt(h);}catch(Throwable ignored){}
        return 0;
    }
    private static void setTabHeaderFooter(Player p,String header,String footer){
        if(p==null)return;
        try{p.getClass().getMethod("setPlayerListHeaderFooter",String.class,String.class).invoke(p,header,footer);}catch(Throwable ignored){}
    }
    private String serverIpDisplay(){
        String v=getConfig().getString("server-ip-display","");
        if(v==null||v.trim().isEmpty())v=yamlText("scoreboards.yml","server-ip","play.emy.lat");
        return (v==null||v.trim().isEmpty())?"play.emy.lat":v.trim();
    }
    private void updateBlitzTablist(Player p,Arena a,Match.Member m){
        if(p==null||a==null||m==null)return;
        String mapName=ExperienceService.prettyArenaName(a.id);
        int maxPlayers=a.capacity*a.spawn.length;
        int curPlayers=a.match.members().size();
        if(a.match.state()!=Match.State.LIVE){
            String header="\u00a76\u00a7lEMY \u00a78\u2022 \u00a7e\u00a7lBEDWARS\n\u00a7eBLITZ \u00b7 El Precio del Oro \u00a78| \u00a7f"+mapName+" \u00a77("+curPlayers+"/"+maxPlayers+")";
            String footer="\u00a77Tu Oro es tu vida \u2022 Protege tu Cama\n\u00a7e"+serverIpDisplay();
            setTabHeaderFooter(p,header,footer);
            return;
        }
        Blitz2Rules.Phase ph=Blitz2Rules.phaseAt(a.match.seconds());
        String header="\u00a76\u00a7lEMY \u00a78\u2022 \u00a7e\u00a7lBEDWARS\n"+BlitzMessages.phaseColor(ph)+BlitzMessages.phaseShort(ph)+" \u00a78| \u00a7fPozo: \u00a76"+blitzBank.pool()+" Oro";
        String footer="\u00a7fBajas: \u00a7a"+m.kills()+" \u00a78| \u00a7fTu Oro: \u00a7e"+m.credits()+"\n\u00a7e"+serverIpDisplay();
        setTabHeaderFooter(p,header,footer);
        String[] codes={"\u00a7c","\u00a79","\u00a7a","\u00a7e","\u00a7b","\u00a7f","\u00a7d","\u00a77"};
        String[] init={"R","A","V","Am","Aq","B","Rs","G"};
        String bounty=Blitz2Rules.hasBounty(m.credits(),0)?"\u00a76[\u2605] ":"";
        int ping=playerPingMs(p);
        String oroTxt=m.credits()==0?"\u00a74[QUIEBRA]":("\u00a7e"+m.credits());
        String listName=bounty+codes[Math.floorMod(m.team,8)]+init[Math.floorMod(m.team,8)]+" "+p.getName()+" \u00a78| "+oroTxt+" \u00a78"+ping+"ms";
        try{p.setPlayerListName(listName);}catch(Throwable ignored){}
    }
    private void updateClassicTablist(Player p,Arena a,Match.Member m){
        if(p==null||a==null||m==null)return;
        org.bukkit.configuration.file.YamlConfiguration ty=yaml("tab.yml");
        boolean respectExt=ty!=null&&ty.getBoolean("respect-external-tab",false);
        if(respectExt)return;
        String modeTag=effectiveMode(a).name();
        String mapName=ExperienceService.prettyArenaName(a.id);
        Map<String,String> tv=new HashMap<>();
        tv.put("arena",mapName);tv.put("mode",modeTag);tv.put("player",p.getName());
        tv.put("kills",String.valueOf(m.kills()));tv.put("beds",String.valueOf(m.bedsBroken()));
        tv.put("server_ip",serverIpDisplay());
        tv.put("event_name",a.mode==Match.Mode.BLITZ?io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzFlow.phaseAt(a.match.seconds()).display:"BedWars");
        tv.put("event_time",ExperienceService.formatTime(a.match.seconds()));
        List<String> hdrList=ty!=null?ty.getStringList("ingame.header"):Collections.emptyList();
        List<String> ftrList=ty!=null?ty.getStringList("ingame.footer"):Collections.emptyList();
        String header=hdrList.isEmpty()?"\u00a7b\u00a7lEMY \u00a7f\u00b7 \u00a73\u00a7lBEDWARS":String.join("\n",HudAndTabEngine.renderLines(hdrList,tv,null));
        String footer=ftrList.isEmpty()?"\u00a77"+mapName+" \u2022 "+modeTag+" \u00a78| \u00a7f"+serverIpDisplay():String.join("\n",HudAndTabEngine.renderLines(ftrList,tv,null));
        setTabHeaderFooter(p,header,footer);
        String[] codes={"\u00a7c","\u00a79","\u00a7a","\u00a7e","\u00a7b","\u00a7f","\u00a7d","\u00a77"};
        String[] init={"R","A","V","Am","Aq","B","Rs","G"};
        tv.put("team_color",codes[Math.floorMod(m.team,8)]);
        tv.put("team_initial",init[Math.floorMod(m.team,8)]);
        String fmt=ty!=null?ty.getString("formats.alive","{team_color}{team_initial} {player}"):"{team_color}{team_initial} {player}";
        String bounty=bounties.hasBounty(p.getUniqueId())?"\u00a76\u2605 ":"";
        int ping=playerPingMs(p);
        String listName=bounty+HudAndTabEngine.formatTabEntry(false,fmt,tv,p.getName())+" \u00a78"+ping+"ms";
        try{p.setPlayerListName(listName);}catch(Throwable ignored){}
    }
    private void clearTablist(Player p){
        if(p==null)return;
        setTabHeaderFooter(p,"","");
        try{p.setPlayerListName(p.getName());}catch(Throwable ignored){}
    }
    private void sendPostMatchButtons(Player p){
        try{
            Class<?> tcCls=Class.forName("net.md_5.bungee.api.chat.TextComponent");
            Class<?> ceCls=Class.forName("net.md_5.bungee.api.chat.ClickEvent");
            Class<?> actionCls=Class.forName("net.md_5.bungee.api.chat.ClickEvent$Action");
            Object runCmd=actionCls.getField("RUN_COMMAND").get(null);
            Object root=tcCls.getConstructor(String.class).newInstance(PREFIX);
            String[][] btns={
                    {"\u00a76\u00a7l[ \u00a1GG! ] ","/bed gg"},
                    {"\u00a7a\u00a7l[ Jugar de nuevo ] ","/bed replay"},
                    {"\u00a7b\u00a7l[ Revancha ]","/bed rematch"}
            };
            java.lang.reflect.Method addExtra=tcCls.getMethod("addExtra",Class.forName("net.md_5.bungee.api.chat.BaseComponent"));
            java.lang.reflect.Method setClick=tcCls.getMethod("setClickEvent",ceCls);
            for(String[] b:btns){
                Object part=tcCls.getConstructor(String.class).newInstance(b[0]);
                Object ce=ceCls.getConstructor(actionCls,String.class).newInstance(runCmd,b[1]);
                setClick.invoke(part,ce);
                addExtra.invoke(root,part);
            }
            Object spigot=p.getClass().getMethod("spigot").invoke(p);
            spigot.getClass().getMethod("sendMessage",Class.forName("net.md_5.bungee.api.chat.BaseComponent")).invoke(spigot,root);
        }catch(Throwable ignored){
            msg(p,ChatColor.GOLD+"[GG] /bed gg "+ChatColor.GRAY+"| "+ChatColor.GREEN+"[Jugar de nuevo] /bed replay "+ChatColor.GRAY+"| "+ChatColor.AQUA+"[Revancha] /bed rematch");
        }
    }
    private static final class TeamsMenu implements InventoryHolder {
        final Arena arena; final UUID owner; Inventory inv;
        TeamsMenu(Arena a,UUID id){arena=a;owner=id;}
        @Override public Inventory getInventory(){return inv;}
    }
    private static final class VotesMenu implements InventoryHolder {
        final Arena arena; final UUID owner; Inventory inv;
        VotesMenu(Arena a,UUID id){arena=a;owner=id;}
        @Override public Inventory getInventory(){return inv;}
    }
    private static final class TrackerMenu implements InventoryHolder {
        final Arena arena; final UUID owner; Inventory inv;
        final Map<Integer,UUID> targets=new HashMap<>();
        TrackerMenu(Arena a,UUID id){arena=a;owner=id;}
        @Override public Inventory getInventory(){return inv;}
    }
    private final Map<UUID,UUID> trackerTargets=new HashMap<>();
    private static boolean isPluginMenuHolder(InventoryHolder h){
        return h instanceof BlitzShopMenu||h instanceof BlitzUpgradesMenu||h instanceof BlitzBankMenu
                ||h instanceof SpectatorMenu||h instanceof StudioProMenu||h instanceof Shop
                ||h instanceof DraftMenu||h instanceof DefenseMenu||h instanceof UpgradesMenu
                ||h instanceof TeamsMenu||h instanceof VotesMenu||h instanceof TrackerMenu
                ||h instanceof Menu||h instanceof Wizard||h instanceof TemplateMenu;
    }
    private void openTrackerMenu(Player p,Arena a){
        if(p==null||a==null||!live(p,a))return;
        Match.Member me=a.match.member(p.getUniqueId());
        if(me==null)return;
        if(a.match.team(me.team).anchor()){
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.YELLOW+"\u26a0 Disponible cuando pierdas tu cama",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),2000L);
            return;
        }
        TrackerMenu menu=new TrackerMenu(a,p.getUniqueId());
        menu.inv=Bukkit.createInventory(menu,27,"\u00a78EMY \u00a77\u25b8 \u00a7b\u00a7lRASTREADOR");
        ItemStack border=glassPane(false);
        for(int i=0;i<27;i++)menu.inv.setItem(i,border);
        int slot=10;
        UUID currentTarget=trackerTargets.get(p.getUniqueId());
        for(Match.Member mm:a.match.members()){
            if(mm.team==me.team||!mm.active())continue;
            Player en=Bukkit.getPlayer(mm.id);
            if(en==null||!en.isOnline()||!en.getWorld().equals(a.world))continue;
            while(slot==17||slot==18)slot++;
            if(slot>=26)break;
            int dist=(int)Math.round(Math.sqrt(en.getLocation().distanceSquared(p.getLocation())));
            ItemStack icon=teamBlock(false,mm.team,1);
            ItemMeta im=icon.getItemMeta();
            if(im!=null){
                im.setDisplayName(teamColorCode(mm.team)+en.getName());
                im.setLore(Arrays.asList(
                        ChatColor.GRAY+"Equipo: "+teamColorCode(mm.team)+ExperienceService.teamName(mm.team),
                        ChatColor.GRAY+"Distancia: "+ChatColor.WHITE+dist+"m",
                        mm.id.equals(currentTarget)?ChatColor.GREEN+"\u2713 Rastreando actualmente":ChatColor.YELLOW+"Clic para rastrear"
                ));
                icon.setItemMeta(im);
            }
            menu.inv.setItem(slot,icon);
            menu.targets.put(slot,mm.id);
            slot++;
        }
        if(menu.targets.isEmpty()){
            menu.inv.setItem(13,item(Material.BARRIER,ChatColor.RED+"Sin enemigos activos","No hay jugadores rastreables"));
        }
        menu.inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar rastreador"));
        p.openInventory(menu.inv);
    }
    private void applyTacticalYamlOverrides(){
        tacticalEmyRules.clearRuleOverrides();
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get("shops/classic.yml");
        if(y==null)return;
        for(TacticalEmyRules.TacticalItem ti:TacticalEmyRules.TacticalItem.values()){
            String base="tactical."+ti.shopId+".";
            if(y.contains(base+"max-per-match")||y.contains(base+"shop-cooldown-seconds")){
                int max=y.getInt(base+"max-per-match",ti.maxPerMatch);
                long cdMs=Math.max(0L,y.getLong(base+"shop-cooldown-seconds",ti.cooldownMs/1000L))*1000L;
                tacticalEmyRules.setRuleOverride(ti,max,cdMs);
            }
        }
    }
    private void openTeamsMenu(Player p,Arena a){
        if(a==null||(a.match.state()!=Match.State.WAITING&&a.match.state()!=Match.State.COUNTDOWN))return;
        io.recodex.bedwars.platform.shop.PrelobbyState pre=prelobbyFor(a);
        TeamsMenu menu=new TeamsMenu(a,p.getUniqueId());
        menu.inv=Bukkit.createInventory(menu,27,io.recodex.bedwars.platform.shop.PrelobbyState.TEAMS_TITLE);
        ItemStack border=glassPane(false);
        for(int i=0;i<27;i++)menu.inv.setItem(i,border);
        int tc=a.spawn.length;
        int start=Math.max(10,13-tc/2);
        Integer mine=pre.selectedTeam(p.getUniqueId());
        for(int t=0;t<tc&&start+t<=16;t++){
            List<UUID> mem=pre.membersOf(t);
            ItemStack icon=teamBlock(false,t,Math.max(1,mem.size()));
            ItemMeta meta=icon.getItemMeta();
            if(meta!=null){
                meta.setDisplayName(ChatColor.AQUA+ExperienceService.teamName(t)+" ("+mem.size()+"/"+a.capacity+")");
                List<String> lore=new ArrayList<>();
                int shown=0;
                for(UUID uid:mem){
                    if(shown>=4)break;
                    OfflinePlayer op=Bukkit.getOfflinePlayer(uid);
                    lore.add(ChatColor.GRAY+"- "+(op!=null&&op.getName()!=null?op.getName():"?"));
                    shown++;
                }
                if(mine!=null&&mine==t)lore.add(ChatColor.GREEN+"\u2713 Tu equipo");
                else if(mem.size()>=a.capacity)lore.add(ChatColor.RED+"\u2717 Equipo lleno");
                else lore.add(ChatColor.GREEN+"\u25b8 Clic para unirte");
                meta.setLore(lore);
                try{meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);}catch(Throwable ignored){}
                icon.setItemMeta(meta);
            }
            menu.inv.setItem(start+t,icon);
        }
        menu.inv.setItem(22,item(Material.COMPASS,ChatColor.GRAY+"Equipo Aleatorio",mine==null?ChatColor.GREEN+"\u2713 Seleccionado":ChatColor.GRAY+"Balanceo autom\u00e1tico"));
        p.openInventory(menu.inv);
    }
    private final Map<String,io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace> activeMatchPace=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.PrelobbyState.FragileBridges> activeMatchFragile=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere> activeMatchAtmosphere=new HashMap<>();
    private final Map<String,Long> nativeArenaTime=new HashMap<>();
    private final Map<String,Boolean> nativeArenaStorm=new HashMap<>();
    private final FragileBridgeTracker fragileBridges=new FragileBridgeTracker();
    private org.bukkit.scheduler.BukkitTask fragileTask;
    private void applyVisualAtmosphere(Arena a,io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere atm){
        if(a==null||a.world==null)return;
        if(!nativeArenaTime.containsKey(a.id))nativeArenaTime.put(a.id,a.world.getTime());
        if(!nativeArenaStorm.containsKey(a.id))nativeArenaStorm.put(a.id,a.world.hasStorm());
        io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere target=atm==null?io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.MAP_DEFAULT:atm;
        try{java.lang.reflect.Method gr=a.world.getClass().getMethod("setGameRuleValue",String.class,String.class);gr.invoke(a.world,"doDaylightCycle","false");gr.invoke(a.world,"doWeatherCycle","false");}catch(Throwable ignored){}
        if(target==io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.MAP_DEFAULT){
            restoreVisualAtmosphere(a);
            return;
        }
        if(target.timeTick>=0L)a.world.setTime(target.timeTick);
        a.world.setStorm(target.storm);
        a.world.setThundering(false);
    }
    private void restoreVisualAtmosphere(Arena a){
        if(a==null||a.world==null)return;
        Long nt=nativeArenaTime.remove(a.id);
        Boolean ns=nativeArenaStorm.remove(a.id);
        if(nt!=null)try{a.world.setTime(nt);}catch(Throwable ignored){}
        if(ns!=null)try{a.world.setStorm(ns);}catch(Throwable ignored){}
        try{a.world.setThundering(false);}catch(Throwable ignored){}
        for(Player pl:a.world.getPlayers()){
            try{pl.resetPlayerTime();}catch(Throwable ignored){}
            try{pl.resetPlayerWeather();}catch(Throwable ignored){}
        }
    }
    private boolean isFragileExcludedSpot(Arena a,Block b){
        if(a==null||b==null)return true;
        int bx=b.getX(),by=b.getY(),bz=b.getZ();
        for(int i=0;i<a.anchor.length;i++){
            Location an=a.anchor[i];
            if(an!=null&&FragileBridgeTracker.isWithinRadius(bx,by,bz,an.getX(),an.getY(),an.getZ(),FragileBridgeTracker.BED_EXCLUDE_RADIUS))return true;
            if(a.beds!=null&&i<a.beds.length&&a.beds[i]!=null){
                ClassicBed cb=a.beds[i];
                if(cb.head!=null&&FragileBridgeTracker.isWithinRadius(bx,by,bz,cb.head.getX()+0.5,cb.head.getY()+0.5,cb.head.getZ()+0.5,FragileBridgeTracker.BED_EXCLUDE_RADIUS))return true;
                if(cb.foot!=null&&FragileBridgeTracker.isWithinRadius(bx,by,bz,cb.foot.getX()+0.5,cb.foot.getY()+0.5,cb.foot.getZ()+0.5,FragileBridgeTracker.BED_EXCLUDE_RADIUS))return true;
            }
            if(a.generator!=null&&i<a.generator.length&&a.generator[i]!=null){
                Location g=a.generator[i];
                if(FragileBridgeTracker.isWithinRadius(bx,by,bz,g.getX(),g.getY(),g.getZ(),FragileBridgeTracker.GEN_EXCLUDE_RADIUS))return true;
            }
            if(a.diamonds!=null&&i<a.diamonds.length&&a.diamonds[i]!=null){
                Location d=a.diamonds[i];
                if(FragileBridgeTracker.isWithinRadius(bx,by,bz,d.getX(),d.getY(),d.getZ(),FragileBridgeTracker.GEN_EXCLUDE_RADIUS))return true;
            }
        }
        for(Location em:a.getEmeralds()){
            if(em!=null&&FragileBridgeTracker.isWithinRadius(bx,by,bz,em.getX(),em.getY(),em.getZ(),FragileBridgeTracker.GEN_EXCLUDE_RADIUS))return true;
        }
        return false;
    }
    private void startFragileTask(){
        if(fragileTask!=null)return;
        fragileTask=getServer().getScheduler().runTaskTimer(this,()->{
            long nowMs=System.currentTimeMillis();
            for(String aid:fragileBridges.activeArenas()){
                Arena fa=arenas.get(aid);
                if(fa==null||fa.world==null||fa.match.state()!=Match.State.LIVE){fragileBridges.clearArena(aid);continue;}
                Sound crack=resolveSound("BLOCK_WOOD_BREAK","STEP_WOOD");
                for(FragileBridgeTracker.BlockEntry w:fragileBridges.pollWarnings(aid,nowMs)){
                    Location wl=new Location(fa.world,w.x+0.5,w.y+0.5,w.z+0.5);
                    if(!fa.world.isChunkLoaded(w.x>>4,w.z>>4))continue;
                    try{fa.world.playEffect(wl,Effect.SMOKE,4);}catch(Throwable ignored){}
                    if(crack!=null)try{fa.world.playSound(wl,crack,0.35f,1.4f);}catch(Throwable ignored){}
                }
                for(FragileBridgeTracker.BlockEntry ex:fragileBridges.pollExpired(aid,nowMs)){
                    if(!fa.world.isChunkLoaded(ex.x>>4,ex.z>>4))continue;
                    Block bl=fa.world.getBlockAt(ex.x,ex.y,ex.z);
                    if(!FragileBridgeTracker.isExcludedMaterial(bl.getType().name())){
                        bl.setType(Material.AIR,false);
                        fa.placed.remove(new Arena.Cell(bl));
                        if(crack!=null)try{fa.world.playSound(new Location(fa.world,ex.x+0.5,ex.y+0.5,ex.z+0.5),crack,0.45f,0.9f);}catch(Throwable ignored){}
                    }
                }
            }
            if(fragileBridges.isEmpty()&&fragileTask!=null){fragileTask.cancel();fragileTask=null;}
        },10L,10L);
    }
    private void openVotesMenu(Player p,Arena a){
        if(a==null||(a.match.state()!=Match.State.WAITING&&a.match.state()!=Match.State.COUNTDOWN))return;
        io.recodex.bedwars.platform.shop.PrelobbyState pre=prelobbyFor(a);
        boolean isBlitz=a.mode==Match.Mode.BLITZ;
        int size=isBlitz?36:27;
        VotesMenu menu=new VotesMenu(a,p.getUniqueId());
        menu.inv=Bukkit.createInventory(menu,size,io.recodex.bedwars.platform.shop.PrelobbyState.VOTES_TITLE);
        ItemStack border=glassPane(false);
        for(int i=0;i<size;i++)menu.inv.setItem(i,border);
        // Row 0: Horario (Día, Atardecer, Noche)
        io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere myAtm=pre.atmosphereVoteOf(p.getUniqueId());
        int aDay=pre.countAtmosphere(io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.DAY);
        int aSun=pre.countAtmosphere(io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.SUNSET);
        int aNgt=pre.countAtmosphere(io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.NIGHT);
        int tA=Math.max(1,aDay+aSun+aNgt);
        menu.inv.setItem(1,item(Studio.material("CLOCK","WATCH"),ChatColor.YELLOW+""+ChatColor.BOLD+"Horario","\u00a77Elige la luz visual de la partida"));
        menu.inv.setItem(3,item(Material.GLOWSTONE,ChatColor.YELLOW+"D\u00eda","Hora fija 6000",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(aDay,tA,5)+" "+aDay+" votos",myAtm==io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.DAY?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar"));
        menu.inv.setItem(4,item(Studio.material("ORANGE_TERRACOTTA","STAINED_CLAY"),ChatColor.GOLD+"Atardecer","Hora fija 12500",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(aSun,tA,5)+" "+aSun+" votos",myAtm==io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.SUNSET?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar"));
        menu.inv.setItem(5,item(Material.OBSIDIAN,ChatColor.DARK_PURPLE+"Noche","Hora fija 18000",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(aNgt,tA,5)+" "+aNgt+" votos",myAtm==io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.NIGHT?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar"));
        // Row 1: Modificador (Normal, Doble Generador, Eventos Rápidos)
        io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier myMod=pre.modifierVoteOf(p.getUniqueId());
        int mN=pre.countModifier(io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.NORMAL);
        int mD=pre.countModifier(io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.DOUBLE_GEN);
        int mF=pre.countModifier(io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.FAST_EVENTS);
        int tM=Math.max(1,mN+mD+mF);
        menu.inv.setItem(10,item(Material.NETHER_STAR,ChatColor.AQUA+""+ChatColor.BOLD+"Modificador","\u00a77Ajusta el ritmo de la partida"));
        menu.inv.setItem(12,item(Material.IRON_INGOT,ChatColor.GREEN+"Normal","Generadores y eventos est\u00e1ndar",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(mN,tM,5)+" "+mN+" votos",myMod==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.NORMAL?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar (default)"));
        menu.inv.setItem(13,item(Material.EMERALD,ChatColor.GOLD+"Doble Generador","Generadores a velocidad x2",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(mD,tM,5)+" "+mD+" votos",myMod==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.DOUBLE_GEN?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar"));
        menu.inv.setItem(14,item(Material.REDSTONE,ChatColor.LIGHT_PURPLE+"Eventos R\u00e1pidos","Eventos de mapa m\u00e1s frecuentes",io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(mF,tM,5)+" "+mF+" votos",myMod==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.FAST_EVENTS?ChatColor.GREEN+"\u2713 Tu voto":ChatColor.GRAY+"Clic para votar"));
        // Row 2 (BLITZ only): Habilidades BLITZ (votación real)
        if(isBlitz){
            BlitzAbilityVote.Ability myAb=blitzAbilityVote.voteOf(a.id,p.getUniqueId());
            menu.inv.setItem(19,item(Material.NETHER_STAR,ChatColor.GOLD+""+ChatColor.BOLD+"Habilidad BLITZ","\u00a77Vota la habilidad de la partida"));
            menu.inv.setItem(22,item(Material.BLAZE_POWDER,ChatColor.GOLD+""+ChatColor.BOLD+"Abrir Votaci\u00f3n de Habilidades",
                "\u00a776 habilidades disponibles en vivo",
                "\u00a77Tu voto actual: \u00a7e"+(myAb==null?"Sin votar":myAb.displayName),
                "\u00a7a\u25b8 Clic para abrir (o usa /bed vote)"));
            menu.inv.setItem(31,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar votaciones"));
        }else{
            menu.inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar votaciones"));
        }
        p.openInventory(menu.inv);
    }
    private io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile combatProfile(){
        String raw=getConfig().getString("classic.combat-profile","FAST");
        return "TACTICAL".equalsIgnoreCase(raw)?io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile.TACTICAL:io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile.FAST;
    }
    private static final String[] YAML_RESOURCES={
        "pvp.yml","messages.yml","sounds.yml","beds.yml","npcs.yml",
        "prelobby.yml","cameras.yml","scoreboards.yml","tab.yml","cosmetics.yml","bossbar.yml",
        "shops/classic.yml","shops/blitz.yml","shops/fracture.yml",
        "upgrades/classic.yml","upgrades/blitz.yml","upgrades/fracture.yml",
        "events/classic.yml","events/blitz.yml","events/fracture.yml"
    };
    private final PartyService partyService=new PartyService();
    private final RejoinAndSpectatorService rejoinService=new RejoinAndSpectatorService();
    private final StatsRepository statsRepo=new StatsRepository();
    private final DeltaRollbackService deltaRollback=new DeltaRollbackService();
    private final Map<String,org.bukkit.configuration.file.YamlConfiguration> yamlStore=new HashMap<>();
    private org.bukkit.configuration.file.YamlConfiguration yaml(String rel){return yamlStore.get(rel);}
    private String yamlText(String rel,String path,String fallback){
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get(rel);
        if(y==null||!y.contains(path))return fallback;
        String v=y.getString(path,fallback);
        return v==null?fallback:HudAndTabEngine.colorize(v);
    }
    private String yamlSound(String cueKey,String fallback){
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get("sounds.yml");
        if(y==null)return fallback;
        return y.getString("cues."+cueKey,fallback);
    }
    private String yamlBedColor(int team){
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get("beds.yml");
        String def=BedMaterialAdapter.defaultColorForTeam(team);
        if(y==null)return def;
        return BedMaterialAdapter.normalizeColor(y.getString("team-colors."+team,def));
    }
    private int yamlShopPrice(String modeKey,String offerId,int defaultCost){
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get("shops/"+modeKey+".yml");
        if(y!=null&&y.contains("items."+offerId+".cost"))return Math.max(1,y.getInt("items."+offerId+".cost",defaultCost));
        org.bukkit.configuration.file.YamlConfiguration def=yamlStore.get("shops/classic.yml");
        if(def!=null&&def.contains("items."+offerId+".cost"))return Math.max(1,def.getInt("items."+offerId+".cost",defaultCost));
        return defaultCost;
    }
    private void saveStatsAsync(UUID id){
        if(id==null)return;
        final StatsRepository.Record rec=statsRepo.getOrCreate(id);
        final int w=rec.wins,gp=rec.gamesPlayed,k=rec.kills,fk=rec.finalKills,bb=rec.bedsBroken,cs=rec.currentStreak,bs=rec.bestStreak;
        final File out=new File(getDataFolder(),"stats.yml");
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            try{
                org.bukkit.configuration.file.YamlConfiguration sy=out.exists()?org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(out):new org.bukkit.configuration.file.YamlConfiguration();
                String base="players."+id+".";
                sy.set(base+"wins",w);sy.set(base+"games_played",gp);sy.set(base+"kills",k);
                sy.set(base+"final_kills",fk);sy.set(base+"beds_broken",bb);
                sy.set(base+"current_streak",cs);sy.set(base+"best_streak",bs);
                sy.save(out);
            }catch(Throwable ignored){}
        });
    }
    private org.bukkit.configuration.file.YamlConfiguration pvpConfig;
    private void saveAllDefaultYamls(){
        for(String rel:YAML_RESOURCES){
            File f=new File(getDataFolder(),rel);
            if(!f.exists()){
                try{
                    File parent=f.getParentFile();
                    if(parent!=null&&!parent.exists())parent.mkdirs();
                    saveResource(rel,false);
                }catch(Throwable ignored){}
            }
        }
    }
    private void loadPvpConfig(){
        saveAllDefaultYamls();
        yamlStore.clear();
        for(String rel:YAML_RESOURCES){
            File f=new File(getDataFolder(),rel);
            if(f.exists())yamlStore.put(rel,org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(f));
        }
        pvpConfig=yamlStore.get("pvp.yml");
        applyTacticalYamlOverrides();
        applyBossBarYaml();
    }
    private void applyBossBarYaml(){
        bossBarService.resetDefaults();
        org.bukkit.configuration.file.YamlConfiguration y=yamlStore.get("bossbar.yml");
        if(y==null)return;
        bossBarService.setGlobalEnabled(y.getBoolean("enabled",true));
        for(BossBarService.Section sec:BossBarService.Section.values()){
            String k=sec.name().toLowerCase(Locale.ROOT);
            BossBarService.SectionConfig def=bossBarService.configFor(sec);
            if(!y.isConfigurationSection(k))continue;
            boolean en=y.getBoolean(k+".enabled",def.enabled);
            BossBarService.Color col=BossBarService.Color.parseSafe(y.getString(k+".color",def.color.name()),def.color);
            String pulseRaw=y.getString(k+".pulse-color",def.pulseColor==null?null:def.pulseColor.name());
            BossBarService.Color pulse=(pulseRaw==null||pulseRaw.trim().isEmpty())?null:BossBarService.Color.parseSafe(pulseRaw,def.pulseColor);
            BossBarService.Style sty=BossBarService.Style.parseSafe(y.getString(k+".style",def.style.name()),def.style);
            double prog=y.getDouble(k+".progress",def.progress);
            long durMs=Math.max(1L,y.getLong(k+".duration-seconds",def.durationMs/1000L))*1000L;
            long frameMs=Math.max(1L,y.getLong(k+".frame-interval-seconds",def.frameIntervalMs/1000L))*1000L;
            String title=y.getString(k+".title",def.title);
            List<String> frames=y.isList(k+".frames")?y.getStringList(k+".frames"):def.frames;
            if(frames!=null&&frames.isEmpty())frames=def.frames;
            bossBarService.setSectionConfig(sec,new BossBarService.SectionConfig(en,col,pulse,sty,prog,durMs,frameMs,title,frames));
        }
    }
    private io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile currentPvpProfile(){
        String presetName=pvpConfig!=null?pvpConfig.getString("preset",getConfig().getString("pvp.preset","bedwars_classic")):getConfig().getString("pvp.preset","bedwars_classic");
        io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile def=
                io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.preset(presetName);
        if(pvpConfig!=null){
            return new io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile(
                    def.name,
                    pvpConfig.getDouble("horizontal",def.horizontal),
                    pvpConfig.getDouble("vertical",def.vertical),
                    pvpConfig.getDouble("vertical-limit",def.verticalLimit),
                    pvpConfig.getDouble("extra-horizontal",def.extraHorizontal),
                    pvpConfig.getDouble("extra-vertical",def.extraVertical),
                    pvpConfig.getDouble("friction",def.friction),
                    pvpConfig.getInt("no-damage-ticks",def.noDamageTicks),
                    pvpConfig.getDouble("attack-speed",def.attackSpeed));
        }
        return new io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile(
                def.name,
                getConfig().getDouble("pvp.horizontal",def.horizontal),
                getConfig().getDouble("pvp.vertical",def.vertical),
                getConfig().getDouble("pvp.vertical-limit",def.verticalLimit),
                getConfig().getDouble("pvp.extra-horizontal",def.extraHorizontal),
                getConfig().getDouble("pvp.extra-vertical",def.extraVertical),
                getConfig().getDouble("pvp.friction",def.friction),
                getConfig().getInt("pvp.no-damage-ticks",def.noDamageTicks),
                getConfig().getDouble("pvp.attack-speed",def.attackSpeed));
    }
    private void applyPvpProfileToLivePlayers(){
        double spd=currentPvpProfile().attackSpeed;
        for(Arena ar:arenas.values()){
            if(ar.match.state()!=Match.State.LIVE)continue;
            for(Match.Member m:ar.match.members()){
                if(!m.active())continue;
                Player pl=Bukkit.getPlayer(m.id);
                if(pl!=null&&pl.isOnline())applyAttackSpeed(pl,spd);
            }
        }
    }
    private void applyAttackSpeed(Player p,double value){
        if(p==null)return;
        try{
            Class<?> attrCls=Class.forName("org.bukkit.attribute.Attribute");
            Object attr=null;
            for(String name:new String[]{"ATTACK_SPEED","GENERIC_ATTACK_SPEED"}){
                try{attr=attrCls.getField(name).get(null);break;}catch(Throwable ignored){}
            }
            if(attr==null)return;
            Object inst=p.getClass().getMethod("getAttribute",attrCls).invoke(p,attr);
            if(inst!=null)inst.getClass().getMethod("setBaseValue",double.class).invoke(inst,value);
        }catch(Throwable ignored){}
    }
    private void restoreAttackSpeed(Player p){applyAttackSpeed(p,4.0);}
    private final Map<UUID,Long> genNoBuildWarnUntil=new HashMap<>();
    private final Map<UUID,Long> lastBlitzRespawnMsgMs=new HashMap<>();
    private final Map<String,io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzPhase> lastBlitzPhase=new HashMap<>();
    private final Map<String,Blitz2Rules.Phase> lastBlitz2Phase=new HashMap<>();
    private final Set<String> blitzDrainAnnounced=new HashSet<>();
    private final Map<String,Integer> blitzTipIndex=new HashMap<>();
    private final Map<String,String> blitzBankLastText=new HashMap<>();
    private final Map<String,Long> blitzBankLastUntil=new HashMap<>();
    private final Map<UUID,Long> blitzNexusWarnUntil=new HashMap<>();
    private boolean isInsideGeneratorNoBuild(Arena a,Block b){
        if(a==null||b==null||!getConfig().getBoolean("protection.generator-no-build.enabled",true))return false;
        int radius=Math.max(0,getConfig().getInt("protection.generator-no-build.radius",io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.DEFAULT_RADIUS));
        int height=Math.max(0,getConfig().getInt("protection.generator-no-build.height",io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.DEFAULT_HEIGHT));
        int bx=b.getX(),by=b.getY(),bz=b.getZ();
        if(a.generator!=null)for(Location gl:a.generator)if(gl!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.isInside(bx,by,bz,gl.getBlockX(),gl.getBlockY(),gl.getBlockZ(),radius,height))return true;
        if(a.diamonds!=null)for(Location gl:a.diamonds)if(gl!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.isInside(bx,by,bz,gl.getBlockX(),gl.getBlockY(),gl.getBlockZ(),radius,height))return true;
        if(a.relay!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.isInside(bx,by,bz,a.relay.getBlockX(),a.relay.getBlockY(),a.relay.getBlockZ(),radius,height))return true;
        return false;
    }
    private void warnGeneratorNoBuild(Player p){
        if(p==null)return;
        long now=System.currentTimeMillis();
        Long until=genNoBuildWarnUntil.get(p.getUniqueId());
        if(until!=null&&now<until)return;
        genNoBuildWarnUntil.put(p.getUniqueId(),now+io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.WARNING_COOLDOWN_MS);
        MatchFeedback.action(p,yamlText("messages.yml","actionbars.generator-no-build",io.recodex.bedwars.platform.shop.ClassicMechanics.GeneratorNoBuild.WARNING_TEXT));
    }
    private final Map<UUID,io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel> recalls=new HashMap<>();
    private org.bukkit.scheduler.BukkitTask recallTask;
    private static final class ActiveTnt {
        final Arena arena; final TNTPrimed tnt; final ArmorStand label; final Player source; final long spawnTick;
        ActiveTnt(Arena arena,TNTPrimed tnt,ArmorStand label,Player source,long spawnTick){this.arena=arena;this.tnt=tnt;this.label=label;this.source=source;this.spawnTick=spawnTick;}
    }
    private final List<ActiveTnt> activeTnts=new ArrayList<>();
    private org.bukkit.scheduler.BukkitTask tntTask;
    private io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile classicProfile(){
        String raw=getConfig().getString("classic.profile","PLUS");
        return "PURO".equalsIgnoreCase(raw)?io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile.PURO:io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile.PLUS;
    }
    private boolean classicPlus(){return classicProfile()==io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicProfile.PLUS;}
    private final Set<UUID> internal=new HashSet<>();
    private final Map<UUID,Hud> huds=new HashMap<>();
    private final Map<UUID,StudioTour> studioTours=new HashMap<>();
    private org.bukkit.scheduler.BukkitTask tourTask;
    private File arenaDir;
    private Sessions sessions;
    private DraftPresenter nativeDraft;
    private Results results;
    private int maxArenas,maxPlaced;
    private long ticks;
    private final Map<Arena,Iterator<Arena.Cell>> resets=new LinkedHashMap<>();
    private org.bukkit.scheduler.BukkitTask resetTask;
    private io.recodex.bedwars.platform.studio.EditorSession.Registry studioSessions;
    private io.recodex.bedwars.platform.studio.StudioCommandRouter studioRouter;
    private StudioTemplates studioTemplates;
    private final io.recodex.bedwars.platform.studio.StudioSession.Registry studioProRegistry=new io.recodex.bedwars.platform.studio.StudioSession.Registry();
    private final Map<String,io.recodex.bedwars.platform.studio.StudioArenaState> studioProStates=new HashMap<>();
    private final Map<UUID,Inventory> studioMatchEnderChests=new HashMap<>();
    private final Map<String,Inventory> studioMatchTeamChests=new HashMap<>();
    private File studioImportsDir;
    private File studioTemplatesDir;
    private org.bukkit.scheduler.BukkitTask studioPreviewTask;
    private final Map<UUID,io.recodex.bedwars.platform.audio.SoundDirector> soundDirectors=new HashMap<>();
    private final ExperienceService experience=new ExperienceService();
    private LobbyNpc lobbyNpcs;
    private VisualProfile visualProfile=VisualProfile.FULL;
    private io.recodex.bedwars.platform.audio.SoundDirector.Profile soundProfile=io.recodex.bedwars.platform.audio.SoundDirector.Profile.NORMAL;
    private final Map<UUID,VisualProfile> playerVisual=new HashMap<>();
    private final Map<UUID,io.recodex.bedwars.platform.audio.SoundDirector.Profile> playerSound=new HashMap<>();
    private final Map<UUID,Long> menuActions=new HashMap<>();
    private io.recodex.bedwars.platform.hud.PreferenceStore preferences;
    private PermissionService permissions;
    private float soundVolume=1.0f;
    private static final java.lang.reflect.Method INTERACTABLE=interactableMethod();
    private static java.lang.reflect.Method interactableMethod(){
        try{return Material.class.getMethod("isInteractable");}catch(NoSuchMethodException e){return null;}
    }
    private static boolean passiveSupport(Material material){
        if(INTERACTABLE!=null){
            try{return material.isSolid()&&!Boolean.TRUE.equals(INTERACTABLE.invoke(material));}
            catch(ReflectiveOperationException e){return false;}
        }
        String name=material.name();
        return Arrays.asList("STONE","SANDSTONE","QUARTZ_BLOCK","GLOWSTONE","PRISMARINE","SEA_LANTERN","SMOOTH_BRICK","WOOL").contains(name);
    }
    private final Incursions incursions=new Incursions();
    private long abilityTick;
    private boolean modernRegenInput;
    private static final int CLASSIC_RECONNECT_SECONDS=io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicEndgame.REJOIN_SECONDS;
    private static final int COMBAT_RECONNECT_LOCK_SECONDS=8;
    private static final String PREFIX=io.recodex.bedwars.platform.shop.ClassicMechanics.EpicMessages.PREFIX_SYSTEM;
    @Override public void onEnable(){
        saveDefaultConfig();ExperienceService.setServerIp(serverIpDisplay());loadPvpConfig();loadBedAdminConfig();nativeDraft=new FloodgatePresenter(this);maxArenas=Math.max(1,Math.min(64,getConfig().getInt("max-arenas",16)));maxPlaced=Math.max(100,Math.min(40000,getConfig().getInt("max-placed-blocks",10000)));
        try{visualProfile=VisualProfile.valueOf(getConfig().getString("experience.visual-profile","FULL").toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException invalid){getLogger().warning("Invalid visual profile; using FULL");}
        try{soundProfile=io.recodex.bedwars.platform.audio.SoundDirector.Profile.valueOf(getConfig().getString("experience.sound-profile","NORMAL").toUpperCase(Locale.ROOT));}
        catch(IllegalArgumentException invalid){getLogger().warning("Invalid sound profile; using NORMAL");}
        soundVolume=(float)Math.max(0,Math.min(1,getConfig().getDouble("experience.sound-volume",1)));
        incursions.configure(getConfig().getInt("incursion-global-limit",24));
        arenaDir=new File(getDataFolder(),"arenas");arenaDir.mkdirs();sessions=new Sessions(new File(getDataFolder(),"sessions"));
        preferences=new io.recodex.bedwars.platform.hud.PreferenceStore(new File(getDataFolder(),"preferences"));
        permissions=new PermissionService(new File(getDataFolder(),"native-permissions.properties"));
        studioSessions=new io.recodex.bedwars.platform.studio.EditorSession.Registry();
        studioImportsDir=new File(getDataFolder(),"imports");
        studioTemplatesDir=new File(getDataFolder(),"templates");
        try{
            io.recodex.bedwars.platform.studio.MapImporter.ensureImportsDir(studioImportsDir.toPath());
            java.nio.file.Files.createDirectories(studioTemplatesDir.toPath());
        }catch(IOException e){getLogger().warning("No se pudo crear imports/templates: "+e.getMessage());}
        try{
            io.recodex.bedwars.platform.studio.TemplateRepository templates=new io.recodex.bedwars.platform.studio.TemplateRepository(studioTemplatesDir.toPath());
            studioRouter=new io.recodex.bedwars.platform.studio.StudioCommandRouter(studioSessions,templates);
            studioTemplates=new StudioTemplates(templates);
        }catch(IOException e){getLogger().warning("Studio 2.0 desactivado: "+e.getMessage());}
        lobbyNpcs=new LobbyNpc(new File(getDataFolder(),"lobby-npcs.properties"));lobbyNpcs.restoreMissing();
        try{results=new Results(new File(getDataFolder(),"results.tsv"));}catch(IOException e){getLogger().warning("Resultados desactivados: "+e.getMessage());}
        File[] fs=arenaDir.listFiles((d,n)->n.endsWith(".yml"));
        if(fs!=null)for(File f:fs){
            String id=f.getName().substring(0,f.getName().length()-4);
            if(arenas.size()>=maxArenas)break;
            try{World w=Studio.openOrAdopt(id);if(VaultTecPrelobbyBuilder.isFalloutArena(id)&&w.getBlockAt(0,FalloutMapBuilder.MID_Y,0).getType()==Material.AIR){List<FalloutMapBuilder.BlockSpec> built=FalloutMapBuilder.buildArena();for(FalloutMapBuilder.BlockSpec ms:built){int chx=ms.x>>4,chz=ms.z>>4;if(!w.isChunkLoaded(chx,chz))w.loadChunk(chx,chz);setFalloutBlock(w.getBlockAt(ms.x,ms.y,ms.z),ms.role);}w.save();getLogger().info("[Fallout] Refugio 77 monumental construido en rx_fallout_4t ("+built.size()+" bloques)");}try{w.setAutoSave(false);w.setKeepSpawnInMemory(false);}catch(Throwable ignored){}Arena a=Arena.load(id,w,f);register(a);Journal.recover(a);if(a.published&&a.restoreBeds())a.world.save();if(a.mode==Match.Mode.FRACTURE){if(a.geometry!=null)a.geometry.restore(a);else{boolean bedsReady=a.fractureBeds();for(ClassicBed cb:a.beds)if(cb==null)bedsReady=false;if(!bedsReady)throw new IOException("Falta geometria");}}if(a.mode==Match.Mode.FRACTURE&&a.geometry!=null)a.world.save();int placedCh=ensureTeamChestsInWorld(a,false);if(placedCh>0){a.world.save();getLogger().info("[Chests] "+a.id+": +"+placedCh+" cofres de equipo colocados");}if(a.published){try{File tpl=new File(getDataFolder(),"world_templates/"+id);if(placedCh>0&&tpl.isDirectory())ArenaWorldResetter.updateTemplate(w.getWorldFolder().toPath(),tpl.toPath());else if(ArenaWorldResetter.ensureTemplate(w.getWorldFolder().toPath(),tpl.toPath()))getLogger().info("[ArenaReset] Plantilla limpia creada para "+id);}catch(Throwable ex){getLogger().warning("[ArenaReset] No se pudo crear plantilla "+id+": "+ex.getMessage());}}if(a.published&&a.validate()!=null){a.published=false;getLogger().warning(id+": "+a.validate());}}
            catch(Exception ex){getLogger().severe("Arena "+id+" no disponible: "+ex.getMessage());Arena a=arenas.get(id);if(a!=null)a.published=false;}
        }
        getServer().getPluginManager().registerEvents(this,this);getCommand("rx").setTabCompleter(this);
        partyManager=new PartyManager(this);
        cosmeticsManager=new CosmeticsManager(getDataFolder());
        try{passiveRiftCards=PassiveRiftCards.load(new File(getDataFolder(),"rift_cards.properties").toPath());}catch(Throwable ignored){passiveRiftCards=new PassiveRiftCards();}
        try{blitzChests=BlitzChests.load(new File(getDataFolder(),"blitz_chests.properties").toPath());}catch(Throwable ignored){blitzChests=new BlitzChests();}
        try{victoryAnims=VictoryAnimationRegistry.load(new File(getDataFolder(),"victory_animations.properties").toPath());}catch(Throwable ignored){victoryAnims=new VictoryAnimationRegistry();}
        economyManager=new EconomyManager(getDataFolder());
        try{
            File phFile=new File(getDataFolder(),"player_history.properties");
            playerRegistry.load(phFile.toPath());
            for(UUID eid:economyManager.knownPlayerIds()){
                if(playerRegistry.get(eid)==null){
                    org.bukkit.OfflinePlayer op=Bukkit.getOfflinePlayer(eid);
                    playerRegistry.recordJoin(eid,op!=null&&op.getName()!=null?op.getName():eid.toString().substring(0,8),0L);
                }
            }
            File sf=new File(getDataFolder(),"stats.yml");
            if(sf.isFile()){
                org.bukkit.configuration.file.YamlConfiguration sy=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(sf);
                if(sy.isConfigurationSection("players")){
                    for(String k:sy.getConfigurationSection("players").getKeys(false)){
                        try{
                            UUID su=UUID.fromString(k);
                            if(playerRegistry.get(su)==null){
                                org.bukkit.OfflinePlayer op=Bukkit.getOfflinePlayer(su);
                                playerRegistry.recordJoin(su,op!=null&&op.getName()!=null?op.getName():k.substring(0,8),0L);
                            }
                        }catch(IllegalArgumentException ignored){}
                    }
                }
            }
        }catch(Throwable ignored){}
        lobbyModeNpcManager=new LobbyModeNpcManager(this);
        legendTop=new LegendBalloonsTop(this);
        getServer().getScheduler().runTaskTimer(this,this::update,20L,20L);
        getServer().getScheduler().runTaskTimer(this,this::tickIpShine,3L,3L);
        getServer().getScheduler().runTaskTimer(this,()->{
            if(legendTop!=null&&getConfig().getBoolean("features.top-3d-enabled",true))legendTop.tickBobAndParticles();
            if(getConfig().getBoolean("features.island-balloons-enabled",true))tickIslandBalloons();
        },2L,2L);
        getServer().getScheduler().runTaskTimer(this,()->{
            if(lobbyModeNpcManager!=null)lobbyModeNpcManager.tickAnimations();
        },3L,3L);
        if(arenas.values().stream().anyMatch(a->a.innerRegenTest))modernRegenInput=registerRegenInput();
        registerSwapHandPing();
        if(arenas.values().stream().anyMatch(a->a.lastBreath()||a.lastBreathTest||a.innerRegenTest))
            getServer().getScheduler().runTaskTimer(this,this::updateAbilities,1L,1L);
        for(Player p:Bukkit.getOnlinePlayers())recover(p);
        ensureMainLobbyPlatform();
        Location mainLobby=lobbySpawnLocation();
        if(mainLobby!=null&&mainLobby.getWorld()!=null){
            ensureLobbyPlatform(mainLobby.getWorld(),mainLobby,false);
            getLogger().info("[EMY-BED] Lobby spawn: "+mainLobby.getWorld().getName()+" ("+mainLobby.getX()+", "+mainLobby.getY()+", "+mainLobby.getZ()+") platform=21x21 @ Y="+(mainLobby.getBlockY()-1));
        }
        if(legendTop!=null&&getConfig().getBoolean("features.top-3d-enabled",true))legendTop.respawnBalloons();
        if(lobbyModeNpcManager!=null)lobbyModeNpcManager.respawnAll(arenas.values());
        long annSec=Math.max(30L,getConfig().getLong("lobby-announcer.interval-seconds",LobbyAnnouncer.DEFAULT_INTERVAL_SECONDS));
        lobbyAnnouncerTask=getServer().getScheduler().runTaskTimer(this,()->{
            LobbyAnnouncer.Message lm=lobbyAnnouncer.nextMessage();
            for(Player lp:Bukkit.getOnlinePlayers()){
                if(arena(lp)==null&&isBedWarsLobbyName(lp.getWorld().getName())){
                    for(String line:lm.lines)lp.sendMessage(line);
                }
            }
        },annSec*20L,annSec*20L);
        getLogger().info("EMY-BED "+getDescription().getVersion()+"; "+arenas.size()+" arenas. API base 1.8.8; compatibilidad runtime no certificada.");
        if(!getServer().getAllowFlight()&&io.recodex.bedwars.platform.shop.ClassicMechanics.TNT_JUMP_DEFAULT.maxVertical>=1.0){
            getLogger().info("[EMY-BED] Aviso: allow-flight=false en server.properties; si TNT Jump alto causa kicks por vuelo, ajusta allow-flight o /bed jump tnt maxv.");
        }
    }
    @Override public void onDisable(){
        bedAdminGui.clearAll();economyStatsGui.clearAll();radialRadiation.resetArena();blitzMillionaire.resetArena();lastMillionaireAnnounceMs.clear();prelobbyRescueCooldownMs.clear();falloutIntroCamera.clearAll();
        for(Arena ba:new ArrayList<>(arenas.values()))clearIslandBalloons(ba);
        if(lobbyAnnouncerTask!=null){lobbyAnnouncerTask.cancel();lobbyAnnouncerTask=null;}
        if(lobbyModeNpcManager!=null)lobbyModeNpcManager.cleanup();
        if(economyManager!=null)economyManager.save();
        if(legendTop!=null)legendTop.cleanupWorldEntities();
        try{if(passiveRiftCards!=null)passiveRiftCards.save(new File(getDataFolder(),"rift_cards.properties").toPath());}catch(Throwable ignored){}
        try{if(blitzChests!=null)blitzChests.save(new File(getDataFolder(),"blitz_chests.properties").toPath());}catch(Throwable ignored){}
        try{if(victoryAnims!=null)victoryAnims.save(new File(getDataFolder(),"victory_animations.properties").toPath());}catch(Throwable ignored){}
        for(String vid:new ArrayList<>(vaultGoldItems.keySet()))clearVaultGold(vid);
        vaultRules.clearAll();
        for(String bid:new ArrayList<>(blitzChestHolos.keySet()))clearBlitzChestHolos(bid);
        blitzChests.clearAll();
        blitzAbilityVote.clearAll();
        suddenDeathAnnounced.clear();grandFinalAnnounced.clear();tieBreakReason.clear();outsideZoneTracker.clearAll();
        for(String pid:new ArrayList<>(prelobbyHolos.keySet()))clearPrelobbyHolo(pid);
        parkourCooldownMs.clear();
        nemesisFeed.clearAll();
        voidGuard.clearAll();
        if(cosmeticsManager!=null)cosmeticsManager.save();
        adminPrompts.clearAll();
        try{playerRegistry.saveAtomic(new File(getDataFolder(),"player_history.properties").toPath());}catch(Throwable ignored){}
        if(partyManager!=null)partyManager.clearAll();
        for(Player p:Bukkit.getOnlinePlayers()){stopTour(p,true);restoreAttackSpeed(p);}
        for(io.recodex.bedwars.platform.studio.StudioSession ss:studioProRegistry.drainAll()){
            Player p=Bukkit.getPlayer(ss.owner());if(p!=null)restoreStudioPlayerState(p,ss);
        }
        if(studioPreviewTask!=null){studioPreviewTask.cancel();studioPreviewTask=null;}
        studioMatchEnderChests.clear();studioMatchTeamChests.clear();
        spectatorSocial.clearAll();spectatorTargets.clear();
        getServer().getScheduler().cancelTasks(this);
        if(studioSessions!=null)for(Player p:Bukkit.getOnlinePlayers())studioSessions.release(p.getUniqueId());
        for(UUID eid:new ArrayList<>(editorBackups.keySet())){Player ep=Bukkit.getPlayer(eid);EditorBackup eb=editorBackups.remove(eid);if(ep!=null&&eb!=null)eb.restore(ep);}
        mapEditor.clearAll();
        for(UUID id:new ArrayList<>(players.keySet())){Player p=Bukkit.getPlayer(id);if(p!=null)leave(p);}
        for(Arena a:arenas.values())try{clearFractureEventState(a);incursions.finish(a);clearProjectiles(a);clearArenaTnts(a);clearArenaUtilities(a);clearIslandNpcs(a);CarrierFeedback.clear(a);a.clearEconomy();Journal.recover(a);if(a.published&&a.restoreBeds())a.world.save();if(a.mode==Match.Mode.FRACTURE&&a.geometry!=null)a.geometry.restore(a);if(a.mode==Match.Mode.FRACTURE)a.world.save();}catch(Exception e){getLogger().severe("Journal retenido "+a.id+": "+e.getMessage());}
        fractureEvents.clearAll();fractureCards.clearAll();fractureShardItems.clear();
        recalls.clear();bounties.clearAll();siegePulse.clearAll();trapWebTracker.clearAll();deathDropGuard.clearAll();teamPingService.clearAll();clutchPulse.clearAll();underdogBalance.clearAll();cameraService.clearAll();actionBarRouter.clearAll();tacticalEmyRules.clearAll();blitzState.clearAll();blitz2Rules.clearAll();blitzBank.clearAll();cameraReturnLoc.clear();for(org.bukkit.scheduler.BukkitTask it:activeIntroTasks.values())it.cancel();activeIntroTasks.clear();for(UUID uid:new ArrayList<>(savedIntroBoards.keySet()))restoreIntroBoard(Bukkit.getPlayer(uid));savedIntroBoards.clear();introActivePlayers.clear();golemCooldowns.clearAll();silverfishCooldowns.clearAll();slimePadCooldowns.clearAll();clearArenaTrapWebs(null);for(ArmorStand bh:bedHolos.values())if(bh!=null&&bh.isValid())bh.remove();bedHolos.clear();bridgeAnchors.clear();teamBridgeAnchors.clear();slimePadOwners.clear();for(ArmorStand h:slimePadHolos.values())if(h!=null&&h.isValid())h.remove();slimePadHolos.clear();
        if(tntTask!=null){tntTask.cancel();tntTask=null;}
        if(trapWebTask!=null){trapWebTask.cancel();trapWebTask=null;}
        if(recallTask!=null){recallTask.cancel();recallTask=null;}
        if(editorReminderTask!=null){editorReminderTask.cancel();editorReminderTask=null;}
        for(String vid:new ArrayList<>(victoryTasks.keySet()))cancelVictoryEffects(vid);
        victoryFireworkIds.clear();introAlreadyPlayed.clear();
        partyService.clearAll();rejoinService.clearAll();deltaRollback.clearAll();
        bossBarService.clearAll();BossBarAdapter.clearAll();prelobbyCache.clear();customIntroCache.clear();trackerTargets.clear();fragileBridges.clearAll();if(fragileTask!=null){fragileTask.cancel();fragileTask=null;}for(Arena ar:arenas.values())restoreVisualAtmosphere(ar);activeMatchPace.clear();activeMatchFragile.clear();activeMatchAtmosphere.clear();actionLimiter.clearAll();if(hallOfLegends!=null)hallOfLegends.shutdown();
    }
    private final Set<String> blitzBedsEnsured=new HashSet<>();
    private void ensureBlitzBedsInWorld(Arena a){
        if(a==null||a.mode!=Match.Mode.BLITZ||a.world==null||a.anchor==null)return;
        for(int t=0;t<a.anchor.length;t++){
            Location anc=a.anchor[t];
            if(anc==null)continue;
            try{a.world.getChunkAt(anc).load();}catch(Throwable ignored){}
            Block ab=anc.getBlock();
            String an=ab.getType().name();
            if(an.contains("BEACON")||an.contains("GLASS"))ab.setType(Material.AIR,false);
            Block above=ab.getRelative(0,1,0);
            String abn=above.getType().name();
            if(abn.contains("BEACON")||abn.contains("GLASS"))above.setType(Material.AIR,false);
            Block below=ab.getRelative(0,-1,0);
            if(below.getType()==Material.OBSIDIAN&&an.contains("BEACON"))below.setType(Studio.material("END_STONE","ENDER_STONE"),false);
            if(a.beds[t]==null&&a.spawn!=null&&t<a.spawn.length&&a.spawn[t]!=null){
                double dx=a.spawn[t].getX()-anc.getX(),dz=a.spawn[t].getZ()-anc.getZ();
                io.recodex.bedwars.platform.defense.SmartDefense.Facing f=Math.abs(dx)>Math.abs(dz)?(dx>0?io.recodex.bedwars.platform.defense.SmartDefense.Facing.EAST:io.recodex.bedwars.platform.defense.SmartDefense.Facing.WEST):(dz>0?io.recodex.bedwars.platform.defense.SmartDefense.Facing.SOUTH:io.recodex.bedwars.platform.defense.SmartDefense.Facing.NORTH);
                String[] bc={"RED_BED","BLUE_BED","GREEN_BED","YELLOW_BED","CYAN_BED","WHITE_BED","PINK_BED","GRAY_BED"};
                a.beds[t]=new ClassicBed(anc.getBlock(),f,Studio.material(bc[Math.floorMod(t,8)],"BED_BLOCK"));
            }
            if(a.beds[t]!=null){
                String hn=a.beds[t].head.getType().name();
                if(hn.contains("BEACON")||hn.contains("GLASS"))a.beds[t].head.setType(Material.AIR,false);
                try{a.beds[t].restore();}catch(Throwable ignored){}
            }
        }
    }
    private void register(Arena a){
        arenas.put(a.id,a);worlds.put(a.world,a);
        if(a.mode==Match.Mode.BLITZ)ensureBlitzBedsInWorld(a);
        if(a.incursion!=null&&!incursions.supported())
            getLogger().warning(a.id+": Incursion desactivada; la API no permite entidades descartables.");
    }
    private static void msg(CommandSender s,String m){s.sendMessage(PREFIX+m);}
    private Arena arena(Player p){return players.get(p.getUniqueId());}
    private boolean editor(Player p,Arena a){return p!=null&&a!=null&&!a.published&&!a.resetting&&a.match.members().isEmpty()&&permissions.has(p,PermissionService.SETUP)&&(studioSessions==null||!studioSessions.isLockedByOther(p.getUniqueId(),a.id));}
    private final Map<UUID,Long> lastJoinNoticeMs=new HashMap<>();
    private final Set<UUID> buildModePlayers=new HashSet<>();
    private PartyManager partyManager;
    private CosmeticsManager cosmeticsManager;
    private LegendBalloonsTop legendTop;
    private EconomyManager economyManager;
    private LobbyModeNpcManager lobbyModeNpcManager;
    private boolean isAdminSender(CommandSender s){
        return s!=null&&(s.isOp()||s.hasPermission("emy.admin")||permissions.has(s,PermissionService.ADMIN));
    }
    private final Map<UUID,Long> lastRecoverNoticeMs=new HashMap<>();
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] args){
        if(c.getName().equalsIgnoreCase("fly")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player fp=(Player)s;
            if(!fp.hasPermission("emy.fly")&&!fp.hasPermission("emy.admin")&&!permissions.has(fp,PermissionService.ADMIN)&&!fp.isOp()){
                msg(fp,"\u00a7cSin permiso para usar /fly.");return true;
            }
            if(arena(fp)!=null||!isFlyAllowedWorld(fp.getWorld())){
                disableFlightInProtectedArea(fp);
                msg(fp,"\u00a7c/fly solo est\u00e1 disponible en hub_spawn y el Lobby de BedWars.");return true;
            }
            boolean next=!fp.getAllowFlight();
            fp.setAllowFlight(next);
            if(!next)fp.setFlying(false);
            msg(fp,next?"\u00a7a\u2713 Vuelo activado.":"\u00a77Vuelo desactivado.");
            return true;
        }
        if(c.getName().equalsIgnoreCase("gm")||c.getName().equalsIgnoreCase("gamemode")){
            if(!s.hasPermission("emy.gamemode")&&!s.hasPermission("emy.admin")&&!permissions.has(s,PermissionService.ADMIN)&&!s.isOp()){
                msg(s,"\u00a7cSin permiso para usar /gm.");return true;
            }
            if(args.length<1){msg(s,"Uso: /gm <0|1|2|3|s|c|a|sp> [jugador]");return true;}
            GameMode gm=parseGameMode(args[0]);
            if(gm==null){msg(s,"\u00a7cModo inv\u00e1lido. Usa: 0|1|2|3|s|c|a|sp");return true;}
            Player target;
            if(args.length>=2){
                target=Bukkit.getPlayer(args[1]);
                if(target==null||!target.isOnline()){msg(s,"\u00a7cJugador no encontrado: "+args[1]);return true;}
            }else if(s instanceof Player){
                target=(Player)s;
            }else{
                msg(s,"Uso desde consola: /gm <modo> <jugador>");return true;
            }
            target.setGameMode(gm);
            msg(target,"\u00a7a\u2713 Modo de juego: \u00a7e"+gm.name());
            if(!target.equals(s))msg(s,"\u00a7a\u2713 Modo de juego de \u00a7f"+target.getName()+"\u00a7a \u2192 \u00a7e"+gm.name());
            return true;
        }
        if(c.getName().equalsIgnoreCase("pc")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            if(partyManager!=null)partyManager.chat((Player)s,String.join(" ",args));
            return true;
        }
        if(c.getName().equalsIgnoreCase("party")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player pp=(Player)s;
            // Preserve /p v|d|a|h team ping inside LIVE arenas
            if(label.equalsIgnoreCase("p")&&args.length==1){
                Arena ap=arena(pp);
                String pk=args[0].toLowerCase(Locale.ROOT);
                if(ap!=null&&live(pp,ap)&&(pk.equals("v")||pk.equals("d")||pk.equals("a")||pk.equals("h"))){
                    io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType pType=null;
                    if(pk.equals("v"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.INCOMING;
                    else if(pk.equals("d"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.DEFEND;
                    else if(pk.equals("a"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.ATTACK;
                    else if(pk.equals("h"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.HELP;
                    sendTeamPing(pp,ap,pType);
                    return true;
                }
            }
            if(partyManager==null)return true;
            if(args.length==0||args[0].equalsIgnoreCase("gui")){partyManager.openGui(pp);return true;}
            String ps=args[0].toLowerCase(Locale.ROOT);
            if(ps.equals("create"))partyManager.create(pp);
            else if(ps.equals("invite")&&args.length>=2)partyManager.invite(pp,args[1]);
            else if(ps.equals("accept"))partyManager.accept(pp,args.length>=2?args[1]:null);
            else if(ps.equals("leave"))partyManager.leave(pp);
            else if(ps.equals("disband"))partyManager.disband(pp);
            else if(ps.equals("kick")&&args.length>=2)partyManager.kick(pp,args[1]);
            else if(ps.equals("list"))partyManager.list(pp);
            else if(ps.equals("warp"))partyManager.warp(pp,pp.getLocation());
            else msg(pp,"Uso: /party [invite|accept|leave|kick|list|warp] o /pc <msg>");
            return true;
        }
        if(c.getName().equalsIgnoreCase("survival")){
            if(!(s instanceof Player)){s.sendMessage("Solo jugadores");return true;}
            Player sp=(Player)s;
            handleSurvivalCommand(sp);
            return true;
        }
        if(c.getName().equalsIgnoreCase("hub")||c.getName().equalsIgnoreCase("lobby")){
            if(!(s instanceof Player)){s.sendMessage("Solo jugadores");return true;}
            Player hp=(Player)s;
            Arena ha=arena(hp);
            if(ha!=null)leave(hp);
            if(arena(hp)==null&&!studioProRegistry.isEditing(hp.getUniqueId())){
                players.remove(hp.getUniqueId());
                sessions.discard(hp);
                try{Sessions.clear(hp);}catch(Throwable ignored){}
            }
            exitBedWarsLobby(hp);
            clearNonBedWarsPlayerState(hp);
            World hw=Bukkit.getWorld("hub_spawn");
            if(hw!=null){
                Location hloc=new Location(hw,0.5,65.0,9.5,180.0f,0.0f);
                teleport(hp,hloc);
                if(!canBypassLobbyProtection(hp))hp.setGameMode(GameMode.ADVENTURE);
                hp.setFallDistance(0f);hp.setFireTicks(0);
                applyHubScoreboard(hp);
                giveHubHotbar(hp);
                updateDomainTablist(hp);
                syncVisibilityFor(hp);
                msg(hp,"\u00a7a\u2713 Has vuelto al Hub.");
            }else{
                msg(hp,"\u00a7cEl mundo hub_spawn no est\u00e1 disponible.");
            }
            return true;
        }
        if(c.getName().equalsIgnoreCase("cam")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            handleCamCommand((Player)s,args);
            return true;
        }
        if(c.getName().equalsIgnoreCase("p")||c.getName().equalsIgnoreCase("ping")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player pl=(Player)s;Arena ap=arena(pl);
            if(ap==null||!live(pl,ap)){msg(pl,"Solo puedes enviar pings en partida");return true;}
            io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType pType=null;
            if(args.length>0){
                String k=args[0].toLowerCase(Locale.ROOT);
                if(k.startsWith("v"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.INCOMING;
                else if(k.startsWith("d"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.DEFEND;
                else if(k.startsWith("a"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.ATTACK;
                else if(k.startsWith("h"))pType=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.HELP;
            }
            sendTeamPing(pl,ap,pType);
            return true;
        }
        if(c.getName().equalsIgnoreCase("leave")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            leave((Player)s);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("cosmetics")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            if(cosmeticsManager!=null)cosmeticsManager.openMainGui((Player)s,economyManager);
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("cajas")||args[0].equalsIgnoreCase("chests"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            msg(s,"\u00a7e\u26a0 Las Cajas Fuertes fueron retiradas de BLITZ. Ahora vota \u00a76Habilidades BLITZ\u00a7e en el prelobby con \u00a7a/bed vote\u00a7e.");
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("vote")||args[0].equalsIgnoreCase("votar"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player vp=(Player)s;Arena va=arena(vp);
            if(va==null){msg(vp,"\u00a7cDebes estar en el prelobby de una arena para votar.");return true;}
            if(va.match.state()!=Match.State.WAITING&&va.match.state()!=Match.State.COUNTDOWN){msg(vp,"\u00a7cLa votaci\u00f3n solo est\u00e1 abierta antes de iniciar la partida.");return true;}
            if(va.mode==Match.Mode.BLITZ)openBlitzAbilityVoteGui(vp,va);
            else openVotesMenu(vp,va);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("blitz")){
            if(!isSuperOp(s)){msg(s,"\u00a7cSolo OP TOTAL puede ajustar opciones de BLITZ.");return true;}
            if(args.length>=3&&(args[1].equalsIgnoreCase("ability")||args[1].equalsIgnoreCase("habilidad"))){
                Arena ta=args.length>=4?arenas.get(args[3]):(s instanceof Player?arena((Player)s):null);
                if(ta==null||ta.mode!=Match.Mode.BLITZ){msg(s,"\u00a7cUso: /bed blitz ability <id|auto|on|off> [arena_blitz]");return true;}
                String val=args[2].toLowerCase(Locale.ROOT);
                if(val.equals("on")){blitzAbilityVote.setVotingEnabled(true);if(s instanceof Player)auditEditorAction((Player)s,"BLITZ_VOTE ON "+ta.id);msg(s,"\u00a7a\u2713 Votaci\u00f3n de habilidades BLITZ ACTIVADA.");return true;}
                if(val.equals("off")){blitzAbilityVote.setVotingEnabled(false);if(s instanceof Player)auditEditorAction((Player)s,"BLITZ_VOTE OFF "+ta.id);msg(s,"\u00a7e\u26a0 Votaci\u00f3n de habilidades BLITZ DESACTIVADA.");return true;}
                if(val.equals("auto")||val.equals("clear")){blitzAbilityVote.forceAbility(ta.id,null);if(s instanceof Player)auditEditorAction((Player)s,"BLITZ_ABILITY AUTO "+ta.id);msg(s,"\u00a7a\u2713 Habilidad forzada limpiada en "+ta.id+" (volver\u00e1 a usar votaci\u00f3n).");return true;}
                BlitzAbilityVote.Ability ab=BlitzAbilityVote.Ability.parse(args[2]);
                if(ab==null){msg(s,"\u00a7cHabilidad inv\u00e1lida. Opciones: PURE, GOLD_RUSH, SAFE_VAULT, LIGHT_STEP, ARENA_SURGE, VIGOR, auto, on, off");return true;}
                blitzAbilityVote.forceAbility(ta.id,ab);
                if(ta.match.state()==Match.State.LIVE)blitzAbilityVote.freezeWinner(ta.id);
                if(s instanceof Player)auditEditorAction((Player)s,"BLITZ_ABILITY FORCE "+ta.id+" "+ab.name());
                msg(s,"\u00a7a\u2713 Habilidad BLITZ forzada en \u00a7e"+ta.id+"\u00a7a: \u00a76"+ab.displayName);
                return true;
            }
            msg(s,"\u00a7eUso: /bed blitz ability <PURE|GOLD_RUSH|SAFE_VAULT|LIGHT_STEP|ARENA_SURGE|VIGOR|auto|on|off> [arena]");
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("gestion")||args[0].equalsIgnoreCase("economia"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores.");return true;}
            Player gp=(Player)s;
            if(!gp.isOp()&&!gp.hasPermission("emy.admin")&&!permissions.has(gp,PermissionService.ADMIN)){msg(gp,"\u00a7cSin permiso.");return true;}
            if(args[0].equalsIgnoreCase("economia"))openAdminEconomyGlobalPanel(gp);
            else openAdminMainPanel(gp);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("opstats")){
            if(!isSuperOp(s)){msg(s,"\u00a7cSolo OP TOTAL (o consola) puede usar /bed opstats.");return true;}
            if(args.length<4){msg(s,"Uso: /bed opstats <ver|dar|quitar|fijar> <victorias|eliminaciones|monedas> <jugador> [cantidad]");return true;}
            String op=args[1].toLowerCase(Locale.ROOT);
            String fRaw=args[2].toLowerCase(Locale.ROOT);
            Player tp=Bukkit.getPlayer(args[3]);
            if(tp==null){msg(s,"\u00a7cJugador offline o no encontrado: "+args[3]);return true;}
            EconomyStatsGui.StatField fld=fRaw.startsWith("vic")?EconomyStatsGui.StatField.WINS:(fRaw.startsWith("eli")||fRaw.startsWith("kill")?EconomyStatsGui.StatField.KILLS:(fRaw.startsWith("mon")||fRaw.startsWith("coin")?EconomyStatsGui.StatField.COINS:null));
            if(fld==null){msg(s,"\u00a7cCampo inv\u00e1lido: victorias|eliminaciones|monedas");return true;}
            long cur=fld==EconomyStatsGui.StatField.WINS?statsRepo.getOrCreate(tp.getUniqueId()).wins:(fld==EconomyStatsGui.StatField.KILLS?statsRepo.getOrCreate(tp.getUniqueId()).kills:(economyManager==null?0L:economyManager.balance(tp.getUniqueId())));
            if(op.equals("ver")){msg(s,"\u00a7e"+tp.getName()+" \u00b7 "+fld.label+": \u00a7f"+cur);return true;}
            if(args.length<5){msg(s,"\u00a7cFalta cantidad.");return true;}
            long amt;
            try{amt=Long.parseLong(args[4]);}catch(NumberFormatException nfe){msg(s,"\u00a7cCantidad inv\u00e1lida.");return true;}
            long after=op.equals("dar")?EconomyStatsGui.safeAdd(cur,Math.abs(amt)):(op.equals("quitar")?EconomyStatsGui.safeAdd(cur,-Math.abs(amt)):EconomyStatsGui.clampStat(amt));
            if(fld==EconomyStatsGui.StatField.WINS)statsRepo.getOrCreate(tp.getUniqueId()).wins=(int)Math.min(Integer.MAX_VALUE,after);
            else if(fld==EconomyStatsGui.StatField.KILLS)statsRepo.getOrCreate(tp.getUniqueId()).kills=(int)Math.min(Integer.MAX_VALUE,after);
            else if(economyManager!=null){economyManager.set(tp.getUniqueId(),after);economyManager.save();}
            appendAdminAudit(s.getName(),tp.getName(),tp.getUniqueId(),fld.name().toLowerCase(Locale.ROOT),cur,after,"CMD");
            msg(s,"\u00a7a\u2713 "+tp.getName()+" \u00b7 "+fld.label+": \u00a7f"+cur+" \u2192 \u00a7e"+after+" \u00a77(auditado).");
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("millonario")||args[0].equalsIgnoreCase("millionaire"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores.");return true;}
            Player mp=(Player)s;Arena ma=arena(mp);
            if(!mp.isOp()&&!mp.hasPermission("emy.admin")&&!permissions.has(mp,PermissionService.ADMIN)){msg(mp,"\u00a7cSolo administradores.");return true;}
            if(ma==null||ma.mode!=Match.Mode.BLITZ){msg(mp,"\u00a7cEntra primero a una arena BLITZ.");return true;}
            String subM=args.length>=2?args[1].toLowerCase(Locale.ROOT):"estado";
            if(subM.equals("forzar")){
                if(!ma.match.test()){msg(mp,"\u00a7cSolo permitido en modo TEST.");return true;}
                Match.Member mm=ma.match.member(mp.getUniqueId());
                if(mm==null){msg(mp,"\u00a7cNo est\u00e1s en la partida.");return true;}
                blitzMillionaire.crown(mp.getUniqueId(),mm.team,ma.match.seconds());
                announceMillionaireCrowned(ma,mp,true);
            }else if(subM.equals("ciclo")){
                if(!ma.match.test()){msg(mp,"\u00a7cSolo permitido en modo TEST.");return true;}
                int div=blitzMillionaire.collectCycleDividend(ma.match.seconds()+BlitzMillionaire.CYCLE_SECONDS,true,100);
                msg(mp,"\u00a76\u2726 Ciclo adelantado \u00b7 Dividendo simulado: \u00a7e+"+div+" Oro");
            }else{
                UUID cur=blitzMillionaire.currentId();
                String cname=cur==null?"ninguno":(Bukkit.getPlayer(cur)!=null?Bukkit.getPlayer(cur).getName():cur.toString().substring(0,8));
                msg(mp,"\u00a76\u2726 Millonario: \u00a7f"+cname+" \u00a78| \u00a77Pozo: \u00a76"+blitzMillionaire.potGold()+"/"+blitzMillionaire.maxPotGold()+" \u00a78| \u00a77Seguro usado: \u00a7f"+blitzMillionaire.isInsuranceUsedThisCycle());
            }
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("radiacion")||args[0].equalsIgnoreCase("radiation"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores.");return true;}
            Player rp=(Player)s;Arena ra=arena(rp);
            if(!rp.isOp()&&!rp.hasPermission("emy.admin")&&!permissions.has(rp,PermissionService.ADMIN)){msg(rp,"\u00a7cSolo administradores.");return true;}
            if(ra==null){msg(rp,"\u00a7cEntra primero a una arena.");return true;}
            double cx=ra.relay!=null?ra.relay.getX():0.0;double cz=ra.relay!=null?ra.relay.getZ():0.0;double cy=ra.relay!=null?ra.relay.getY():64.0;
            if(VaultTecPrelobbyBuilder.isFalloutArena(ra.id)){cx=0.5;cz=0.5;cy=FalloutMapBuilder.MID_Y;}
            double baseR=VaultTecPrelobbyBuilder.isFalloutArena(ra.id)?Math.max(RadialRadiation.DEFAULT_BASE_RADIUS,FalloutMapBuilder.RADIAL_BASE_RADIUS):RadialRadiation.DEFAULT_BASE_RADIUS;
            double sr=radialRadiation.safeRadiusFor(baseR,ra.match.seconds());
            double ceil=radialRadiation.ceilingYFor(cy);
            String subR=args.length>=2?args[1].toLowerCase(Locale.ROOT):"estado";
            if(subR.equals("forzar")&&ra.match.test()){
                sr=Math.max(RadialRadiation.DEFAULT_MIN_RADIUS,12.0);
                msg(rp,"\u00a7e\u26a0 Radiaci\u00f3n forzada (radio prueba: \u00a7f"+(int)sr+"\u00a7e, techo Y: \u00a7f"+(int)ceil+"\u00a7e).");
            }else{
                boolean out=radialRadiation.isOutsideCylinder(rp.getLocation().getX(),rp.getLocation().getY(),rp.getLocation().getZ(),cx,cz,sr,ceil);
                msg(rp,"\u00a7e\u26a0 Radiaci\u00f3n \u00b7 radio: \u00a7f"+(int)sr+"\u00a77, techo Y: \u00a7f"+(int)ceil+"\u00a77, fuera: \u00a7"+(out?"cS\u00cd":"aNO")+"\u00a77, gracia: \u00a7f"+radialRadiation.graceSecondsFor(rp.getUniqueId())+"s");
            }
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("editor")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores.");return true;}
            Player ep=(Player)s;
            if(!isSuperOp(ep)){msg(ep,"\u00a7cSolo OP TOTAL puede usar /bed editor.");return true;}
            handleMapEditorCommand(ep,args);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("falloutcam")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores.");return true;}
            Player cp=(Player)s;
            if(!isSuperOp(cp)){msg(cp,"\u00a7cSolo OP TOTAL puede usar /bed falloutcam.");return true;}
            Arena fa=arenas.get("fallout_4t");
            if(fa==null||fa.world==null){msg(cp,"\u00a7cArena fallout_4t no cargada.");return true;}
            int idx=1;if(args.length>=2){try{idx=Integer.parseInt(args[1]);}catch(NumberFormatException ignored){idx=-1;}}
            if(idx<1||idx>5){msg(cp,"\u00a7eUso: /bed falloutcam <1|2|3|4|5>");return true;}
            if(idx==1)clearPrelobby(fa);
            else if(idx==2||idx==5)ensurePrelobbyBuilt(fa);
            double[][] cams={
                {-86.5,126.0,-86.5,0.5,72.0,0.5},
                {-52.5,108.0,-52.5,0.5,92.0,0.5},
                {-16.5,82.0,-44.5,0.5,77.0,-69.0},
                {-24.5,86.0,-68.5,-48.0,75.0,-48.0},
                {-5.5,116.5,-5.5,0.5,115.0,0.5}
            };
            double[] fc=cams[idx-1];
            int chx=((int)Math.floor(fc[0]))>>4,chz=((int)Math.floor(fc[2]))>>4;
            if(!fa.world.isChunkLoaded(chx,chz))fa.world.loadChunk(chx,chz);
            FalloutIntroCamera.CameraFrame fr=FalloutIntroCamera.lookAt(fc[0],fc[1],fc[2],fc[3],fc[4],fc[5],idx);
            cp.setGameMode(GameMode.SPECTATOR);
            teleport(cp,new Location(fa.world,fr.x,fr.y,fr.z,fr.yaw,fr.pitch));
            msg(cp,"\u00a7e\u2605 falloutcam \u00a7a#"+idx+"\u00a77 ("+fc[0]+", "+fc[1]+", "+fc[2]+") \u2192 ("+fc[3]+", "+fc[4]+", "+fc[5]+")");
            return true;
        }
        if(args.length>=1&&(args[0].equalsIgnoreCase("victories")||args[0].equalsIgnoreCase("victorias"))){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            openVictoryAnimationsGui((Player)s);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("top")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            if(legendTop!=null)legendTop.openTopGui((Player)s);
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("settop")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player tp=(Player)s;
            if(!isAdminSender(tp)){msg(tp,"\u00a77Comando desconocido. Usa \u00a7e/bed \u00a77para ver tus opciones.");return true;}
            if(legendTop!=null){
                legendTop.setCenter(tp.getLocation());
                msg(tp,"\u00a7a\u2713 Centro de EMY \u00b7 Sal\u00f3n de Leyendas guardado en tu ubicaci\u00f3n.");
            }
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("party")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            Player pl=(Player)s;
            String pSub=args.length>=2?args[1].toLowerCase(Locale.ROOT):"list";
            long pNow=System.currentTimeMillis();
            if(pSub.equals("invite")&&args.length>=3){
                Player tgt=Bukkit.getPlayer(args[2]);
                if(tgt==null||!tgt.isOnline()){msg(pl,"\u00a7cJugador no encontrado.");return true;}
                if(partyService.invite(pl.getUniqueId(),tgt.getUniqueId(),pNow)){msg(pl,"\u00a7a\u2713 Invitaci\u00f3n enviada a "+tgt.getName());msg(tgt,"\u00a7e"+pl.getName()+" te invit\u00f3 a su party. Usa \u00a7f/bed party accept");}
                else msg(pl,"\u00a7cNo puedes invitarte a ti mismo.");
            }else if(pSub.equals("accept")){
                msg(pl,partyService.accept(pl.getUniqueId(),pNow)?"\u00a7a\u2713 Te uniste a la party.":"\u00a7cNo tienes invitaciones pendientes.");
            }else if(pSub.equals("leave")){
                msg(pl,partyService.leave(pl.getUniqueId())?"\u00a77Saliste de la party.":"\u00a77No est\u00e1s en ninguna party.");
            }else if(pSub.equals("kick")&&args.length>=3){
                Player tgt=Bukkit.getPlayer(args[2]);
                msg(pl,tgt!=null&&partyService.kick(pl.getUniqueId(),tgt.getUniqueId())?"\u00a7eExpulsado: "+tgt.getName():"\u00a7cSolo el l\u00edder puede expulsar miembros.");
            }else{
                PartyService.Party pt=partyService.partyOf(pl.getUniqueId());
                if(pt==null)msg(pl,"\u00a77Sin party. Usa \u00a7f/bed party invite <jugador>");
                else{StringBuilder sb=new StringBuilder("\u00a7bParty ("+pt.members.size()+"): \u00a7f");for(UUID mid:pt.members){OfflinePlayer op=Bukkit.getOfflinePlayer(mid);sb.append(op.getName()!=null?op.getName():"?").append(" ");}msg(pl,sb.toString().trim());}
            }
            return true;
        }
        if(args.length>=1&&args[0].equalsIgnoreCase("pings")){
            if(!(s instanceof Player)){msg(s,"Solo jugadores");return true;}
            boolean muted=teamPingService.toggleMute(((Player)s).getUniqueId());
            msg(s,muted?"\u00a77Pings de equipo \u00a7csilenciados\u00a77.":"\u00a77Pings de equipo \u00a7aactivados\u00a77.");
            return true;
        }
        if(args.length==0){
            if(s instanceof Player)openMenu((Player)s,Menu.Kind.MAIN);
            else msg(s,"/bed ayuda | lista | jugar <arena> | salir | tienda | defensa | poder | estado | stats | studio | test");
            return true;
        }
        if(args[0].equalsIgnoreCase("help")||args[0].equalsIgnoreCase("ayuda")){
            msg(s,"\u00a76=== EMY BedWars ===");
            msg(s,"\u00a7e/bed join <arena> \u00a78- \u00a77Unirse a una sala");
            msg(s,"\u00a7e/bed leave \u00a78- \u00a77Salir de la partida");
            msg(s,"\u00a7e/bed stats \u00a78- \u00a77Ver tus estad\u00edsticas");
            msg(s,"\u00a7e/bed top \u00a78- \u00a77Abrir Sal\u00f3n de Leyendas");
            msg(s,"\u00a7e/bed cosmetics \u00a78- \u00a77Cosm\u00e9ticos y monedas");
            msg(s,"\u00a77Fiesta: usa \u00a7e/party \u00a77o \u00a7e/pc <msg>\u00a77.");
            if(isAdminSender(s)){
                msg(s,"\u00a7c--- Admin ---");
                msg(s,"\u00a7c/bed admin \u00a78- \u00a77Panel de control (mapas, funciones, cosm\u00e9ticos, coins, setnpc)");
                msg(s,"\u00a7c/bed setlobby \u00a78| \u00a7c/bed settop \u00a78| \u00a7c/bed reload");
            }
            return true;
        }
        String sub=args[0].toLowerCase(Locale.ROOT);
        if(!isAdminSender(s)&&(sub.equals("admin")||sub.equals("setlobby")||sub.equals("settop")||sub.equals("reload")||sub.equals("studio")||sub.equals("buildmode")||sub.equals("test")||sub.equals("permisos")||sub.equals("pvp")||sub.equals("jump"))){
            msg(s,"\u00a77Comando desconocido. Usa \u00a7e/bed \u00a77para ver tus opciones.");
            return true;
        }
        try{
            if(sub.equals("menu")){if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");openMenu((Player)s,Menu.Kind.MAIN);return true;}
            if(sub.equals("buildmode")){
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                Player bp=(Player)s;
                if(!permissions.has(bp,PermissionService.ADMIN)&&!bp.hasPermission("emy.admin")&&!bp.isOp())throw new IllegalArgumentException("Sin permiso");
                boolean enabled;
                if(buildModePlayers.contains(bp.getUniqueId())){
                    buildModePlayers.remove(bp.getUniqueId());
                    enabled=false;
                    if(isProtectedLobbyWorld(bp.getWorld())&&arena(bp)==null){
                        bp.setGameMode(GameMode.ADVENTURE);
                        if("auth_lobby".equalsIgnoreCase(bp.getWorld().getName()))disableFlightInProtectedArea(bp);
                    }
                }else{
                    buildModePlayers.add(bp.getUniqueId());
                    enabled=true;
                }
                msg(bp,enabled?"\u00a7a\u2713 BuildMode ACTIVADO \u00a77(puedes editar bloques en lobbies).":"\u00a7eBuildMode DESACTIVADO \u00a77(protecci\u00f3n restaurada).");
                return true;
            }
            if(sub.equals("admin")){
                if(!permissions.has(s,PermissionService.ADMIN)&&!s.hasPermission("emy.admin")&&!s.isOp())throw new IllegalArgumentException("Sin permiso");
                handleAdminCommand(s,args);
                return true;
            }
            if(sub.equals("setup")){
                if(!permissions.has(s,PermissionService.SETUP))throw new IllegalArgumentException("Sin permiso");
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                if(args.length<2)throw new IllegalArgumentException("Uso: /bed setup <arena>");
                Arena target=arenas.get(args[1].toLowerCase(Locale.ROOT));
                if(target==null)throw new IllegalArgumentException("Arena no encontrada: "+args[1]);
                enterStudioPro((Player)s,target);
                return true;
            }
            if(sub.equals("reload")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                CommandSurface.ReloadResult rr=reloadAllConfigsAtomic();
                msg(s,rr.format());
                return true;
            }
            if(sub.equals("pvp")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(args.length>=3&&args[1].equalsIgnoreCase("preset")){
                    String name=args[2].toLowerCase(Locale.ROOT);
                    if(!io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.isValidPreset(name))throw new IllegalArgumentException("Presets: bedwars_classic | hy_smooth | vanilla");
                    io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile pr=io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.preset(name);
                    getConfig().set("pvp.preset",pr.name);
                    getConfig().set("pvp.horizontal",pr.horizontal);
                    getConfig().set("pvp.vertical",pr.vertical);
                    getConfig().set("pvp.vertical-limit",pr.verticalLimit);
                    getConfig().set("pvp.extra-horizontal",pr.extraHorizontal);
                    getConfig().set("pvp.extra-vertical",pr.extraVertical);
                    getConfig().set("pvp.friction",pr.friction);
                    getConfig().set("pvp.no-damage-ticks",pr.noDamageTicks);
                    getConfig().set("pvp.attack-speed",pr.attackSpeed);
                    saveConfig();
                    applyPvpProfileToLivePlayers();
                    msg(s,"\u00a7aPreset PvP actualizado a \u00a7f"+pr.name);
                    return true;
                }
                if(args.length>=2&&args[1].equalsIgnoreCase("reload")){
                    reloadConfig();ExperienceService.setServerIp(serverIpDisplay());loadPvpConfig();
                    applyPvpProfileToLivePlayers();
                    msg(s,"\u00a7aConfig PvP recargada (preset: \u00a7f"+getConfig().getString("pvp.preset","bedwars_classic")+"\u00a7a).");
                    return true;
                }
                msg(s,"Uso: /bed pvp preset <bedwars_classic|hy_smooth|vanilla> | /bed pvp reload");
                return true;
            }
            if(sub.equals("start")){
                if(!permissions.has(s,PermissionService.TEST))throw new IllegalArgumentException("Sin permiso");
                boolean instant=false;
                String arenaArg=null;
                for(int i=1;i<args.length;i++){
                    if(args[i].equalsIgnoreCase("instant")||args[i].equalsIgnoreCase("skip-intro"))instant=true;
                    else if(arenaArg==null)arenaArg=args[i];
                }
                Arena target=arenaArg!=null?required(arenaArg):(s instanceof Player?arena((Player)s):null);
                if(target==null)throw new IllegalArgumentException("/bed start <arena> [instant]");
                if(instant||!getConfig().getBoolean("cameras.intro.enabled",true))startTest(target);
                else {introAlreadyPlayed.add(target.id);runIntroThenStart(target,()->{try{startTest(target);}catch(Exception ex){msg(s,ex.getMessage());}});}
                return true;
            }
            if(sub.equals("test")){
                if(!permissions.has(s,PermissionService.TEST))throw new IllegalArgumentException("Sin permiso");
                if(args.length>=2&&args[1].equalsIgnoreCase("nightgold")){
                    Arena target=args.length>=3?required(args[2]):(s instanceof Player?arena((Player)s):null);
                    if(target==null)throw new IllegalArgumentException("/bed test nightgold <arena>");
                    if(target.mode!=Match.Mode.BLITZ){msg(s,ChatColor.RED+"\u2717 Night Gold es exclusivo del modo BLITZ.");return true;}
                    triggerBlitzMiniEvent(target,BlitzMiniEvents.MiniEvent.NIGHT_GOLD);
                    msg(s,ChatColor.GOLD+"\u2726 NIGHT GOLD activado en "+target.id+" (3s aviso + 10s descuentos).");
                    return true;
                }
                if(args.length>=3&&args[1].equalsIgnoreCase("event")){
                    Arena target=args.length>=4?required(args[3]):(s instanceof Player?arena((Player)s):null);
                    if(target==null)throw new IllegalArgumentException("/bed test event <viento|bloques|chispas> <arena>");
                    if(target.mode!=Match.Mode.BLITZ){msg(s,ChatColor.RED+"\u2717 Los mini-eventos son exclusivos del modo BLITZ.");return true;}
                    String ek=args[2].toLowerCase(Locale.ROOT);
                    BlitzMiniEvents.MiniEvent ev=ek.startsWith("blo")?BlitzMiniEvents.MiniEvent.FREE_BLOCKS:(ek.startsWith("chi")?BlitzMiniEvents.MiniEvent.CENTER_SPARKS:BlitzMiniEvents.MiniEvent.TAILWIND);
                    triggerBlitzMiniEvent(target,ev);
                    msg(s,ChatColor.AQUA+"\u2726 Evento "+ev.displayName+" activado en "+target.id+".");
                    return true;
                }
                if(args.length!=3||!(args[1].equalsIgnoreCase("iniciar")||args[1].equalsIgnoreCase("fin")))throw new IllegalArgumentException("/bed test iniciar|fin|nightgold|event <arena>");
                Arena target=required(args[2]);
                if(args[1].equalsIgnoreCase("iniciar")){
                    if(isFalloutArena(target)&&getConfig().getBoolean("cameras.intro.enabled",true)){
                        introAlreadyPlayed.add(target.id);
                        runIntroThenStart(target,()->{try{startTest(target);}catch(Exception ex){msg(s,ex.getMessage());}});
                    }else startTest(target);
                }else finishTest(target);
                return true;
            }
            if(sub.equals("permisos")||sub.equals("permissions")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                permissionsCommand(s,args);
                return true;
            }
            if(sub.equals("banca")){
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                Player bp=(Player)s;Arena ba=arena(bp);
                if(ba==null||ba.mode!=Match.Mode.BLITZ)throw new IllegalArgumentException("La Banca solo est\u00e1 disponible en modo BLITZ");
                openBlitzBankMenu(bp,ba);return true;
            }
            if(sub.equals("hall")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(hallOfLegends==null){hallOfLegends=new HallOfLegendsManager(this);hallOfLegends.loadConfig();}
                if(args.length>=3&&args[1].equalsIgnoreCase("style")){
                    HallOfLegendsRules.Style st=HallOfLegendsRules.Style.parseSafe(args[2]);
                    hallOfLegends.setStyle(st);
                    msg(s,"\u00a7a\u2713 Hall de Leyendas estilo: \u00a7f"+st.id);
                    return true;
                }
                msg(s,"Uso: /bed hall style <emy|medieval|obsidian|minimal>");
                return true;
            }
            if(sub.equals("settop")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                if(args.length<2)throw new IllegalArgumentException("Uso: /bed settop <1|2|3>");
                int rank=Integer.parseInt(args[1]);
                if(rank<1||rank>3)throw new IllegalArgumentException("Rango invalido (1, 2 o 3)");
                if(hallOfLegends==null){hallOfLegends=new HallOfLegendsManager(this);hallOfLegends.loadConfig();}
                hallOfLegends.setPedestal(rank,((Player)s).getLocation());
                msg(s,"\u00a7a\u2713 Pedestal #"+rank+" del Hall de Leyendas fijado.");
                return true;
            }
            if(sub.equals("setlobby")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                Player lp=(Player)s;Location loc=lp.getLocation();
                saveLobbyConfig(loc);
                msg(s,"\u00a7a\u2713 Lobby principal guardado en ("+loc.getBlockX()+", "+loc.getBlockY()+", "+loc.getBlockZ()+").");
                return true;
            }
            if(sub.equals("buildlobby")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                Player lp=(Player)s;Location loc=lp.getLocation();
                ensureLobbyPlatform(loc.getWorld(),loc,true);
                Location centered=new Location(loc.getWorld(),loc.getBlockX()+0.5,loc.getBlockY(),loc.getBlockZ()+0.5,loc.getYaw(),loc.getPitch());
                saveLobbyConfig(centered);
                teleport(lp,centered);
                msg(s,"\u00a7a\u2713 Plataforma 21x21 de lobby construida y fijada.");
                return true;
            }
            if(sub.equals("top")||sub.equals("rankings")){showTop(s);return true;}
            if(sub.equals("list")||sub.equals("lista")||sub.equals("arenas")){for(Arena a:arenas.values())if(a.published)msg(s,a.id+" · "+a.mode+" · "+a.match.state()+" · "+a.match.members().size()+"/"+(a.capacity*a.spawn.length)+(a.match.test()?" TEST":""));return true;}
            if(sub.equals("studio")){if(!permissions.has(s,PermissionService.SETUP))throw new IllegalArgumentException("Sin permiso");studio(s,args);return true;}
            if(sub.equals("studio2")){
                if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
                if(studioRouter==null)throw new IllegalArgumentException("Studio 2.0 no disponible");
                Player admin=(Player)s;Location loc=admin.getLocation();
                String[] tail=args.length<=1?new String[0]:Arrays.copyOfRange(args,1,args.length);
                studioAction(admin,loc,tail);
                return true;
            }
            if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
            Player p=(Player)s;if(!p.hasPermission("recodex.bedwars.play"))throw new IllegalArgumentException("Sin permiso");
            switch(sub){
                case "lobby": {
                    sendToBedWarsLobby(p);
                    msg(p,"\u00a7a\u2713 Bienvenido al Lobby de BedWars.");
                    break;
                }
                case "join": case "jugar": if(!actionLimiter.allow(p.getUniqueId(),"join",System.currentTimeMillis()))break; if(args.length!=2)throw new IllegalArgumentException("/bed jugar <arena>");join(p,required(args[1]));break;
                case "leave": case "salir": if(!actionLimiter.allow(p.getUniqueId(),"leave",System.currentTimeMillis()))break; leave(p);break;
                case "shop": case "tienda": {Arena a=arena(p);if(a==null||!canShop(p,a))throw new IllegalArgumentException("Tienda disponible en tu base durante la partida");shop(p,a);break;}
                case "draft": case "poder":{
                    Arena a=arena(p);if(!live(p,a)||a.match.fracture()==null)throw new IllegalArgumentException("Draft solo en FRACTURE");
                    PowerDraft.Offer o=a.match.fracture().offer(p.getUniqueId(),a.match.seconds());if(o==null)throw new IllegalArgumentException("No hay carta pendiente");
                    if(args.length==2)selectDraft(p,a,a.match,o.round,Integer.parseInt(args[1])-1);else openDraft(p,a,o);break;}
                case "camara": case "camera": {
                    Arena a=arena(p);
                    if(a==null||a.match.state()!=Match.State.FINISHED||p.getGameMode()!=GameMode.SPECTATOR)
                        throw new IllegalArgumentException("Camara disponible para espectadores tras la partida");
                    if(studioTours.containsKey(p.getUniqueId()))stopTour(p,true);else beginTour(p,a,true);
                    break;
                }
                case "stats": msg(p,results==null?"Resultados no disponibles":results.describe(p.getUniqueId()));break;
                case "top": case "rankings": showTop(p);break;
                case "npc":{
                    if(!permissions.has(p,PermissionService.ADMIN))throw new IllegalArgumentException("Sin permiso");
                    if(args.length>=2&&(args[1].equalsIgnoreCase("tienda")||args[1].equalsIgnoreCase("mejoras"))){
                        if(args.length<3)throw new IllegalArgumentException("/bed npc <tienda|mejoras> <villager|zombie|skeleton|blaze|witch|golem>");
                        boolean isUpg=args[1].equalsIgnoreCase("mejoras");
                        io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme theme=io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.parse(args[2]);
                        if(isUpg)playerUpgradeThemePref.put(p.getUniqueId(),theme);
                        else playerShopThemePref.put(p.getUniqueId(),theme);
                        Arena na=arena(p);
                        if(na!=null&&na.mode==Match.Mode.CLASSIC&&live(p,na)){
                            int team=na.match.member(p.getUniqueId()).team;
                            if(isUpg)teamUpgradeTheme.put(tKey(na,team),theme);
                            else teamShopTheme.put(tKey(na,team),theme);
                            spawnIslandNpcs(na);
                            try{p.getWorld().playEffect(p.getLocation().add(0,1,0),Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
                        }
                        msg(p,"NPC de "+(isUpg?"MEJORAS":"TIENDA")+" actualizado a "+ChatColor.AQUA+theme.name());
                        break;
                    }
                    if(args.length>=3&&args[1].equalsIgnoreCase("spawn")){
                        LobbyNpc.Role role=LobbyNpc.Role.parse(args[2]);
                        if(role==null)throw new IllegalArgumentException("Roles validos: modes | arenas | top");
                        lobbyNpcs.spawn(role,p.getLocation());
                        msg(p,"NPC persistente creado: "+role.name());
                    }else if(args.length>=2&&args[1].equalsIgnoreCase("clear")){
                        int n=lobbyNpcs.clearAll(Bukkit.getWorlds());
                        msg(p,"NPCs eliminados: "+n);
                    }else throw new IllegalArgumentException("/bed npc spawn <modes|arenas|top> | clear");
                    break;}
                case "jump": {
                    if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Requiere permiso admin");
                    if(args.length<4)throw new IllegalArgumentException("/bed jump <tnt|fireball> <h|v|maxh|maxv|r> <valor>");
                    String kind=args[1].toLowerCase(Locale.ROOT);
                    if(!kind.equals("tnt")&&!kind.equals("fireball"))throw new IllegalArgumentException("Usa tnt o fireball");
                    String key;
                    switch(args[2].toLowerCase(Locale.ROOT)){
                        case "h": key="horizontal-power"; break;
                        case "v": key="vertical-boost"; break;
                        case "maxh": key="max-horizontal"; break;
                        case "maxv": key="max-vertical"; break;
                        case "r": key="radius"; break;
                        default: throw new IllegalArgumentException("Usa h, v, maxh, maxv o r");
                    }
                    double val=Double.parseDouble(args[3]);
                    if(Double.isNaN(val)||Double.isInfinite(val)||val<0.0||val>12.0)throw new IllegalArgumentException("Valor fuera de rango (0..12)");
                    String cfgPath="classic."+(kind.equals("tnt")?"tnt-jump.":"fireball-jump.")+key;
                    getConfig().set(cfgPath,val);saveConfig();
                    io.recodex.bedwars.platform.shop.ClassicMechanics.JumpProfile jp=jumpProfile(kind.equals("fireball"));
                    msg(s,ChatColor.AQUA+kind.toUpperCase(Locale.ROOT)+" jump"+ChatColor.GRAY+" actualizado: r="+jp.radius+" h="+jp.horizontalPower+" v="+jp.verticalBoost+" maxH="+jp.maxHorizontal+" maxV="+jp.maxVertical);
                    break;
                }
                case "combat": {
                    if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Requiere permiso admin");
                    if(p!=null&&arena(p)!=null&&arena(p).match.state()==Match.State.LIVE)throw new IllegalArgumentException("Bloqueado durante partida en curso");
                    if(args.length<2||(!args[1].equalsIgnoreCase("fast")&&!args[1].equalsIgnoreCase("tactical")))
                        throw new IllegalArgumentException("/bed combat <fast|tactical> (actual: "+combatProfile()+")");
                    String mode=args[1].toUpperCase(Locale.ROOT);
                    getConfig().set("classic.combat-profile",mode);saveConfig();
                    if(mode.equals("TACTICAL")&&!io.recodex.bedwars.platform.ClassicBed.supported())msg(s,ChatColor.YELLOW+"Nota: TACTICAL usa velocidad 1.21.4; en 1.8.8 sigue nativo.");
                    else msg(s,"Perfil de combate CLASSIC: "+ChatColor.AQUA+mode);
                    break;
                }
                case "replay": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    Arena target=null;
                    for(Arena cand:arenas.values())if(cand.published&&cand.mode==Match.Mode.CLASSIC&&!cand.resetting&&(cand.match.state()==Match.State.WAITING||cand.match.state()==Match.State.COUNTDOWN)){target=cand;break;}
                    if(target==null)throw new IllegalArgumentException("No hay arenas CLASSIC disponibles ahora");
                    if(arena(p)!=null)leave(p);
                    join(p,target);
                    break;
                }
                case "rematch": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    String prev=lastPlayedArena.get(p.getUniqueId());
                    Arena target=prev==null?null:arenas.get(prev);
                    if(target==null||!target.published||target.resetting)throw new IllegalArgumentException("La arena anterior se est\u00e1 reiniciando");
                    if(arena(p)!=null)leave(p);
                    join(p,target);
                    break;
                }
                case "gg": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    if(!awardsTracker.claimGg(p.getUniqueId())){msg(p,ChatColor.GRAY+"Ya enviaste tu GG en esta partida.");break;}
                    Arena ag=arena(p);
                    if(ag!=null)broadcast(ag,ChatColor.GOLD+"\u2605 "+ChatColor.YELLOW+p.getName()+ChatColor.WHITE+": \u00a1GG!");
                    else msg(p,ChatColor.GREEN+"\u00a1GG!");
                    break;
                }
                case "alientos": case "cheers": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    boolean muted=spectatorSocial.toggleMute(p.getUniqueId());
                    MatchFeedback.action(p,muted?"\u00a7e\u2717 Alientos silenciados":"\u00a7a\u2713 Alientos activados");
                    msg(p,muted?"\u00a7eAlientos silenciados. Usa /bed alientos para reactivarlos.":"\u00a7aAlientos activados en Action Bar.");
                    break;
                }
                case "shout": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    Arena as=arena(p);
                    if(as==null||args.length<2){msg(p,"\u00a77Uso: /shout <mensaje>");break;}
                    String text=String.join(" ",Arrays.copyOfRange(args,1,args.length)).trim();
                    if(!text.isEmpty())sendArenaShout(p,as,text);
                    break;
                }
                case "ping": {
                    if(p==null)throw new IllegalArgumentException("Solo jugadores");
                    Arena ap=arena(p);if(ap!=null&&live(p,ap))sendTeamPing(p,ap);
                    else msg(p,"Disponible en partida activa.");
                    break;
                }
                case "classic": {
                    if(!permissions.has(s,PermissionService.ADMIN))throw new IllegalArgumentException("Requiere permiso admin");
                    if(args.length<2||(!args[1].equalsIgnoreCase("puro")&&!args[1].equalsIgnoreCase("plus")))
                        throw new IllegalArgumentException("/bed classic <puro|plus> (actual: "+classicProfile()+")");
                    String mode=args[1].toUpperCase(Locale.ROOT);
                    getConfig().set("classic.profile",mode);saveConfig();
                    msg(s,"Perfil CLASSIC cambiado a "+ChatColor.AQUA+mode);
                    break;
                }
                case "defensa": case "defense": {Arena a=arena(p);if(a!=null&&a.mode==Match.Mode.CLASSIC)adaptiveDefend(p,a);else msg(p,"Defensa disponible cerca de tu cama en CLASSIC.");break;}
                case "status": case "estado": {Arena a=arena(p);if(a==null)msg(p,"Sin partida");else{msg(p,a.id+" · "+a.match.state()+" · "+a.match.flux()+" · "+a.match.seconds()+"s");if(a.match.fracture()!=null){Match.Member m=a.match.member(p.getUniqueId());LivingCore core=a.match.fracture().core(m.team);msg(p,"Fase "+a.match.fracture().phase()+" · Nexo "+core.state()+" "+core.integrity()+"/"+core.maxIntegrity()+" · Socket "+(core.socket()+1)+" · Nivel "+a.match.fracture().level(m.team));}}break;}
                default: throw new IllegalArgumentException("Comando desconocido. /rx help");
            }
        }catch(Exception e){msg(s,ChatColor.RED+String.valueOf(e.getMessage()));getLogger().fine("Comando: "+e);}
        return true;
    }
    private void studioAction(Player player,Location loc,String[] args)throws IOException{
        UUID id=player.getUniqueId();
        io.recodex.bedwars.platform.studio.Vec3i cursor=new io.recodex.bedwars.platform.studio.Vec3i(loc.getBlockX(),loc.getBlockY(),loc.getBlockZ());
        String action=args.length==0?"":args[0].toLowerCase(Locale.ROOT);
        if(action.equals("preview")){
            double yaw=Math.toRadians(loc.getYaw());
            Location target=loc.clone().add(-Math.sin(yaw)*3,0,Math.cos(yaw)*3);
            cursor=new io.recodex.bedwars.platform.studio.Vec3i(target.getBlockX(),target.getBlockY(),target.getBlockZ());
        }
        Arena a=worlds.get(loc.getWorld());
        if(action.equals("session")){
            if(args.length!=2||!editor(player,a)||!a.id.equals(args[1]))throw new IllegalArgumentException("Entra al borrador antes de reservarlo");
        }
        if(action.equals("release"))studioTemplates.release(id);
        if(Arrays.asList("capture","save","load","preview","apply","undo").contains(action)){
            io.recodex.bedwars.platform.studio.EditorSession session=studioSessions.get(id);
            if(!editor(player,a)||session==null||!a.id.equals(session.arenaId()))throw new IllegalArgumentException("Reserva este borrador primero");
            args[0]=action;
            msg(player,studioTemplates.execute(player,a,session,cursor,args));return;
        }
        if(Arrays.asList("pos1","pos2","selection").contains(action)){
            io.recodex.bedwars.platform.studio.EditorSession session=studioSessions.get(id);
            if(!editor(player,a)||session==null||!a.id.equals(session.arenaId()))throw new IllegalArgumentException("Reserva este borrador primero");
        }
        if(action.isEmpty()){msg(player,"session, pos1, pos2, capture <id>, save, templates, load <id>, preview, apply, undo, release");return;}
        msg(player,studioRouter.dispatch(id,cursor,args));
    }
    private void startTour(Player player,Arena arena){
        if(!editor(player,arena)||!arena.world.equals(player.getWorld())||arena.relay==null||player.getGameMode()!=GameMode.SPECTATOR){
            throw new IllegalArgumentException("Entra al borrador en modo espectador para iniciar el recorrido");
        }
        beginTour(player,arena,false);
    }
    private void beginTour(Player player,Arena arena,boolean postMatch){
        if(studioTours.size()>=8)throw new IllegalArgumentException("Limite de recorridos activos");
        Location center=arena.relay;
        CameraPath path=CameraPath.arenaOrbit(arena.id,center.getX(),center.getY()+8,center.getZ(),8,postMatch?10:25);
        for(CameraPoint point:path.points()){
            if(!arena.inside(new Location(arena.world,point.x,point.y,point.z)))throw new IllegalArgumentException("Recorrido fuera de limites");
        }
        UUID id=player.getUniqueId();
        LensSession session=new LensSession(id,path,VisualProfile.FULL);
        session.start();
        studioTours.put(id,new StudioTour(arena,session,player.getLocation(),postMatch));
        if(tourTask==null)tourTask=getServer().getScheduler().runTaskTimer(this,this::updateTours,1L,2L);
        msg(player,"Recorrido iniciado. Repite el comando para cancelar");
    }
    private void updateTours(){
        for(UUID id:new ArrayList<>(studioTours.keySet())){
            StudioTour tour=studioTours.get(id);
            Player player=Bukkit.getPlayer(id);
            if(player==null){studioTours.remove(id);continue;}
            boolean allowed=tour.postMatch?(arena(player)==tour.arena&&(tour.arena.match.state()==Match.State.FINISHED||!live(player,tour.arena))):editor(player,tour.arena);
            if(!allowed||!tour.arena.world.equals(player.getWorld())||player.getGameMode()!=GameMode.SPECTATOR){
                stopTour(player,false);continue;
            }
            CameraPoint point=tour.session.step();
            if(point==null){stopTour(player,true);msg(player,"Recorrido finalizado");continue;}
            if(!teleport(player,new Location(tour.arena.world,point.x,point.y,point.z,point.yaw,point.pitch)))stopTour(player,true);
        }
        if(studioTours.isEmpty()&&tourTask!=null){tourTask.cancel();tourTask=null;}
    }
    private void stopTour(Player player,boolean restore){
        StudioTour tour=studioTours.remove(player.getUniqueId());
        if(tour==null)return;
        tour.session.restore();
        if(restore&&tour.arena.world.equals(player.getWorld()))teleport(player,tour.origin);
    }
    private static final class StudioTour {
        final Arena arena;
        final LensSession session;
        final Location origin;
        final boolean postMatch;
        StudioTour(Arena arena,LensSession session,Location origin,boolean postMatch){this.arena=arena;this.session=session;this.origin=origin;this.postMatch=postMatch;}
    }
    private Arena required(String id){Arena a=arenas.get(id.toLowerCase(Locale.ROOT));if(a==null)throw new IllegalArgumentException("Arena inexistente");return a;}
    private final Map<String,Long> lastArenaResetMs=new HashMap<>();
    private final Set<String> studioOpLocks=new HashSet<>();
    private static boolean hasFlag(String[] args,String flag){for(String x:args)if(flag.equalsIgnoreCase(x))return true;return false;}
    /** Cleanly unloads world (flushing Purpur async chunk I/O), snapshots template, and reloads arena. */
    private boolean flushAndUpdateTemplate(Arena a,File tpl)throws Exception{
        if(a==null||a.world==null)return false;
        String aid=a.id;
        World w=a.world;
        if(!w.getPlayers().isEmpty()){
            w.save();
            return ArenaWorldResetter.updateTemplate(w.getWorldFolder().toPath(),tpl.toPath());
        }
        Path wDir=w.getWorldFolder().toPath();
        arenas.remove(aid);
        worlds.remove(w);
        Bukkit.unloadWorld(w,true);
        boolean ok=ArenaWorldResetter.updateTemplate(wDir,tpl.toPath());
        World reloaded=Studio.openOrAdopt(aid);
        try{reloaded.setAutoSave(false);reloaded.setKeepSpawnInMemory(false);}catch(Throwable ignored){}
        File yml=new File(arenaDir,aid+".yml");
        Arena ra=Arena.load(aid,reloaded,yml);
        register(ra);
        return ok;
    }
    private static String detectedMcVersion(){
        String bv=Bukkit.getBukkitVersion();
        int dash=bv.indexOf('-');
        return dash>0?bv.substring(0,dash):bv;
    }
    private File blueprintsDir(){File d=new File(getDataFolder(),"blueprints");d.mkdirs();return d;}
    private void logStudioApplyErrors(String cmd,String arenaId,List<StudioBlueprint.Issue> issues){
        if(issues==null||issues.isEmpty())return;
        try{
            File f=new File(getDataFolder(),"studio-apply.log");
            StringBuilder sb=new StringBuilder();
            String ts=java.time.Instant.now().toString();
            for(StudioBlueprint.Issue it:issues){
                sb.append(ts).append(" [").append(cmd).append("] arena=").append(arenaId)
                  .append(" line=").append(it.line).append(" code=").append(it.code)
                  .append(" msg=").append(StudioBlueprint.stripCodes(it.message)).append("\n");
            }
            java.nio.file.Files.write(f.toPath(),sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
        }catch(Throwable ignored){}
    }
    private void applyConstructEntry(Arena a,StudioBlueprint.BlockEntry be){
        if(a==null||a.world==null||be==null)return;
        Block b=a.world.getBlockAt(be.x,be.y,be.z);
        Material fallback=Material.matchMaterial(be.material);
        if(fallback==null)fallback=Studio.material(be.material,"STONE");
        if(fallback==null)fallback=Material.STONE;
        if(be.blockData!=null&&!be.blockData.isEmpty()){
            try{
                Class<?> bdCls=Class.forName("org.bukkit.block.data.BlockData");
                Object data=Bukkit.class.getMethod("createBlockData",String.class).invoke(null,be.blockData);
                Block.class.getMethod("setBlockData",bdCls,boolean.class).invoke(b,data,Boolean.FALSE);
                return;
            }catch(Throwable ignored){}
        }
        b.setType(fallback,false);
    }
    private Map<String,Object> scanArenaStats(Arena a){
        int blocks=0,chunks=0,beds=0,emeralds=0,diamonds=0,lights=0;
        int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE;
        int maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
        Set<Long> seenChunks=new HashSet<>();
        int r=Math.min(80,Math.max(48,a.radius));
        int minScanY=Math.max(0,a.floor-5);
        int maxScanY=Math.min(a.world.getMaxHeight()-1,140);
        for(int x=-r;x<=r;x++){
            for(int z=-r;z<=r;z++){
                if(!a.world.getChunkAt(x>>4,z>>4).isLoaded())a.world.getChunkAt(x>>4,z>>4).load(false);
                for(int y=minScanY;y<=maxScanY;y++){
                    Material m=a.world.getBlockAt(x,y,z).getType();
                    if(m==Material.AIR)continue;
                    blocks++;
                    String n=m.name();
                    if(n.endsWith("_BED")||"BED_BLOCK".equals(n))beds++;
                    else if(m==Material.EMERALD_BLOCK)emeralds++;
                    else if(m==Material.DIAMOND_BLOCK)diamonds++;
                    if(StudioBlueprint.isLightEmitting(n))lights++;
                    seenChunks.add((((long)(x>>4))<<32)^((z>>4)&0xffffffffL));
                    if(x<minX)minX=x;if(x>maxX)maxX=x;
                    if(y<minY)minY=y;if(y>maxY)maxY=y;
                    if(z<minZ)minZ=z;if(z>maxZ)maxZ=z;
                }
            }
        }
        chunks=seenChunks.size();
        if(blocks==0){minX=minY=minZ=maxX=maxY=maxZ=0;}
        long tplBytes=StudioBlueprint.folderSizeBytes(new File(getDataFolder(),"world_templates/"+a.id).toPath());
        long bpBytes=StudioBlueprint.folderSizeBytes(new File(blueprintsDir(),a.id).toPath());
        int npcs=a.spawn==null?0:(a.spawn.length*2+(a.mode==Match.Mode.BLITZ?1:0));
        int gens=emeralds+diamonds+(a.generator==null?0:a.generator.length);
        Map<String,Object> st=new LinkedHashMap<>();
        st.put("blocks",blocks);st.put("chunks",chunks);
        st.put("beds",beds/2);st.put("teams",a.spawn==null?0:a.spawn.length);
        st.put("emeralds",emeralds);st.put("diamonds",diamonds);st.put("generators",gens);
        st.put("npcs",npcs);st.put("lights",lights);
        st.put("min_x",minX);st.put("min_y",minY);st.put("min_z",minZ);
        st.put("max_x",maxX);st.put("max_y",maxY);st.put("max_z",maxZ);
        st.put("template_kb",tplBytes/1024L);st.put("blueprint_kb",bpBytes/1024L);
        Long lastR=lastArenaResetMs.get(a.id);
        st.put("last_reset_ms",lastR==null?"N/D":lastR);
        return st;
    }
    private String detectArenaBiome(Arena a){
        if(a==null||a.world==null)return "";
        try{
            Object bio=a.world.getClass().getMethod("getBiome",int.class,int.class,int.class).invoke(a.world,0,64,0);
            if(bio==null)return "";
            String s=bio.toString();
            return s.contains(":")?s:("minecraft:"+s.toLowerCase(Locale.ROOT));
        }catch(Throwable ignored){return "";}
    }
    private void applyArenaBiome(World w,String biome){
        if(w==null||biome==null||biome.isEmpty()||biome.endsWith("the_void"))return;
        try{
            for(int bx=-64;bx<64;bx+=16){
                for(int bz=-64;bz<64;bz+=16){
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"execute in minecraft:"+w.getName()+" run fillbiome "+bx+" 32 "+bz+" "+(bx+15)+" 95 "+(bz+15)+" "+biome);
                }
            }
        }catch(Throwable ignored){}
    }
    private void studio(CommandSender s,String[] args)throws Exception{
        if(args.length<2){
            if(s instanceof Player){openStudioMain((Player)s);return;}
            msg(s,"/bed studio: bootstrap | classic/blitz/fracture/create/import <id> <2-8>, edit/exit/wizard/tour/validate/check/load/save/publish/unpublish <id>, mark <id> <spawn|anchor|generator|diamonds|relay> [equipo], options <id> <modo> <cap> <radio> <suelo>, start <id>");
            return;
        }
        String op=args[1].toLowerCase(Locale.ROOT);
        boolean jsonOut=hasFlag(args,"--json");
        boolean quietOut=hasFlag(args,"--quiet");
        boolean dryRun=hasFlag(args,"--dry-run");
        String mcVer=detectedMcVersion();
        if(op.equals("status")){
            String filterId=args.length>=3&&!args[2].startsWith("--")?args[2].toLowerCase(Locale.ROOT):null;
            if(filterId!=null&&!StudioBlueprint.isSafeArenaId(filterId)){
                if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(false,"status",filterId,mcVer,null,Collections.singletonList(new StudioBlueprint.Issue(0,"INVALID_ID","ID de arena invalido")),Collections.emptyList(),Collections.emptyMap()));return;}
                throw new IllegalArgumentException("ID invalido");
            }
            List<String> ids=new ArrayList<>(arenas.keySet());Collections.sort(ids);
            Map<String,Object> st=new LinkedHashMap<>();
            st.put("arenas_total",arenas.size());
            if(filterId!=null){
                Arena fa=arenas.get(filterId);
                if(fa==null){
                    if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(false,"status",filterId,mcVer,null,Collections.singletonList(new StudioBlueprint.Issue(0,"NOT_FOUND","Arena no encontrada")),Collections.emptyList(),st));return;}
                    throw new IllegalArgumentException("Arena no encontrada: "+filterId);
                }
                st.put("state",fa.match.state().name());st.put("players",fa.match.members().size());
                Long lr=lastArenaResetMs.get(fa.id);st.put("last_reset_ms",lr==null?"N/D":lr);
            }else{
                st.put("arenas",String.join(",",ids));
                int totalPl=0;for(Arena ar:arenas.values())totalPl+=ar.match.members().size();
                st.put("players_total",totalPl);
            }
            if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(true,"status",filterId==null?"":filterId,mcVer,null,Collections.emptyList(),Collections.emptyList(),st));return;}
            if(quietOut){s.sendMessage("OK status arenas="+arenas.size());return;}
            msg(s,"\u00a7bArenas ("+arenas.size()+"): \u00a7f"+String.join(", ",ids));
            return;
        }
        if(op.equals("blueprint")){
            if(args.length<4||!"save".equalsIgnoreCase(args[2]))throw new IllegalArgumentException("/bed studio blueprint save <arena>");
            String bid=args[3].toLowerCase(Locale.ROOT);
            if(!StudioBlueprint.isSafeArenaId(bid))throw new IllegalArgumentException("ID invalido (anti path-traversal)");
            Arena ba=required(bid);
            if(!studioOpLocks.add(bid))throw new IllegalArgumentException("Operacion concurrente de Studio en "+bid);
            try{
                if(ba.match.state()==Match.State.LIVE||!ba.match.members().isEmpty())throw new IllegalArgumentException("No puedes guardar blueprint con partida en curso o jugadores dentro");
                Path targetDir=new File(blueprintsDir(),bid).toPath();
                Path tmpDir=targetDir.resolveSibling(bid+".tmp-"+System.nanoTime());
                java.nio.file.Files.createDirectories(tmpDir);
                ba.save();ba.world.save();
                File srcYml=new File(arenaDir,bid+".yml");
                java.nio.file.Files.copy(srcYml.toPath(),tmpDir.resolve("arena.yml"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                StringBuilder txt=new StringBuilder("# EMY-BED construccion.txt v1\n");
                int blocks=0,beds=0,emeralds=0,diamonds=0;
                int minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxY=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
                Set<Long> seenChunks=new HashSet<>();
                int r=Math.min(80,Math.max(48,ba.radius));
                int minScanY=Math.max(0,ba.floor-5),maxScanY=Math.min(ba.world.getMaxHeight()-1,140);
                for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                    if(!ba.world.getChunkAt(x>>4,z>>4).isLoaded())ba.world.getChunkAt(x>>4,z>>4).load(false);
                    for(int y=minScanY;y<=maxScanY;y++){
                        Block bk=ba.world.getBlockAt(x,y,z);Material m=bk.getType();if(m==Material.AIR)continue;
                        String bd=null;
                        try{Object o=Block.class.getMethod("getBlockData").invoke(bk);if(o!=null){String ds=o.getClass().getMethod("getAsString").invoke(o).toString();if(ds.contains("["))bd=ds;}}catch(Throwable ignored){}
                        txt.append(new StudioBlueprint.BlockEntry(x,y,z,m.name(),bd).formatLine()).append('\n');
                        blocks++;String n=m.name();
                        if(n.endsWith("_BED")||"BED_BLOCK".equals(n))beds++;
                        else if(m==Material.EMERALD_BLOCK)emeralds++;
                        else if(m==Material.DIAMOND_BLOCK)diamonds++;
                        seenChunks.add((((long)(x>>4))<<32)^((z>>4)&0xffffffffL));
                        if(x<minX)minX=x;if(x>maxX)maxX=x;if(y<minY)minY=y;if(y>maxY)maxY=y;if(z<minZ)minZ=z;if(z>maxZ)maxZ=z;
                    }
                }
                if(blocks==0){minX=minY=minZ=maxX=maxY=maxZ=0;}
                byte[] buildBytes=txt.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                java.nio.file.Files.write(tmpDir.resolve("construccion.txt"),buildBytes);
                String sha=StudioBlueprint.sha256Hex(buildBytes);
                String biome=detectArenaBiome(ba);
                int npcs=ba.spawn==null?0:(ba.spawn.length*2+(ba.mode==Match.Mode.BLITZ?1:0));
                int gens=emeralds+diamonds+(ba.generator==null?0:ba.generator.length);
                String meta=StudioBlueprint.buildMetadataJson(bid,mcVer,biome,blocks,seenChunks.size(),beds/2,gens,npcs,minX,minY,minZ,maxX,maxY,maxZ,sha,java.time.Instant.now().toString());
                java.nio.file.Files.write(tmpDir.resolve("metadata.json"),meta.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StudioBlueprint.atomicReplaceDir(tmpDir,targetDir);
                long kb=StudioBlueprint.folderSizeBytes(targetDir)/1024L;
                msg(s,"\u00a7a\u2713 Blueprint guardado: \u00a7f"+targetDir+" \u00a77("+blocks+" bloques, "+seenChunks.size()+" chunks, "+kb+" KB)");
            }finally{studioOpLocks.remove(bid);}
            return;
        }
        if(op.equals("rebuild")){
            if(args.length<3)throw new IllegalArgumentException("/bed studio rebuild <arena> [--dry-run] [--json] [--quiet]");
            String rid=args[2].toLowerCase(Locale.ROOT);
            prelobbyCache.remove(rid);customIntroCache.remove(rid);
            if(!StudioBlueprint.isSafeArenaId(rid)){
                List<StudioBlueprint.Issue> es=Collections.singletonList(new StudioBlueprint.Issue(0,"INVALID_ID","ID invalido (anti path-traversal)"));
                if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(false,"rebuild",rid,mcVer,dryRun,es,Collections.emptyList(),Collections.emptyMap()));return;}
                throw new IllegalArgumentException("ID invalido (anti path-traversal)");
            }
            Path bpDir=new File(blueprintsDir(),rid).toPath();
            StudioBlueprint.ValidationResult vr=StudioBlueprint.validateBlueprintDir(bpDir,mcVer);
            if(!vr.errors.isEmpty())logStudioApplyErrors("rebuild",rid,vr.errors);
            Map<String,Object> st=new LinkedHashMap<>();
            st.put("blocks",vr.blockCount);st.put("biome",vr.biome);st.put("sha256",vr.actualSha256);
            if(dryRun||!vr.ok){
                if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(vr.ok,"rebuild",rid,mcVer,dryRun,vr.errors,vr.warnings,st));return;}
                if(quietOut){s.sendMessage((vr.ok?"OK":"ERROR")+" rebuild "+rid+" dry_run="+dryRun+" blocks="+vr.blockCount);return;}
                if(vr.ok)msg(s,"\u00a7a\u2713 Dry-run OK: "+rid+" ("+vr.blockCount+" bloques, bioma="+vr.biome+")");
                else for(StudioBlueprint.Issue it:vr.errors)msg(s,"\u00a7c\u2717 "+it.message);
                return;
            }
            if(!studioOpLocks.add(rid))throw new IllegalArgumentException("Operacion concurrente de Studio en "+rid);
            try{
                Arena existing=arenas.get(rid);
                if(existing!=null&&(existing.match.state()==Match.State.LIVE||!existing.match.members().isEmpty()||!existing.world.getPlayers().isEmpty())){
                    int cnt=existing.match.members().size()+existing.world.getPlayers().size();
                    List<StudioBlueprint.Issue> es=Collections.singletonList(new StudioBlueprint.Issue(0,"OCCUPIED","Arena ocupada ("+cnt+" jugador(es) dentro)"));
                    if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(false,"rebuild",rid,mcVer,false,es,Collections.emptyList(),st));return;}
                    throw new IllegalArgumentException("Arena ocupada ("+cnt+" jugador(es) dentro)");
                }
                long t0=System.currentTimeMillis();
                File tpl=new File(getDataFolder(),"world_templates/"+rid);
                if(existing!=null&&existing.world!=null){
                    World oldW=existing.world;
                    Path oldDir=oldW.getWorldFolder().toPath();
                    arenas.remove(rid);worlds.remove(oldW);
                    Bukkit.unloadWorld(oldW,false);
                    StudioBlueprint.deleteTree(oldDir);
                }
                StudioBlueprint.deleteTree(tpl.toPath());
                World fresh=Studio.open(rid,true);
                File dstYml=new File(arenaDir,rid+".yml");
                java.nio.file.Files.copy(bpDir.resolve("arena.yml"),dstYml.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Arena rebuilt=Arena.load(rid,fresh,dstYml);
                for(StudioBlueprint.BlockEntry be:vr.entries)applyConstructEntry(rebuilt,be);
                if(vr.biome!=null&&!vr.biome.isEmpty())applyArenaBiome(fresh,vr.biome);
                fresh.save();rebuilt.save();register(rebuilt);
                flushAndUpdateTemplate(rebuilt,tpl);
                Arena liveRebuilt=arenas.getOrDefault(rid,rebuilt);
                lastArenaResetMs.put(rid,Math.max(0L,System.currentTimeMillis()-t0));
                ArenaLiveAuditor.Report aud=runLiveAudit(liveRebuilt);
                String valErr=liveRebuilt.validate();
                List<StudioBlueprint.Issue> errs=new ArrayList<>();
                if(valErr!=null)errs.add(new StudioBlueprint.Issue(0,"VALIDATE",valErr));
                for(ArenaLiveAuditor.Finding fn:aud.findings)if(fn.status==ArenaLiveAuditor.Status.BLOQUEANTE)errs.add(new StudioBlueprint.Issue(0,"CHECK",fn.message));
                boolean ok=errs.isEmpty();
                st.put("elapsed_ms",lastArenaResetMs.get(rid));
                if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(ok,"rebuild",rid,mcVer,false,errs,vr.warnings,st));return;}
                if(quietOut){s.sendMessage((ok?"OK":"ERROR")+" rebuild "+rid+" blocks="+vr.blockCount+" ms="+lastArenaResetMs.get(rid));return;}
                msg(s,(ok?"\u00a7a\u2713 ":"\u00a7e\u26a0 ")+"Rebuild "+rid+": "+vr.blockCount+" bloques en "+lastArenaResetMs.get(rid)+" ms");
            }finally{studioOpLocks.remove(rid);}
            return;
        }
        if(op.equals("apply")){
            if(args.length<4)throw new IllegalArgumentException("/bed studio apply <arena> <archivo> [--dry-run] [--json] [--quiet]");
            String aid=args[2].toLowerCase(Locale.ROOT);
            if(!StudioBlueprint.isSafeArenaId(aid))throw new IllegalArgumentException("ID invalido");
            Arena aa=required(aid);
            File src=new File(args[3]);
            if(!src.isFile())src=new File(new File(blueprintsDir(),aid),args[3]);
            List<StudioBlueprint.Issue> errs=new ArrayList<>();
            List<StudioBlueprint.BlockEntry> parsed=new ArrayList<>();
            if(!src.isFile()){errs.add(new StudioBlueprint.Issue(0,"NOT_FOUND","No existe "+args[3]));}
            else{
                String[] lines=new String(java.nio.file.Files.readAllBytes(src.toPath()),java.nio.charset.StandardCharsets.UTF_8).split("\\r?\\n");
                for(int i=0;i<lines.length;i++){
                    try{StudioBlueprint.BlockEntry be=StudioBlueprint.parseLine(lines[i],i+1);if(be!=null)parsed.add(be);}
                    catch(IllegalArgumentException ex){errs.add(new StudioBlueprint.Issue(i+1,"PARSE_ERROR",ex.getMessage()));}
                }
            }
            if(!errs.isEmpty())logStudioApplyErrors("apply",aid,errs);
            boolean ok=errs.isEmpty();
            if(ok&&!dryRun){for(StudioBlueprint.BlockEntry be:parsed)applyConstructEntry(aa,be);aa.world.save();}
            Map<String,Object> st=new LinkedHashMap<>();st.put("blocks",parsed.size());
            if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(ok,"apply",aid,mcVer,dryRun,errs,Collections.emptyList(),st));return;}
            if(quietOut){s.sendMessage((ok?"OK":"ERROR")+" apply "+aid+" blocks="+parsed.size());return;}
            msg(s,ok?("\u00a7a\u2713 Apply "+aid+": "+parsed.size()+" bloques"+(dryRun?" (dry-run)":"")):("\u00a7c\u2717 Apply "+aid+": "+errs.size()+" error(es)"));
            return;
        }
        if(op.equals("stats")){
            if(args.length<3)throw new IllegalArgumentException("/bed studio stats <arena> [--json] [--quiet]");
            String sid=args[2].toLowerCase(Locale.ROOT);
            if(!StudioBlueprint.isSafeArenaId(sid))throw new IllegalArgumentException("ID invalido");
            Arena sa=required(sid);
            Map<String,Object> st=scanArenaStats(sa);
            if(jsonOut){s.sendMessage(StudioBlueprint.buildJsonResponse(true,"stats",sid,mcVer,null,Collections.emptyList(),Collections.emptyList(),st));return;}
            if(quietOut){s.sendMessage("OK stats "+sid+" blocks="+st.get("blocks")+" chunks="+st.get("chunks")+" beds="+st.get("beds")+" lights="+st.get("lights"));return;}
            msg(s,"\u00a7b\u2726 Stats "+sid+": \u00a7f"+st.get("blocks")+" bloques \u00a78| \u00a7f"+st.get("chunks")+" chunks \u00a78| \u00a7fCamas: "+st.get("beds")+" \u00a78| \u00a7fGens: "+st.get("generators")+" \u00a78| \u00a7fLuces: "+st.get("lights")+" \u00a78| \u00a7fPlantilla: "+st.get("template_kb")+" KB \u00a78| \u00a7fBlueprint: "+st.get("blueprint_kb")+" KB \u00a78| \u00a7fReset: "+st.get("last_reset_ms"));
            return;
        }
        if(op.equals("bossbar")){
            String sub=args.length>=3?args[2].toLowerCase(Locale.ROOT):"status";
            if("clear".equals(sub)){bossBarService.clearAll();BossBarAdapter.clearAll();}
            else if("reload".equals(sub)){
                File bf=new File(getDataFolder(),"bossbar.yml");
                if(!bf.exists())try{saveResource("bossbar.yml",false);}catch(Throwable ignored){}
                if(bf.exists())yamlStore.put("bossbar.yml",org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(bf));
                applyBossBarYaml();
                bossBarService.clearAll();BossBarAdapter.clearAll();
                msg(s,"\u00a7a\u2713 bossbar.yml recargado (global="+(bossBarService.isGlobalEnabled()?"ON":"OFF")+")");
            }else if("preview".equals(sub)){
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores pueden previsualizar BossBar");
                if(args.length<4)throw new IllegalArgumentException("/bed studio bossbar preview <lobby|waiting|starting|event|critical>");
                Player pp=(Player)s;
                BossBarService.Section sec;
                try{sec=BossBarService.Section.valueOf(args[3].toUpperCase(Locale.ROOT));}
                catch(IllegalArgumentException ex){throw new IllegalArgumentException("Seccion invalida: lobby|waiting|starting|event|critical");}
                BossBarService.SectionConfig sc=bossBarService.configFor(sec);
                Map<String,String> pv=new HashMap<>();
                pv.put("arena","Laberinto Claro");pv.put("players","4");pv.put("max","8");
                pv.put("countdown","5");pv.put("event","DIAMANTE II");pv.put("time","01:30");
                pv.put("team","Rojo");pv.put("mode","Cl\u00e1sico");
                String txt=BossBarService.formatPlaceholders(sc.resolveFrame(System.currentTimeMillis()),pv);
                long nowMs=System.currentTimeMillis();
                BossBarService.Priority pr=sec==BossBarService.Section.CRITICAL?BossBarService.Priority.CRITICAL
                        :sec==BossBarService.Section.EVENT?BossBarService.Priority.EVENT
                        :(sec==BossBarService.Section.WAITING||sec==BossBarService.Section.STARTING)?BossBarService.Priority.START
                        :BossBarService.Priority.BASE;
                bossBarService.setPlayerAlert(pp.getUniqueId(),txt,sc.progress,sc.resolveColor(nowMs),sc.style,pr,nowMs,5000L);
                BossBarService.BarState ds=bossBarService.resolveIfDirty(pp.getUniqueId(),null,nowMs);
                if(ds!=null)BossBarAdapter.apply(pp,ds);
                msg(s,"\u00a7b\u2726 Preview BossBar: \u00a7f"+sec.name()+" \u00a77(5s)");
            }
            msg(s,"[BossBar] adapter="+(BossBarAdapter.isModern()?"NATIVE_1.9+":"LEGACY_1.8.8")+" global="+(bossBarService.isGlobalEnabled()?"ON":"OFF")+" trackedPlayers="+bossBarService.trackedPlayers()+" trackedArenas="+bossBarService.trackedArenas()+" activeBars="+BossBarAdapter.activeCount()+" caches=(prelobby:"+prelobbyCache.size()+",intro:"+customIntroCache.size()+")");
            return;
        }
        if(op.equals("introinfo")){
            if(args.length<3)throw new IllegalArgumentException("/bed studio introinfo <arena>");
            Arena ia=required(args[2].toLowerCase(Locale.ROOT));
            CustomIntroConfig ic=loadCustomIntroConfig(ia.id);
            if(ic==null){
                msg(s,"[Intro] "+ia.id+" source=GLOBAL(cameras.yml) prelobby_blocks="+countPrelobbyBlocks(ia));
            }else{
                msg(s,"[Intro] "+ia.id+" source=CUSTOM duration="+ic.durationSec+"s shots="+ic.shots.size()+" end_sound="+ic.endSound+" prelobby_blocks="+countPrelobbyBlocks(ia));
            }
            return;
        }
        if(op.equals("prelobby")){
            if(args.length<4)throw new IllegalArgumentException("/bed studio prelobby <arena> <build|clear|status>");
            Arena pa=required(args[2].toLowerCase(Locale.ROOT));
            String action=args[3].toLowerCase(Locale.ROOT);
            int n=action.equals("build")?ensurePrelobbyBuilt(pa):(action.equals("clear")?clearPrelobby(pa):countPrelobbyBlocks(pa));
            Location sp=findPrelobbyPlatform(pa);
            msg(s,"[Prelobby] "+pa.id+" action="+action+" blocks="+n+" spawn=("+sp.getX()+", "+sp.getY()+", "+sp.getZ()+") tracked="+activePrelobbyCells.getOrDefault(pa.id,Collections.emptyList()).size());
            return;
        }
        if(op.equals("auditbackrooms")){
            Arena br=required("backrooms_4t");
            for(String line:BackroomsBuilder.auditLiveWorld(br.world))msg(s,line);
            return;
        }
        if(op.equals("rebuildbackrooms")){
            Arena br=required("backrooms_4t");
            BackroomsBuilder.BuildSummary sum=BackroomsBuilder.rebuild(br);
            File tpl=new File(getDataFolder(),"world_templates/backrooms_4t");
            try{flushAndUpdateTemplate(br,tpl);}catch(Throwable ex){getLogger().warning("[Backrooms] Template: "+ex.getMessage());}
            msg(s,"\u00a7a\u2713 backrooms_4t reconstruida: "+sum.totalBlocks+" bloques (birch_log="+sum.birchLogCount+", walls="+sum.wallBlocks+", cols="+sum.columnBlocks+", ceil="+sum.ceilingBlocks+")");
            msg(s,"Mid: "+sum.midCoord);
            for(String bc:sum.baseCoords)msg(s,"Base: "+bc);
            for(String dc:sum.diamondCoords)msg(s,"Diamante: "+dc);
            return;
        }
        if(op.equals("bootstrap")){
            String[] names={"demo_classic","demo_blitz","demo_fracture"};
            int created=0,skipped=0;
            for(String name:names){
                if(arenas.containsKey(name)){skipped++;continue;}
                if(name.equals("demo_classic"))studio(s,new String[]{"studio","classic",name,"2"});
                else if(name.equals("demo_blitz"))studio(s,new String[]{"studio","blitz",name,"2"});
                else studio(s,new String[]{"studio","fracture",name});
                created++;
            }
            msg(s,"Bootstrap completado: "+created+" creadas, "+skipped+" ya existian.");
            return;
        }
        if(args.length<3)throw new IllegalArgumentException("Indica ID");
        String id=args[2].toLowerCase(Locale.ROOT);
        if(op.equals("create")||op.equals("quick")||op.equals("blitz")||op.equals("import")||op.equals("fracture")||op.equals("classic")){
            if(args.length!=(op.equals("fracture")?3:4))throw new IllegalArgumentException("/rx studio "+op+" <id> <2-8>");
            if(!Studio.idValid(id)||arenas.containsKey(id)||arenas.size()>=maxArenas)throw new IllegalArgumentException("ID ocupado/invalido o limite de arenas");
            int n=op.equals("fracture")?2:Integer.parseInt(args[3]);if(n<2||n>8)throw new IllegalArgumentException("2-8 equipos");
            File f=new File(arenaDir,id+".yml");if(f.exists())throw new IllegalArgumentException("Ya existe la configuracion");
            World w=Studio.open(id,!op.equals("import"));
            Arena a=new Arena(id,w,f,n);if(op.equals("fracture"))a.mode=Match.Mode.FRACTURE;if(op.equals("blitz"))a.mode=Match.Mode.BLITZ;if(op.equals("classic")){a.mode=Match.Mode.CLASSIC;a.physicalEconomy=true;}a.resetMatch();register(a);
            if(!op.equals("import"))Studio.generate(a,id.hashCode());
            else {a.floor=0;a.radius=128;}
            a.save();
            if(op.equals("quick")||op.equals("blitz")||op.equals("fracture")||op.equals("classic")){
                String err=a.validate();if(err!=null)throw new IllegalArgumentException(err);a.published=true;
            }
            a.save();msg(s,a.published?"Arena lista: /rx join "+id:"Borrador "+id+" creado. /rx studio edit "+id+" y wizard "+id);
            if(a.mode==Match.Mode.CLASSIC&&!a.physicalEconomy)msg(s,"Aviso: arena CLASSIC con nexo BEACON heredado (sin camas reales ni economia fisica). Para la experiencia completa usa /rx studio classic "+id+" <2-8>.");
            return;
        }
        if(op.equals("load")){
            File ymlF=new File(arenaDir,id+".yml");
            if(!ymlF.isFile())throw new IllegalArgumentException("No existe arenas/"+id+".yml");
            World lw=Studio.open(id,false);
            try{lw.setAutoSave(false);lw.setKeepSpawnInMemory(false);}catch(Throwable ignored){}
            Arena la=Arena.load(id,lw,ymlF);register(la);
            File tpl=new File(getDataFolder(),"world_templates/"+id);
            try{ArenaWorldResetter.ensureTemplate(lw.getWorldFolder().toPath(),tpl.toPath());}catch(Throwable ignored){}
            msg(s,"\u00a7a\u2713 Arena "+id+" cargada en vivo");return;
        }
        Arena a=required(id);
        if(op.equals("check")){
            ArenaLiveAuditor.Report rep=runLiveAudit(a);
            if(jsonOut){
                List<StudioBlueprint.Issue> es=new ArrayList<>();List<String> ws=new ArrayList<>();
                for(ArenaLiveAuditor.Finding fn:rep.findings){
                    if(fn.status==ArenaLiveAuditor.Status.BLOQUEANTE)es.add(new StudioBlueprint.Issue(0,"CHECK",fn.message));
                    else if(fn.status==ArenaLiveAuditor.Status.AVISO)ws.add(fn.message);
                }
                Map<String,Object> st=new LinkedHashMap<>();st.put("overall",rep.overall().name());st.put("findings",rep.findings.size());
                s.sendMessage(StudioBlueprint.buildJsonResponse(!rep.hasBlockers(),"check",a.id,mcVer,null,es,ws,st));return;
            }
            if(quietOut){s.sendMessage((rep.hasBlockers()?"ERROR":"OK")+" check "+a.id+" overall="+rep.overall().name()+" findings="+rep.findings.size());return;}
            if(rep.findings.isEmpty())msg(s,"\u00a7a\u2713 LISTO: "+a.id+" sin hallazgos");
            else for(ArenaLiveAuditor.Finding fn:rep.findings)msg(s,fn.format());
            return;
        }
        if(op.equals("save")){
            a.world.save();
            File tpl=new File(getDataFolder(),"world_templates/"+a.id);
            boolean updated=false;
            try{updated=ArenaWorldResetter.updateTemplate(a.world.getWorldFolder().toPath(),tpl.toPath());}catch(Throwable ex){getLogger().warning("[ArenaSave] "+a.id+": "+ex.getMessage());}
            if(!updated)throw new IllegalArgumentException("No se pudo actualizar world_templates/"+a.id+" (verifica level.dat y region/)");
            ArenaLiveAuditor.Report rep=runLiveAudit(a);
            msg(s,rep.hasBlockers()?"\u00a7e\u26a0 Guardada con "+rep.findings.size()+" hallazgo(s)":"\u00a7a\u2713 LISTO: "+a.id+" guardada y plantilla actualizada");
            return;
        }
        if(op.equals("validate")){
            String err=a.validate();
            if(jsonOut){
                List<StudioBlueprint.Issue> es=err==null?Collections.emptyList():Collections.singletonList(new StudioBlueprint.Issue(0,"VALIDATE",err));
                s.sendMessage(StudioBlueprint.buildJsonResponse(err==null,"validate",a.id,mcVer,null,es,Collections.emptyList(),Collections.emptyMap()));return;
            }
            if(quietOut){s.sendMessage((err==null?"OK":"ERROR")+" validate "+a.id+(err==null?"":" "+err));return;}
            msg(s,err==null?"Validacion correcta.":"Pendiente: "+err);return;
        }
        if(op.equals("start")){if(a.match.start()){startPlayers(a);msg(s,"Partida iniciada");}else throw new IllegalArgumentException("Se necesitan al menos 2 jugadores");return;}
        if(a.resetting||!a.match.members().isEmpty()||a.match.state()==Match.State.LIVE||a.match.state()==Match.State.FINISHED)throw new IllegalArgumentException("Arena ocupada");
        switch(op){
            case "unpublish": a.published=false;a.save();msg(s,"Borrador editable");break;
            case "publish": {
                if(Journal.file(a).exists())throw new IllegalArgumentException("Journal pendiente; revisa log");
                String err=a.validate();if(err!=null)throw new IllegalArgumentException(err);
                if(!a.world.getPlayers().isEmpty())throw new IllegalArgumentException("Sal del mundo antes de publicar (/rx studio exit "+id+")");
                ArenaLiveAuditor.Report aud=runLiveAudit(a);
                if(aud.hasBlockers()){
                    for(ArenaLiveAuditor.Finding fn:aud.findings)if(fn.status==ArenaLiveAuditor.Status.BLOQUEANTE)msg(s,fn.format());
                    throw new IllegalArgumentException("Corrige los bloqueantes antes de publicar (/bed studio check "+id+")");
                }
                a.world.save();a.published=true;a.resetMatch();a.save();msg(s,"Publicada: /rx join "+a.id);break;}
            case "edit": {
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugador");
                Player p=(Player)s;if(arena(p)!=null||a.published)throw new IllegalArgumentException("Sal de partida o despublica");
                Location loc=a.relay!=null?a.relay:a.world.getSpawnLocation();
                p.teleport(loc);msg(s,"Studio: "+a.id+"; usa creativo y mark; guarda al publicar");break;}
            case "wizard": {
                if(!(s instanceof Player)||!editor((Player)s,a)||!((Player)s).getWorld().equals(a.world))throw new IllegalArgumentException("Entra a un borrador primero");
                wizard((Player)s,a);break;}
            case "tour": {
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugador");
                Player p=(Player)s;
                if(studioTours.containsKey(p.getUniqueId())){stopTour(p,true);msg(p,"Recorrido cancelado");break;}
                startTour(p,a);break;
            }
            case "exit": {
                if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugador");
                Player p=(Player)s;if(arena(p)!=null)throw new IllegalArgumentException("Usa /rx leave");
                stopTour(p,false);if(studioTemplates!=null)studioTemplates.release(p.getUniqueId());if(studioSessions!=null)studioSessions.release(p.getUniqueId());p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());msg(s,"Fuera del Studio");break;}
            case "mark":{
                if(a.published||!(s instanceof Player)||args.length<4)throw new IllegalArgumentException("Despublica y entra al mundo");
                Player p=(Player)s;if(!p.getWorld().equals(a.world))throw new IllegalArgumentException("Entra al mundo");
                Location l=p.getLocation().getBlock().getLocation().add(.5,0,.5);l.setYaw(p.getLocation().getYaw());
                String type=args[3].toLowerCase(Locale.ROOT);
                if(type.equals("relay"))a.relay=l;
                else{
                    if(args.length!=5)throw new IllegalArgumentException("Indica numero de equipo");
                    int t=Integer.parseInt(args[4])-1;if(t<0||t>=a.spawn.length)throw new IllegalArgumentException("Equipo invalido");
                    if(type.equals("spawn"))a.spawn[t]=l;else if(type.equals("generator"))a.generator[t]=l;else if(type.equals("diamonds"))a.diamonds[t]=l;else if(type.equals("anchor")){
                        Block b=p.getTargetBlock((Set<Material>)null,6);
                        ClassicBed bed=a.usesBeds()&&b!=null?ClassicBed.detect(b):null;
                        if(b==null||bed==null&&!b.getType().isSolid())throw new IllegalArgumentException("Mira un bloque solido o una cama completa a menos de 6 bloques");
                        a.beds[t]=bed;
                        a.anchor[t]=bed==null?b.getLocation():bed.foot.getLocation();
                    }else throw new IllegalArgumentException("Marcador invalido");
                }
                a.save();msg(s,"Marcador guardado");break;}
            case "options":{
                if(a.published||args.length!=7)throw new IllegalArgumentException("/rx studio options <id> <EVOLUTION|CLASSIC|BLITZ> <1-4> <16-256> <suelo>");
                Match.Mode mode=Match.Mode.valueOf(args[3].toUpperCase(Locale.ROOT));int cap=Integer.parseInt(args[4]),r=Integer.parseInt(args[5]),floor=Integer.parseInt(args[6]);
                if(mode==Match.Mode.FRACTURE&&a.geometry==null){boolean bedsReady=true;for(ClassicBed cb:a.beds)if(cb==null)bedsReady=false;if(!bedsReady)throw new IllegalArgumentException("Crea mapa FRACTURE con /rx studio fracture <id> o marca una cama por equipo");}
                if(cap<1||cap>4||r<16||r>256||floor<-64||floor>=a.world.getMaxHeight()-5)throw new IllegalArgumentException("Opciones invalidas");
                a.capacity=cap;a.mode=mode;a.defaultMode=mode;a.radius=r;a.floor=floor;a.resetMatch();a.save();msg(s,"Opciones guardadas");
                if(mode==Match.Mode.CLASSIC&&!a.physicalEconomy)msg(s,"Aviso: arena CLASSIC con nexo BEACON heredado (sin camas reales ni economia fisica). Para la experiencia completa usa /rx studio classic "+a.id+" <2-8>.");
                break;}
            default:throw new IllegalArgumentException("Studio desconocido");
        }
    }
    @Override public List<String> onTabComplete(CommandSender s,Command cmd,String alias,String[] a){
        boolean isAdm=isAdminSender(s);
        Collection<String> options=Collections.emptyList();
        if(a.length==1){
            options=isAdm?CommandSurface.rootCompletions(true):Arrays.asList("join","leave","stats","top","cosmetics");
        }
        else if(!isAdm&&(a[0].equalsIgnoreCase("admin")||a[0].equalsIgnoreCase("setlobby")||a[0].equalsIgnoreCase("settop")||a[0].equalsIgnoreCase("reload")||a[0].equalsIgnoreCase("studio")||a[0].equalsIgnoreCase("buildmode")||a[0].equalsIgnoreCase("test")||a[0].equalsIgnoreCase("permisos")||a[0].equalsIgnoreCase("pvp")||a[0].equalsIgnoreCase("jump"))){
            return Collections.emptyList();
        }
        else if(a.length==2&&a[0].equalsIgnoreCase("setup")&&permissions.has(s,PermissionService.SETUP))options=arenas.keySet();
        else if(a.length==2&&(a[0].equalsIgnoreCase("join")||a[0].equalsIgnoreCase("jugar"))){List<String> p=new ArrayList<>();for(Arena ar:arenas.values())if(ar.published)p.add(ar.id);options=p;}
        else if(a.length==2&&(a[0].equalsIgnoreCase("defensa")||a[0].equalsIgnoreCase("defense")))options=Arrays.asList("menu");
        else if(a.length==2&&a[0].equalsIgnoreCase("poder"))options=Arrays.asList("1","2","3");
        else if(a[0].equalsIgnoreCase("permisos")&&permissions.has(s,PermissionService.ADMIN)){
            if(a.length==2)options=Arrays.asList("info","proveedor","diagnostico","grant","revoke");
            else if(a.length==3&&(a[1].equalsIgnoreCase("grant")||a[1].equalsIgnoreCase("revoke"))){
                List<String> names=new ArrayList<>();for(Player online:Bukkit.getOnlinePlayers())names.add(online.getName());options=names;
            }
            else if(a.length==4&&(a[1].equalsIgnoreCase("grant")||a[1].equalsIgnoreCase("revoke")))options=PermissionService.KNOWN;
        }
        else if(permissions.has(s,PermissionService.ADMIN)&&a[0].equalsIgnoreCase("test")){
            if(a.length==2)options=Arrays.asList("iniciar","fin","nightgold","event");
            else if(a.length==3)options=arenas.keySet();
            else if(a.length==4&&a[1].equalsIgnoreCase("event"))options=Arrays.asList("bloques","chispas","viento");
        }
        else if(permissions.has(s,PermissionService.ADMIN)&&a[0].equalsIgnoreCase("pvp")){
            if(a.length==2)options=Arrays.asList("preset","reload");
            else if(a.length==3&&a[1].equalsIgnoreCase("preset"))options=Arrays.asList("bedwars_classic","hy_smooth","vanilla");
        }
        else if(permissions.has(s,PermissionService.ADMIN)&&a[0].equalsIgnoreCase("jump")){
            if(a.length==2)options=Arrays.asList("tnt","fireball");
        }
        else if(isAdm&&a[0].equalsIgnoreCase("editor")){
            if(a.length==2){List<String> opts=new ArrayList<>(arenas.keySet());opts.addAll(Arrays.asList("undo","redo","history","revert","autochests","save","exit"));options=opts;}
            else if(a.length==3&&a[1].equalsIgnoreCase("save"))options=Collections.singletonList("keep");
            else if(a.length==3&&(a[1].equalsIgnoreCase("undo")||a[1].equalsIgnoreCase("redo")))options=Arrays.asList("1","2","3","5");
        }
        else if(isAdm&&a[0].equalsIgnoreCase("admin")){
            if(a.length==2)options=Arrays.asList("list","info","toggle","enable","disable","drain","rename","mode","category","clone","import","delete","reload","gui","setnpc","coins");
            else if(a.length==3&&a[1].equalsIgnoreCase("setnpc"))options=Arrays.asList("CLASSIC","BLITZ","FRACTURE");
            else if(a.length==3&&a[1].equalsIgnoreCase("coins"))options=Arrays.asList("give","set","take");
            else if(a.length==3&&!a[1].equalsIgnoreCase("list")&&!a[1].equalsIgnoreCase("reload")&&!a[1].equalsIgnoreCase("gui"))options=new ArrayList<>(arenas.keySet());
            else if(a.length==4&&a[1].equalsIgnoreCase("mode"))options=Arrays.asList("CLASSIC","BLITZ","FRACTURE");
            else if(a.length==4&&a[1].equalsIgnoreCase("category"))options=Arrays.asList("SOLO","DUOS","SQUADS");
            else if(a.length==4&&a[1].equalsIgnoreCase("delete"))options=Collections.singletonList("confirm");
        }
        else if(permissions.has(s,PermissionService.ADMIN)&&a[0].equalsIgnoreCase("studio")){
            if(a.length==2)options=Arrays.asList("bootstrap","fracture","classic","blitz","quick","create","import","edit","exit","wizard","tour","mark","options","validate","check","load","save","publish","unpublish","start","blueprint","rebuild","apply","status","stats");
            else if(a.length==3)options=arenas.keySet();
            else if(a.length==4&&a[1].equalsIgnoreCase("mark"))options=Arrays.asList("spawn","anchor","generator","diamonds","relay");
            else if(a.length==4&&a[1].equalsIgnoreCase("options"))options=Arrays.asList("EVOLUTION","CLASSIC","BLITZ","FRACTURE");
        }
        List<String> res=new ArrayList<>();String prefix=a[a.length-1].toLowerCase(Locale.ROOT);for(String opt:options)if(opt.toLowerCase(Locale.ROOT).startsWith(prefix))res.add(opt);return res;
    }
    private void join(Player p,Arena a)throws IOException{
        if(!p.hasPermission("recodex.bedwars.play"))throw new IllegalArgumentException("Sin permiso");
        if(a.match.test()&&!permissions.has(p,PermissionService.TEST))throw new IllegalArgumentException("Arena en modo TEST: solo administradores");
        if(a.match.state()==Match.State.LIVE||a.match.state()==Match.State.FINISHED)throw new IllegalArgumentException("Arena en partida");
        if(!players.containsKey(p.getUniqueId())&&!worlds.containsKey(p.getWorld())&&sessions.pending(p)&&!studioProRegistry.isEditing(p.getUniqueId())){
            sessions.discard(p);
        }
        disableFlightInProtectedArea(p);
        removeFromRankTeams(p);
        if(players.containsKey(p.getUniqueId())||worlds.containsKey(p.getWorld())||sessions.pending(p))throw new IllegalArgumentException("Sal del studio/partida o recupera tu sesion");
        if(a.resetting||!a.published||drainingArenas.contains(a.id.toLowerCase(Locale.ROOT))||!a.match.join(p.getUniqueId()))throw new IllegalArgumentException("Arena cerrada, en mantenimiento, llena o en partida");
        try{sessions.capture(p);}catch(IOException e){a.match.leave(p.getUniqueId());throw e;}
        players.put(p.getUniqueId(),a);
        try{Sessions.clear(p);ensurePrelobbyBuilt(a);Location joinLoc=findPrelobbyPlatform(a);if(!teleport(p,joinLoc))throw new IOException("Teleport fallido");Hud hud=huds.get(p.getUniqueId());if(hud==null){hud=new Hud(p);huds.put(p.getUniqueId(),hud);}clearIpShineFromBoard(hud.board);CarrierFeedback.clear(p);giveWaitingHotbar(p);Match.Member jm=a.match.member(p.getUniqueId());int initTeam=jm.team;syncTeamWool(p,initTeam);
        if(a.mode==Match.Mode.BLITZ){p.getInventory().setItem(2,item(Material.NETHER_STAR,"\u00a76\u2726 Votar Habilidad BLITZ","\u00a77Clic derecho: elegir habilidad","\u00a77Tambi\u00e9n: /bed vote"));}
        if(a.mode==Match.Mode.FRACTURE){p.getInventory().setItem(2,item(Material.BOOK,"\u00a7d\u2726 Mazo de Cartas","\u00a77Clic derecho: elegir carta pasiva"));p.getInventory().setItem(3,item(Material.NETHER_STAR,"\u00a7d\u2726 Elegir Poder","\u00a77Clic derecho: pre-elegir poder en prelobby"));}hud.update(p,a,jm,experience.directorFor(p.getUniqueId(),40),scoreboardTitleAnim());getServer().getScheduler().runTaskLater(this,()->{if(p.isOnline()&&arena(p)==a){Match.Member m2=a.match.member(p.getUniqueId());Hud h2=huds.get(p.getUniqueId());if(m2!=null&&h2!=null){clearIpShineFromBoard(h2.board);h2.update(p,a,m2,experience.directorFor(p.getUniqueId(),40),scoreboardTitleAnim());}}},1L);lastJoinNoticeMs.put(p.getUniqueId(),System.currentTimeMillis());syncVisibilityFor(p);}
        catch(Exception e){leave(p);throw new IOException("Entrada cancelada: "+e.getMessage(),e);}
    }
    private boolean teleport(Player p,Location loc){internal.add(p.getUniqueId());try{return p.teleport(loc);}finally{internal.remove(p.getUniqueId());}}
    private File prelobbyBlueprintFile(Arena a){
        File dir=new File(blueprintsDir(),a.id);
        boolean modern=io.recodex.bedwars.platform.ClassicBed.supported();
        File primary=new File(dir,modern?"prelobby.txt":"prelobby_1_8_8.txt");
        if(primary.isFile())return primary;
        File fallback=new File(dir,modern?"prelobby_1_8_8.txt":"prelobby.txt");
        return fallback.isFile()?fallback:null;
    }
    private void setCompatBlock(Block b,String modernMat,String legacyMat,byte legacyData){
        if(b==null)return;
        boolean modern=io.recodex.bedwars.platform.ClassicBed.supported();
        Material mat=null;
        if(modern){try{mat=Material.valueOf(modernMat);}catch(Throwable ignored){}}
        if(mat==null){try{mat=Material.valueOf(legacyMat);}catch(Throwable ignored){}}
        if(mat==null&&"SEA_LANTERN".equals(modernMat))mat=Material.GLOWSTONE;
        if(mat==null)mat=Material.STONE;
        b.setType(mat,false);
        if(!modern&&legacyData!=0){
            try{b.getClass().getMethod("setData",byte.class,boolean.class).invoke(b,legacyData,false);}
            catch(Throwable t){
                try{b.getClass().getMethod("setData",byte.class).invoke(b,legacyData);}catch(Throwable ignored){}
            }
        }
    }
    private void setPenthouseBlock(Block b,PenthousePrelobbyBuilder.BlockRole role){
        if(b==null||role==null)return;
        setCompatBlock(b,role.modernMaterial,role.legacyMaterial,role.legacyData);
    }
    private void setFalloutBlock(Block b,FalloutMapBuilder.BlockRole role){
        if(b==null||role==null)return;
        setCompatBlock(b,role.modernMaterial,role.legacyMaterial,role.legacyData);
    }
    private int ensurePrelobbyBuilt(Arena a){
        if(a==null||a.world==null)return 0;
        List<Arena.Cell> prev=activePrelobbyCells.get(a.id);
        if(prev!=null&&!prev.isEmpty())return prev.size();
        if(VaultTecPrelobbyBuilder.isFalloutArena(a.id)){
            int cy=VaultTecPrelobbyBuilder.DEFAULT_Y;
            // Ensure Refugio 77 map geometry exists when arena is freshly bootstrapped
            if(a.world.getBlockAt(0,FalloutMapBuilder.MID_Y,0).getType()==Material.AIR){
                for(FalloutMapBuilder.BlockSpec ms:FalloutMapBuilder.buildArena()){
                    int chx=ms.x>>4,chz=ms.z>>4;
                    if(!a.world.isChunkLoaded(chx,chz))a.world.loadChunk(chx,chz);
                    setFalloutBlock(a.world.getBlockAt(ms.x,ms.y,ms.z),ms.role);
                }
            }
            List<VaultTecPrelobbyBuilder.BlockSpec> specs=VaultTecPrelobbyBuilder.buildControlChamber(0,cy,0);
            List<Arena.Cell> placed=new ArrayList<>(specs.size());
            for(VaultTecPrelobbyBuilder.BlockSpec sp:specs){
                int chx=sp.x>>4,chz=sp.z>>4;
                if(!a.world.isChunkLoaded(chx,chz))a.world.loadChunk(chx,chz);
                Block blk=a.world.getBlockAt(sp.x,sp.y,sp.z);
                setCompatBlock(blk,sp.role.modernMaterial,sp.role.legacyMaterial,sp.role.legacyData);
                placed.add(new Arena.Cell(blk));
            }
            activePrelobbyCells.put(a.id,placed);
            getLogger().info("[Prelobby] "+a.id+": Camara de Control Vault-Tec ("+placed.size()+" bloques solidos, 0 BARRIER) en (0, "+cy+", 0)");
            return placed.size();
        }
        if(PenthousePrelobbyBuilder.usesPenthouse(a.mode==Match.Mode.BLITZ,a.id)){
            int cy=PenthousePrelobbyBuilder.DEFAULT_Y;
            // Clear any old floating BLITZ prelobby blocks inside safe sky zone [84..112] without touching map below
            for(int sx=-11;sx<=11;sx++){
                for(int sz=-11;sz<=11;sz++){
                    int chx=sx>>4,chz=sz>>4;
                    if(!a.world.isChunkLoaded(chx,chz))a.world.loadChunk(chx,chz);
                    for(int sy=84;sy<=Math.min(a.world.getMaxHeight()-1,112);sy++){
                        Block oldB=a.world.getBlockAt(sx,sy,sz);
                        if(oldB.getType()!=Material.AIR)oldB.setType(Material.AIR,false);
                    }
                }
            }
            List<PenthousePrelobbyBuilder.BlockSpec> specs=PenthousePrelobbyBuilder.buildCasino(0,cy,0);
            List<Arena.Cell> placed=new ArrayList<>(specs.size());
            for(PenthousePrelobbyBuilder.BlockSpec sp:specs){
                int chx=sp.x>>4,chz=sp.z>>4;
                if(!a.world.isChunkLoaded(chx,chz))a.world.loadChunk(chx,chz);
                Block blk=a.world.getBlockAt(sp.x,sp.y,sp.z);
                setPenthouseBlock(blk,sp.role);
                placed.add(new Arena.Cell(blk));
            }
            activePrelobbyCells.put(a.id,placed);
            getLogger().info("[Prelobby] "+a.id+": Penthouse de Cristal ("+placed.size()+" bloques solidos, 0 BARRIER) en (0, "+cy+", 0)");
            return placed.size();
        }
        File f=prelobbyBlueprintFile(a);
        if(f==null)return 0;
        List<StudioBlueprint.BlockEntry> entries=prelobbyCache.get(a.id);
        if(entries==null){
            entries=new ArrayList<>();
            try{
                String[] lines=new String(java.nio.file.Files.readAllBytes(f.toPath()),java.nio.charset.StandardCharsets.UTF_8).split("\\r?\\n");
                for(int i=0;i<lines.length;i++){
                    StudioBlueprint.BlockEntry be=StudioBlueprint.parseLine(lines[i],i+1);
                    if(be!=null)entries.add(be);
                }
                if(!entries.isEmpty())prelobbyCache.put(a.id,entries);
            }catch(Exception ex){
                getLogger().warning("[Prelobby] Error colocando "+a.id+": "+ex.getMessage());
                return 0;
            }
        }
        List<Arena.Cell> placed=new ArrayList<>(entries.size());
        for(StudioBlueprint.BlockEntry be:entries){
            int cx=be.x>>4,cz=be.z>>4;
            if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
            applyConstructEntry(a,be);
            placed.add(new Arena.Cell(a.world.getBlockAt(be.x,be.y,be.z)));
        }
        if(!placed.isEmpty()){
            Location sp=findPrelobbyPlatform(a);
            if(sp!=null&&a.world!=null){
                final org.bukkit.World pw=a.world;
                PrelobbyBorderBuilder.BlockQuery bq=new PrelobbyBorderBuilder.BlockQuery(){
                    @Override public boolean isAir(int x,int y,int z){return pw.getBlockAt(x,y,z).getType()==Material.AIR;}
                    @Override public boolean isSolidFloor(int x,int y,int z){Material m=pw.getBlockAt(x,y,z).getType();return m!=Material.AIR&&m.isSolid()&&!m.name().contains("CARPET");}
                    @Override public boolean isCarpet(int x,int y,int z){return pw.getBlockAt(x,y,z).getType().name().contains("CARPET");}
                };
                List<PrelobbyBorderBuilder.Coord> contour=PrelobbyBorderBuilder.computeContourBarriers(bq,sp.getBlockX(),sp.getBlockY(),sp.getBlockZ(),PrelobbyBorderBuilder.DEFAULT_RADIUS_LIMIT,PrelobbyBorderBuilder.DEFAULT_WALL_HEIGHT,PrelobbyBorderBuilder.DEFAULT_MAX_ITERATIONS);
                Material barMat=Studio.material("BARRIER","BARRIER");
                for(PrelobbyBorderBuilder.Coord bc:contour){
                    Block bb=pw.getBlockAt(bc.x,bc.y,bc.z);
                    if(bb.getType()==Material.AIR){bb.setType(barMat,false);placed.add(new Arena.Cell(bb));}
                }
            }
            activePrelobbyCells.put(a.id,placed);
        }
        spawnPrelobbyHolo(a);
        getLogger().info("[Prelobby] "+a.id+": "+placed.size()+" bloques colocados desde "+f.getName());
        return placed.size();
    }
    private void clearPrelobbyHolo(String arenaId){
        List<ArmorStand> list=prelobbyHolos.remove(arenaId);
        if(list!=null)for(ArmorStand as:list)if(as!=null&&as.isValid())as.remove();
    }
    private void spawnPrelobbyHolo(Arena a){
        clearPrelobbyHolo(a.id);
        if(a==null||a.world==null||!hasThematicPrelobby(a))return;
        if(a.world.getBlockAt(0,95,0).getType()==Material.AIR)return;
        String title="\u00a7a\u2726 "+ExperienceService.shortMapLabel(a.id).toUpperCase(Locale.ROOT)+" \u00a78\u00b7 \u00a7f"+a.mode.name();
        String sub="\u00a77Esperando jugadores...";
        String[] lines={title,sub};
        List<ArmorStand> list=new ArrayList<>(2);
        for(int i=0;i<lines.length;i++){
            Location l=new Location(a.world,0.5,98.1-(i*0.30),0.5);
            spawningPluginEntity=true;
            try{
                ArmorStand as=(ArmorStand)a.world.spawnEntity(l,EntityType.ARMOR_STAND);
                as.setVisible(false);as.setGravity(false);as.setBasePlate(false);as.setSmall(true);
                as.setCustomName(lines[i]);as.setCustomNameVisible(true);
                try{as.setMarker(true);}catch(Throwable ignored){}
                try{as.getClass().getMethod("setInvulnerable",boolean.class).invoke(as,true);}catch(Throwable ignored){}
                list.add(as);
            }catch(Throwable ignored){}finally{spawningPluginEntity=false;}
        }
        if(!list.isEmpty())prelobbyHolos.put(a.id,list);
    }
    private boolean hasThematicPrelobby(Arena a){
        return a!=null&&(VaultTecPrelobbyBuilder.isFalloutArena(a.id)||PenthousePrelobbyBuilder.usesPenthouse(a.mode==Match.Mode.BLITZ,a.id)||prelobbyBlueprintFile(a)!=null);
    }
    private void clearVaultGold(String arenaId){
        List<Item> list=vaultGoldItems.remove(arenaId);
        if(list!=null)for(Item it:list)if(it!=null&&it.isValid())it.remove();
    }
    private int clearPrelobby(Arena a){
        if(a==null||a.world==null)return 0;
        clearPrelobbyHolo(a.id);
        clearVaultGold(a.id);
        for(Match.Member vm:a.match.members())vaultRules.clearPlayer(vm.id);
        int cleared=0;
        List<Arena.Cell> cells=activePrelobbyCells.remove(a.id);
        if(cells!=null){
            for(Arena.Cell c:cells){
                Block b=a.world.getBlockAt(c.x,c.y,c.z);
                if(b.getType()!=Material.AIR){b.setType(Material.AIR,false);cleared++;}
            }
        }
        // Safety sweep for Vault-Tec Control Chamber prelobby (rx_fallout_4t at Y=114, antenna up to Y=131)
        if(VaultTecPrelobbyBuilder.isFalloutArena(a.id)){
            int vMaxY=Math.min(a.world.getMaxHeight()-1,132);
            for(int x=-10;x<=10;x++){
                for(int z=-10;z<=10;z++){
                    int cx=x>>4,cz=z>>4;
                    if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                    for(int y=111;y<=vMaxY;y++){
                        Block b=a.world.getBlockAt(x,y,z);
                        if(b.getType()!=Material.AIR){b.setType(Material.AIR,false);cleared++;}
                    }
                }
            }
        }
        // Safety sweep for any thematic Y=95 prelobby (FRACTURE, BLITZ, or CLASSIC Observatory)
        if(hasThematicPrelobby(a)){
            int tMaxY=Math.min(a.world.getMaxHeight()-1,112);
            int tMinY=a.mode==Match.Mode.BLITZ?84:93;
            int rad=11;
            for(int x=-rad;x<=rad;x++){
                for(int z=-rad;z<=rad;z++){
                    int cx=x>>4,cz=z>>4;
                    if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                    for(int y=tMinY;y<=tMaxY;y++){
                        Block b=a.world.getBlockAt(x,y,z);
                        if(b.getType()!=Material.AIR){b.setType(Material.AIR,false);cleared++;}
                    }
                }
            }
        }
        // Safety sweep across x,z in [-6,6], Y in [125,152] (removes barriers, chains, bars, lanterns, vines, glass, end_rods)
        int maxY=Math.min(a.world.getMaxHeight()-1,152);
        for(int x=-6;x<=6;x++){
            for(int z=-6;z<=6;z++){
                int cx=x>>4,cz=z>>4;
                if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                for(int y=125;y<=maxY;y++){
                    Block b=a.world.getBlockAt(x,y,z);
                    if(b.getType()!=Material.AIR){b.setType(Material.AIR,false);cleared++;}
                }
            }
        }
        if(cleared>0)getLogger().info("[Prelobby] "+a.id+": "+cleared+" bloques retirados");
        return cleared;
    }
    private int countPrelobbyBlocks(Arena a){
        if(a==null||a.world==null)return 0;
        int count=0,maxY=Math.min(a.world.getMaxHeight()-1,152);
        for(int x=-6;x<=6;x++){
            for(int z=-6;z<=6;z++){
                int cx=x>>4,cz=z>>4;
                if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                for(int y=125;y<=maxY;y++){
                    if(a.world.getBlockAt(x,y,z).getType()!=Material.AIR)count++;
                }
            }
        }
        if(hasThematicPrelobby(a)){
            if(a.mode==Match.Mode.FRACTURE){
                int fMaxY=Math.min(a.world.getMaxHeight()-1,102);
                for(int x=-7;x<=7;x++){
                    for(int z=-7;z<=7;z++){
                        int cx=x>>4,cz=z>>4;
                        if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                        for(int y=94;y<=fMaxY;y++){
                            if(a.world.getBlockAt(x,y,z).getType()!=Material.AIR)count++;
                        }
                    }
                }
            }else if(a.mode==Match.Mode.BLITZ){
                int bMaxY=Math.min(a.world.getMaxHeight()-1,112);
                for(int x=-11;x<=11;x++){
                    for(int z=-11;z<=11;z++){
                        int cx=x>>4,cz=z>>4;
                        if(!a.world.isChunkLoaded(cx,cz))a.world.loadChunk(cx,cz);
                        for(int y=84;y<=bMaxY;y++){
                            if(a.world.getBlockAt(x,y,z).getType()!=Material.AIR)count++;
                        }
                    }
                }
            }
        }
        return count;
    }
    private Location findPrelobbyPlatform(Arena a){
        if(a==null||a.world==null||a.relay==null)return a==null?null:a.relay;
        int cx0=0>>4,cz0=0>>4;
        if(!a.world.isChunkLoaded(cx0,cz0))a.world.loadChunk(cx0,cz0);
        boolean y95Prelobby=hasThematicPrelobby(a);
        if(VaultTecPrelobbyBuilder.isFalloutArena(a.id)&&a.world.getBlockAt(0,VaultTecPrelobbyBuilder.DEFAULT_Y,0).getType().isSolid()){
            return new Location(a.world,0.5,VaultTecPrelobbyBuilder.DEFAULT_Y+1.0,0.5,0.0f,15.0f);
        }
        if(PenthousePrelobbyBuilder.usesPenthouse(a.mode==Match.Mode.BLITZ,a.id)&&a.world.getBlockAt(0,PenthousePrelobbyBuilder.DEFAULT_Y,0).getType().isSolid()){
            return new Location(a.world,0.5,PenthousePrelobbyBuilder.DEFAULT_Y+1.0,0.5,0.0f,15.0f);
        }
        if(y95Prelobby&&a.world.getBlockAt(0,95,0).getType().isSolid()){
            // La Bóveda del Cielo (blitz_citadel_8t): safe spawn at (0.5,96.0,5.5) facing skylight & mini-bazar
            if("blitz_citadel_8t".equalsIgnoreCase(a.id)&&!a.world.getBlockAt(0,96,5).getType().isSolid()&&!a.world.getBlockAt(0,97,5).getType().isSolid()){
                return new Location(a.world,0.5,96.0,5.5,180.0f,0.0f);
            }
            // If central pedestal occupies (0,96,0) (e.g. Observatory), spawn safely at (0.5,96.0,4.5) facing center!
            if(a.world.getBlockAt(0,96,0).getType().isSolid()&&!a.world.getBlockAt(0,96,4).getType().isSolid()&&!a.world.getBlockAt(0,97,4).getType().isSolid()){
                return new Location(a.world,0.5,96.0,4.5,180.0f,0.0f);
            }
            if(!a.world.getBlockAt(0,96,0).getType().isSolid()&&!a.world.getBlockAt(0,97,0).getType().isSolid()){
                return new Location(a.world,0.5,96.0,0.5,a.relay.getYaw(),a.relay.getPitch());
            }
        }
        if(a.world.getBlockAt(0,125,0).getType().isSolid()&&!a.world.getBlockAt(0,126,0).getType().isSolid()&&!a.world.getBlockAt(0,127,0).getType().isSolid()){
            return new Location(a.world,0.5,126.0,0.5,a.relay.getYaw(),a.relay.getPitch());
        }
        int bx=a.relay.getBlockX(),bz=a.relay.getBlockZ(),baseY=a.relay.getBlockY();
        int maxY=Math.min(a.world.getMaxHeight()-3,baseY+80);
        for(int y=baseY+8;y<=maxY;y++){
            Block below=a.world.getBlockAt(bx,y-1,bz);
            Block feet=a.world.getBlockAt(bx,y,bz);
            Block head=a.world.getBlockAt(bx,y+1,bz);
            if(below.getType().isSolid()&&!feet.getType().isSolid()&&!head.getType().isSolid()){
                return new Location(a.world,bx+0.5,y,bz+0.5,a.relay.getYaw(),a.relay.getPitch());
            }
        }
        return a.relay;
    }
    private org.bukkit.scoreboard.Scoreboard getBlankScoreboard(){
        if(blankScoreboard==null&&Bukkit.getScoreboardManager()!=null)blankScoreboard=Bukkit.getScoreboardManager().getNewScoreboard();
        return blankScoreboard;
    }
    private void restoreIntroBoard(Player pl){
        if(pl==null)return;
        org.bukkit.scoreboard.Scoreboard prev=savedIntroBoards.remove(pl.getUniqueId());
        if(prev!=null&&pl.isOnline())try{pl.setScoreboard(prev);}catch(Throwable ignored){}
    }
    private void playIntroCue(Player pl,io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCue cue){
        if(pl==null||!pl.isOnline()||cue==null)return;
        Location loc=pl.getLocation();
        switch(cue){
            case START:{
                Sound s=resolveSound("BLOCK_NOTE_BLOCK_CHIME","NOTE_PLING");
                float v=(float)getConfig().getDouble("cameras.intro.sounds.start.volume",0.55);
                float p=(float)getConfig().getDouble("cameras.intro.sounds.start.pitch",0.95);
                if(s!=null)pl.playSound(loc,s,v,p);
                break;
            }
            case DESCENT:{
                Sound s=resolveSound("ENTITY_BAT_TAKEOFF","BAT_TAKEOFF");
                float v=(float)getConfig().getDouble("cameras.intro.sounds.descent.volume",0.35);
                float p=(float)getConfig().getDouble("cameras.intro.sounds.descent.pitch",1.25);
                if(s!=null)pl.playSound(loc,s,v,p);
                break;
            }
            case T3: case T2: case T1:{
                Sound s=resolveSound("BLOCK_NOTE_BLOCK_HAT","NOTE_STICKS");
                float v=(float)getConfig().getDouble("cameras.intro.sounds.countdown.volume",0.45);
                float p=cue==io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCue.T3?1.0f:(cue==io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCue.T2?1.2f:1.4f);
                if(s!=null)pl.playSound(loc,s,v,p);
                break;
            }
            case SPAWN:{
                Sound s1=resolveSound("BLOCK_NOTE_BLOCK_BELL","NOTE_PLING");
                Sound s2=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                float v=(float)getConfig().getDouble("cameras.intro.sounds.spawn.volume",0.60);
                float p=(float)getConfig().getDouble("cameras.intro.sounds.spawn.pitch",1.20);
                if(s1!=null)pl.playSound(loc,s1,v,p);
                if(s2!=null)pl.playSound(loc,s2,v*0.7f,p);
                break;
            }
        }
    }
    private void cancelIntro(Arena a){
        if(a==null)return;
        org.bukkit.scheduler.BukkitTask task=activeIntroTasks.remove(a.id);
        if(task!=null)task.cancel();
        for(Match.Member m:a.match.members()){
            if(introActivePlayers.remove(m.id)){
                Player pl=Bukkit.getPlayer(m.id);
                if(pl!=null&&pl.isOnline()){restoreIntroBoard(pl);pl.setGameMode(GameMode.SURVIVAL);pl.setCanPickupItems(true);}
            }
        }
    }
    private void ensureMainLobbyPlatform(){
        try{
            World w=Bukkit.getWorlds().isEmpty()?null:Bukkit.getWorlds().get(0);
            if(w==null)return;
            Location sp=w.getSpawnLocation();
            int cx=sp.getBlockX(),cy=sp.getBlockY(),cz=sp.getBlockZ();
            if(!w.isChunkLoaded(cx>>4,cz>>4))w.loadChunk(cx>>4,cz>>4);
            if(w.getBlockAt(cx,cy-1,cz).getType().isSolid())return;
            Material floor=resolveMat("QUARTZ_BLOCK","QUARTZ_BLOCK");
            Material rim=resolveMat("SEA_LANTERN","GLOWSTONE");
            Material fence=resolveMat("OAK_FENCE","FENCE");
            for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
                boolean edge=Math.abs(dx)==5||Math.abs(dz)==5;
                boolean corner=Math.abs(dx)==5&&Math.abs(dz)==5;
                w.getBlockAt(cx+dx,cy-1,cz+dz).setType(corner?rim:floor,false);
                if(edge)w.getBlockAt(cx+dx,cy,cz+dz).setType(fence,false);
                else for(int dy=0;dy<=3;dy++)w.getBlockAt(cx+dx,cy+dy,cz+dz).setType(Material.AIR,false);
            }
            getLogger().info("[EMY-BED] Mini Lobby generado en "+w.getName()+" ("+cx+","+cy+","+cz+")");
        }catch(Throwable ex){
            getLogger().warning("[EMY-BED] No se pudo generar mini lobby: "+ex.getMessage());
        }
    }
    private static final class CustomIntroShot {
        final String id, title, easing;
        final double tStart, tEnd;
        final double[] from, to, lookAt, relBase;
        final boolean relative;
        CustomIntroShot(String id,String title,String easing,double tStart,double tEnd,double[] from,double[] to,double[] lookAt,double[] relBase,boolean relative){
            this.id=id;this.title=title;this.easing=easing;this.tStart=tStart;this.tEnd=tEnd;
            this.from=from;this.to=to;this.lookAt=lookAt;this.relBase=relBase;this.relative=relative;
        }
    }
    private static final class CustomIntroConfig {
        final double durationSec;
        final String endSound;
        final List<CustomIntroShot> shots;
        CustomIntroConfig(double durationSec,String endSound,List<CustomIntroShot> shots){
            this.durationSec=durationSec;this.endSound=endSound;this.shots=shots;
        }
    }
    private static double[] parseJsonDoubleArray(String json,String key){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+java.util.regex.Pattern.quote(key)+"\"\\s*:\\s*\\[([^\\]]+)\\]").matcher(json);
        if(!m.find())return null;
        String[] parts=m.group(1).split(",");
        double[] out=new double[parts.length];
        for(int i=0;i<parts.length;i++){
            try{out[i]=Double.parseDouble(parts[i].trim());}catch(NumberFormatException ex){return null;}
        }
        return out;
    }
    private static String parseJsonStr(String json,String key){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+java.util.regex.Pattern.quote(key)+"\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find()?m.group(1):null;
    }
    private static double parseJsonNum(String json,String key,double def){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+java.util.regex.Pattern.quote(key)+"\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)").matcher(json);
        if(!m.find())return def;
        try{return Double.parseDouble(m.group(1));}catch(NumberFormatException ex){return def;}
    }
    private CustomIntroConfig loadCustomIntroConfig(String arenaId){
        if(customIntroCache.containsKey(arenaId))return customIntroCache.get(arenaId);
        File metaFile=new File(new File(blueprintsDir(),arenaId),"metadata.json");
        if(!metaFile.isFile()){customIntroCache.put(arenaId,null);return null;}
        try{
            String json=new String(java.nio.file.Files.readAllBytes(metaFile.toPath()),java.nio.charset.StandardCharsets.UTF_8);
            int camIdx=json.indexOf("\"cameras\"");
            int shotsIdx=json.indexOf("\"intro_shots\"",camIdx>=0?camIdx:0);
            if(shotsIdx<0)shotsIdx=json.indexOf("\"intro_cameras\"");
            if(shotsIdx<0)return null;
            int arrStart=json.indexOf('[',shotsIdx);
            if(arrStart<0)return null;
            int depth=0,arrEnd=-1;
            for(int i=arrStart;i<json.length();i++){
                char ch=json.charAt(i);
                if(ch=='[')depth++;
                else if(ch==']'){depth--;if(depth==0){arrEnd=i;break;}}
            }
            if(arrEnd<=arrStart)return null;
            String arr=json.substring(arrStart+1,arrEnd);
            List<CustomIntroShot> shots=new ArrayList<>();
            int objStart=-1,objDepth=0;
            for(int i=0;i<arr.length();i++){
                char ch=arr.charAt(i);
                if(ch=='{'){if(objDepth==0)objStart=i;objDepth++;}
                else if(ch=='}'){
                    objDepth--;
                    if(objDepth==0&&objStart>=0){
                        String obj=arr.substring(objStart,i+1);
                        double[] t=parseJsonDoubleArray(obj,"t");
                        double[] from=parseJsonDoubleArray(obj,"from");
                        double[] to=parseJsonDoubleArray(obj,"to");
                        double[] look=parseJsonDoubleArray(obj,"look_at");
                        double[] rel=parseJsonDoubleArray(obj,"relative_to_base");
                        if(t!=null&&t.length>=2&&((from!=null&&from.length>=3)||(rel!=null&&rel.length>=3))){
                            shots.add(new CustomIntroShot(
                                    parseJsonStr(obj,"id"),parseJsonStr(obj,"title"),parseJsonStr(obj,"easing"),
                                    t[0],t[1],from,to!=null&&to.length>=3?to:from,look,rel,rel!=null&&rel.length>=3
                            ));
                        }
                        objStart=-1;
                    }
                }
            }
            if(shots.isEmpty())return null;
            double maxEnd=0.0;for(CustomIntroShot sh:shots)if(sh.tEnd>maxEnd)maxEnd=sh.tEnd;
            String scope=camIdx>=0?json.substring(camIdx,arrStart):json;
            double dur=parseJsonNum(scope,"duration_seconds",maxEnd>0?maxEnd:10.0);
            String endSound=parseJsonStr(scope,"end_sound");
            CustomIntroConfig cfg=new CustomIntroConfig(Math.max(1.0,dur),endSound,shots);
            customIntroCache.put(arenaId,cfg);
            return cfg;
        }catch(Throwable ex){
            getLogger().warning("[EMY-BED] Error leyendo cameras.intro_shots en "+arenaId+": "+ex.getMessage());
            return null;
        }
    }
    private static double[] sampleCustomShotPose(CustomIntroConfig cfg,double elapsed,Location sp,Location relay){
        CustomIntroShot sh=cfg.shots.get(cfg.shots.size()-1);
        for(CustomIntroShot cand:cfg.shots){if(elapsed>=cand.tStart&&elapsed<=cand.tEnd){sh=cand;break;}}
        double span=Math.max(0.05,sh.tEnd-sh.tStart);
        double u=Math.max(0.0,Math.min(1.0,(elapsed-sh.tStart)/span));
        if(sh.easing!=null&&sh.easing.contains("ease_out"))u=1.0-(1.0-u)*(1.0-u);
        else if(sh.easing!=null&&sh.easing.contains("ease_in_out"))u=u*u*(3.0-2.0*u);
        double[] pos;
        double[] target;
        if(sh.relative&&sp!=null){
            double yawRad=Math.toRadians(sp.getYaw());
            double fx=-Math.sin(yawRad),fz=Math.cos(yawRad);
            double rx=-fz,rz=fx;
            double back=sh.relBase[2],right=sh.relBase[0],up=sh.relBase[1];
            double sx=sp.getX()-fx*back+rx*right;
            double sy=sp.getY()+up;
            double sz=sp.getZ()-fz*back+rz*right;
            pos=new double[]{sx,sy,sz};
            target=relay!=null?new double[]{relay.getX(),relay.getY()+1.5,relay.getZ()}:new double[]{sp.getX()+fx*8,sp.getY()+1.0,sp.getZ()+fz*8};
        }else{
            pos=new double[]{
                    sh.from[0]+(sh.to[0]-sh.from[0])*u,
                    sh.from[1]+(sh.to[1]-sh.from[1])*u,
                    sh.from[2]+(sh.to[2]-sh.from[2])*u
            };
            target=sh.lookAt!=null&&sh.lookAt.length>=3?sh.lookAt:(relay!=null?new double[]{relay.getX(),relay.getY(),relay.getZ()}:pos);
        }
        float[] ang=CameraCurves.lookAt(pos,target);
        return new double[]{pos[0],pos[1],pos[2],ang[0],ang[1]};
    }
    private boolean isFalloutArena(Arena a){
        return a!=null&&FalloutIntroCamera.isFalloutArena(a.id,a.world==null?null:a.world.getName());
    }
    private void runFalloutIntro(Arena a,Runnable finish){
        final List<UUID> viewers=new ArrayList<>();
        final List<String> viewerNames=new ArrayList<>();
        final Map<UUID,Integer> teamIdxMap=new HashMap<>();
        final Map<UUID,Float> lastYawMap=new HashMap<>();
        final Match.State initialState=a.match.state();
        for(Match.Member mm:a.match.members()){
            Player mp=Bukkit.getPlayer(mm.id);
            if(mp==null||!mp.isOnline())continue;
            viewers.add(mp.getUniqueId());
            viewerNames.add(mp.getName());
            int tIdx=Math.max(0,Math.min(3,mm.team));
            teamIdxMap.put(mp.getUniqueId(),tIdx);
            falloutIntroCamera.startViewer(mp.getUniqueId());
            introActivePlayers.add(mp.getUniqueId());
            mp.setGameMode(GameMode.SPECTATOR);
            mp.setFallDistance(0f);
            MatchFeedback.title(mp,FalloutIntroCamera.HERO_TITLE,FalloutIntroCamera.shot1Subtitle(a.mode.name()));
            Sound anvil=resolveSound("BLOCK_ANVIL_LAND","ANVIL_LAND");
            if(anvil!=null)try{mp.playSound(mp.getLocation(),anvil,0.7f,0.6f);}catch(Throwable ignored){}
        }
        getLogger().info("[FalloutIntro] Iniciada para "+String.join(", ",viewerNames)+" en "+a.id+" (state="+initialState+")");
        final int[] tick={0};
        final org.bukkit.scheduler.BukkitTask[] ref=new org.bukkit.scheduler.BukkitTask[1];
        ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
            int t=tick[0];
            if(FalloutIntroCamera.shouldAbortIntro(t,a.world!=null,a.match.state(),initialState)){
                if(ref[0]!=null)ref[0].cancel();
                for(UUID uid:viewers){
                    falloutIntroCamera.clearViewer(uid);
                    introActivePlayers.remove(uid);
                    Player vp=Bukkit.getPlayer(uid);
                    if(vp==null||!vp.isOnline())continue;
                    Match.Member vm=a.match.member(uid);
                    if(vm!=null&&vm.team>=0&&vm.team<a.spawn.length&&a.spawn[vm.team]!=null){
                        Location base=a.spawn[vm.team].clone();
                        FalloutIntroCamera.CameraFrame look=FalloutIntroCamera.lookAt(base.getX(),base.getY(),base.getZ(),0.5,FalloutMapBuilder.MID_Y,0.5,3);
                        base.setYaw(look.yaw);base.setPitch(0f);
                        teleport(vp,base);
                    }
                    vp.setGameMode(GameMode.SURVIVAL);
                    vp.setFallDistance(0f);
                    Sound pip=resolveSound("BLOCK_NOTE_BLOCK_PLING","NOTE_PLING");
                    if(pip!=null)try{vp.playSound(vp.getLocation(),pip,0.9f,1.6f);}catch(Throwable ignored){}
                    vp.sendMessage(FalloutIntroCamera.chatHeader(a.mode.name()));
                }
                getLogger().info("[FalloutIntro] Finalizada para "+String.join(", ",viewerNames)+" en "+a.id+" (tick="+t+")");
                finish.run();
                return;
            }
            for(UUID uid:viewers){
                if(!falloutIntroCamera.isViewing(uid))continue;
                Player vp=Bukkit.getPlayer(uid);
                if(vp==null||!vp.isOnline()||arena(vp)!=a){
                    falloutIntroCamera.clearViewer(uid);
                    introActivePlayers.remove(uid);
                    continue;
                }
                int tIdx=teamIdxMap.getOrDefault(uid,0);
                FalloutIntroCamera.CameraFrame fr=FalloutIntroCamera.frameAtTeam(t,tIdx);
                Float prevYaw=lastYawMap.get(uid);
                float smoothYaw=(prevYaw==null||t==FalloutIntroCamera.SHOT1_END||t==FalloutIntroCamera.SHOT2_END)
                    ?fr.yaw:FalloutIntroCamera.lerpAngle(prevYaw,fr.yaw,0.45);
                lastYawMap.put(uid,smoothYaw);
                teleport(vp,new Location(a.world,fr.x,fr.y,fr.z,smoothYaw,fr.pitch));
                if(t==FalloutIntroCamera.SHOT1_END){
                    MatchFeedback.title(vp,FalloutIntroCamera.HERO_TITLE,FalloutIntroCamera.shot2Subtitle(a.mode.name()));
                    Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
                    if(clk!=null)try{vp.playSound(vp.getLocation(),clk,0.8f,1.2f);}catch(Throwable ignored){}
                }else if(t==FalloutIntroCamera.SHOT2_END){
                    Match.Member vm=a.match.member(uid);
                    String tc=vm==null?"Equipo":ExperienceService.teamName(vm.team);
                    MatchFeedback.action(vp,FalloutIntroCamera.shot3ActionBar(tc));
                }
            }
            tick[0]=t+FalloutIntroCamera.BEDROCK_TICK_STEP;
        },0L,2L);
    }
    private void runIntroThenStart(Arena a,Runnable finish){
        cancelIntro(a);
        // Remove prelobby cleanly (thematic Y=95 / Y=114 / Y=125..152) BEFORE launching camera so nothing blocks any shot
        clearPrelobby(a);
        if(a!=null&&a.world!=null&&isFalloutArena(a)&&getConfig().getBoolean("cameras.intro.enabled",true)&&!a.match.members().isEmpty()){
            runFalloutIntro(a,finish);
            return;
        }
        if(!getConfig().getBoolean("cameras.intro.enabled",true)||a==null||a.world==null||a.relay==null||a.match.members().isEmpty()){
            getLogger().info("[EMY-BED] Intro omitida en "+(a==null?"null":a.id)+": enabled="+getConfig().getBoolean("cameras.intro.enabled",true)+" world="+(a!=null&&a.world!=null)+" relay="+(a!=null&&a.relay!=null)+" members="+(a==null?0:a.match.members().size()));
            finish.run();return;
        }
        initClassicWaystones(a);
        final CustomIntroConfig customIntro=loadCustomIntroConfig(a.id);
        org.bukkit.configuration.file.YamlConfiguration camCfg=yaml("cameras.yml");
        final String modeKeyDur=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");
        final double defaultDur=CameraCurves.introDurationForMode(a.mode.name());
        final double durationSec=customIntro!=null?customIntro.durationSec:Math.max(1.0,camCfg!=null?camCfg.getDouble("intro.durations."+modeKeyDur,camCfg.getDouble("duration-seconds",defaultDur)):defaultDur);
        getLogger().info("[EMY-BED] Intro iniciada en "+a.id+": "+durationSec+"s, source="+(customIntro!=null?("CUSTOM("+customIntro.shots.size()+" tomas)"):"GLOBAL(cameras.yml)")+", "+a.match.members().size()+" jugadores, "+cameraService.waystones(a.id).size()+" waystones");
        final CameraCurves.Curve introCurve=CameraCurves.parseCurve(camCfg!=null?camCfg.getString("intro.curve",camCfg.getString("curve","CATMULL_ROM")):"CATMULL_ROM");
        final long introStartedMs=System.currentTimeMillis();
        final long stepTicks=Math.max(1L,camCfg!=null?camCfg.getLong("step-ticks",1L):getConfig().getLong("cameras.intro.step-ticks",1L));
        final int fadeIn=getConfig().getInt("cameras.intro.title.fade-in",10);
        final int stay=getConfig().getInt("cameras.intro.title.stay",50);
        final int fadeOut=getConfig().getInt("cameras.intro.title.fade-out",15);
        final boolean soundsEnabled=getConfig().getBoolean("cameras.intro.sounds.enabled",true);
        final io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint mid=cameraService.getMid(a.id);
        final List<io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint> wps=cameraService.waystones(a.id);
        if(mid!=null){int mcx=((int)Math.floor(mid.x))>>4,mcz=((int)Math.floor(mid.z))>>4;if(!a.world.isChunkLoaded(mcx,mcz))a.world.loadChunk(mcx,mcz);}
        for(Location sp:a.spawn)if(sp!=null){int scx=sp.getBlockX()>>4,scz=sp.getBlockZ()>>4;if(!a.world.isChunkLoaded(scx,scz))a.world.loadChunk(scx,scz);}
        final Map<UUID,Location> reuseLoc=new HashMap<>();
        final List<UUID> participants=new ArrayList<>();
        final org.bukkit.scoreboard.Scoreboard blank=getBlankScoreboard();
        final ModeHandler.Spec modeSpec=ModeHandler.forMode(a.mode);
        final String modeKey=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");
        final String mapTitle=yamlText("cameras.yml","modes."+modeKey+".title",modeSpec.introTitle);
        final String mapSub=yamlText("cameras.yml","modes."+modeKey+".subtitle-1",modeSpec.introSubtitle1);
        final String mapSub2=yamlText("cameras.yml","modes."+modeKey+".subtitle-2",modeSpec.introSubtitle2);
        final ModeHandler.IntroBeat[] lastBeat={ModeHandler.IntroBeat.MID_OVERVIEW};
        for(Match.Member m:a.match.members()){
            Player pl=Bukkit.getPlayer(m.id);
            if(pl!=null&&pl.isOnline()){
                participants.add(m.id);
                introActivePlayers.add(m.id);
                CarrierFeedback.clear(pl);
                if(blank!=null){savedIntroBoards.put(m.id,pl.getScoreboard());pl.setScoreboard(blank);}
                pl.setGameMode(GameMode.SPECTATOR);
                pl.setCanPickupItems(false);
                MatchFeedback.titleDuration(pl,mapTitle,mapSub,fadeIn,stay,fadeOut);
            }
        }
        if(participants.isEmpty()){finish.run();return;}
        final io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCueTracker cueTracker=
                new io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCueTracker();
        final double[] elapsed={0.0};
        final org.bukkit.scheduler.BukkitTask[] ref=new org.bukkit.scheduler.BukkitTask[1];
        ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
            List<io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCue> cues=cueTracker.pollDue(elapsed[0],durationSec,soundsEnabled);
            for(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroCue c:cues){
                for(UUID uid:participants){Player pl=Bukkit.getPlayer(uid);if(pl!=null&&pl.isOnline())playIntroCue(pl,c);}
            }
            if(elapsed[0]>=durationSec||CameraCurves.isWatchdogExpired(introStartedMs,System.currentTimeMillis(),durationSec)){
                if(ref[0]!=null)ref[0].cancel();
                activeIntroTasks.remove(a.id);
                for(UUID uid:participants){
                    savedIntroBoards.remove(uid);
                    Player pl=Bukkit.getPlayer(uid);
                    if(pl!=null&&pl.isOnline()){
                        Match.Member mm=a.match.member(uid);
                        if(mm!=null&&mm.team>=0&&mm.team<a.spawn.length&&a.spawn[mm.team]!=null)teleport(pl,a.spawn[mm.team]);
                        pl.setGameMode(GameMode.SURVIVAL);
                        pl.setCanPickupItems(true);
                        if(customIntro!=null&&customIntro.endSound!=null&&!customIntro.endSound.isEmpty()){
                            Sound es=resolveSound(customIntro.endSound,"NOTE_PLING");
                            if(es!=null)try{pl.playSound(pl.getLocation(),es,0.7f,0.8f);}catch(Throwable ignored){}
                        }
                    }
                }
                finish.run();
                for(UUID uid:participants)introActivePlayers.remove(uid);
                try{updateArena(a);}catch(Throwable ignored){}
                return;
            }
            ModeHandler.IntroBeat beat=ModeHandler.beatAt(elapsed[0],durationSec);
            if(beat!=lastBeat[0]){
                lastBeat[0]=beat;
                for(UUID uid:participants){
                    Player pl=Bukkit.getPlayer(uid);
                    if(pl==null||!pl.isOnline())continue;
                    if(beat==ModeHandler.IntroBeat.ISLAND_OBJECTIVE)MatchFeedback.titleDuration(pl,mapTitle,mapSub2,4,45,8);
                    else if(beat==ModeHandler.IntroBeat.SPAWN_DESCENT)MatchFeedback.titleDuration(pl,"\u00a7a\u00a7l\u00a1A JUGAR!",ChatColor.WHITE+modeSpec.prelobbyBadge,4,30,10);
                }
            }
            io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.IntroPhase phase=
                    io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.introPhaseAt(elapsed[0],durationSec);
            String ab=a.mode==Match.Mode.BLITZ
                    ?BlitzMessages.introActionBar(elapsed[0]/Math.max(0.1,durationSec))
                    :io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.introActionBar(phase,false);
            for(UUID uid:participants){
                Player pl=Bukkit.getPlayer(uid);
                if(pl==null||!pl.isOnline())continue;
                Match.Member mm=a.match.member(uid);
                if(mm==null||mm.team<0||mm.team>=a.spawn.length||a.spawn[mm.team]==null)continue;
                Location sp=a.spawn[mm.team];
                io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint isl=null;
                for(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint pt:wps){
                    if(("team_island_"+mm.team).equals(pt.id)){isl=pt;break;}
                }
                double[] pose;
                if(customIntro!=null){
                    pose=sampleCustomShotPose(customIntro,elapsed[0],sp,a.relay);
                }else if(introCurve==CameraCurves.Curve.CATMULL_ROM&&mid!=null){
                    double prog=Math.max(0.0,Math.min(1.0,elapsed[0]/Math.max(0.1,durationSec)));
                    double[] objPt=isl!=null?new double[]{isl.x,isl.y,isl.z}:new double[]{sp.getX(),sp.getY(),sp.getZ()};
                    double[] pos=CameraCurves.catmullRom(CameraCurves.autoGenerateIntroPath(
                            new double[]{mid.x,mid.y,mid.z},objPt,new double[]{sp.getX(),sp.getY(),sp.getZ()}),prog);
                    float[] angMid=CameraCurves.lookAt(pos,new double[]{mid.x,mid.y,mid.z});
                    float[] angObj=CameraCurves.lookAt(pos,objPt);
                    double blend=CameraCurves.apply(CameraCurves.Curve.SMOOTHSTEP,Math.max(0.0,Math.min(1.0,(prog-0.40)/0.30)));
                    float yaw=CameraCurves.lerpYaw(angMid[0],angObj[0],blend);
                    float pitch=CameraCurves.clampPitch((float)(angMid[1]+(angObj[1]-angMid[1])*blend));
                    pose=new double[]{pos[0],pos[1],pos[2],yaw,pitch};
                }else{
                    pose=io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.sampleIntroPose(
                            elapsed[0],durationSec,mid,isl,sp.getX(),sp.getY(),sp.getZ());
                }
                double[] safe=io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.adjustForObstruction(
                        pose[0],pose[1],pose[2],a.relay.getX(),a.relay.getZ(),
                        c->a.world.getBlockAt((int)Math.floor(c[0]),(int)Math.floor(c[1]),(int)Math.floor(c[2])).getType().isSolid());
                Location dst=reuseLoc.computeIfAbsent(uid,k->new Location(a.world,safe[0],safe[1],safe[2],(float)pose[3],(float)pose[4]));
                dst.setWorld(a.world);dst.setX(safe[0]);dst.setY(safe[1]);dst.setZ(safe[2]);dst.setYaw((float)pose[3]);dst.setPitch((float)pose[4]);
                Location cur=pl.getLocation();
                double dsq=(cur.getX()-safe[0])*(cur.getX()-safe[0])+(cur.getY()-safe[1])*(cur.getY()-safe[1])+(cur.getZ()-safe[2])*(cur.getZ()-safe[2]);
                double dyaw=Math.abs(((cur.getYaw()-pose[3]+540.0)%360.0)-180.0);
                if(dsq>0.000025||dyaw>0.1)teleport(pl,dst);
                if(!ab.isEmpty())MatchFeedback.action(pl,ab);
            }
            elapsed[0]+=stepTicks/20.0;
        },0L,stepTicks);
        activeIntroTasks.put(a.id,ref[0]);
    }
    private void initClassicWaystones(Arena a){
        if(a==null||a.world==null||a.relay==null)return;
        double mx=a.relay.getX(),my=a.relay.getY(),mz=a.relay.getZ();
        double[][] spawns=new double[a.spawn.length][];
        String[] labels=new String[a.spawn.length];
        for(int i=0;i<a.spawn.length;i++){
            if(a.spawn[i]!=null)spawns[i]=new double[]{a.spawn[i].getX(),a.spawn[i].getY(),a.spawn[i].getZ()};
            labels[i]=ExperienceService.teamName(i);
        }
        List<io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint> raw=
                cameraService.registerAutoWaystones(a.id,mx,my,mz,spawns,labels);
        List<io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint> safe=new ArrayList<>();
        for(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint pt:raw){
            double[] adj=io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.adjustForObstruction(
                    pt.x,pt.y,pt.z,mx,mz,coords->a.world.getBlockAt((int)Math.floor(coords[0]),(int)Math.floor(coords[1]),(int)Math.floor(coords[2])).getType().isSolid());
            safe.add(new io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint(pt.id,pt.label,adj[0],adj[1],adj[2],pt.yaw,pt.pitch,pt.autoGenerated));
        }
        for(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint pt:safe)cameraService.setCustomPoint(a.id,pt);
        getLogger().info("[EMY-BED] Waystones generados en "+a.id+": "+safe.size()+" puntos");
    }
    private void handleCamCommand(Player p,String[] args){
        Arena a=arena(p);
        if(a==null){msg(p,"Debes estar dentro de una arena para usar /cam.");return;}
        boolean isAdmin=permissions.has(p,PermissionService.ADMIN);
        boolean isSpec=p.getGameMode()==GameMode.SPECTATOR||!live(p,a);
        if(!isSpec&&!isAdmin){msg(p,"\u00a77/cam disponible al ser espectador.");return;}
        String sub=args.length==0?"next":args[0].toLowerCase(Locale.ROOT);
        if("exit".equals(sub)||"salir".equals(sub)){
            cameraService.exitCamera(p.getUniqueId());
            Location ret=cameraReturnLoc.remove(p.getUniqueId());
            if(ret!=null)teleport(p,ret);
            MatchFeedback.action(p,ChatColor.GRAY+"C\u00e1mara cerrada.");
            return;
        }
        if("list".equals(sub)){
            List<io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint> pts=cameraService.waystones(a.id);
            msg(p,"\u00a7bWaystones ("+pts.size()+"):");
            for(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint pt:pts){
                msg(p,"\u00a78- \u00a7f"+pt.id+" \u00a77("+pt.label+") \u00a78["+(pt.autoGenerated?"auto":"manual")+"]");
            }
            return;
        }
        if("reset".equals(sub)){
            if(!isAdmin){msg(p,"Solo admin.");return;}
            initClassicWaystones(a);
            msg(p,"\u00a7aWaystones recalculados autom\u00e1ticamente.");
            return;
        }
        if("preview".equals(sub)){
            if(!isAdmin){msg(p,"Solo admin.");return;}
            runIntroThenStart(a,()->msg(p,"\u00a7aPreview de intro completado."));
            return;
        }
        if("set".equals(sub)){
            if(!isAdmin){msg(p,"Solo admin.");return;}
            String id=args.length>1?args[1]:"custom_"+(cameraService.waystones(a.id).size()+1);
            Location l=p.getLocation();
            cameraService.setCustomPoint(a.id,new io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint(id,id,l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch(),false));
            msg(p,"\u00a7aWaystone guardado: \u00a7f"+id);
            return;
        }
        cameraReturnLoc.putIfAbsent(p.getUniqueId(),p.getLocation().clone());
        if("mid".equals(sub)){
            io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint mid=cameraService.getMid(a.id);
            if(mid!=null){teleport(p,new Location(a.world,mid.x,mid.y,mid.z,mid.yaw,mid.pitch));MatchFeedback.action(p,"\u00a7b\u25b8 C\u00e1mara: \u00a7f"+mid.label+" \u00a77(/cam next | /cam exit)");}
            return;
        }
        if("team".equals(sub)){
            Match.Member cm=a.match.member(p.getUniqueId());
            int myTeam=cm==null?-1:cm.team;
            List<UUID> alive=new ArrayList<>();
            for(Match.Member m:a.match.members()){
                if(m.active()&&!m.id.equals(p.getUniqueId())&&io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.canSpectateTarget(myTeam,m.team,invisHidden.contains(m.id),isAdmin)){
                    Player tp=Bukkit.getPlayer(m.id);if(tp!=null&&tp.isOnline())alive.add(m.id);
                }
            }
            UUID next=cameraService.cycleTeamCam(p.getUniqueId(),alive);
            if(next!=null){Player tp=Bukkit.getPlayer(next);if(tp!=null){teleport(p,tp.getLocation());MatchFeedback.action(p,"\u00a7b\u25b8 C\u00e1mara: \u00a7f"+tp.getName()+" \u00a77(/cam next | /cam exit)");}}
            else{io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint mid=cameraService.getMid(a.id);if(mid!=null)teleport(p,new Location(a.world,mid.x,mid.y,mid.z,mid.yaw,mid.pitch));MatchFeedback.action(p,"\u00a7b\u25b8 C\u00e1mara: \u00a7fMid \u00a77(/cam next | /cam exit)");}
            return;
        }
        io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaCameraService.CameraPoint pt=cameraService.cycleWaystone(p.getUniqueId(),a.id);
        if(pt!=null){teleport(p,new Location(a.world,pt.x,pt.y,pt.z,pt.yaw,pt.pitch));MatchFeedback.action(p,"\u00a7b\u25b8 C\u00e1mara: \u00a7f"+pt.label+" \u00a77(/cam next | /cam exit)");}
    }
    private void sendTeamPing(Player p,Arena a){
        sendTeamPing(p,a,null);
    }
    private void sendTeamPing(Player p,Arena a,io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType explicit){
        int myTeam=a.match.member(p.getUniqueId()).team;
        Block target=null;
        try{target=p.getTargetBlock((Set<Material>)null,48);}catch(Throwable ignored){}
        Location pingLoc=target!=null&&target.getType()!=Material.AIR?target.getLocation().add(0.5,1.0,0.5):p.getLocation().add(0,1.0,0);
        io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType type=explicit;
        if(type==null){
            if(a.anchor[myTeam]!=null&&pingLoc.distanceSquared(a.anchor[myTeam])<=100.0)type=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.DEFEND;
            else type=io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.PingType.HELP;
        }
        io.recodex.bedwars.platform.shop.ClassicMechanics.TeamPingService.ActivePing active=teamPingService.triggerManual(p.getUniqueId(),myTeam,type,pingLoc.getX(),pingLoc.getY(),pingLoc.getZ(),System.currentTimeMillis());
        if(active==null){
            MatchFeedback.action(p,ChatColor.GRAY+"Ping en enfriamiento...");return;
        }
        Sound pingSnd=resolveSound("BLOCK_NOTE_BLOCK_PLING","NOTE_PLING");
        for(Match.Member m:a.match.members()){
            if(m.team!=myTeam||!m.active())continue;
            Player tp=Bukkit.getPlayer(m.id);
            if(tp==null||!tp.isOnline())continue;
            int dist=(int)tp.getLocation().distance(pingLoc);
            String line=type.icon+" "+ChatColor.WHITE+p.getName()+ChatColor.GRAY+": "+type.label+ChatColor.DARK_GRAY+" ("+dist+"m)";
            MatchFeedback.action(tp,line);
            if(!teamPingService.isMuted(tp.getUniqueId())){
                if(pingSnd!=null)tp.playSound(tp.getLocation(),pingSnd,0.8f,1.5f);
                tp.sendMessage(line);
            }
        }
        for(int h=0;h<4;h++){
            try{pingLoc.getWorld().playEffect(pingLoc.clone().add(0,h*0.8,0),Effect.ENDER_SIGNAL,0);}catch(Throwable ignored){}
        }
    }
    private void clearClassicPlayerState(UUID id){
        respawningUntil.remove(id);permanentArmor.remove(id);pickaxeTier.remove(id);axeTier.remove(id);
        loadouts.remove(id);magicMilkUntil.remove(id);lastDamager.remove(id);lastDamagerTick.remove(id);
        fireballCooldownMs.remove(id);lastClassicOffer.remove(id);classicQuickFavs.remove(id);
        bounties.remove(id);recalls.remove(id);recallCooldownMs.remove(id);decoyCooldownMs.remove(id);fallImmuneUntil.remove(id);teamPings.remove(id);teamPingService.removePlayer(id);clutchPulse.clearPlayer(id);blitzState.clearPlayer(id);cameraService.exitCamera(id);actionBarRouter.clearPlayer(id);tacticalEmyRules.clearPlayer(id);trackerTargets.remove(id);cameraReturnLoc.remove(id);restoreIntroBoard(Bukkit.getPlayer(id));introActivePlayers.remove(id);npcReactionMs.remove(id);invisHidden.remove(id);
        Player pl=Bukkit.getPlayer(id);if(pl!=null){restoreAttackSpeed(pl);try{pl.setPlayerListName(pl.getName());}catch(Throwable ignored){}}
    }
    private static boolean giveOrDrop(Player p,ItemStack stack){
        if(p==null||stack==null||stack.getAmount()<=0)return false;
        Map<Integer,ItemStack> left=p.getInventory().addItem(stack);
        if(left.isEmpty())return false;
        for(ItemStack rem:left.values())p.getWorld().dropItemNaturally(p.getLocation(),rem);
        return true;
    }
    private void hideInvisArmor(Player p){
        if(p==null||!invisHidden.add(p.getUniqueId()))return;
        PlayerInventory inv=p.getInventory();
        inv.setHelmet(null);inv.setChestplate(null);inv.setLeggings(null);inv.setBoots(null);
    }
    private void revealInvisArmor(Player p,Arena a){
        if(p==null||!invisHidden.remove(p.getUniqueId()))return;
        if(a!=null&&a.mode==Match.Mode.CLASSIC&&live(p,a)){
            Match.Member m=a.match.member(p.getUniqueId());
            if(m!=null){
                int prot=teamProtLevel.getOrDefault(tKey(a,m.team),0);
                equipFullArmor(p,loadouts.get(p.getUniqueId()).armorTier(),m.team,prot);
            }
        }
        PotionEffectType inv=effectType("INVISIBILITY","INVISIBILITY");
        if(inv!=null)p.removePotionEffect(inv);
    }
    private void registerSwapHandPing(){
        try{
            Class<? extends Event> cls=Class.forName("org.bukkit.event.player.PlayerSwapHandItemsEvent").asSubclass(Event.class);
            getServer().getPluginManager().registerEvent(cls,this,EventPriority.HIGHEST,(listener,event)->{
                Player p=((PlayerEvent)event).getPlayer();
                if(!p.isSneaking())return;
                Arena a=arena(p);
                if(a==null||a.mode!=Match.Mode.CLASSIC||!live(p,a))return;
                if(event instanceof Cancellable)((Cancellable)event).setCancelled(true);
                sendTeamPing(p,a,null);
            },this);
        }catch(ClassNotFoundException legacy){
            // 1.8.8 has no off-hand swap event; /ping remains available.
        }
    }
    private void spawnBedMemorial(Arena a,int team,String breakerName){
        if(a==null||team<0||team>=a.anchor.length||a.anchor[team]==null)return;
        Location base=a.anchor[team].clone().add(0.5,1.2,0.5);
        String tName=ExperienceService.teamName(team);
        spawningPluginEntity=true;
        try{
            ArmorStand top=spawnMemorialLine(base.clone().add(0,0.28,0),ChatColor.RED+""+ChatColor.BOLD+"\u2715 Cama "+tName);
            ArmorStand sub=spawnMemorialLine(base,ChatColor.GRAY+"Rota por "+breakerName);
            try{base.getWorld().playEffect(base,Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
            List<Entity> group=new ArrayList<>();
            if(top!=null){group.add(top);arenaUtilities.computeIfAbsent(a,x->new HashSet<>()).add(top);}
            if(sub!=null){group.add(sub);arenaUtilities.computeIfAbsent(a,x->new HashSet<>()).add(sub);}
            if(!group.isEmpty()){
                getServer().getScheduler().runTaskLater(this,()->{for(Entity en:group)if(en.isValid())en.remove();},160L);
            }
        }finally{spawningPluginEntity=false;}
    }
    private ArmorStand spawnMemorialLine(Location loc,String text){
        try{
            ArmorStand s=(ArmorStand)loc.getWorld().spawnEntity(loc,EntityType.ARMOR_STAND);
            s.setVisible(false);s.setGravity(false);s.setSmall(true);
            s.setCustomNameVisible(true);s.setCustomName(text);
            try{s.getClass().getMethod("setMarker",boolean.class).invoke(s,Boolean.TRUE);}catch(Throwable ignored){}
            try{s.getClass().getMethod("setPersistent",boolean.class).invoke(s,Boolean.FALSE);}catch(Throwable ignored){}
            return s;
        }catch(Throwable ignored){return null;}
    }
    private void cancelVictoryEffects(String arenaId){
        List<org.bukkit.scheduler.BukkitTask> list=victoryTasks.remove(arenaId);
        if(list!=null)for(org.bukkit.scheduler.BukkitTask t:list)if(t!=null)t.cancel();
        List<Entity> ents=victoryTempEntities.remove(arenaId);
        if(ents!=null)for(Entity en:ents)if(en!=null&&en.isValid())en.remove();
    }
    private void playVictoryAnimation(Arena a,Player pl,int team){
        if(a==null||a.world==null||pl==null||!pl.isOnline())return;
        VictoryAnimationRegistry.VictoryAnimationType anim=victoryAnims.active(pl.getUniqueId());
        if(anim==VictoryAnimationRegistry.VictoryAnimationType.CLASSIC_FIREWORKS)return;
        List<org.bukkit.scheduler.BukkitTask> tasks=victoryTasks.computeIfAbsent(a.id,k->new ArrayList<>());
        List<Entity> ents=victoryTempEntities.computeIfAbsent(a.id,k->new ArrayList<>());
        final int[] step={0};
        final org.bukkit.scheduler.BukkitTask[] ref=new org.bukkit.scheduler.BukkitTask[1];
        if(anim==VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM){
            ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
                if(!pl.isOnline()||a.match.state()!=Match.State.FINISHED||step[0]++>=8){if(ref[0]!=null)ref[0].cancel();return;}
                double ang=step[0]*(Math.PI/4.0);
                Location strike=pl.getLocation().clone().add(Math.cos(ang)*3.5,0,Math.sin(ang)*3.5);
                try{a.world.strikeLightningEffect(strike);}catch(Throwable ignored){}
            },5L,15L);
            tasks.add(ref[0]);
        }else if(anim==VictoryAnimationRegistry.VictoryAnimationType.GOLD_FOUNTAIN){
            ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
                if(!pl.isOnline()||a.match.state()!=Match.State.FINISHED||step[0]++>=14){if(ref[0]!=null)ref[0].cancel();return;}
                Material[] mats={Material.GOLD_INGOT,Material.DIAMOND,Material.EMERALD};
                Material m=mats[step[0]%mats.length];
                Item it=a.world.dropItem(pl.getLocation().clone().add(0,1.4,0),new ItemStack(m,1));
                it.setPickupDelay(32767);
                it.setVelocity(new org.bukkit.util.Vector((Math.random()-0.5)*0.35,0.55,(Math.random()-0.5)*0.35));
                ents.add(it);
                getServer().getScheduler().runTaskLater(this,()->{if(it.isValid())it.remove();},30L);
                Sound chime=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                if(chime!=null)pl.playSound(pl.getLocation(),chime,0.45f,1.5f);
            },2L,8L);
            tasks.add(ref[0]);
        }else if(anim==VictoryAnimationRegistry.VictoryAnimationType.VOID_VORTEX){
            fallImmuneUntil.put(pl.getUniqueId(),System.currentTimeMillis()+8000L);
            pl.setVelocity(new org.bukkit.util.Vector(0,0.45,0));
            ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
                if(!pl.isOnline()||a.match.state()!=Match.State.FINISHED||step[0]++>=36){if(ref[0]!=null)ref[0].cancel();return;}
                double ang=step[0]*0.45,yy=0.2+(step[0]%16)*0.18;
                Location l1=pl.getLocation().clone().add(Math.cos(ang)*1.3,yy,Math.sin(ang)*1.3);
                Location l2=pl.getLocation().clone().add(-Math.cos(ang)*1.3,yy,-Math.sin(ang)*1.3);
                CosmeticsManager.spawnParticle(l1,"PORTAL","PORTAL",2,0.05);
                CosmeticsManager.spawnParticle(l2,"FIREWORKS_SPARK","END_ROD",2,0.05);
            },1L,3L);
            tasks.add(ref[0]);
        }else if(anim==VictoryAnimationRegistry.VictoryAnimationType.TEAM_CONFETTI){
            ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
                if(!pl.isOnline()||a.match.state()!=Match.State.FINISHED||step[0]++>=14){if(ref[0]!=null)ref[0].cancel();return;}
                Item it=a.world.dropItem(pl.getLocation().clone().add((Math.random()-0.5)*2.5,2.6,(Math.random()-0.5)*2.5),teamBlock(false,team,1));
                it.setPickupDelay(32767);
                it.setVelocity(new org.bukkit.util.Vector((Math.random()-0.5)*0.25,0.2,(Math.random()-0.5)*0.25));
                ents.add(it);
                getServer().getScheduler().runTaskLater(this,()->{if(it.isValid())it.remove();},30L);
            },2L,8L);
            tasks.add(ref[0]);
        }
    }
    private Color teamFireworkColor(int team){
        switch(Math.floorMod(team,6)){
            case 0:return Color.RED;
            case 1:return Color.BLUE;
            case 2:return Color.LIME;
            case 3:return Color.YELLOW;
            case 4:return Color.AQUA;
            default:return Color.WHITE;
        }
    }
    private void launchVictoryFireworks(Arena a,int winnerTeam){
        if(a==null||a.world==null)return;
        cancelVictoryEffects(a.id);
        Color primary=teamFireworkColor(winnerTeam);
        List<Location> origins=new ArrayList<>();
        for(Match.Member m:a.match.members()){
            if(m.team!=winnerTeam)continue;
            Player pl=Bukkit.getPlayer(m.id);
            if(pl!=null&&pl.isOnline())origins.add(pl.getLocation());
        }
        if(origins.isEmpty()&&a.relay!=null)origins.add(a.relay);
        if(origins.isEmpty())return;
        List<org.bukkit.scheduler.BukkitTask> tasks=new ArrayList<>();
        Sound sLvl=resolveSound(SoundAdapter.toModern(yamlSound("match-start","ENTITY_PLAYER_LEVELUP")),SoundAdapter.toLegacy(yamlSound("match-start","LEVEL_UP")));
        Sound sBoom=resolveSound(SoundAdapter.toModern(yamlSound("victory","ENTITY_FIREWORK_ROCKET_BLAST")),SoundAdapter.toLegacy(yamlSound("victory","FIREWORK_BLAST")));
        for(int i=0;i<6;i++){
            final int step=i;
            org.bukkit.scheduler.BukkitTask t=getServer().getScheduler().runTaskLater(this,()->{
                if(!a.published||a.world==null)return;
                try{
                    Location base=origins.get(step%origins.size());
                    double ang=step*(Math.PI/3.0);
                    Location l=base.clone().add(Math.cos(ang)*2.2,0.5,Math.sin(ang)*2.2);
                    EntityType fwType=null;
                    try{fwType=EntityType.valueOf("FIREWORK_ROCKET");}catch(Throwable ignored){try{fwType=EntityType.valueOf("FIREWORK");}catch(Throwable ignored2){}}
                    if(fwType==null)return;
                    org.bukkit.entity.Firework fw=(org.bukkit.entity.Firework)l.getWorld().spawnEntity(l,fwType);
                    victoryFireworkIds.add(fw.getUniqueId());
                    org.bukkit.inventory.meta.FireworkMeta fm=fw.getFireworkMeta();
                    fm.setPower(1);
                    fm.addEffect(org.bukkit.FireworkEffect.builder().withColor(primary,Color.YELLOW,Color.WHITE).withFade(Color.WHITE).with(org.bukkit.FireworkEffect.Type.BALL_LARGE).flicker(true).build());
                    fw.setFireworkMeta(fm);
                    getServer().getScheduler().runTaskLater(this,()->victoryFireworkIds.remove(fw.getUniqueId()),100L);
                    for(Match.Member m:a.match.members()){
                        if(m.team!=winnerTeam)continue;
                        Player wp=Bukkit.getPlayer(m.id);
                        if(wp==null||!wp.isOnline())continue;
                        if(step==0&&sLvl!=null)wp.playSound(wp.getLocation(),sLvl,0.9f,1.2f);
                        if(sBoom!=null)wp.playSound(wp.getLocation(),sBoom,0.65f,1.0f+(step%3)*0.1f);
                    }
                }catch(Throwable ignored){}
            },i*14L);
            tasks.add(t);
        }
        victoryTasks.put(a.id,tasks);
    }
    private void clearArenaTnts(Arena a){
        Iterator<ActiveTnt> it=activeTnts.iterator();
        while(it.hasNext()){
            ActiveTnt at=it.next();
            if(a==null||at.arena==a){
                if(at.tnt!=null&&at.tnt.isValid())at.tnt.remove();
                if(at.label!=null&&at.label.isValid())at.label.remove();
                it.remove();
            }
        }
        if(activeTnts.isEmpty()&&tntTask!=null){tntTask.cancel();tntTask=null;}
    }
    private void clearArenaUtilities(Arena a){
        Set<Entity> ents=arenaUtilities.remove(a);
        if(ents!=null)for(Entity en:ents)if(en!=null&&en.isValid())en.remove();
    }
    private void sendToBedWarsLobby(Player p){
        if(p==null)return;
        UUID id=p.getUniqueId();
        players.remove(id);
        if(!studioProRegistry.isEditing(id))sessions.discard(p);
        Sessions.clear(p);
        Location sp=lobbySpawnLocation();
        if(sp!=null&&sp.getWorld()!=null){
            p.setFallDistance(0f);
            p.setVelocity(new org.bukkit.util.Vector(0,0,0));
            teleport(p,sp);
        }
        if(!canBypassLobbyProtection(p))p.setGameMode(GameMode.ADVENTURE);
        p.setFallDistance(0f);
        p.setFireTicks(0);
        p.setFoodLevel(20);
        p.setSaturation(10.0f);
        activeLobbyPlayers.add(id);
        giveLobbyHotbar(p);
        huds.computeIfAbsent(id,k->new Hud(p));
        updateLobbyHud(p);
        updateDomainTablist(p);
        syncVisibilityFor(p);
    }
    private void leave(Player p){
        stopTour(p,false);
        Arena a=players.remove(p.getUniqueId());if(a!=null){if(a.mode==Match.Mode.BLITZ){blitzAbilityVote.removeVote(a.id,p.getUniqueId());try{PotionEffectType sp=effectType("SPEED","SPEED");if(sp!=null)p.removePotionEffect(sp);PotionEffectType ab=effectType("ABSORPTION","ABSORPTION");if(ab!=null)p.removePotionEffect(ab);}catch(Throwable ignored){}}a.shopLastPurchase.remove(p.getUniqueId());a.regenSessions.remove(p.getUniqueId());a.classicBorderView.detach(p);a.reconnectUntil.remove(p.getUniqueId());a.match.leave(p.getUniqueId());if(a.mode==Match.Mode.FRACTURE&&a.match.state()!=Match.State.WAITING)syncGeometry(a);CarrierFeedback.clear(a);if(a.match.members().isEmpty()&&!a.resetting&&a.match.state()!=Match.State.WAITING)abort(a);}
        bossBarService.removePlayer(p.getUniqueId());BossBarAdapter.remove(p.getUniqueId());CarrierFeedback.clear(p);actionLimiter.clearPlayer(p.getUniqueId());
        Hud hud=huds.get(p.getUniqueId());if(hud!=null){hud.notifications.clearAll();hud.lastNotification=null;hud.lobbyBarLabel=null;hud.lobbyBarFraction=-1;Arrays.fill(hud.old,null);Arrays.fill(hud.shown,false);for(String en:new HashSet<>(hud.board.getEntries()))hud.board.resetScores(en);}try{p.resetPlayerTime();}catch(Throwable ignored){}clearClassicPlayerState(p.getUniqueId());clearTablist(p);experience.removePlayer(p.getUniqueId());soundDirectors.remove(p.getUniqueId());lastJoinNoticeMs.remove(p.getUniqueId());if(a!=null){io.recodex.bedwars.platform.shop.PrelobbyState pre=prelobbies.get(a.id);if(pre!=null)pre.removePlayer(p.getUniqueId());}
        sessions.discard(p);
        String destCmd=getConfig().getString("leave-command-destination","").trim();
        if(!destCmd.isEmpty()&&isEnabled()&&p.isOnline()&&a!=null){
            final String fc=destCmd.startsWith("/")?destCmd.substring(1):destCmd;
            getServer().getScheduler().runTask(this,()->{if(p.isOnline())p.performCommand(fc);});
            return;
        }
        if(p.isOnline()&&isEnabled())sendToBedWarsLobby(p);
    }
    private void recover(Player p){
        if(!sessions.pending(p))return;
        internal.add(p.getUniqueId());
        try{if(!sessions.restore(p))throw new IOException("Teleport bloqueado");long now=System.currentTimeMillis();Long prev=lastRecoverNoticeMs.put(p.getUniqueId(),now);if(prev==null||now-prev>3000L)msg(p,"Inventario original recuperado");}
        catch(Exception e){getLogger().warning("Snapshot de "+p.getUniqueId()+" preservado: "+e.getMessage());p.kickPlayer("RECODEX: tu sesion requiere recuperacion. Contacta a un administrador.");}
        finally{internal.remove(p.getUniqueId());}
    }
    static boolean spawningPluginEntity;
    private final Map<UUID,Boolean> arenaNpcs=new HashMap<>();
    private final Map<UUID,Integer> arenaNpcTeams=new HashMap<>();
    private final Set<UUID> arenaNpcHolos=new HashSet<>();
    private final Map<UUID,UUID> arenaNpcHoloToNpc=new HashMap<>();
    private final Map<UUID,Long> respawningUntil=new HashMap<>();
    private final MapEditorSession mapEditor=new MapEditorSession();
    private final Map<UUID,EditorBackup> editorBackups=new HashMap<>();
    private org.bukkit.scheduler.BukkitTask editorReminderTask;
    private static final class EditorBackup {
        final Location loc; final GameMode mode; final boolean allowFlight, flying;
        final double health; final int foodLevel; final float saturation;
        final ItemStack[] inv, armor;
        EditorBackup(Player p){
            loc=p.getLocation().clone();mode=p.getGameMode();allowFlight=p.getAllowFlight();flying=p.isFlying();
            health=p.getHealth();foodLevel=p.getFoodLevel();saturation=p.getSaturation();
            inv=p.getInventory().getContents().clone();armor=p.getInventory().getArmorContents().clone();
        }
        void restoreNoTeleport(Player p){
            if(p==null||!p.isOnline())return;
            p.getInventory().setContents(inv);p.getInventory().setArmorContents(armor);
            p.setGameMode(mode);p.setAllowFlight(allowFlight);p.setFlying(allowFlight&&flying);
            try{p.setHealth(Math.max(1.0,Math.min(p.getMaxHealth(),health)));}catch(Throwable ignored){}
            try{p.setFoodLevel(Math.max(0,Math.min(20,foodLevel)));p.setSaturation(Math.max(0f,saturation));}catch(Throwable ignored){}
            p.setFallDistance(0f);
            try{p.setVelocity(new org.bukkit.util.Vector(0,0,0));}catch(Throwable ignored){}
        }
        void restore(Player p,Location overrideLoc){
            if(p==null||!p.isOnline())return;
            restoreNoTeleport(p);
            Location dest=overrideLoc!=null&&overrideLoc.getWorld()!=null?overrideLoc:loc;
            if(dest!=null&&dest.getWorld()!=null)p.teleport(dest);
        }
        void restore(Player p){restore(p,null);}
    }
    private boolean teleportToBedWarsLobby(Player p){
        if(p==null||!p.isOnline())return false;
        Location sp=lobbySpawnLocation();
        if(sp==null||sp.getWorld()==null)return false;
        int cx=sp.getBlockX()>>4,cz=sp.getBlockZ()>>4;
        if(!sp.getWorld().isChunkLoaded(cx,cz))sp.getWorld().loadChunk(cx,cz);
        p.setFallDistance(0f);
        try{p.setVelocity(new org.bukkit.util.Vector(0,0,0));}catch(Throwable ignored){}
        return teleport(p,sp);
    }
    private static final String SHOP_NPC_NAME=ChatColor.AQUA+""+ChatColor.BOLD+"TIENDA";
    private static final String SHOP_NPC_SUB=ChatColor.YELLOW+""+ChatColor.BOLD+"CLIC DERECHO";
    private static final String UPGRADES_NPC_NAME=ChatColor.GREEN+""+ChatColor.BOLD+"MEJORAS";
    private static final String UPGRADES_NPC_SUB=ChatColor.YELLOW+""+ChatColor.BOLD+"CLIC DERECHO";
    private Location findSolidSpot(Location preferred,Location fallback){
        World w=preferred.getWorld();if(w==null)return fallback;
        int cx=preferred.getBlockX()>>4,cz=preferred.getBlockZ()>>4;
        if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
        int bx=preferred.getBlockX(),baseY=preferred.getBlockY(),bz=preferred.getBlockZ();
        // 1. Exact preferred spot at baseY
        if(isClearStandingSpot(w,bx,baseY,bz))return new Location(w,bx+0.5,baseY,bz+0.5);
        // 2. Search adjacent horizontal floor at the SAME baseY (avoids climbing onto wooden shop counters in Estaciones/Ciudadela!)
        int[][] offsets={{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1}};
        for(int[] o:offsets){
            if(isClearStandingSpot(w,bx+o[0],baseY,bz+o[1]))return new Location(w,bx+o[0]+0.5,baseY,bz+o[1]+0.5);
        }
        // 3. Vertical fallback if horizontal ring has no floor
        for(int dy=1;dy<=2;dy++){
            for(int sign:new int[]{-1,1}){
                int y=baseY+dy*sign;
                if(isClearStandingSpot(w,bx,y,bz))return new Location(w,bx+0.5,y,bz+0.5);
            }
        }
        return fallback.clone();
    }
    private boolean isClearStandingSpot(World w,int x,int y,int z){
        int cx=x>>4,cz=z>>4;
        if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
        Block below=w.getBlockAt(x,y-1,z);
        Block feet=w.getBlockAt(x,y,z);
        Block head=w.getBlockAt(x,y+1,z);
        return below.getType().isSolid()&&!feet.getType().isSolid()&&!head.getType().isSolid();
    }
    private void spawnIslandNpcs(Arena a){
        clearIslandNpcs(a);
        if(a.world==null)return;
        for(org.bukkit.entity.Entity e:new ArrayList<>(a.world.getEntities())){
            String n=e.getCustomName();
            if(SHOP_NPC_NAME.equals(n)||UPGRADES_NPC_NAME.equals(n))e.remove();
        }
        int spawned=0;
        if(!a.customNpcs.isEmpty()){
            for(MapEditorSession.NpcPoint np:a.customNpcs){
                Location loc=new Location(a.world,np.x,np.y,np.z,np.yaw,0f);
                Location face=loc.clone().add(-Math.sin(Math.toRadians(np.yaw))*3.0,0,Math.cos(Math.toRadians(np.yaw))*3.0);
                boolean isUpg=np.type==MapEditorSession.NpcType.UPGRADES;
                int tm=np.type==MapEditorSession.NpcType.BANK?-99:np.team;
                String nm=np.type==MapEditorSession.NpcType.BANK?(ChatColor.GOLD+""+ChatColor.BOLD+"\u2726 LA BANCA"):(isUpg?UPGRADES_NPC_NAME:SHOP_NPC_NAME);
                String tk=tm>=0?tKey(a,tm):"";
                io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme th=isUpg?teamUpgradeTheme.getOrDefault(tk,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER):teamShopTheme.getOrDefault(tk,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER);
                if(spawnTeamNpc(a,tm,loc,face,nm,isUpg,th))spawned++;
            }
            getLogger().info("[EMY-BED] NPCs personalizados creados en "+a.id+": "+spawned);
            return;
        }
        for(int t=0;t<a.spawn.length;t++){
            Location base=a.spawn[t];if(base==null)continue;
            double yawRad=Math.toRadians(base.getYaw());
            double fx=-Math.sin(yawRad),fz=Math.cos(yawRad);
            double rx=-fz,rz=fx;
            Location shopLoc=findSolidSpot(base.clone().add(rx*3.5,0,rz*3.5),base.clone().add(rx*2.5,0,rz*2.5));
            Location upgLoc=findSolidSpot(base.clone().add(-rx*3.5,0,-rz*3.5),base.clone().add(-rx*2.5,0,-rz*2.5));
            String tk=tKey(a,t);
            io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme sTheme=teamShopTheme.getOrDefault(tk,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER);
            io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme uTheme=teamUpgradeTheme.getOrDefault(tk,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER);
            if(spawnTeamNpc(a,t,shopLoc,base,SHOP_NPC_NAME,false,sTheme))spawned++;
            if(spawnTeamNpc(a,t,upgLoc,base,UPGRADES_NPC_NAME,true,uTheme))spawned++;
        }
        if(a.mode==Match.Mode.BLITZ&&a.relay!=null){
            Location bankLoc=findSolidSpot(a.relay.clone(),a.relay);
            if(spawnTeamNpc(a,-99,bankLoc,a.relay,ChatColor.GOLD+""+ChatColor.BOLD+"\u2726 LA BANCA",false,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER))spawned++;
        }
        getLogger().info("[EMY-BED] NPCs de isla creados en "+a.id+": "+spawned);
    }
    private boolean spawnTeamNpc(Arena a,int npcTeam,Location loc,Location faceTarget,String name,boolean upgrades,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme theme){
        spawningPluginEntity=true;
        try{
            Location oriented=loc.clone();
            double dx=faceTarget.getX()-loc.getX(),dz=faceTarget.getZ()-loc.getZ();
            oriented.setYaw((float)Math.toDegrees(Math.atan2(-dx,dz)));
            int cx=oriented.getBlockX()>>4,cz=oriented.getBlockZ()>>4;
            if(!oriented.getWorld().isChunkLoaded(cx,cz))oriented.getWorld().loadChunk(cx,cz);
            EntityType type=EntityType.VILLAGER;
            String npcKey=upgrades?"upgrades":"shop";
            String cfgNpc=yamlText("npcs.yml",npcKey+".entity","");
            if(!cfgNpc.isEmpty()){
                try{type=EntityType.valueOf(cfgNpc.toUpperCase(Locale.ROOT));}catch(Throwable ignored){type=EntityType.VILLAGER;}
            }
            if(theme!=null&&theme!=io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER){
                try{type=EntityType.valueOf(theme.entityTypeName);}catch(Throwable ignored){type=EntityType.VILLAGER;}
            }
            org.bukkit.entity.Entity en=oriented.getWorld().spawnEntity(oriented,type);
            en.setCustomName(null);
            en.setCustomNameVisible(false);
            if(en instanceof org.bukkit.entity.LivingEntity){
                ((org.bukkit.entity.LivingEntity)en).setRemoveWhenFarAway(false);
            }
            if(en instanceof org.bukkit.entity.Villager){
                LobbyNpc.applyProfession((org.bukkit.entity.Villager)en,upgrades?"CLERIC":"WEAPONSMITH");
            }
            try{en.getClass().getMethod("setAI",boolean.class).invoke(en,false);}catch(Throwable ignored){}
            try{en.getClass().getMethod("setInvulnerable",boolean.class).invoke(en,true);}catch(Throwable ignored){}
            try{en.getClass().getMethod("setSilent",boolean.class).invoke(en,true);}catch(Throwable ignored){}
            try{en.getClass().getMethod("setCollidable",boolean.class).invoke(en,false);}catch(Throwable ignored){}
            try{en.getClass().getMethod("setPersistent",boolean.class).invoke(en,false);}catch(Throwable ignored){}
            boolean isBlaze=theme==io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.BLAZE;
            spawnNpcHolo(new Location(oriented.getWorld(),oriented.getX(),HologramLayout.npcTopY(oriented.getY(),isBlaze),oriented.getZ()),name,en.getUniqueId());
            spawnNpcHolo(new Location(oriented.getWorld(),oriented.getX(),HologramLayout.npcBottomY(oriented.getY(),isBlaze),oriented.getZ()),upgrades?UPGRADES_NPC_SUB:SHOP_NPC_SUB,en.getUniqueId());
            arenaNpcs.put(en.getUniqueId(),upgrades);
            arenaNpcTeams.put(en.getUniqueId(),npcTeam);
            return true;
        }catch(Throwable ex){
            getLogger().warning("[EMY-BED] No se pudo crear NPC "+name+" en "+a.id+": "+ex.getMessage());
            return false;
        }finally{
            spawningPluginEntity=false;
        }
    }
    private void spawnNpcHolo(Location loc,String text,UUID npcId){
        try{
            org.bukkit.entity.ArmorStand s=(org.bukkit.entity.ArmorStand)loc.getWorld().spawnEntity(loc,EntityType.ARMOR_STAND);
            s.setVisible(false);s.setGravity(false);s.setCustomNameVisible(true);s.setCustomName(text);
            try{s.getClass().getMethod("setPersistent",boolean.class).invoke(s,false);}catch(Throwable ignored){}
            try{s.getClass().getMethod("setMarker",boolean.class).invoke(s,true);}catch(Throwable ignored){}
            arenaNpcHolos.add(s.getUniqueId());
            if(npcId!=null)arenaNpcHoloToNpc.put(s.getUniqueId(),npcId);
        }catch(Throwable ignored){}
    }
    private static final class IslandBalloon {
        final int team;
        final ArmorStand stand;
        final LivingEntity leashMob;
        final LeashHitch hitch;
        final Location baseLoc;
        final Location mobOffsetLoc;
        final org.bukkit.block.Block fenceBlock;
        final Material origFenceType;
        IslandBalloon(int team,ArmorStand stand,LivingEntity leashMob,LeashHitch hitch,Location baseLoc,Location mobOffsetLoc,org.bukkit.block.Block fenceBlock,Material origFenceType){
            this.team=team;this.stand=stand;this.leashMob=leashMob;this.hitch=hitch;this.baseLoc=baseLoc;this.mobOffsetLoc=mobOffsetLoc;this.fenceBlock=fenceBlock;this.origFenceType=origFenceType;
        }
    }
    private final Map<String,List<IslandBalloon>> arenaBalloons=new HashMap<>();
    private final Set<UUID> balloonEntityIds=new HashSet<>();
    private long islandBalloonTick=0L;
    private boolean isNearArenaNpc(Arena a,Location loc,double minDistSq){
        if(a==null||loc==null||loc.getWorld()==null)return false;
        for(UUID npcId:arenaNpcs.keySet()){
            Entity en=resolveEntity(a,npcId);
            if(en!=null&&loc.getWorld().equals(en.getWorld())&&en.getLocation().distanceSquared(loc)<minDistSq)return true;
        }
        return false;
    }
    private void spawnIslandBalloons(Arena a){
        clearIslandBalloons(a);
        if(a==null||a.world==null||a.spawn==null||cosmeticsManager==null)return;
        if(!getConfig().getBoolean("features.island-balloons-enabled",true)||!getConfig().getBoolean("cosmetics.island-balloons",true))return;
        List<IslandBalloon> list=new ArrayList<>();
        spawningPluginEntity=true;
        try{
            for(int t=0;t<a.spawn.length;t++){
                Location sp=a.spawn[t];
                if(sp==null)continue;
                // Smart rarity-first team selection (tie -> random among tied members)
                int bestRarity=-1;
                List<Match.Member> tiedOwners=new ArrayList<>();
                List<String> tiedOpts=new ArrayList<>();
                for(Match.Member m:a.match.members()){
                    if(m.team!=t)continue;
                    String opt=cosmeticsManager.get(m.id,CosmeticsManager.Category.BALLOON);
                    if(opt==null||"NONE".equalsIgnoreCase(opt))continue;
                    int rank=CosmeticsManager.rarityRank(EconomyManager.priceOf(CosmeticsManager.Category.BALLOON,opt,getConfig()));
                    if(rank>bestRarity){
                        bestRarity=rank;
                        tiedOwners.clear();tiedOpts.clear();
                        tiedOwners.add(m);tiedOpts.add(opt);
                    }else if(rank==bestRarity){
                        tiedOwners.add(m);tiedOpts.add(opt);
                    }
                }
                if(tiedOwners.isEmpty())continue;
                int pick=tiedOwners.size()==1?0:new java.util.Random().nextInt(tiedOwners.size());
                Match.Member ownerMember=tiedOwners.get(pick);
                String chosen=tiedOpts.get(pick);
                Player ownerPl=Bukkit.getPlayer(ownerMember.id);
                String ownerName=ownerPl!=null?ownerPl.getName():Bukkit.getOfflinePlayer(ownerMember.id).getName();
                if(ownerName==null||ownerName.isEmpty())ownerName="Equipo";
                ItemStack headItem=CosmeticsManager.resolveBalloonItem(chosen,t,ownerName);
                if(headItem==null)continue;
                String balloonNotice="\u00a78\u00bb \u00a77Globo de tu isla: \u00a7e"+CosmeticsManager.optionLabel(chosen)+" \u00a78(de \u00a7f"+ownerName+"\u00a78)";
                for(Match.Member m:a.match.members()){
                    if(m.team!=t)continue;
                    Player tpl=Bukkit.getPlayer(m.id);
                    if(tpl!=null&&tpl.isOnline())tpl.sendMessage(balloonNotice);
                }
                // Anchor 3.8 blocks laterally/diagonally behind bed, away from center (a.relay) and shop NPCs
                Location bedRef=(a.anchor!=null&&t<a.anchor.length&&a.anchor[t]!=null)?a.anchor[t]:sp;
                org.bukkit.block.Block fence=null;
                double[] angles={32.0,-32.0,52.0,-52.0};
                for(double angDeg:angles){
                    double dx,dz;
                    if(a.relay!=null){
                        double vx=bedRef.getX()-a.relay.getX();
                        double vz=bedRef.getZ()-a.relay.getZ();
                        double len=Math.sqrt(vx*vx+vz*vz);
                        if(len>0.1){
                            vx/=len;vz/=len;
                            double ang=Math.toRadians(angDeg);
                            double ca=Math.cos(ang),sa=Math.sin(ang);
                            dx=(vx*ca-vz*sa)*3.8;
                            dz=(vx*sa+vz*ca)*3.8;
                        }else{
                            dx=2.8;dz=2.8;
                        }
                    }else{
                        double rad=Math.toRadians(sp.getYaw()+angDeg);
                        dx=Math.sin(rad)*3.8;
                        dz=-Math.cos(rad)*3.8;
                    }
                    int tx=(int)Math.floor(bedRef.getX()+dx);
                    int ty=bedRef.getBlockY();
                    int tz=(int)Math.floor(bedRef.getZ()+dz);
                    org.bukkit.block.Block cand=null;
                    candSearch:
                    for(int ox=0;ox<=1;ox++){
                        for(int oz=0;oz<=1;oz++){
                            int[] xSigns=ox==0?new int[]{0}:new int[]{-1,1};
                            int[] zSigns=oz==0?new int[]{0}:new int[]{-1,1};
                            for(int sx:xSigns){
                                for(int sz:zSigns){
                                    int cx=tx+sx,cz=tz+sz;
                                    for(int dy=1;dy>=-2;dy--){
                                        org.bukkit.block.Block ground=a.world.getBlockAt(cx,ty+dy-1,cz);
                                        org.bukkit.block.Block above=a.world.getBlockAt(cx,ty+dy,cz);
                                        if(ground.getType().isSolid()&&!ground.isLiquid()&&above.getType()==Material.AIR){
                                            Location cl=above.getLocation().add(0.5,0,0.5);
                                            if(!isNearArenaNpc(a,cl,4.84)){cand=above;break candSearch;}
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if(cand!=null){fence=cand;break;}
                }
                if(fence==null){
                    double rad=Math.toRadians(sp.getYaw());
                    fence=a.world.getBlockAt((int)Math.floor(bedRef.getX()+Math.sin(rad)*3.5),bedRef.getBlockY(),(int)Math.floor(bedRef.getZ()-Math.cos(rad)*3.5));
                }
                int fcx=fence.getX()>>4,fcz=fence.getZ()>>4;
                if(!a.world.isChunkLoaded(fcx,fcz))a.world.loadChunk(fcx,fcz);
                Material origType=fence.getType();
                if(origType==Material.AIR){
                    Material fMat=Studio.material("OAK_FENCE","FENCE");
                    try{fence.setType(fMat,false);}catch(Throwable ignored){}
                }
                // Base height lowered ~1.7 blocks: stand at +2.6 (visual center ~+4.3), mob at +3.40 (same 0.80 diff)
                double standOff=2.6;
                for(int cy=1;cy<=6;cy++){
                    org.bukkit.block.Block ceil=a.world.getBlockAt(fence.getX(),fence.getY()+cy,fence.getZ());
                    if(ceil.getType().isSolid()&&!ceil.isLiquid()){
                        // Keep balloon head top (~standOff + 1.95) at least 1.0 block below ceiling
                        standOff=Math.max(0.8,Math.min(standOff,cy-2.95));
                        break;
                    }
                }
                double mobOff=standOff+0.80;
                Location standLoc=new Location(a.world,fence.getX()+0.5,fence.getY()+standOff,fence.getZ()+0.5);
                Location mobLoc=new Location(a.world,fence.getX()+0.5,fence.getY()+mobOff,fence.getZ()+0.5);
                ArmorStand st=a.world.spawn(standLoc,ArmorStand.class);
                st.setVisible(false);st.setGravity(false);st.setBasePlate(false);st.setArms(false);
                try{st.setSmall(false);}catch(Throwable ignored){}
                try{st.setMarker(true);}catch(Throwable ignored){}
                try{st.getClass().getMethod("setInvulnerable",boolean.class).invoke(st,true);}catch(Throwable ignored){}
                try{st.getClass().getMethod("setPersistent",boolean.class).invoke(st,true);}catch(Throwable ignored){}
                try{st.setHelmet(headItem);}catch(Throwable ignored){}
                balloonEntityIds.add(st.getUniqueId());

                LeashHitch hitch=null;
                LivingEntity leashMob=null;
                try{
                    hitch=a.world.spawn(fence.getLocation(),LeashHitch.class);
                    try{hitch.getClass().getMethod("setInvulnerable",boolean.class).invoke(hitch,true);}catch(Throwable ignored){}
                    try{hitch.getClass().getMethod("setPersistent",boolean.class).invoke(hitch,true);}catch(Throwable ignored){}
                    balloonEntityIds.add(hitch.getUniqueId());
                    EntityType mobType=null;
                    try{mobType=EntityType.valueOf("CHICKEN");}catch(Throwable ignored){}
                    if(mobType==null){try{mobType=EntityType.valueOf("BAT");}catch(Throwable ignored){}}
                    if(mobType!=null){
                        Entity ent=a.world.spawnEntity(mobLoc,mobType);
                        if(ent instanceof LivingEntity){
                            leashMob=(LivingEntity)ent;
                            leashMob.setRemoveWhenFarAway(false);
                            try{leashMob.getClass().getMethod("setAI",boolean.class).invoke(leashMob,false);}catch(Throwable ignored){}
                            try{leashMob.getClass().getMethod("setSilent",boolean.class).invoke(leashMob,true);}catch(Throwable ignored){}
                            try{leashMob.getClass().getMethod("setInvulnerable",boolean.class).invoke(leashMob,true);}catch(Throwable ignored){}
                            try{leashMob.getClass().getMethod("setGravity",boolean.class).invoke(leashMob,false);}catch(Throwable ignored){}
                            try{leashMob.getClass().getMethod("setCollidable",boolean.class).invoke(leashMob,false);}catch(Throwable ignored){}
                            try{leashMob.getClass().getMethod("setPersistent",boolean.class).invoke(leashMob,true);}catch(Throwable ignored){}
                            try{
                                org.bukkit.potion.PotionEffectType inv=effectType("INVISIBILITY","INVISIBILITY");
                                if(inv!=null)leashMob.addPotionEffect(new org.bukkit.potion.PotionEffect(inv,Integer.MAX_VALUE,0,false,false),true);
                            }catch(Throwable ignored){}
                            if(hitch!=null)leashMob.setLeashHolder(hitch);
                            balloonEntityIds.add(leashMob.getUniqueId());
                        }
                    }
                }catch(Throwable ex){
                    getLogger().warning("[EMY-BED] No se pudo crear cuerda del globo en "+a.id+" equipo "+t+": "+ex.getMessage());
                }
                list.add(new IslandBalloon(t,st,leashMob,hitch,standLoc,mobLoc,fence,origType));
            }
        }finally{
            spawningPluginEntity=false;
        }
        if(!list.isEmpty())arenaBalloons.put(a.id,list);
    }
    private void tickIslandBalloons(){
        if(arenaBalloons.isEmpty())return;
        islandBalloonTick+=2L;
        double tick=islandBalloonTick;
        for(Map.Entry<String,List<IslandBalloon>> en:arenaBalloons.entrySet()){
            Arena a=arenas.get(en.getKey());
            if(a==null||a.match.state()!=Match.State.LIVE||a.world==null||a.world.getPlayers().isEmpty())continue;
            int idx=0;
            for(IslandBalloon b:en.getValue()){
                double dy=Math.sin(tick*0.075+idx*0.7)*0.16;
                Location target=b.baseLoc.clone().add(0,dy,0);
                try{
                    if(b.stand!=null&&b.stand.isValid()){
                        b.stand.teleport(target);
                        b.stand.setHeadPose(new org.bukkit.util.EulerAngle(0.0,(tick*0.03+idx*0.5)%(Math.PI*2.0),0.0));
                    }
                }catch(Throwable ignored){}
                try{
                    if(b.leashMob!=null&&b.leashMob.isValid()){
                        Location mTarget=b.mobOffsetLoc.clone().add(0,dy,0);
                        b.leashMob.teleport(mTarget);
                        if(b.hitch!=null&&b.hitch.isValid()){
                            boolean leashed=false;
                            try{leashed=b.leashMob.isLeashed();}catch(Throwable ignored){}
                            if(!leashed){try{b.leashMob.setLeashHolder(b.hitch);}catch(Throwable ignored){}}
                        }
                    }
                }catch(Throwable ignored){}
                idx++;
            }
        }
    }
    private void despawnBalloon(IslandBalloon b,boolean popEffect){
        if(b==null)return;
        if(popEffect&&b.mobOffsetLoc!=null&&b.mobOffsetLoc.getWorld()!=null){
            CosmeticsManager.spawnParticle(b.mobOffsetLoc,"CLOUD","CLOUD",10,0.45);
            CosmeticsManager.spawnParticle(b.mobOffsetLoc,"FIREWORKS_SPARK","FIREWORK",8,0.4);
        }
        try{if(b.leashMob!=null){balloonEntityIds.remove(b.leashMob.getUniqueId());if(b.leashMob.isValid()){b.leashMob.setLeashHolder(null);b.leashMob.remove();}}}catch(Throwable ignored){}
        try{if(b.hitch!=null){balloonEntityIds.remove(b.hitch.getUniqueId());if(b.hitch.isValid())b.hitch.remove();}}catch(Throwable ignored){}
        try{if(b.stand!=null){balloonEntityIds.remove(b.stand.getUniqueId());if(b.stand.isValid())b.stand.remove();}}catch(Throwable ignored){}
        try{if(b.fenceBlock!=null&&b.origFenceType==Material.AIR)b.fenceBlock.setType(Material.AIR,false);}catch(Throwable ignored){}
    }
    private void removeTeamIslandBalloon(Arena a,int team){
        if(a==null)return;
        List<IslandBalloon> list=arenaBalloons.get(a.id);
        if(list==null||list.isEmpty())return;
        Iterator<IslandBalloon> it=list.iterator();
        while(it.hasNext()){
            IslandBalloon b=it.next();
            if(b.team==team){
                despawnBalloon(b,true);
                it.remove();
            }
        }
        if(list.isEmpty())arenaBalloons.remove(a.id);
    }
    private void clearIslandBalloons(Arena a){
        if(a==null)return;
        List<IslandBalloon> list=arenaBalloons.remove(a.id);
        if(list==null)return;
        for(IslandBalloon b:list)despawnBalloon(b,false);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false)
    public void onBalloonHangingBreak(org.bukkit.event.hanging.HangingBreakEvent e){
        if(balloonEntityIds.contains(e.getEntity().getUniqueId()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false)
    public void onBalloonUnleash(org.bukkit.event.entity.EntityUnleashEvent e){
        if(!balloonEntityIds.contains(e.getEntity().getUniqueId()))return;
        try{e.getClass().getMethod("setDropLeash",boolean.class).invoke(e,false);}catch(Throwable ignored){}
        try{e.getClass().getMethod("setCancelled",boolean.class).invoke(e,true);}catch(Throwable ignored){}
    }
    private void clearIslandNpcs(Arena a){
        clearIslandBalloons(a);
        if(a==null||a.world==null||(arenaNpcs.isEmpty()&&arenaNpcHolos.isEmpty()))return;
        for(org.bukkit.entity.Entity e:new ArrayList<>(a.world.getEntities())){
            UUID uid=e.getUniqueId();
            arenaNpcTeams.remove(uid);
            arenaNpcHoloToNpc.remove(uid);
            if(arenaNpcs.remove(uid)!=null||arenaNpcHolos.remove(uid))e.remove();
        }
    }
    private org.bukkit.entity.Entity resolveEntity(Arena a,UUID id){
        if(a==null||a.world==null||id==null)return null;
        if(bukkitGetEntity!=null){
            try{
                Object en=bukkitGetEntity.invoke(null,id);
                if(en instanceof org.bukkit.entity.Entity)return (org.bukkit.entity.Entity)en;
                return null;
            }catch(Throwable ignored){}
        }
        for(org.bukkit.entity.Entity en:a.world.getEntities())if(id.equals(en.getUniqueId()))return en;
        return null;
    }
    private void spawnBedHolos(Arena a){
        clearBedHolos(a);
        if(a!=null&&a.mode==Match.Mode.BLITZ)ensureBlitzBedsInWorld(a);
        // Floating bed hologram removed in favor of smart Action Bar while bed is exposed.
    }
    private void joinWithParty(Player p,Arena target){
        if(p==null||target==null)return;
        try{
            join(p,target);
            PartyManager.Party pt=partyManager!=null?partyManager.partyOf(p.getUniqueId()):null;
            if(pt!=null&&pt.leader.equals(p.getUniqueId())){
                for(UUID mid:pt.members){
                    if(mid.equals(p.getUniqueId()))continue;
                    Player mp=Bukkit.getPlayer(mid);
                    if(mp!=null&&mp.isOnline()&&arena(mp)==null)try{join(mp,target);}catch(Exception ignored){}
                }
            }
        }catch(Exception ex){msg(p,"\u00a7c"+ex.getMessage());}
    }
    private void joinRandomModeArena(Player p,Match.Mode targetMode,int cap){
        Arena best=null;
        int bestPlayers=-1;
        int bestRank=99;
        for(Arena ar:arenas.values()){
            if(!ar.canJoinInMode(targetMode)||ar.capacity!=cap)continue;
            int cur=ar.match.members().size();
            int rank=ArenaRouting.arenaPriorityRank(targetMode,ar.id);
            if(cur>bestPlayers||(cur==bestPlayers&&rank<bestRank)||(cur==bestPlayers&&rank==bestRank&&best!=null&&ar.id.compareToIgnoreCase(best.id)<0)){
                best=ar;bestPlayers=cur;bestRank=rank;
            }
        }
        if(best==null){msg(p,"\u00a7cNo hay salas disponibles de \u00a7e"+targetMode.name()+" ("+cap+"v"+cap+")\u00a7c.");return;}
        if(best.mode!=targetMode&&!best.switchModeForQueue(targetMode)){msg(p,"\u00a7cNo se pudo preparar la sala para \u00a7e"+targetMode.name()+"\u00a7c.");return;}
        joinWithParty(p,best);
    }
    private void removeBedHolo(Arena a,int team){
        ArmorStand holo=bedHolos.remove(tKey(a,team));
        if(holo!=null&&holo.isValid())holo.remove();
    }
    private void clearBedHolos(Arena a){
        if(a==null)return;
        String prefix=a.id+":";
        bedDefenseCount.entrySet().removeIf(en->en.getKey().startsWith(prefix));
        Iterator<Map.Entry<String,ArmorStand>> it=bedHolos.entrySet().iterator();
        while(it.hasNext()){
            Map.Entry<String,ArmorStand> en=it.next();
            if(en.getKey().startsWith(prefix)){
                if(en.getValue()!=null&&en.getValue().isValid())en.getValue().remove();
                it.remove();
            }
        }
    }
    private int sweepTemporaryEntities(Arena a){
        if(a==null||a.world==null)return 0;
        int removed=0;
        for(org.bukkit.entity.Entity en:new ArrayList<>(a.world.getEntities())){
            if(en==null||en instanceof Player)continue;
            UUID uid=en.getUniqueId();
            boolean protectedEnt=arenaNpcs.containsKey(uid)||arenaNpcHolos.contains(uid)||(lobbyNpcs!=null&&lobbyNpcs.isNpc(en));
            if(io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaResetPolicy.shouldSweepEntity(en.getType().name(),protectedEnt)){
                en.remove();
                removed++;
            }
        }
        return removed;
    }
    private void startPlayers(Arena a){
        sweepTemporaryEntities(a);
        io.recodex.bedwars.platform.shop.PrelobbyState preAny=prelobbies.get(a.id);
        io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere winAtmAny=preAny==null?io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.MAP_DEFAULT:preAny.winningAtmosphere();
        io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier winModAny=preAny==null?io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.NORMAL:preAny.winningModifier();
        if(a.mode==Match.Mode.CLASSIC){
            io.recodex.bedwars.platform.shop.PrelobbyState pre=preAny;
            io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace winPace=pre==null?io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.NORMAL:pre.winningPace();
            if(winModAny==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.DOUBLE_GEN&&winPace==io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.NORMAL){
                winPace=io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.FRENETIC;
            }
            io.recodex.bedwars.platform.shop.PrelobbyState.FragileBridges winFrag=pre==null?io.recodex.bedwars.platform.shop.PrelobbyState.FragileBridges.OFF:pre.winningFragile();
            io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere winAtm=winAtmAny;
            activeMatchPace.put(a.id,winPace);
            activeMatchFragile.put(a.id,winFrag);
            activeMatchAtmosphere.put(a.id,winAtm);
            a.match.setClassicPaceFactor(winModAny==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.FAST_EVENTS?Math.min(winPace.phaseTimeFactor,0.65):winPace.phaseTimeFactor);
            applyVisualAtmosphere(a,winAtm);
            String voteSummary=io.recodex.bedwars.platform.shop.PrelobbyState.summaryLine(winPace,winFrag,winAtm)+" \u00a78\u2022 \u00a7bModificador: \u00a7f"+winModAny.displayName;
            broadcastRaw(a,"\u00a78\u25b8 "+voteSummary);
            bossBarService.pushArenaAlert(a.id,voteSummary,1.0,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.START,System.currentTimeMillis(),5000L);
            if(pre!=null){
                activeMatchMode.put(a.id,pre.winningMode());
                activeMatchCombat.put(a.id,io.recodex.bedwars.platform.ClassicBed.supported()?pre.winningCombat():io.recodex.bedwars.platform.shop.AlmaEmy.CombatProfile.FAST);
                pre.clearAll();
            }
        }else{
            activeMatchAtmosphere.put(a.id,winAtmAny);
            applyVisualAtmosphere(a,winAtmAny);
            if(a.mode==Match.Mode.FRACTURE){
                fractureEvents.configureArena(a.id,winModAny==io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.FAST_EVENTS);
            }
            String voteSummary=io.recodex.bedwars.platform.shop.PrelobbyState.summaryLineWithModifier(winAtmAny,winModAny);
            broadcastRaw(a,"\u00a78\u25b8 "+voteSummary);
            bossBarService.pushArenaAlert(a.id,voteSummary,1.0,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.START,System.currentTimeMillis(),4500L);
            if(preAny!=null)preAny.clearAll();
        }
        if(a.physical()){
            List<Integer> memberTeamsEco=new ArrayList<>();
            for(Match.Member mm:a.match.members())memberTeamsEco.add(mm.team);
            Set<Integer> activeTeamsEco=io.recodex.bedwars.platform.shop.ClassicMechanics.DynamicTeamActivationPolicy.computeActiveTeams(memberTeamsEco);
            a.clearEconomy();
            a.economy=new ClassicEconomy(a);
            a.economy.setMatchPace(activeMatchPace.getOrDefault(a.id,io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.NORMAL));
            a.economy.setActiveTeams(activeTeamsEco);
            a.economy.setFairSplitEnabled(getConfig().getBoolean("classic.generators.fair-split-enabled",true));
            a.economy.startSpinnerTask(this);
            getLogger().info("[EMY-BED] Generadores/hologramas activos en "+a.id+": "+a.economy.hologramCount()+" (equipos activos="+activeTeamsEco.size()+")");
        }
        if(a.usesBeds()){
            List<Integer> memberTeams=new ArrayList<>();
            for(Match.Member mm:a.match.members())memberTeams.add(mm.team);
            Set<Integer> activeTeams=io.recodex.bedwars.platform.shop.ClassicMechanics.DynamicTeamActivationPolicy.computeActiveTeams(memberTeams);
            int placedBeds=0,omittedBeds=0;
            for(int t=0;t<a.beds.length;t++){
                ClassicBed bed=a.beds[t];if(bed==null)continue;
                if(io.recodex.bedwars.platform.shop.ClassicMechanics.DynamicTeamActivationPolicy.shouldKeepBed(t,activeTeams)){
                    try{bed.restore();}catch(Throwable ignored){}
                    placedBeds++;
                }else{
                    try{bed.remove();}catch(Throwable ignored){}
                    omittedBeds++;
                }
            }
            getLogger().info("[EMY-BED] Camas activas en "+a.id+": "+placedBeds+" colocadas, "+omittedBeds+" omitidas (equipos vacios)");
        }
        ensureTeamChestsInWorld(a,true);
        spawnIslandNpcs(a);
        spawnIslandBalloons(a);
        initClassicWaystones(a);
        spawnBedHolos(a);
        if(a.mode==Match.Mode.BLITZ){
            clearBlitzChestHolos(a.id);
            blitzAbilityVote.freezeWinner(a.id);
        }
        clearPrelobby(a);
        syncGeometry(a);
        getLogger().info("Inicio "+a.id+" modo "+a.mode+" seed "+a.match.seed());
        for(Match.Member m:a.match.members()){
            tacticalEmyRules.clearPlayer(m.id);
            trackerTargets.remove(m.id);
            Player p=Bukkit.getPlayer(m.id);
            if(p==null)continue;
            kit(p,a,m);
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.MATCH_START);
            if(cosmeticsManager!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)&&getConfig().getBoolean("cosmetics.war-cries",true))cosmeticsManager.playWarCry(p.getUniqueId(),p);
            if(a.mode==Match.Mode.CLASSIC){
                Hud startHud=huds.get(p.getUniqueId());
                if(startHud!=null){startHud.lastNotification=null;startHud.notifications.clearAll();}
                MatchFeedback.title(p,"\u00a7c\u00a7l\u00a1A PELEAR!","\u00a77Protege tu cama");
                MatchFeedback.action(p,io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicBedGuard.EXPOSED_ACTION_BAR);
                p.sendMessage("\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501");
                p.sendMessage(" \u00a7b\u00a7lEMY \u00b7 BEDWARS \u00a78\u25b8 \u00a7fCl\u00e1sico");
                p.sendMessage(" \u00a77Protege tu cama y elimina a los rivales.");
                p.sendMessage("\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501");
            }else if(a.mode==Match.Mode.BLITZ){
                Hud startHud=huds.get(p.getUniqueId());
                if(startHud!=null){startHud.lastNotification=null;startHud.notifications.clearAll();}
                lastBlitz2Phase.remove(a.id);
                blitzDrainAnnounced.remove(a.id);
                blitzTipIndex.remove(a.id);
                blitzBankLastText.remove(a.id);
                blitzBankLastUntil.remove(a.id);
                blitz2Rules.clearAll();
                blitzBank.clearAll();
                radialRadiation.resetArena();
                blitzMillionaire.resetArena();
                BlitzAbilityVote.Ability winAb=blitzAbilityVote.activeOf(a.id);
                if(winAb==BlitzAbilityVote.Ability.LIGHT_STEP)effect(p,"SPEED","SPEED",12000,0);
                if(winAb==BlitzAbilityVote.Ability.VIGOR)effect(p,"ABSORPTION","ABSORPTION",BlitzAbilityVote.VIGOR_ABSORPTION_TICKS,0);
                MatchFeedback.title(p,BlitzMessages.START_TITLE,"\u00a7eHabilidad: \u00a76"+winAb.displayName);
                p.sendMessage(BlitzMessages.START_CHAT);
                p.sendMessage(BlitzMessages.VAULT_START_CHAT);
                p.sendMessage("\u00a76\u2726 \u00a7fHabilidad BLITZ activa: \u00a7e"+winAb.displayName+" \u00a78\u00b7 \u00a77"+winAb.line1);
                Sound winSnd=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                if(winSnd!=null)try{p.playSound(p.getLocation(),winSnd,0.85f,1.25f);}catch(Throwable ignored){}
                bossBarService.pushArenaAlert(a.id,"\u00a76BLITZ \u00a78\u00b7 \u00a7e"+winAb.displayName,1.0,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.EVENT,System.currentTimeMillis(),4500L);
            }else{
                int myTeamSize=0;
                for(Match.Member tm:a.match.members())if(tm.team==m.team)myTeamSize++;
                p.sendMessage(LobbyAnnouncer.SEPARATOR);
                p.sendMessage(" \u00a7d\u2726 FRACTURE \u00a77\u00b7 \u00a7f"+ExperienceService.shortMapLabel(a.id));
                p.sendMessage(" \u00a7d\u2726 \u00a7fCarta activa: \u00a7d"+passiveRiftCards.activeCard(p.getUniqueId()).displayName);
                if(a.lastBreath()){
                    if(myTeamSize>1)p.sendMessage(" \u00a7d\u2726 \u00daltimo Aliento: \u00a7fsin cama, reanima a un aliado con \u00a7eShift\u00a7f (3s).");
                    else p.sendMessage(" \u00a7d\u2726 \u00daltimo Aliento: \u00a7factivo (modo solitario: sin aliado que reanimar).");
                }
                p.sendMessage(LobbyAnnouncer.SEPARATOR);
            }
            if(a.innerRegen())msg(p,"Inner Regen: mant�n Shift sin moverte. Tras 3 s, cada pulso cura un coraz�n y cuesta 2 puntos de hambre.");
        }
    }
    private final Map<UUID,Integer> permanentArmor=new HashMap<>();
    private final Map<UUID,Integer> pickaxeTier=new HashMap<>();
    private final Map<UUID,Integer> axeTier=new HashMap<>();
    private static boolean isSword(Material m){
        if(m==null)return false;
        String n=m.name();
        return n.equals("WOODEN_SWORD")||n.equals("WOOD_SWORD")||n.equals("STONE_SWORD")||n.equals("IRON_SWORD")||n.equals("GOLDEN_SWORD")||n.equals("GOLD_SWORD")||n.equals("DIAMOND_SWORD");
    }
    private static int swordRank(Material m){
        if(m==null)return 0;
        String n=m.name();
        if(n.equals("DIAMOND_SWORD"))return 4;
        if(n.equals("IRON_SWORD"))return 3;
        if(n.equals("STONE_SWORD"))return 2;
        if(n.equals("WOODEN_SWORD")||n.equals("WOOD_SWORD")||n.equals("GOLDEN_SWORD")||n.equals("GOLD_SWORD"))return 1;
        return 0;
    }
    private static void removeInferiorSwords(Player p,Material bought){
        int rank=swordRank(bought);
        if(rank<=1)return;
        PlayerInventory inv=p.getInventory();
        for(int i=0;i<36;i++){
            ItemStack st=inv.getItem(i);
            if(st!=null&&isSword(st.getType())&&swordRank(st.getType())<rank)inv.setItem(i,null);
        }
    }
    private static Material resolveMat(String modern,String legacy){
        Material m=Material.matchMaterial(modern);
        if(m!=null)return m;
        m=Material.matchMaterial(legacy);
        return m!=null?m:Material.STONE;
    }
    private static void setUnbreakable(ItemMeta meta){
        if(meta==null)return;
        try{meta.getClass().getMethod("setUnbreakable",boolean.class).invoke(meta,Boolean.TRUE);return;}catch(Throwable ignored){}
        try{Object sp=meta.getClass().getMethod("spigot").invoke(meta);sp.getClass().getMethod("setUnbreakable",boolean.class).invoke(sp,Boolean.TRUE);}catch(Throwable ignored){}
    }
    private static org.bukkit.enchantments.Enchantment findEnchant(String modern,String legacy){
        try{org.bukkit.enchantments.Enchantment e=org.bukkit.enchantments.Enchantment.getByName(modern);if(e!=null)return e;}catch(Throwable ignored){}
        try{return org.bukkit.enchantments.Enchantment.getByName(legacy);}catch(Throwable ignored){}
        return null;
    }
    private static void applyEnchant(ItemStack st,String modern,String legacy,int level){
        if(st==null||level<=0)return;
        org.bukkit.enchantments.Enchantment ench=findEnchant(modern,legacy);
        if(ench!=null)try{st.addUnsafeEnchantment(ench,level);}catch(Throwable ignored){}
    }
    private static Color teamLeatherColor(int team){
        switch(team%8){
            case 0:return Color.RED;
            case 1:return Color.BLUE;
            case 2:return Color.LIME;
            case 3:return Color.YELLOW;
            case 4:return Color.AQUA;
            case 5:return Color.WHITE;
            case 6:return Color.FUCHSIA;
            default:return Color.GRAY;
        }
    }
    private static ItemStack teamBlock(boolean clay,int team,int amount){
        String[] modernWool={"RED_WOOL","BLUE_WOOL","LIME_WOOL","YELLOW_WOOL","CYAN_WOOL","WHITE_WOOL","PINK_WOOL","GRAY_WOOL"};
        String[] modernClay={"RED_TERRACOTTA","BLUE_TERRACOTTA","LIME_TERRACOTTA","YELLOW_TERRACOTTA","CYAN_TERRACOTTA","WHITE_TERRACOTTA","PINK_TERRACOTTA","GRAY_TERRACOTTA"};
        short[] legacyData={14,11,5,4,9,0,6,7};
        int idx=Math.floorMod(team,8);
        Material m=Material.matchMaterial(clay?modernClay[idx]:modernWool[idx]);
        if(m!=null)return new ItemStack(m,amount);
        Material leg=Material.matchMaterial(clay?"STAINED_CLAY":"WOOL");
        if(leg!=null)return new ItemStack(leg,amount,legacyData[idx]);
        return new ItemStack(Studio.material("WHITE_WOOL","WOOL"),amount);
    }
    private static boolean isTeamWoolOrClay(Material m){
        if(m==null)return false;
        String n=m.name();
        return n.endsWith("WOOL")||n.endsWith("TERRACOTTA")||n.equals("STAINED_CLAY")||n.equals("HARD_CLAY");
    }
    private static ItemStack makeArmorPiece(Material mat,boolean dyeLeather,int team,int protLevel){
        ItemStack st=new ItemStack(mat);
        ItemMeta meta=st.getItemMeta();
        if(meta!=null){
            setUnbreakable(meta);
            if(dyeLeather&&meta instanceof org.bukkit.inventory.meta.LeatherArmorMeta){
                ((org.bukkit.inventory.meta.LeatherArmorMeta)meta).setColor(teamLeatherColor(team));
            }
            st.setItemMeta(meta);
        }
        if(protLevel>0)applyEnchant(st,"PROTECTION","PROTECTION_ENVIRONMENTAL",protLevel);
        return st;
    }
    private static void equipFullArmor(Player p,int tier,int team,int protLevel){
        PlayerInventory inv=p.getInventory();
        Material helm=resolveMat("LEATHER_HELMET","LEATHER_HELMET");
        Material chest=resolveMat("LEATHER_CHESTPLATE","LEATHER_CHESTPLATE");
        Material legs,boots;
        if(tier>=3){legs=resolveMat("DIAMOND_LEGGINGS","DIAMOND_LEGGINGS");boots=resolveMat("DIAMOND_BOOTS","DIAMOND_BOOTS");}
        else if(tier==2){legs=resolveMat("IRON_LEGGINGS","IRON_LEGGINGS");boots=resolveMat("IRON_BOOTS","IRON_BOOTS");}
        else if(tier==1){legs=resolveMat("CHAINMAIL_LEGGINGS","CHAINMAIL_LEGGINGS");boots=resolveMat("CHAINMAIL_BOOTS","CHAINMAIL_BOOTS");}
        else{legs=resolveMat("LEATHER_LEGGINGS","LEATHER_LEGGINGS");boots=resolveMat("LEATHER_BOOTS","LEATHER_BOOTS");}
        inv.setHelmet(makeArmorPiece(helm,true,team,protLevel));
        inv.setChestplate(makeArmorPiece(chest,true,team,protLevel));
        inv.setLeggings(makeArmorPiece(legs,tier==0,team,protLevel));
        inv.setBoots(makeArmorPiece(boots,tier==0,team,protLevel));
    }
    private static void equipPermanentArmor(Player p,int tier){equipFullArmor(p,tier,0,0);}
    private static ItemStack makeSword(int tier,boolean sharp){
        Material m=tier>=3?resolveMat("DIAMOND_SWORD","DIAMOND_SWORD"):tier==2?resolveMat("IRON_SWORD","IRON_SWORD"):tier==1?resolveMat("STONE_SWORD","STONE_SWORD"):resolveMat("WOODEN_SWORD","WOOD_SWORD");
        ItemStack st=new ItemStack(m);
        ItemMeta meta=st.getItemMeta();
        if(meta!=null){setUnbreakable(meta);st.setItemMeta(meta);}
        if(sharp)applyEnchant(st,"SHARPNESS","DAMAGE_ALL",1);
        return st;
    }
    private static ItemStack makePickaxe(int tier){
        Material m=tier>=4?resolveMat("DIAMOND_PICKAXE","DIAMOND_PICKAXE"):tier==3?resolveMat("GOLDEN_PICKAXE","GOLD_PICKAXE"):tier==2?resolveMat("IRON_PICKAXE","IRON_PICKAXE"):resolveMat("WOODEN_PICKAXE","WOOD_PICKAXE");
        ItemStack st=new ItemStack(m);
        ItemMeta meta=st.getItemMeta();if(meta!=null){setUnbreakable(meta);st.setItemMeta(meta);}
        applyEnchant(st,"EFFICIENCY","DIG_SPEED",tier>=3?3:tier==2?2:1);
        return st;
    }
    private static ItemStack makeAxe(int tier){
        Material m=tier>=4?resolveMat("DIAMOND_AXE","DIAMOND_AXE"):tier==3?resolveMat("IRON_AXE","IRON_AXE"):tier==2?resolveMat("STONE_AXE","STONE_AXE"):resolveMat("WOODEN_AXE","WOOD_AXE");
        ItemStack st=new ItemStack(m);
        ItemMeta meta=st.getItemMeta();if(meta!=null){setUnbreakable(meta);st.setItemMeta(meta);}
        applyEnchant(st,"EFFICIENCY","DIG_SPEED",tier>=4?3:tier==3?2:1);
        return st;
    }
    private static ItemStack makeShears(){
        ItemStack st=new ItemStack(Material.SHEARS);
        ItemMeta meta=st.getItemMeta();if(meta!=null){setUnbreakable(meta);st.setItemMeta(meta);}
        return st;
    }
    private static boolean isPickaxe(Material m){return m!=null&&m.name().endsWith("_PICKAXE");}
    private static boolean isAxe(Material m){return m!=null&&m.name().endsWith("_AXE");}
    private static int replaceMatchingInPlace(Player p,io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup group,ItemStack replacement){
        PlayerInventory inv=p.getInventory();
        for(int i=0;i<36;i++){
            ItemStack st=inv.getItem(i);
            if(st==null)continue;
            boolean match=(group==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SWORD&&isSword(st.getType()))
                    ||(group==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE&&isPickaxe(st.getType()))
                    ||(group==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE&&isAxe(st.getType()));
            if(match){inv.setItem(i,replacement);return i;}
        }
        inv.addItem(replacement);
        return -1;
    }
    private boolean isLargeTeams(Arena a){return a!=null&&a.match!=null&&a.spawn.length>0&&(a.match.members().size()>=6&&a.spawn.length<=4);}
    private void applyTeamWeaponEnchant(Arena a,int team,boolean sharp){
        for(Match.Member m:a.match.members()){
            if(m.team!=team)continue;
            Player pl=Bukkit.getPlayer(m.id);if(pl==null)continue;
            PlayerInventory inv=pl.getInventory();
            for(int i=0;i<36;i++){
                ItemStack st=inv.getItem(i);
                if(st!=null&&isSword(st.getType())&&sharp)applyEnchant(st,"SHARPNESS","DAMAGE_ALL",1);
            }
        }
    }
    private void applyTeamArmorEnchant(Arena a,int team,int protLevel){
        for(Match.Member m:a.match.members()){
            if(m.team!=team)continue;
            Player pl=Bukkit.getPlayer(m.id);if(pl==null)continue;
            equipFullArmor(pl,loadouts.get(m.id).armorTier(),team,protLevel);
        }
    }
    private void kit(Player p,Arena a,Match.Member m){
        Sessions.clear(p);p.setFallDistance(0f);p.setFireTicks(0);p.setFoodLevel(20);
        try{p.setHealth(Math.min(20.0,p.getMaxHealth()));}catch(Throwable ignored){}
        p.setVelocity(new org.bukkit.util.Vector());
        if(a.mode==Match.Mode.CLASSIC){
            io.recodex.bedwars.platform.shop.PlayerLoadout l=loadouts.get(m.id);
            String k=tKey(a,m.team);
            boolean sharp=Boolean.TRUE.equals(teamSharpness.get(k));
            int prot=teamProtLevel.getOrDefault(k,0);
            p.getInventory().setItem(0,makeSword(l.swordTier(),sharp));
            equipFullArmor(p,l.armorTier(),m.team,prot);
            if(l.pickaxeTier()>=1)p.getInventory().addItem(makePickaxe(l.pickaxeTier()));
            if(l.axeTier()>=1)p.getInventory().addItem(makeAxe(l.axeTier()));
            if(l.hasShears()&&ClassicPolishRules.isPermanentGear("SHEARS"))p.getInventory().addItem(makeShears());
            applyAttackSpeed(p,currentPvpProfile().attackSpeed);
        }else{
            p.getInventory().addItem(new ItemStack(Material.STONE_SWORD),new ItemStack(bridge(),a.match.card(m.id,PowerDraft.Card.TINKER)?48:32));
            p.getInventory().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
        }
        // Passive Rift Cards are equipped in Prelobby only (no Nether Star / no Mazo book during PLAYING).
        if(a.mode==Match.Mode.FRACTURE){
            PlayerInventory pi=p.getInventory();
            for(int si=0;si<pi.getSize();si++){
                ItemStack st=pi.getItem(si);
                if(st!=null&&st.hasItemMeta()&&st.getItemMeta().hasDisplayName()){
                    String dn=st.getItemMeta().getDisplayName();
                    if((st.getType()==Material.BOOK&&dn.contains("Mazo de Cartas"))||(st.getType()==Material.NETHER_STAR&&(dn.contains("Cartas de Fractura")||dn.contains("Elegir Poder"))))pi.setItem(si,null);
                }
            }
        }
        teleport(p,spawnAt(a,m));a.shield.put(m.id,ticks+3);
        if(a.match.state()==Match.State.LIVE){
            if(tacticalEmyRules.purchasedCount(m.id,TacticalEmyRules.TacticalItem.TRACKER_COMPASS)>0){
                ItemStack compass=new ItemStack(Material.COMPASS,1);
                ItemMeta cm=compass.getItemMeta();
                if(cm!=null){cm.setDisplayName(ChatColor.AQUA+"Br\u00fajula Rastreadora");cm.setLore(Collections.singletonList(ChatColor.GREEN+"\u2713 Desbloqueada (slot 8)"));compass.setItemMeta(cm);}
                p.getInventory().setItem(8,compass);
            }
            MatchFeedback.titleDuration(p,ChatColor.GREEN+"\u00a1HAS REAPARECIDO!",ChatColor.GRAY+"Sigue defendiendo tu base",5,30,10);
        }
    }
    private Material bridge(){return Studio.material("WHITE_WOOL","WOOL");}
    private void playCue(Player p,io.recodex.bedwars.platform.audio.SoundCue cue){
        io.recodex.bedwars.platform.audio.SoundDirector dir=soundDirectors.computeIfAbsent(p.getUniqueId(),k->new io.recodex.bedwars.platform.audio.SoundDirector(soundProfile));
        dir.setProfile(sound(p));
        if(!dir.allow(cue,System.currentTimeMillis()))return;
        Sound s=null;try{s=Sound.valueOf(cue.modernKey);}catch(IllegalArgumentException e){try{s=Sound.valueOf(cue.legacyKey);}catch(IllegalArgumentException ignored){}}
        if(s!=null)p.playSound(p.getLocation(),s,dir.effectiveVolume(cue)*soundVolume,cue.pitch);
    }
    private int defenseBlocksThisTick;
    private boolean defenseBudgetScheduled;
    private static final class DefenseMenu implements InventoryHolder {
        final Arena arena; final Match match; final UUID owner; final List<Material> materials;
        Inventory inv;
        DefenseMenu(Arena a,UUID id,List<Material> materials){arena=a;match=a.match;owner=id;this.materials=materials;}
        @Override public Inventory getInventory(){return inv;}
    }
    private boolean defenseMaterial(Material material){return buildMaterial(material)&&material!=Material.LADDER;}
    private boolean canDefend(Player p,Arena a){
        if(a==null||a.mode!=Match.Mode.CLASSIC||!live(p,a)||!p.hasPermission("recodex.bedwars.play")||!p.getWorld().equals(a.world))return false;
        Match.Member m=a.match.member(p.getUniqueId());
        return a.beds[m.team]!=null&&p.getLocation().distanceSquared(a.beds[m.team].foot.getLocation())<=144;
    }
    private int defenseAvailable(Player p,Material material){
        int have=0;
        for(int slot=0;slot<36;slot++){ItemStack item=p.getInventory().getItem(slot);
            if(item!=null&&item.getType()==material&&!item.hasItemMeta())have+=item.getAmount();}
        return have;
    }
    private io.recodex.bedwars.platform.defense.SmartDefense.BuildPlan defensePlan(Player p,Arena a,Material material){
        int team=a.match.member(p.getUniqueId()).team;
        ClassicBed bed=a.beds[team];
        io.recodex.bedwars.platform.studio.Vec3i foot=new io.recodex.bedwars.platform.studio.Vec3i(bed.foot.getX(),bed.foot.getY(),bed.foot.getZ());
        Set<io.recodex.bedwars.platform.studio.Vec3i> occupied=new HashSet<>();
        for(io.recodex.bedwars.platform.studio.Vec3i v:io.recodex.bedwars.platform.defense.SmartDefense.classicShell(foot,bed.facing))
            if(a.world.getBlockAt(v.x,v.y,v.z).getType()!=Material.AIR)occupied.add(v);
        return io.recodex.bedwars.platform.defense.SmartDefense.planClassic(foot,bed.facing,occupied,
                a.match.team(team).anchor()&&bed.matches(),ticks-a.lastDefenseAttack.getOrDefault(team,-100L)<Math.max(1,getConfig().getInt("defense.pressure-seconds",10)),defenseAvailable(p,material));
    }
    private static final int[] DEFENSE_SLOTS={10,12,13,14,16};
    private static final int[] DEFENSE_STATUS_SLOTS={19,21,22,23,25};
    private static final String[] DEFENSE_TITLES={"Express \u00b7 Lana","Anti-Explosi\u00f3n \u00b7 Cristal","Escudo \u00b7 Madera","B\u00fanker \u00b7 Piedra del End","Fortaleza \u00b7 Obsidiana"};
    private static final String[] DEFENSE_NOTES={"Capa r\u00e1pida de equipo","Protege contra TNT","Resistente a mano","Bloque intermedio s\u00f3lido","M\u00e1xima protecci\u00f3n"};
    private final Map<UUID,Long> lastDefenseMsgMs=new HashMap<>();
    private static void setHideTooltip(ItemMeta meta){
        if(meta==null)return;
        try{meta.getClass().getMethod("setHideTooltip",boolean.class).invoke(meta,Boolean.TRUE);}catch(Throwable ignored){}
    }
    private static ItemStack colorPane(String modernName,short legacyData){
        Material modern=Material.matchMaterial(modernName);
        if(modern!=null){ItemStack pane=new ItemStack(modern);ItemMeta meta=pane.getItemMeta();meta.setDisplayName(" ");setHideTooltip(meta);pane.setItemMeta(meta);return pane;}
        Material old=Material.matchMaterial("STAINED_GLASS_PANE");
        if(old!=null){ItemStack pane=new ItemStack(old,1,legacyData);ItemMeta meta=pane.getItemMeta();meta.setDisplayName(" ");setHideTooltip(meta);pane.setItemMeta(meta);return pane;}
        return item(Material.GLASS," ","");
    }
    private static ItemStack glassPane(boolean lime){
        return lime?colorPane("LIME_STAINED_GLASS_PANE",(short)5):colorPane("GRAY_STAINED_GLASS_PANE",(short)7);
    }
    private static String levelBar(int current,int max){
        StringBuilder sb=new StringBuilder();
        sb.append(ChatColor.AQUA);
        for(int i=0;i<max;i++){if(i==current)sb.append(ChatColor.DARK_GRAY);sb.append(i<current?'\u25b0':'\u25b1');}
        return sb.toString()+ChatColor.GRAY+" "+current+"/"+max;
    }
    private static String materialDisplayEs(Material m){
        if(m==Material.GLASS)return "Cristal";
        if(m==Material.OBSIDIAN)return "Obsidiana";
        if(m==Studio.material("END_STONE","ENDER_STONE"))return "Piedra del End";
        if(m==Studio.material("OAK_PLANKS","WOOD"))return "Madera";
        return "Lana";
    }
    private int countShellMaterial(Player p,Arena a,Material mat){
        int team=a.match.member(p.getUniqueId()).team;
        ClassicBed bed=a.beds[team];
        if(bed==null)return 0;
        io.recodex.bedwars.platform.studio.Vec3i foot=new io.recodex.bedwars.platform.studio.Vec3i(bed.foot.getX(),bed.foot.getY(),bed.foot.getZ());
        int matches=0;
        boolean woolGroup=isTeamWoolOrClay(mat)&&!mat.name().contains("TERRACOTTA")&&!mat.name().equals("STAINED_CLAY");
        for(io.recodex.bedwars.platform.studio.Vec3i v:io.recodex.bedwars.platform.defense.SmartDefense.classicShell(foot,bed.facing)){
            Material bt=a.world.getBlockAt(v.x,v.y,v.z).getType();
            if(bt==mat||(woolGroup&&bt.name().endsWith("WOOL")))matches++;
        }
        return matches;
    }
    private static String defenseOfferId(Material mat){
        if(mat==Material.GLASS)return "glass";
        if(mat==Material.OBSIDIAN)return "obsidian";
        if(mat==Studio.material("END_STONE","ENDER_STONE"))return "end_stone";
        if(mat==Studio.material("OAK_PLANKS","WOOD"))return "wood";
        return "wool";
    }
    private int defenseInvAvailable(Player p,Material material){
        boolean woolGroup=material==bridge();
        int have=0;
        for(int slot=0;slot<36;slot++){
            ItemStack item=p.getInventory().getItem(slot);
            if(item==null||item.hasItemMeta())continue;
            if(item.getType()==material||(woolGroup&&item.getType().name().endsWith("WOOL")))have+=item.getAmount();
        }
        return have;
    }
    private void defenseMenu(Player p,Arena a){
        if(!canDefend(p,a)){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);String dk=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");MatchFeedback.action(p,ChatColor.RED+yamlText("messages.yml","modes."+dk+".defend-prompt",ModeHandler.forMode(a.mode).defendPrompt));return;}
        List<Material> materials=Arrays.asList(bridge(),Material.GLASS,Studio.material("OAK_PLANKS","WOOD"),Studio.material("END_STONE","ENDER_STONE"),Material.OBSIDIAN);
        DefenseMenu menu=new DefenseMenu(a,p.getUniqueId(),materials);
        menu.inv=Bukkit.createInventory(menu,36,"\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lDEFENSA SMART");
        ItemStack border=glassPane(false);
        for(int i=0;i<36;i++)menu.inv.setItem(i,border);
        boolean large=isLargeTeams(a);
        for(int i=0;i<materials.size();i++){
            Material material=materials.get(i);
            String matName=materialDisplayEs(material);
            io.recodex.bedwars.platform.defense.SmartDefense.BuildPlan plan=defensePlan(p,a,material);
            int exactCount=countShellMaterial(p,a,material);
            int avail=defenseInvAvailable(p,material);
            io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef off=io.recodex.bedwars.platform.shop.ShopCatalog.byId(defenseOfferId(material));
            int missingBlocks=Math.max(0,plan.requiredMaterials-avail);
            int mineralCost=off==null?0:io.recodex.bedwars.platform.shop.ShopCatalog.defenseBlockCost(missingBlocks,off.amount,off.cost(large));
            Material curMat=off==null?Material.IRON_INGOT:Material.matchMaterial(off.currency.materialName);
            int curHave=curMat==null?0:ShopPurchase.available(p.getInventory(),curMat);
            boolean canPay=missingBlocks==0||curHave>=mineralCost;
            String state;
            ItemStack statusPane;
            if(plan.blockedReason!=null){state=ChatColor.RED+plan.blockedReason;statusPane=colorPane("RED_STAINED_GLASS_PANE",(short)14);}
            else if(exactCount>=8){state=ChatColor.GREEN+"\u2713 Completa (8/8)";statusPane=colorPane("LIME_STAINED_GLASS_PANE",(short)5);}
            else if(missingBlocks==0){state=ChatColor.GREEN+"\u25b8 1 clic: construir con tu inventario";statusPane=colorPane(exactCount>0?"YELLOW_STAINED_GLASS_PANE":"LIME_STAINED_GLASS_PANE",(short)(exactCount>0?4:5));}
            else if(canPay){state=ChatColor.GREEN+"\u25b8 1 clic: comprar "+missingBlocks+" ("+mineralCost+" "+currencyDisplay(curMat)+ChatColor.GREEN+") y colocar";statusPane=colorPane("YELLOW_STAINED_GLASS_PANE",(short)4);}
            else{state=ChatColor.RED+"\u2717 Faltan "+missingBlocks+" "+matName+" ("+mineralCost+" "+currencyDisplay(curMat)+ChatColor.RED+")";statusPane=colorPane("RED_STAINED_GLASS_PANE",(short)14);}
            menu.inv.setItem(DEFENSE_SLOTS[i],item(material,ChatColor.AQUA+DEFENSE_TITLES[i],
                    DEFENSE_NOTES[i],
                    ChatColor.WHITE+"Cobertura: "+ChatColor.AQUA+exactCount+"/8 "+ChatColor.DARK_GRAY+"("+plan.alreadyProtected+"/8 total)",
                    ChatColor.WHITE+"En inventario: "+ChatColor.GREEN+avail+" "+matName,
                    state));
            menu.inv.setItem(DEFENSE_STATUS_SLOTS[i],statusPane);
        }
        menu.inv.setItem(27,item(Material.ARROW,ChatColor.YELLOW+"Volver","A Mejoras de Equipo"));
        menu.inv.setItem(31,item(bridge(),ChatColor.AQUA+"Reparar / Completar huecos","Coloca solo bloques faltantes",ChatColor.GREEN+"\u25b8 1 clic para reparar"));
        menu.inv.setItem(35,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar men\u00fa"));
        p.openInventory(menu.inv);
    }
    private static final class UpgradesMenu implements InventoryHolder {
        final Arena arena; final UUID owner; Inventory inv;
        UpgradesMenu(Arena a,UUID id){arena=a;owner=id;}
        @Override public Inventory getInventory(){return inv;}
    }
    private final Map<String,Integer> teamProtLevel=new HashMap<>();
    private final Map<String,Boolean> teamSharpness=new HashMap<>();
    private final Map<String,Integer> teamHasteLevel=new HashMap<>();
    private final Map<String,Boolean> teamHealPool=new HashMap<>();
    private final Map<String,Integer> teamForgeLevel=new HashMap<>();
    private final Map<String,List<String>> teamTraps=new HashMap<>();
    private String tKey(Arena a,int team){return a.id+"#"+team;}
    private int sharpCost(Arena a){return isLargeTeams(a)?8:4;}
    private int hasteCost(Arena a,int lv){return isLargeTeams(a)?(lv==0?4:6):(lv==0?2:4);}
    private int healCost(Arena a){return isLargeTeams(a)?3:1;}
    private int[] largeOrSmallArr(Arena a,int[] large,int[] small){return isLargeTeams(a)?large:small;}
    private io.recodex.bedwars.platform.shop.ClassicMechanics.AdaptivePlan computeAdaptivePlan(Arena a,int team){
        ClassicBed bed=a.beds[team];
        if(bed==null)return null;
        io.recodex.bedwars.platform.studio.Vec3i foot=new io.recodex.bedwars.platform.studio.Vec3i(bed.foot.getX(),bed.foot.getY(),bed.foot.getZ());
        List<io.recodex.bedwars.platform.studio.Vec3i> shell=io.recodex.bedwars.platform.defense.SmartDefense.classicShell(foot,bed.facing);
        int[] levels=new int[shell.size()];
        boolean[] playerPlaced=new boolean[shell.size()];
        boolean[] blocked=new boolean[shell.size()];
        for(int i=0;i<shell.size();i++){
            io.recodex.bedwars.platform.studio.Vec3i v=shell.get(i);
            Block b=a.world.getBlockAt(v.x,v.y,v.z);
            Arena.Cell cell=new Arena.Cell(b);
            Material m=b.getType();
            blocked[i]=a.bedSpace(cell)||(a.geometry!=null&&a.geometry.reserved(cell))||!a.inside(b.getLocation());
            if(m==Material.AIR){levels[i]=0;playerPlaced[i]=false;}
            else{
                levels[i]=io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.fromMaterialName(m.name()).level;
                playerPlaced[i]=a.placed.contains(cell);
                if(!playerPlaced[i])blocked[i]=true;
            }
        }
        return io.recodex.bedwars.platform.shop.ClassicMechanics.planAdaptiveDefense(levels,playerPlaced,blocked);
    }
    private static Material layerMaterial(io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer layer){
        if(layer==null||layer==io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.NONE)return Material.AIR;
        return resolveMat(layer.materialModern,layer.materialLegacy);
    }
    private static ItemStack layerSample(io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer layer,int team,int amount){
        if(layer==io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.WOOL)return teamBlock(false,team,amount);
        return new ItemStack(layerMaterial(layer),amount);
    }
    private void adaptiveDefend(Player p,Arena a){
        if(!canDefend(p,a)){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);String dk=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");MatchFeedback.action(p,ChatColor.RED+yamlText("messages.yml","modes."+dk+".defend-prompt",ModeHandler.forMode(a.mode).defendPrompt));return;}
        int team=a.match.member(p.getUniqueId()).team;
        ClassicBed bed=a.beds[team];
        io.recodex.bedwars.platform.shop.ClassicMechanics.AdaptivePlan plan=computeAdaptivePlan(a,team);
        if(plan==null||plan.isMaxed()){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_COMPLETE);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Fortaleza m\u00e1xima 8/8 Obsidiana");
            return;
        }
        io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer target=plan.nextLayer;
        Material mat=layerMaterial(target);
        int needed=plan.neededBlocks();
        if(needed<=0){MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Defensa al d\u00eda ("+plan.coveredCount+"/8)");return;}
        int invHave=defenseInvAvailable(p,mat);
        int fromInv=Math.min(needed,invHave);
        int missingToBuy=needed-fromInv;
        Material curMat=Material.matchMaterial(target.currency.materialName);
        int mineralCost=missingToBuy<=0?0:io.recodex.bedwars.platform.shop.ShopCatalog.defenseBlockCost(missingToBuy,target.bundleSize,target.bundlePrice);
        if(missingToBuy>0&&(curMat==null||ShopPurchase.available(p.getInventory(),curMat)<mineralCost)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.RED+"\u2717 Faltan "+missingToBuy+" "+target.displayEs+" ("+mineralCost+" "+currencyDisplay(curMat)+ChatColor.RED+")");
            return;
        }
        int budget=Math.max(8,Math.min(256,getConfig().getInt("defense.blocks-per-tick",64)));
        if(defenseBlocksThisTick+needed>budget){MatchFeedback.action(p,ChatColor.YELLOW+"Defensa ocupada; reintenta");return;}
        if(!defenseBudgetScheduled){defenseBudgetScheduled=true;getServer().getScheduler().runTask(this,()->{defenseBlocksThisTick=0;defenseBudgetScheduled=false;});}
        boolean woolGroup=target==io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.WOOL;
        int reserve=fromInv;
        for(int slot=0;slot<36&&reserve>0;slot++){
            ItemStack st=p.getInventory().getItem(slot);
            if(st==null||st.hasItemMeta())continue;
            if(st.getType()!=mat&&!(woolGroup&&st.getType().name().endsWith("WOOL")))continue;
            int take=Math.min(reserve,st.getAmount());reserve-=take;
            if(take==st.getAmount())p.getInventory().setItem(slot,null);
            else{st=st.clone();st.setAmount(st.getAmount()-take);p.getInventory().setItem(slot,st);}
        }
        if(missingToBuy>0&&curMat!=null)takeCurrencyExact(p.getInventory(),curMat,mineralCost);
        io.recodex.bedwars.platform.studio.Vec3i foot=new io.recodex.bedwars.platform.studio.Vec3i(bed.foot.getX(),bed.foot.getY(),bed.foot.getZ());
        List<io.recodex.bedwars.platform.studio.Vec3i> shell=io.recodex.bedwars.platform.defense.SmartDefense.classicShell(foot,bed.facing);
        ItemStack sample=layerSample(target,team,1);
        int placed=0;
        Map<io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer,Integer> recycledActual=new LinkedHashMap<>();
        try{
            for(int idx:plan.indicesToReplace){
                io.recodex.bedwars.platform.studio.Vec3i v=shell.get(idx);
                Block b=a.world.getBlockAt(v.x,v.y,v.z);
                if(!a.inside(b.getLocation())||a.placed.size()>=maxPlaced)continue;
                Arena.Cell cell=new Arena.Cell(b);
                if(a.bedSpace(cell)||(a.geometry!=null&&a.geometry.reserved(cell)))continue;
                Material oldMat=b.getType();
                if(oldMat!=Material.AIR&&!a.placed.contains(cell))continue;
                if(oldMat==Material.AIR&&!a.world.getNearbyEntities(new Location(a.world,v.x+.5,v.y+.5,v.z+.5),.45,.45,.45).isEmpty())continue;
                if(a.placed.add(cell))try{Journal.record(a,cell);}catch(IOException failure){a.placed.remove(cell);continue;}
                if(oldMat!=Material.AIR){
                    io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer oldLayer=io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.fromMaterialName(oldMat.name());
                    if(oldLayer!=io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer.NONE){
                        recycledActual.put(oldLayer,recycledActual.getOrDefault(oldLayer,0)+1);
                    }
                }
                b.setType(sample.getType(),false);
                if(b.getType()==sample.getType()){placed++;defenseBlocksThisTick++;}
            }
        }catch(RuntimeException failure){getLogger().warning("Defensa adaptativa interrumpida: "+failure.getMessage());}
        finally{
            int unused=(fromInv-reserve)+missingToBuy-placed;
            boolean dropped=false;
            if(unused>0&&giveOrDrop(p,layerSample(target,team,unused)))dropped=true;
            for(Map.Entry<io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer,Integer> en:recycledActual.entrySet()){
                if(giveOrDrop(p,layerSample(en.getKey(),team,en.getValue())))dropped=true;
            }
            if(dropped)MatchFeedback.action(p,ChatColor.YELLOW+"Inventario lleno: bloques dejados a tus pies");
        }
        String recycleNote="";
        if(!recycledActual.isEmpty()){
            StringBuilder sb=new StringBuilder(" \u00a77(reciclaste ");
            boolean first=true;
            for(Map.Entry<io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer,Integer> en:recycledActual.entrySet()){
                if(!first)sb.append(", ");
                sb.append(en.getValue()).append(' ').append(en.getKey().displayEs);
                first=false;
            }
            sb.append(')');
            recycleNote=sb.toString();
        }
        playCue(p,placed>0?io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_COMPLETE:io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_PLACE);
        MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Defensa: "+placed+"/"+needed+" "+target.displayEs+recycleNote);
    }
    private static ItemStack levelItem(Material m,int amount,String name,String... lore){
        ItemStack st=item(m,name,lore);
        st.setAmount(Math.max(1,Math.min(64,amount)));
        return st;
    }
    private void upgradesMenu(Player p,Arena a){
        if(!live(p,a)){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);return;}
        if(a.mode==Match.Mode.BLITZ){openBlitzUpgradesMenu(p,a);return;}
        int team=a.match.member(p.getUniqueId()).team;
        String k=tKey(a,team);
        UpgradesMenu menu=new UpgradesMenu(a,p.getUniqueId());
        String upgModeKey=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");
        String upgTitle=yamlText("upgrades/"+upgModeKey+".yml","title","\u00a78EMY \u00a77\u25b8 \u00a73\u00a7lMEJORAS");
        menu.inv=Bukkit.createInventory(menu,36,upgTitle);
        ItemStack border=glassPane(false);
        for(int i=0;i<36;i++)menu.inv.setItem(i,border);
        int dia=ShopPurchase.available(p.getInventory(),Material.DIAMOND);
        boolean sharp=Boolean.TRUE.equals(teamSharpness.get(k));
        int prot=teamProtLevel.getOrDefault(k,0);
        int haste=teamHasteLevel.getOrDefault(k,0);
        int forge=teamForgeLevel.getOrDefault(k,0);
        boolean heal=Boolean.TRUE.equals(teamHealPool.get(k));
        int sc=sharpCost(a),pc=protCostScaled(a,prot),hc=hasteCost(a,haste),fc=forgeCostScaled(a,forge),hlc=healCost(a);
        Material goldPick=resolveMat("GOLDEN_PICKAXE","GOLD_PICKAXE");
        Material alarmIcon=resolveMat("BELL","REDSTONE_TORCH_ON");
        // Row 0: Diamonds badge at slot 4
        menu.inv.setItem(4,item(Material.DIAMOND,ChatColor.AQUA+"\u25c6 "+dia+" Diamantes",ChatColor.GRAY+"Moneda de mejoras y trampas"));
        // Row 1: 10..14 upgrades (stack = level if >=1), 15 separator, 16 Defensa Adaptativa
        menu.inv.setItem(10,levelItem(Material.IRON_SWORD,sharp?1:1,ChatColor.RED+""+ChatColor.BOLD+"Filo","Afilado I para espadas",levelBar(sharp?1:0,1),sharp?ChatColor.GREEN+"\u2713 Desbloqueado":(ChatColor.AQUA+"Coste: "+sc+" Diam.")));
        menu.inv.setItem(11,levelItem(Material.IRON_CHESTPLATE,Math.max(1,prot),ChatColor.AQUA+""+ChatColor.BOLD+"Protecci\u00f3n","Armadura 4/4 del equipo",levelBar(prot,4),prot>=4?ChatColor.GREEN+"\u2713 M\u00e1ximo":(ChatColor.AQUA+"Coste: "+pc+" Diam.")));
        menu.inv.setItem(12,levelItem(goldPick,Math.max(1,haste),ChatColor.YELLOW+""+ChatColor.BOLD+"Prisa","Pica bloques m\u00e1s r\u00e1pido",levelBar(haste,2),haste>=2?ChatColor.GREEN+"\u2713 M\u00e1ximo":(ChatColor.AQUA+"Coste: "+hc+" Diam.")));
        menu.inv.setItem(13,levelItem(Material.FURNACE,Math.max(1,forge),ChatColor.GOLD+""+ChatColor.BOLD+"Forja","Nv.3+ genera Esmeraldas",levelBar(forge,4),forge>=4?ChatColor.GREEN+"\u2713 M\u00e1ximo":(ChatColor.AQUA+"Coste: "+fc+" Diam.")));
        menu.inv.setItem(14,levelItem(Material.BEACON,heal?1:1,ChatColor.GREEN+""+ChatColor.BOLD+"Curaci\u00f3n","Regeneraci\u00f3n en tu isla",levelBar(heal?1:0,1),heal?ChatColor.GREEN+"\u2713 Activa":(ChatColor.AQUA+"Coste: "+hlc+" Diam.")));
        menu.inv.setItem(15,colorPane("BLACK_STAINED_GLASS_PANE",(short)15));
        io.recodex.bedwars.platform.shop.ClassicMechanics.AdaptivePlan adp=a.mode==Match.Mode.CLASSIC?computeAdaptivePlan(a,team):null;
        if(a.mode==Match.Mode.BLITZ){
            boolean nexusAlive=a.match.team(team).anchor();
            menu.inv.setItem(16,item(Material.BEACON,ChatColor.AQUA+""+ChatColor.BOLD+"Defensa de Nexo",
                    ChatColor.WHITE+"Estado: "+(nexusAlive?ChatColor.GREEN+"Activo":ChatColor.RED+"Destruido"),
                    ChatColor.GRAY+"Protege el Nexo con bloques",
                    nexusAlive?ChatColor.YELLOW+"Capa base: 0/8":ChatColor.RED+"Nexo ca\u00eddo"));
        }else if(adp==null){
            menu.inv.setItem(16,item(resolveMat("WHITE_WOOL","WOOL"),ChatColor.GREEN+""+ChatColor.BOLD+"Defensa Adaptativa",
                    ChatColor.WHITE+"Capa: "+ChatColor.AQUA+"0/8",
                    ChatColor.WHITE+"Siguiente: "+ChatColor.YELLOW+"Lana",
                    ChatColor.GRAY+"Coloca o compra bloques"));
        }else if(adp.isMaxed()){
            menu.inv.setItem(16,item(Material.OBSIDIAN,ChatColor.GREEN+""+ChatColor.BOLD+"Defensa Adaptativa",
                    ChatColor.WHITE+"Capa: "+ChatColor.AQUA+"8/8 Obsidiana",ChatColor.WHITE+"Siguiente: "+ChatColor.GREEN+"Ninguna",ChatColor.GREEN+"\u2713 M\u00e1xima"));
        }else{
            io.recodex.bedwars.platform.shop.ClassicMechanics.DefenseLayer nxt=adp.nextLayer;
            Material nxtMat=layerMaterial(nxt);
            int needed=adp.neededBlocks();
            int invHave=defenseInvAvailable(p,nxtMat);
            int missingToBuy=Math.max(0,needed-invHave);
            Material curMat=Material.matchMaterial(nxt.currency.materialName);
            int cost=missingToBuy<=0?0:io.recodex.bedwars.platform.shop.ShopCatalog.defenseBlockCost(missingToBuy,nxt.bundleSize,nxt.bundlePrice);
            String state=missingToBuy<=0?ChatColor.GREEN+"\u25b8 Clic: instalar":(ChatColor.AQUA+"Faltan: "+cost+" "+currencyDisplay(curMat));
            menu.inv.setItem(16,item(nxtMat,ChatColor.GREEN+""+ChatColor.BOLD+"Defensa Adaptativa",
                    ChatColor.WHITE+"Capa: "+ChatColor.AQUA+adp.coveredCount+"/8",
                    ChatColor.WHITE+"Siguiente: "+ChatColor.YELLOW+nxt.displayEs,state));
        }
        // Row 2: 19..22 traps, 23 separator, 24 Cola de Trampas, 25 Cerrar
        List<String> q=teamTraps.getOrDefault(k,Collections.emptyList());
        int trapCost=io.recodex.bedwars.platform.shop.ShopCatalog.trapCost(q.size());
        String tcLine=q.size()>=3?ChatColor.RED+"Cola llena (3/3)":(ChatColor.AQUA+"Coste: "+trapCost+" Diam.");
        menu.inv.setItem(19,item(Material.TRIPWIRE_HOOK,ChatColor.GOLD+"Trampa","Ceguera + Lentitud",tcLine));
        menu.inv.setItem(20,item(Material.FEATHER,ChatColor.GOLD+"Contraataque","Velocidad + Salto",tcLine));
        menu.inv.setItem(21,item(alarmIcon,ChatColor.GOLD+"Alarma","Revela invisibles",tcLine));
        menu.inv.setItem(22,item(Material.IRON_PICKAXE,ChatColor.GOLD+"Fatiga","Fatiga minera 10s",tcLine));
        menu.inv.setItem(23,colorPane("BLACK_STAINED_GLASS_PANE",(short)15));
        List<String> qLore=new ArrayList<>();
        for(int i=0;i<3;i++)qLore.add((i+1)+"\u00aa: "+(i<q.size()?(ChatColor.GREEN+q.get(i)):(ChatColor.DARK_GRAY+"Vac\u00eda")));
        qLore.add(ChatColor.GRAY+"Coste: 1 / 2 / 4 Diam.");
        menu.inv.setItem(24,item(Material.EMERALD,ChatColor.YELLOW+"Cola de Trampas ("+q.size()+"/3)",qLore.toArray(new String[0])));
        menu.inv.setItem(25,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar men\u00fa"));
        p.openInventory(menu.inv);
    }
    private int protCostScaled(Arena a,int lv){int[] small={2,4,8,16};int[] large={5,10,20,30};return largeOrSmallArr(a,large,small)[Math.max(0,Math.min(3,lv))];}
    private int forgeCostScaled(Arena a,int lv){int[] small={2,4,6,8};int[] large={4,8,12,16};return largeOrSmallArr(a,large,small)[Math.max(0,Math.min(3,lv))];}
    private static final class BlitzShopMenu implements InventoryHolder {
        final Arena arena; int tab; Inventory inv;
        final Map<Integer,String> keys=new HashMap<>();
        final Map<Integer,Integer> costs=new HashMap<>();
        BlitzShopMenu(Arena a,int tab){arena=a;this.tab=tab;}
        @Override public Inventory getInventory(){return inv;}
    }
    private void openBlitzShopMenu(Player p,Arena a,int tab){
        int t=Math.max(0,Math.min(3,tab));
        BlitzShopMenu m=new BlitzShopMenu(a,t);
        m.inv=Bukkit.createInventory(m,54,ChatColor.GOLD+"BLITZ \u2022 TIENDA ("+ (t==0?"Rusheo":t==1?"Combate":t==2?"Reloj & Casino":"Cama & Mejoras") +")");
        String[] tabTitles={"Rusheo & Asedio","Combate","Reloj & Casino","Cama & Mejoras"};
        Material[] tabIcons={Studio.material("WHITE_WOOL","WOOL"),Material.IRON_SWORD,Studio.material("CLOCK","WATCH"),Studio.material("RED_BED","BED")};
        ItemStack gray=glassPane(false),lime=glassPane(true);
        for(int i=0;i<54;i++)if(i<18||i>=45||i%9==0||i%9==8)m.inv.setItem(i,gray);
        for(int i=0;i<4;i++){
            m.inv.setItem(1+i*2,item(tabIcons[i],(i==t?ChatColor.GREEN:ChatColor.AQUA)+tabTitles[i],i==t?ChatColor.GREEN+"Pesta\u00f1a activa":ChatColor.GRAY+"Clic para abrir"));
            m.inv.setItem(10+i*2,i==t?lime:gray);
        }
        Match.Member mem=a.match.member(p.getUniqueId());
        int bal=mem==null?0:mem.credits();
        boolean ng=blitzActiveMiniEvent.get(a.id)==BlitzMiniEvents.MiniEvent.NIGHT_GOLD&&System.currentTimeMillis()<blitzMiniEventEndsMs.getOrDefault(a.id,0L);
        if(t==0){
            blitzSlot(m,p,bal,ng,19,"wool",Studio.material("WHITE_WOOL","WOOL"),"Lana x16",4,16);
            blitzSlot(m,p,bal,ng,20,"wood",Studio.material("OAK_PLANKS","WOOD"),"Madera x16",8,16);
            blitzSlot(m,p,bal,ng,21,"ladder",Material.LADDER,"Escalera x8",10,8);
            blitzSlot(m,p,bal,ng,22,"end_stone",Studio.material("END_STONE","ENDER_STONE"),"Roca x16",25,16);
            blitzSlot(m,p,bal,ng,23,"obsidian",Material.OBSIDIAN,"Obsidiana x4",140,4);
            blitzSlot(m,p,bal,ng,28,"shears",Material.SHEARS,"Tijeras",15,1);
            blitzSlot(m,p,bal,ng,29,"pickaxe",Material.STONE_PICKAXE,"Pico",20,1);
            blitzSlot(m,p,bal,ng,30,"axe",Material.STONE_AXE,"Hacha",20,1);
            blitzSlot(m,p,bal,ng,31,"tnt",Material.TNT,"TNT",25,1);
            blitzSlot(m,p,bal,ng,32,"fireball",Studio.material("FIRE_CHARGE","FIREBALL"),"Fireball",20,1);
        }else if(t==1){
            blitzSlot(m,p,bal,ng,19,"sword_stone",Material.STONE_SWORD,"Espada de Piedra",30,1);
            blitzSlot(m,p,bal,ng,20,"sword_iron",Material.IRON_SWORD,"Espada de Hierro",75,1);
            blitzSlot(m,p,bal,ng,21,"sword_diamond",Material.DIAMOND_SWORD,"Espada de Diamante",150,1);
            blitzSlot(m,p,bal,ng,22,"armor_chain",Material.CHAINMAIL_BOOTS,"Armadura Cota",35,1);
            blitzSlot(m,p,bal,ng,23,"armor_iron",Material.IRON_BOOTS,"Armadura Hierro",80,1);
            blitzSlot(m,p,bal,ng,24,"armor_diamond",Material.DIAMOND_BOOTS,"Armadura Diamante",160,1);
            blitzSlot(m,p,bal,ng,28,"gapple",Material.GOLDEN_APPLE,"Manzana Dorada",20,1);
            blitzSlot(m,p,bal,ng,29,"bow",Material.BOW,"Arco B\u00e1sico",45,1);
        }else if(t==2){
            blitzSlot(m,p,bal,ng,19,"pill",Material.SUGAR,"P\u00edldora de Tiempo (15s)",blitz2Rules.inflatedPrice(p.getUniqueId(),"pill",18),1);
            blitzSlot(m,p,bal,ng,20,"insurance",Studio.material("TOTEM_OF_UNDYING","EMERALD"),"Seguro de Bancarrota",blitz2Rules.inflatedPrice(p.getUniqueId(),"insurance",30),1);
            blitzSlot(m,p,bal,ng,21,"loan",Material.GOLD_NUGGET,"Pr\u00e9stamo Peligroso (+40)",blitz2Rules.inflatedPrice(p.getUniqueId(),"loan",0),1);
            blitzSlot(m,p,bal,ng,22,"dice",Material.QUARTZ,"Dado del Destino",blitz2Rules.inflatedPrice(p.getUniqueId(),"dice",25),1);
            blitzSlot(m,p,bal,ng,23,"express",Material.CHEST,"Tienda Express",20,1);
            blitzSlot(m,p,bal,ng,28,"tool_compass",Material.COMPASS,"Br\u00fajula Rastreadora",35,1);
            blitzSlot(m,p,bal,ng,29,"tool_recall",Material.ENDER_PEARL,"Regreso a Base",25,1);
            blitzSlot(m,p,bal,ng,30,"tool_crystal",Material.GLASS,"Cristal de Emergencia",20,1);
            blitzSlot(m,p,bal,ng,31,"tool_decoy",Material.NOTE_BLOCK,"Se\u00f1uelo de Sonido",20,1);
            blitzSlot(m,p,bal,ng,32,"tool_anchor",Material.SLIME_BALL,"Ancla Puente",25,1);
        }else{
            blitzSlot(m,p,bal,ng,20,"repair_bed",Studio.material("RED_BED","BED"),"Reparar Cama (+1)",90,1);
            blitzSlot(m,p,bal,ng,21,"alarm",Material.TRIPWIRE_HOOK,"Alarma / Fatiga",35,1);
            blitzSlot(m,p,bal,ng,22,"upg_sharp",Material.IRON_SWORD,"Afilado I",50,1);
            blitzSlot(m,p,bal,ng,23,"upg_prot",Material.IRON_CHESTPLATE,"Protecci\u00f3n",70,1);
            blitzSlot(m,p,bal,ng,24,"upg_haste",Studio.material("GOLDEN_PICKAXE","GOLD_PICKAXE"),"Mina (Prisa)",120,1);
        }
        m.inv.setItem(49,item(Material.GOLD_INGOT,ChatColor.YELLOW+"Tu saldo: "+bal+" Oro",ChatColor.GRAY+"Pozo La Banca: "+ChatColor.GOLD+blitzBank.pool()+" Oro"));
        p.openInventory(m.inv);
    }
    private void blitzSlot(BlitzShopMenu m,Player p,int bal,boolean ng,int slot,String key,Material mat,String name,int basePrice,int amt){
        int cost=ng?Blitz2Rules.nightGold2Price(basePrice,key):basePrice;
        int after=bal-cost;
        String risk=Blitz2Rules.isSuicideBuy(after)?ChatColor.RED+"\u26a0 Riesgo de quiebra":ChatColor.GRAY+"Saldo seguro";
        ItemStack it=new ItemStack(mat==null?Material.STONE:mat,Math.max(1,amt));
        ItemMeta meta=it.getItemMeta();
        if(meta!=null){
            meta.setDisplayName((bal>=cost?ChatColor.GREEN:ChatColor.RED)+name);
            meta.setLore(Arrays.asList(ChatColor.YELLOW+"Precio: "+cost+" Oro",ChatColor.GRAY+"Te quedan: "+after+" Oro",risk));
            it.setItemMeta(meta);
        }
        m.inv.setItem(slot,it);m.keys.put(slot,key);m.costs.put(slot,cost);
    }
    private void handleBlitzShopClick(Player p,BlitzShopMenu m,int slot){
        for(int i=0;i<4;i++)if(slot==1+i*2){openBlitzShopMenu(p,m.arena,i);return;}
        String key=m.keys.get(slot);if(key==null)return;
        Arena a=m.arena;Match.Member mem=a.match.member(p.getUniqueId());if(mem==null||!mem.alive())return;
        int cost=m.costs.getOrDefault(slot,0);long nowMs=System.currentTimeMillis();
        if("loan".equals(key)){
            if(!blitz2Rules.tryTakeLoan(p.getUniqueId(),nowMs)){actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 M\u00e1ximo 3 pr\u00e9stamos",ActionBarRouter.P2_ALERT,nowMs,1800L);return;}
            a.match.rewardIncursion(p.getUniqueId(),Blitz2Rules.LOAN_GOLD);blitz2Rules.recordInflatedBuy(p.getUniqueId(),"loan");
            actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.LOAN_ACTIVE,ActionBarRouter.P2_ALERT,nowMs,2000L);
            openBlitzShopMenu(p,a,m.tab);return;
        }
        if(cost>0&&!a.match.spend(p.getUniqueId(),cost)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 Faltan "+cost+" Oro",ActionBarRouter.P2_ALERT,nowMs,1800L);
            return;
        }
        if("pill".equals(key)){blitz2Rules.freezeDrain(p.getUniqueId(),nowMs,Blitz2Rules.PILL_FREEZE_SECONDS*1000L);blitz2Rules.recordInflatedBuy(p.getUniqueId(),"pill");}
        else if("insurance".equals(key)){blitz2Rules.grantInsurance(p.getUniqueId());blitz2Rules.recordInflatedBuy(p.getUniqueId(),"insurance");}
        else if("dice".equals(key)){blitz2Rules.recordInflatedBuy(p.getUniqueId(),"dice");if(new java.util.Random().nextBoolean())a.match.rewardIncursion(p.getUniqueId(),40);}
        else if("repair_bed".equals(key)){if(!blitz2Rules.repairBed(mem.team)){a.match.rewardIncursion(p.getUniqueId(),cost);actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 No puedes reparar ahora",ActionBarRouter.P2_ALERT,nowMs,1800L);return;}}
        else if("alarm".equals(key)){teamTraps.computeIfAbsent(tKey(a,mem.team),k->new ArrayList<>()).add("Fatiga");}
        else if("upg_sharp".equals(key)){teamSharpness.put(tKey(a,mem.team),true);}
        else if("upg_prot".equals(key)){String tk=tKey(a,mem.team);teamProtLevel.put(tk,Math.min(4,teamProtLevel.getOrDefault(tk,0)+1));}
        else if("upg_haste".equals(key)){String tk=tKey(a,mem.team);teamHasteLevel.put(tk,Math.min(2,teamHasteLevel.getOrDefault(tk,0)+1));}
        else{ItemStack cur=m.inv.getItem(slot);if(cur!=null)p.getInventory().addItem(cur.clone());}
        playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
        openBlitzShopMenu(p,a,m.tab);
    }
    private static final class BlitzUpgradesMenu implements InventoryHolder {
        final Arena arena; Inventory inv;
        final Map<Integer,String> keys=new HashMap<>();
        final Map<Integer,Integer> costs=new HashMap<>();
        BlitzUpgradesMenu(Arena a){arena=a;}
        @Override public Inventory getInventory(){return inv;}
    }
    private void openBlitzUpgradesMenu(Player p,Arena a){
        if(p==null||a==null||a.mode!=Match.Mode.BLITZ)return;
        Match.Member mem=a.match.member(p.getUniqueId());
        if(mem==null||!mem.alive())return;
        int team=mem.team;String tk=tKey(a,team);int bal=mem.credits();
        BlitzUpgradesMenu m=new BlitzUpgradesMenu(a);
        m.inv=Bukkit.createInventory(m,36,"\u00a76\u00a7lBLITZ \u00a78\u25b8 \u00a7eMEJORAS");
        ItemStack border=glassPane(false);
        for(int i=0;i<36;i++)m.inv.setItem(i,border);
        m.inv.setItem(4,item(Material.GOLD_INGOT,ChatColor.YELLOW+"Tu saldo: "+bal+" Oro",ChatColor.GRAY+"Todas las mejoras se pagan en Oro"));
        boolean sharp=Boolean.TRUE.equals(teamSharpness.get(tk));
        blitzUpgSlot(m,bal,10,"sharp",Material.IRON_SWORD,"Afilado",sharp?-1:Blitz2Rules.UPGRADE_SHARP_COST,"Filo extra para todo el equipo");
        int prot=teamProtLevel.getOrDefault(tk,0);
        int protCost=prot>=2?-1:Blitz2Rules.UPGRADE_PROT_COSTS[prot];
        blitzUpgSlot(m,bal,11,"prot",Material.IRON_CHESTPLATE,"Protecci\u00f3n ("+prot+"/2)",protCost,"Armadura reforzada del equipo");
        int haste=teamHasteLevel.getOrDefault(tk,0);
        int hasteCost=haste>=2?-1:Blitz2Rules.UPGRADE_HASTE_COSTS[haste];
        blitzUpgSlot(m,bal,12,"haste",Studio.material("GOLDEN_PICKAXE","GOLD_PICKAXE"),"Prisa ("+haste+"/2)",hasteCost,"Pica bloques m\u00e1s r\u00e1pido");
        int ch=blitz2Rules.getBedCharges(team);
        blitzUpgSlot(m,bal,14,"repair_nexus",Studio.material("RED_BED","BED"),"Reparar Cama (+1 carga)",(ch<=0||ch>=Blitz2Rules.BED_MAX_CHARGES)?-1:Blitz2Rules.UPGRADE_REPAIR_COST,"Cargas actuales: "+ch+"/3 (m\u00e1x. 1 uso)");
        List<String> traps=teamTraps.getOrDefault(tk,Collections.emptyList());
        blitzUpgSlot(m,bal,15,"alarm",Material.TRIPWIRE_HOOK,"Alarma / Fatiga",traps.size()>=3?-1:Blitz2Rules.UPGRADE_ALARM_COST,"Avisa y aplica fatiga en base");
        boolean aura=blitz2Rules.hasClockAura(team);
        blitzUpgSlot(m,bal,16,"clock_aura",Studio.material("CLOCK","WATCH"),"Aura de Reloj",aura?-1:Blitz2Rules.UPGRADE_CLOCK_AURA_COST,"+3 s extra de pausa en La B\u00f3veda");
        m.inv.setItem(31,item(Material.BARRIER,ChatColor.RED+"Cerrar",ChatColor.GRAY+"Volver a la partida"));
        p.openInventory(m.inv);
    }
    private void blitzUpgSlot(BlitzUpgradesMenu m,int bal,int slot,String key,Material mat,String name,int cost,String desc){
        if(cost<0){
            m.inv.setItem(slot,item(mat==null?Material.STONE:mat,ChatColor.GREEN+"\u2713 "+name,ChatColor.GRAY+desc,ChatColor.GREEN+"Desbloqueada / no disponible"));
            return;
        }
        int after=bal-cost;
        String risk=after<Blitz2Rules.LOW_GOLD_WARNING?ChatColor.RED+"\u26a0 Riesgo (<10 Oro)":ChatColor.GRAY+"Saldo seguro";
        m.inv.setItem(slot,item(mat==null?Material.STONE:mat,(bal>=cost?ChatColor.GREEN:ChatColor.RED)+name,ChatColor.GRAY+desc,ChatColor.YELLOW+"Coste: "+cost+" Oro",ChatColor.GRAY+"Te quedan: "+after+" Oro",risk));
        m.keys.put(slot,key);m.costs.put(slot,cost);
    }
    private void handleBlitzUpgradesClick(Player p,BlitzUpgradesMenu um,int slot){
        if(slot==31){p.closeInventory();return;}
        String key=um.keys.get(slot);if(key==null)return;
        Arena a=um.arena;Match.Member mem=a.match.member(p.getUniqueId());
        if(mem==null||!mem.alive())return;
        int cost=um.costs.getOrDefault(slot,0);long nowMs=System.currentTimeMillis();
        if(mem.credits()<cost){
            int missing=cost-mem.credits();
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 Faltan "+missing+" Oro",ActionBarRouter.P2_ALERT,nowMs,1800L);
            return;
        }
        if("repair_nexus".equals(key)&&!blitz2Rules.repairBed(mem.team)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 No puedes reparar la Cama ahora",ActionBarRouter.P2_ALERT,nowMs,1800L);
            return;
        }
        if(cost>0&&!a.match.spend(p.getUniqueId(),cost)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 Faltan "+(cost-mem.credits())+" Oro",ActionBarRouter.P2_ALERT,nowMs,1800L);
            return;
        }
        String tk=tKey(a,mem.team);
        if("sharp".equals(key))teamSharpness.put(tk,true);
        else if("prot".equals(key))teamProtLevel.put(tk,Math.min(2,teamProtLevel.getOrDefault(tk,0)+1));
        else if("haste".equals(key))teamHasteLevel.put(tk,Math.min(2,teamHasteLevel.getOrDefault(tk,0)+1));
        else if("alarm".equals(key))teamTraps.computeIfAbsent(tk,k->new ArrayList<>()).add("Fatiga");
        else if("clock_aura".equals(key))blitz2Rules.grantClockAura(mem.team);
        playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
        actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.GREEN+"\u2713 Mejora comprada (-"+cost+" Oro)",ActionBarRouter.P2_ALERT,nowMs,1800L);
        openBlitzUpgradesMenu(p,a);
    }
    private static final class BlitzBankMenu implements InventoryHolder {
        final Arena arena; Inventory inv;
        BlitzBankMenu(Arena a){arena=a;}
        @Override public Inventory getInventory(){return inv;}
    }
    private void openBlitzBankMenu(Player p,Arena a){
        if(p==null||a==null||a.mode!=Match.Mode.BLITZ)return;
        BlitzBankMenu m=new BlitzBankMenu(a);
        m.inv=Bukkit.createInventory(m,27,ChatColor.GOLD+"\u2726 LA BANCA \u2022 Pozo: "+blitzBank.pool()+" Oro");
        ItemStack border=glassPane(false);
        for(int i=0;i<27;i++)m.inv.setItem(i,border);
        Match.Member mem=a.match.member(p.getUniqueId());
        int bal=mem==null?0:mem.credits();
        long nowMs=System.currentTimeMillis();
        int cdSec=blitzBank.remainingCooldownSec(p.getUniqueId(),nowMs);
        String cdLine=cdSec>0?("\u00a7c\u23f3 Espera "+cdSec+"s"):ChatColor.GREEN+"Listo para apostar (CD: 10s / 20s Jackpot)";
        String btnCd=cdSec>0?("\u00a7c\u23f3 Espera "+cdSec+"s"):ChatColor.GREEN+"Clic para apostar";
        m.inv.setItem(4,item(Material.GOLD_INGOT,ChatColor.YELLOW+"Tu saldo: "+bal+" Oro",ChatColor.GRAY+"Pozo Jackpot: "+ChatColor.GOLD+blitzBank.pool()+" Oro",cdLine));
        m.inv.setItem(11,item(Material.EMERALD,ChatColor.GREEN+"Tirada R\u00e1pida ("+BlitzBank.COST_QUICK_ROLL+" Oro)","45% pierdes \u2022 40% +30 Oro","15% P\u00edldora (15s sin drenaje)",btnCd));
        m.inv.setItem(13,item(Material.DIAMOND,ChatColor.AQUA+"Todo o Nada ("+BlitzBank.COST_ALL_OR_NOTHING+" Oro)","50% pierdes \u2022 35% +90 Oro","15% +60 Oro + Velocidad/Fuerza",btnCd));
        m.inv.setItem(15,item(Material.NETHER_STAR,ChatColor.GOLD+"Ticket de Jackpot ("+BlitzBank.COST_JACKPOT_TICKET+" Oro)","~10% de ganar TODO el pozo","Actual: "+blitzBank.pool()+" Oro",btnCd));
        m.inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar","Volver a la partida"));
        p.openInventory(m.inv);
    }
    private void handleBlitzBankClick(Player p,BlitzBankMenu bm,int slot){
        if(slot==22){p.closeInventory();return;}
        BlitzBank.BetType bt=slot==11?BlitzBank.BetType.QUICK_ROLL:(slot==13?BlitzBank.BetType.ALL_OR_NOTHING:(slot==15?BlitzBank.BetType.JACKPOT_TICKET:null));
        if(bt==null)return;
        Arena a=bm.arena;Match.Member mem=a.match.member(p.getUniqueId());
        if(mem==null||!mem.alive())return;
        long nowMs=System.currentTimeMillis();
        BlitzBank.Outcome o=blitzBank.placeBet(p.getUniqueId(),mem.credits(),bt,nowMs,new java.util.Random());
        if(!o.allowed){
            Sound deny=resolveSound("ENTITY_VILLAGER_NO","VILLAGER_NO");
            if(deny!=null)p.playSound(p.getLocation(),deny,0.9f,0.9f);
            else playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            String why=o.denyReason==null?"No puedes apostar":o.denyReason;
            int remCd=blitzBank.remainingCooldownSec(p.getUniqueId(),nowMs);
            if(remCd>0)why=BlitzMessages.bankCooldown(remCd);
            else if(mem.credits()<bt.cost)why="\u00a7c\u2717 Faltan "+(bt.cost-mem.credits())+" Oro";
            actionBarRouter.pushAlert(p.getUniqueId(),why,ActionBarRouter.P2_ALERT,nowMs,1800L);
            return;
        }
        if(o.goldDelta<0)a.match.spend(p.getUniqueId(),-o.goldDelta);
        else if(o.goldDelta>0)a.match.rewardIncursion(p.getUniqueId(),o.goldDelta);
        if(o.grantPill)blitz2Rules.freezeDrain(p.getUniqueId(),nowMs,Blitz2Rules.PILL_FREEZE_SECONDS*1000L);
        if(o.grantBuff){
            PotionEffectType sp=effectType("SPEED","SPEED"),st=effectType("INCREASE_DAMAGE","STRENGTH");
            if(sp!=null)p.addPotionEffect(new PotionEffect(sp,200,0,true),true);
            if(st!=null)p.addPotionEffect(new PotionEffect(st,140,0,true),true);
        }
        String holoRes;
        if(o.jackpot){
            String jp=BlitzMessages.jackpotChat(p.getName(),o.goldDelta);
            holoRes=ChatColor.GOLD+""+ChatColor.BOLD+"JACKPOT!";
            Sound th=resolveSound("ENTITY_LIGHTNING_BOLT_THUNDER","AMBIENCE_THUNDER");
            for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null&&pl.isOnline()){pl.sendMessage(jp);if(th!=null)pl.playSound(pl.getLocation(),th,0.9f,1.0f);}}
            signal(a,"blitz-event",95,jp,1.0,5000L);
            actionBarRouter.pushAlert(p.getUniqueId(),jp,ActionBarRouter.P1_CRITICAL,nowMs,3000L);
            try{if(a.world!=null){org.bukkit.entity.Firework fw=a.world.spawn(p.getLocation().add(0,1,0),org.bukkit.entity.Firework.class);org.bukkit.inventory.meta.FireworkMeta fm=fw.getFireworkMeta();fm.addEffect(org.bukkit.FireworkEffect.builder().withColor(org.bukkit.Color.YELLOW,org.bukkit.Color.ORANGE).with(org.bukkit.FireworkEffect.Type.STAR).build());fm.setPower(0);fw.setFireworkMeta(fm);}}catch(Throwable ignored){}
        }else if(o.goldDelta>0||o.grantPill||o.grantBuff){
            holoRes=ChatColor.GREEN+"+"+Math.max(0,o.goldDelta)+" Oro";
            Sound ok=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
            if(ok!=null)p.playSound(p.getLocation(),ok,0.8f,1.3f);
            else playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            String msgWin=o.grantPill?("\u00a7a\u2714 \u00a1P\u00edldora 15 s gratis!"):(o.grantBuff?("\u00a7a\u2714 \u00a1Ganaste! \u00a7e+"+o.goldDelta+" Oro + Buffs"):BlitzMessages.bankWin(o.goldDelta));
            actionBarRouter.pushAlert(p.getUniqueId(),msgWin,ActionBarRouter.P2_ALERT,nowMs,2000L);
            try{if(a.world!=null)a.world.playEffect(p.getLocation().add(0,1.2,0),studioEffect("HAPPY_VILLAGER",Effect.MOBSPAWNER_FLAMES),0);}catch(Throwable ignored){}
        }else{
            holoRes=ChatColor.RED+"-"+bt.cost+" Oro";
            Sound fail=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
            if(fail!=null)p.playSound(p.getLocation(),fail,0.8f,0.7f);
            else playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.bankLose(bt.cost,o.poolAfter),ActionBarRouter.P2_ALERT,nowMs,2000L);
            try{if(a.world!=null)a.world.playEffect(p.getLocation().add(0,1.0,0),Effect.SMOKE,0);}catch(Throwable ignored){}
        }
        blitzBankLastText.put(a.id,holoRes);
        blitzBankLastUntil.put(a.id,nowMs+2500L);
        if(blitzBank.consumeHighPoolAlert()){
            signal(a,"blitz-event",80,BlitzMessages.HIGH_POOL_ALERT,1.0,4000L);
        }
        if(a.world!=null&&a.relay!=null){
            for(org.bukkit.entity.Entity en:a.world.getNearbyEntities(a.relay,6,6,6)){
                if(en instanceof ArmorStand&&en.getCustomName()!=null&&en.getCustomName().contains("LA BANCA")){
                    en.setCustomName(ChatColor.GOLD+""+ChatColor.BOLD+"LA BANCA \u00a78\u2022 "+holoRes);
                }
            }
        }
        openBlitzBankMenu(p,a);
    }
    private boolean takeDiamonds(Player p,int cost){
        Arena a=arena(p);
        if(a!=null&&a.mode==Match.Mode.BLITZ){
            int oroCost=BlitzMiniEvents.blitzUpgradeGoldPrice(cost);
            if(!a.match.spend(p.getUniqueId(),oroCost)){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=ChatColor.RED+"\u2717 Faltan "+oroCost+" Oro";
                actionBarRouter.pushAlert(p.getUniqueId(),deny,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
                MatchFeedback.action(p,deny);
                return false;
            }
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            return true;
        }
        if(ShopPurchase.available(p.getInventory(),Material.DIAMOND)<cost){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);MatchFeedback.action(p,ChatColor.RED+"\u2717 Necesitas "+cost+" Diamante(s)");return false;}
        int rem=cost;
        for(int slot=0;slot<36&&rem>0;slot++){
            ItemStack st=p.getInventory().getItem(slot);
            if(st==null||st.getType()!=Material.DIAMOND)continue;
            int take=Math.min(rem,st.getAmount());rem-=take;
            if(take==st.getAmount())p.getInventory().setItem(slot,null);
            else{st=st.clone();st.setAmount(st.getAmount()-take);p.getInventory().setItem(slot,st);}
        }
        playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
        return true;
    }
    private void autoDefend(Player p,Arena a){
        Material held=p.getItemInHand()==null?Material.AIR:p.getItemInHand().getType();
        autoDefend(p,a,defenseMaterial(held)?held:bridge());
    }
    private static void takeCurrencyExact(PlayerInventory inv,Material mat,int amount){
        int rem=amount;
        for(int slot=0;slot<36&&rem>0;slot++){
            ItemStack st=inv.getItem(slot);
            if(st==null||st.getType()!=mat)continue;
            int take=Math.min(rem,st.getAmount());rem-=take;
            if(take==st.getAmount())inv.setItem(slot,null);
            else{st=st.clone();st.setAmount(st.getAmount()-take);inv.setItem(slot,st);}
        }
    }
    private void autoDefend(Player p,Arena a,Material material){
        if(!canDefend(p,a)||!defenseMaterial(material)){msg(p,"Defensa disponible cerca de tu cama en CLASSIC.");return;}
        io.recodex.bedwars.platform.defense.SmartDefense.BuildPlan plan=defensePlan(p,a,material);
        boolean woolGroup=material==bridge();
        int invHave=defenseInvAvailable(p,material);
        int team=a.match.member(p.getUniqueId()).team;
        if(plan.blockedReason!=null&&!plan.blockedReason.startsWith("Materiales insuficientes")){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.RED+"\u2717 "+plan.blockedReason);
            return;
        }
        int needed=plan.missing.size();
        if(needed<=0){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Defensa completa (8/8)");
            return;
        }
        int fromInv=Math.min(needed,invHave);
        int missingToBuy=needed-fromInv;
        io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef off=io.recodex.bedwars.platform.shop.ShopCatalog.byId(defenseOfferId(material));
        Material curMat=off==null?Material.IRON_INGOT:Material.matchMaterial(off.currency.materialName);
        int mineralCost=missingToBuy<=0||off==null?0:io.recodex.bedwars.platform.shop.ShopCatalog.defenseBlockCost(missingToBuy,off.amount,off.cost(isLargeTeams(a)));
        if(missingToBuy>0&&(curMat==null||ShopPurchase.available(p.getInventory(),curMat)<mineralCost)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.RED+"\u2717 Faltan "+missingToBuy+" "+materialDisplayEs(material)+" ("+mineralCost+" "+currencyDisplay(curMat)+ChatColor.RED+")");
            return;
        }
        int budget=Math.max(8,Math.min(256,getConfig().getInt("defense.blocks-per-tick",64)));
        if(defenseBlocksThisTick+needed>budget){msg(p,"Defensa ocupada; vuelve a intentarlo.");return;}
        if(!defenseBudgetScheduled){defenseBudgetScheduled=true;getServer().getScheduler().runTask(this,()->{defenseBlocksThisTick=0;defenseBudgetScheduled=false;});}
        // Atomic deduction: take from inventory first, then exact mineral cost for missing blocks
        int reserve=fromInv;
        for(int slot=0;slot<36&&reserve>0;slot++){
            ItemStack stack=p.getInventory().getItem(slot);
            if(stack==null||stack.hasItemMeta())continue;
            if(stack.getType()!=material&&!(woolGroup&&stack.getType().name().endsWith("WOOL")))continue;
            int take=Math.min(reserve,stack.getAmount());reserve-=take;
            if(take==stack.getAmount())p.getInventory().setItem(slot,null);
            else{stack=stack.clone();stack.setAmount(stack.getAmount()-take);p.getInventory().setItem(slot,stack);}
        }
        if(missingToBuy>0&&curMat!=null)takeCurrencyExact(p.getInventory(),curMat,mineralCost);
        int placed=0;
        ItemStack placeSample=woolGroup?teamBlock(false,team,1):new ItemStack(material,1);
        try{
            for(io.recodex.bedwars.platform.studio.Vec3i v:plan.missing){
                Block block=a.world.getBlockAt(v.x,v.y,v.z);
                if(!a.inside(block.getLocation())||block.getType()!=Material.AIR||a.placed.size()>=maxPlaced)continue;
                if(!a.world.getNearbyEntities(new Location(a.world,v.x+.5,v.y+.5,v.z+.5),.5,.5,.5).isEmpty())continue;
                Arena.Cell cell=new Arena.Cell(block);
                if(a.bedSpace(cell)||a.geometry!=null&&a.geometry.reserved(cell))continue;
                if(a.placed.add(cell))try{Journal.record(a,cell);}catch(IOException failure){a.placed.remove(cell);throw failure;}
                try{block.setType(placeSample.getType(),false);}
                finally{if(block.getType()==placeSample.getType()){placed++;defenseBlocksThisTick++;}}
            }
        }catch(IOException|RuntimeException failure){getLogger().warning("Defensa interrumpida: "+failure.getMessage());}
        finally{
            int unusedBlocks=(fromInv-reserve)+missingToBuy-placed;
            if(unusedBlocks>0){
                ItemStack refund=placeSample.clone();refund.setAmount(unusedBlocks);
                p.getInventory().addItem(refund);
            }
        }
        int total=plan.alreadyProtected+placed;
        playCue(p,total==8?io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_COMPLETE:io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_PLACE);
        String boughtNote=missingToBuy>0?(" \u00b7 -"+mineralCost+" "+currencyDisplay(curMat)):"";
        MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Defensa ("+total+"/8)"+boughtNote);
    }
    private boolean live(Player p,Arena a){Match.Member m=a==null?null:a.match.member(p.getUniqueId());return m!=null&&m.active()&&a.match.state()==Match.State.LIVE;}
    private boolean canShop(Player p,Arena a){
        if(!live(p,a)||!p.getWorld().equals(a.world))return false;
        Location loc=p.getLocation();
        for(Location sp:a.spawn)if(sp!=null&&sp.getWorld().equals(a.world)&&loc.distanceSquared(sp)<=100.0)return true;
        for(UUID npcId:arenaNpcs.keySet()){
            org.bukkit.entity.Entity en=resolveEntity(a,npcId);
            if(en!=null&&en.getWorld().equals(a.world)&&loc.distanceSquared(en.getLocation())<=100.0)return true;
        }
        Match.Member m=a.match.member(p.getUniqueId());
        return a.match.fracture()!=null&&loc.distanceSquared(spawnAt(a,m))<=100.0;
    }
    private void update(){
        ticks++;
        if(Bukkit.getOnlinePlayers().isEmpty())return;
        for(Arena a:new ArrayList<>(arenas.values())){
            try{updateArena(a);}catch(Exception e){getLogger().severe("Arena "+a.id+" detenida: "+e);a.published=false;abort(a);}
            // Fiebre del Oro cosmetic waiting mini-game (only in blitz_citadel_8t WAITING/COUNTDOWN with players)
            if("blitz_citadel_8t".equalsIgnoreCase(a.id)&&a.world!=null
                    &&(a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)
                    &&!a.match.members().isEmpty()){
                List<Item> gList=vaultGoldItems.computeIfAbsent(a.id,k->new ArrayList<>());
                gList.removeIf(it->it==null||!it.isValid());
                if(ticks%4==0&&gList.size()<5){
                    double ang=Math.random()*Math.PI*2.0,rad=1.5+Math.random()*5.0;
                    Location gl=new Location(a.world,Math.cos(ang)*rad+0.5,96.4,Math.sin(ang)*rad+0.5);
                    Item gi=a.world.dropItem(gl,new ItemStack(Material.GOLD_INGOT,1));
                    gi.setPickupDelay(32767);gi.setVelocity(new org.bukkit.util.Vector(0,0.05,0));
                    gList.add(gi);
                }
                Iterator<Item> git=gList.iterator();
                while(git.hasNext()){
                    Item gi=git.next();
                    for(Match.Member mm:a.match.members()){
                        Player pl=Bukkit.getPlayer(mm.id);
                        if(pl!=null&&pl.isOnline()&&pl.getWorld()==a.world&&pl.getLocation().distanceSquared(gi.getLocation())<=3.0){
                            gi.remove();git.remove();
                            int sc=vaultRules.collectWaitGold(mm.id);
                            actionBarRouter.pushAlert(mm.id,VaultActivitiesRules.formatWaitGoldActionBar(sc),ActionBarRouter.P3_INFO,System.currentTimeMillis(),2200L);
                            Sound orb=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                            if(orb!=null)pl.playSound(pl.getLocation(),orb,0.75f,1.35f);
                            break;
                        }
                    }
                }
            }
        }
        if(ticks%10==0)hubMusicStep=(hubMusicStep+1)%32;
        if(ticks%5==0&&lobbyModeNpcManager!=null)lobbyModeNpcManager.refreshCounts(arenas.values());
        int rotSec=Math.max(5,getConfig().getInt("top.rotation-seconds",35));
        if(ticks>0&&ticks%rotSec==0&&legendTop!=null&&getConfig().getBoolean("features.top-3d-enabled",true))legendTop.rotateNext();
        int annSec=Math.max(30,getConfig().getInt("announcements.interval-seconds",270));
        if(ticks>0&&ticks%annSec==0&&getConfig().getBoolean("features.announcements-enabled",true)){
            List<String> hubAnns=getConfig().getStringList("announcements.hub");
            List<String> bwAnns=getConfig().getStringList("announcements.bedwars");
            if(hubAnns==null||hubAnns.isEmpty())hubAnns=Arrays.asList(
                "Un proyecto hecho con ganas para jugar tranquilos, sin pay-to-win y con todos en igualdad.",
                "Con o sin rango, aqu\u00ed vales lo mismo. Gracias por darte una vuelta por el server.",
                "\u00bfTe apetece algo m\u00e1s chill? El Survival 1.21.11 te espera en emy.lat (Bedrock: 25096).",
                "Usa la br\u00fajula para explorar. Si entras con cuenta original, /premium activa el autologin.");
            if(bwAnns==null||bwAnns.isEmpty())bwAnns=Arrays.asList(
                "Tienes 3 modos en la br\u00fajula: CLASSIC (puro), BLITZ (r\u00e1pido) y FRACTURE (ca\u00f3tico).",
                "Al entrar a una sala, recuerda usar la votaci\u00f3n del prelobby para elegir el mapa y el ritmo.");
            int hIdx=(int)((ticks/annSec)%hubAnns.size());
            int bIdx=(int)((ticks/annSec)%bwAnns.size());
            for(Player pl:Bukkit.getOnlinePlayers()){
                if(arena(pl)!=null||pl.getWorld()==null)continue;
                String wname=pl.getWorld().getName();
                if(isHubWorldName(wname))msg(pl,"\u00a7f"+hubAnns.get(hIdx));
                else if(isBedWarsLobbyName(wname))msg(pl,"\u00a7f"+bwAnns.get(bIdx));
            }
        }
        for(Player p:Bukkit.getOnlinePlayers()){
            rescueFromVoid(p);
            if(arena(p)==null){
                String wn=p.getWorld()!=null?p.getWorld().getName():"";
                if(ticks%2==0&&("hub_spawn".equalsIgnoreCase(wn)||"world".equalsIgnoreCase(wn))){
                    boolean bm=buildModePlayers.contains(p.getUniqueId());
                    boolean fl=p.getAllowFlight();
                    if(bm||fl){
                        StringBuilder sb=new StringBuilder();
                        if(bm)sb.append("\u00a77buildmode \u00a7aactivo");
                        if(bm&&fl)sb.append(" \u00a78\u2502 ");
                        if(fl)sb.append("\u00a77vuelo \u00a7aactivo");
                        try{MatchFeedback.action(p,sb.toString());}catch(Throwable ignored){}
                    }
                }
                if(isAuthOrHubWorld(wn)){
                    if(activeLobbyPlayers.contains(p.getUniqueId()))exitBedWarsLobby(p);
                    if("hub_spawn".equalsIgnoreCase(wn)){
                        if(ticks%20==0){applyHubScoreboard(p);updateDomainTablist(p);}
                        if(ticks%10==0&&!hubSnowOff.contains(p.getUniqueId()))spawnHubSnow(p);
                        if(ticks%10==0&&!hubMusicOff.contains(p.getUniqueId()))playHubChristmasNote(p);
                    }else{
                        if(ticks%20==0)updateDomainTablist(p);
                    }
                    continue;
                }
                if(activeLobbyPlayers.contains(p.getUniqueId())){
                    Location lsp=lobbySpawnLocation();
                    if(lsp!=null&&lsp.getWorld()!=null&&p.getWorld()!=lsp.getWorld()&&!worlds.containsKey(p.getWorld())){
                        exitBedWarsLobby(p);
                        continue;
                    }
                }
                if(isBedWarsLobbyName(wn)&&cosmeticsManager!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)){
                    cosmeticsManager.playLobbyAura(p);
                }
                if((isStandaloneLobby()||activeLobbyPlayers.contains(p.getUniqueId()))&&!worlds.containsKey(p.getWorld())) updateLobbyHud(p);
            }
        }
    }
    private void rescueFromVoid(Player p){
        if(p==null||!p.isOnline()||p.getWorld()==null)return;
        if(arena(p)!=null||studioProRegistry.isEditing(p.getUniqueId()))return;
        String wn=p.getWorld().getName();
        double y=p.getLocation().getY();
        if("hub_spawn".equalsIgnoreCase(wn)&&y<45.0){
            p.setFallDistance(0f);
            p.setVelocity(new org.bukkit.util.Vector(0,0,0));
            teleport(p,new Location(p.getWorld(),0.5,65.0,9.5,180.0f,0.0f));
        }else if("auth_lobby".equalsIgnoreCase(wn)&&y<45.0){
            p.setFallDistance(0f);
            p.setVelocity(new org.bukkit.util.Vector(0,0,0));
            teleport(p,new Location(p.getWorld(),0.5,65.0,0.5,0.0f,0.0f));
        }else if(!worlds.containsKey(p.getWorld())&&y<45.0){
            Location lsp=lobbySpawnLocation();
            if(lsp!=null&&lsp.getWorld()!=null&&p.getWorld().equals(lsp.getWorld())){
                sendToBedWarsLobby(p);
            }
        }
    }
    private boolean canBypassLobbyProtection(Player p){
        return p!=null&&buildModePlayers.contains(p.getUniqueId())&&(p.hasPermission("emy.admin")||permissions.has(p,PermissionService.ADMIN)||p.isOp());
    }
    private static boolean isFlyAllowedWorld(World w){
        if(w==null)return false;
        String n=w.getName();
        return "hub_spawn".equalsIgnoreCase(n)||"world".equalsIgnoreCase(n);
    }
    private void disableFlightInProtectedArea(Player p){
        if(p==null)return;
        try{
            if(p.getGameMode()!=GameMode.CREATIVE&&p.getGameMode()!=GameMode.SPECTATOR){
                p.setFlying(false);
                p.setAllowFlight(false);
            }
        }catch(Throwable ignored){}
    }
    private static GameMode parseGameMode(String raw){
        if(raw==null)return null;
        String k=raw.trim().toLowerCase(Locale.ROOT);
        if(k.equals("0")||k.equals("s")||k.equals("survival"))return GameMode.SURVIVAL;
        if(k.equals("1")||k.equals("c")||k.equals("creative"))return GameMode.CREATIVE;
        if(k.equals("2")||k.equals("a")||k.equals("adventure"))return GameMode.ADVENTURE;
        if(k.equals("3")||k.equals("sp")||k.equals("spectator"))return GameMode.SPECTATOR;
        return null;
    }
    private String luckPermsPrefix(Player p){
        if(p==null)return "";
        try{
            Class<?> provCls=Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api=provCls.getMethod("get").invoke(null);
            Object userMgr=api.getClass().getMethod("getUserManager").invoke(api);
            Object user=userMgr.getClass().getMethod("getUser",UUID.class).invoke(userMgr,p.getUniqueId());
            if(user==null)return "";
            Object cached=user.getClass().getMethod("getCachedData").invoke(user);
            Object meta=cached.getClass().getMethod("getMetaData").invoke(cached);
            Object pref=meta.getClass().getMethod("getPrefix").invoke(meta);
            if(pref instanceof String&&!((String)pref).isEmpty()){
                return ChatColor.translateAlternateColorCodes('&',(String)pref);
            }
        }catch(Throwable ignored){}
        return "";
    }
    private String luckPermsGroup(Player p){
        if(p==null)return "default";
        try{
            Class<?> provCls=Class.forName("net.luckperms.api.LuckPermsProvider");
            Object api=provCls.getMethod("get").invoke(null);
            Object userMgr=api.getClass().getMethod("getUserManager").invoke(api);
            Object user=userMgr.getClass().getMethod("getUser",UUID.class).invoke(userMgr,p.getUniqueId());
            if(user==null)return "default";
            Object pg=user.getClass().getMethod("getPrimaryGroup").invoke(user);
            if(pg instanceof String&&!((String)pg).trim().isEmpty())return ((String)pg).trim().toLowerCase(Locale.ROOT);
        }catch(Throwable ignored){}
        return "default";
    }
    private String roleDisplayName(Player p){
        String g=luckPermsGroup(p);
        if(g.equals("owner"))return "\u00a7cOwner";
        if(g.equals("admin"))return "\u00a76Admin";
        if(g.equals("mod"))return "\u00a73Mod";
        if(g.equals("vip"))return "\u00a7eVIP";
        return "\u00a77Jugador";
    }
    private String tabSortTeamName(Player p){
        String g=luckPermsGroup(p);
        if(g.equals("owner"))return "a_owner";
        if(g.equals("admin"))return "b_admin";
        if(g.equals("mod"))return "c_mod";
        if(g.equals("vip"))return "d_vip";
        return "e_default";
    }
    private static String safeTeamPrefix(String raw){
        if(raw==null||raw.isEmpty())return "";
        if(raw.length()<=16)return raw;
        String cut=raw.substring(0,16);
        if(cut.endsWith("\u00a7"))cut=cut.substring(0,15);
        return cut;
    }
    private static String nametagPrefixForTeam(String tn){
        if("a_owner".equals(tn))return safeTeamPrefix("\u00a78[\u00a7cOw\u00a78] \u00a77");
        if("b_admin".equals(tn))return safeTeamPrefix("\u00a78[\u00a76Adm\u00a78] \u00a77");
        if("c_mod".equals(tn))return safeTeamPrefix("\u00a78[\u00a73Mod\u00a78] \u00a77");
        if("d_vip".equals(tn))return safeTeamPrefix("\u00a78[\u00a7eVip\u00a78] \u00a77");
        return "";
    }
    private void applyTabSortTeams(Scoreboard sb){
        if(sb==null)return;
        try{
            String[] names={"a_owner","b_admin","c_mod","d_vip","e_default"};
            for(String tn:names){
                org.bukkit.scoreboard.Team t=sb.getTeam(tn);
                if(t==null)t=sb.registerNewTeam(tn);
                t.setPrefix(nametagPrefixForTeam(tn));
            }
            for(Player o:Bukkit.getOnlinePlayers()){
                if(o.getWorld()==null||arena(o)!=null){
                    org.bukkit.scoreboard.Team cur=sb.getEntryTeam(o.getName());
                    if(cur!=null&&Arrays.asList(names).contains(cur.getName()))cur.removeEntry(o.getName());
                    continue;
                }
                String sc=visibilityScope(o);
                if(!"HUB".equals(sc)&&!"LOBBY".equals(sc)){
                    org.bukkit.scoreboard.Team cur=sb.getEntryTeam(o.getName());
                    if(cur!=null&&Arrays.asList(names).contains(cur.getName()))cur.removeEntry(o.getName());
                    continue;
                }
                String targetTeam=tabSortTeamName(o);
                org.bukkit.scoreboard.Team cur=sb.getEntryTeam(o.getName());
                if(cur!=null&&cur.getName().equals(targetTeam))continue;
                if(cur!=null)cur.removeEntry(o.getName());
                org.bukkit.scoreboard.Team t=sb.getTeam(targetTeam);
                if(t!=null)t.addEntry(o.getName());
            }
        }catch(Throwable ignored){}
    }
    private static void clearIpShineFromBoard(Scoreboard sb){
        if(sb==null)return;
        try{
            sb.resetScores("\u00a79");
            org.bukkit.scoreboard.Team t=sb.getTeam("emy_ip_shine");
            if(t!=null)t.unregister();
        }catch(Throwable ignored){}
    }
    private void removeFromRankTeams(Player p){
        if(p==null)return;
        try{
            Scoreboard sb=p.getScoreboard();
            if(sb==null)return;
            String[] names={"a_owner","b_admin","c_mod","d_vip","e_default"};
            for(String tn:names){
                org.bukkit.scoreboard.Team t=sb.getTeam(tn);
                if(t!=null)t.removeEntry(p.getName());
            }
            clearIpShineFromBoard(sb);
        }catch(Throwable ignored){}
    }
    private int playerProtocolVersion(Player p){
        if(p==null)return -1;
        try{
            Object r=p.getClass().getMethod("getProtocolVersion").invoke(p);
            if(r instanceof Integer)return (Integer)r;
        }catch(Throwable ignored){}
        try{
            Class<?> viaCls=Class.forName("com.viaversion.viaversion.api.Via");
            Object api=viaCls.getMethod("getAPI").invoke(null);
            Object r=api.getClass().getMethod("getPlayerVersion",UUID.class).invoke(api,p.getUniqueId());
            if(r instanceof Integer)return (Integer)r;
        }catch(Throwable ignored){}
        return -1;
    }
    private void playMentionPing(Player p){
        if(p==null||!p.isOnline())return;
        try{
            Sound s=null;
            try{s=Sound.valueOf("BLOCK_NOTE_BLOCK_PLING");}catch(Throwable ignored){}
            if(s==null)try{s=Sound.valueOf("NOTE_PLING");}catch(Throwable ignored){}
            if(s!=null)p.playSound(p.getLocation(),s,0.4f,1.6f);
        }catch(Throwable ignored){}
    }
    private static String shortFullDate(){
        return new java.text.SimpleDateFormat("dd/MM/yyyy",Locale.ROOT).format(new Date());
    }
    private String hubWorldName(){return getConfig().getString("worlds.hub","hub_spawn");}
    private String bedWarsLobbyWorldName(){return getConfig().getString("worlds.bedwars-lobby","world");}
    private String authWorldName(){return getConfig().getString("worlds.auth","auth_lobby");}
    private String arenaWorldPrefix(){return getConfig().getString("worlds.arena-prefix","rx_");}
    private boolean isHubWorldName(String n){return n!=null&&hubWorldName().equalsIgnoreCase(n);}
    private boolean isBedWarsLobbyName(String n){return n!=null&&bedWarsLobbyWorldName().equalsIgnoreCase(n);}
    private boolean isAuthWorldName(String n){return n!=null&&authWorldName().equalsIgnoreCase(n);}
    private boolean isArenaWorldName(String n){return n!=null&&n.toLowerCase(Locale.ROOT).startsWith(arenaWorldPrefix().toLowerCase(Locale.ROOT));}
    private static boolean isProtectedLobbyWorld(World w){
        if(w==null)return false;
        String n=w.getName();
        return "world".equalsIgnoreCase(n)||"hub_spawn".equalsIgnoreCase(n)||"auth_lobby".equalsIgnoreCase(n);
    }
    @EventHandler(ignoreCancelled=true) public void onBedEnter(org.bukkit.event.player.PlayerBedEnterEvent e){
        World bw=e.getPlayer().getWorld();
        if(isProtectedLobbyWorld(bw)||arena(e.getPlayer())!=null||isArenaWorldName(bw.getName()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void onLobbyBlockBreak(BlockBreakEvent e){
        Player p=e.getPlayer();
        if(arena(p)!=null||!isProtectedLobbyWorld(p.getWorld()))return;
        if(canBypassLobbyProtection(p))return;
        e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void onLobbyBlockPlace(BlockPlaceEvent e){
        Player p=e.getPlayer();
        if(arena(p)!=null||!isProtectedLobbyWorld(p.getWorld()))return;
        if(canBypassLobbyProtection(p))return;
        e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void onLobbyDamage(EntityDamageEvent e){
        if(!(e.getEntity() instanceof Player))return;
        Player p=(Player)e.getEntity();
        if(arena(p)==null&&isProtectedLobbyWorld(p.getWorld()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void onLobbyFood(FoodLevelChangeEvent e){
        if(!(e.getEntity() instanceof Player))return;
        Player p=(Player)e.getEntity();
        if(arena(p)==null&&isProtectedLobbyWorld(p.getWorld())){e.setCancelled(true);p.setFoodLevel(20);}
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void onLobbyEnvInteract(org.bukkit.event.player.PlayerInteractEvent e){
        Player p=e.getPlayer();
        if(arena(p)!=null||!isProtectedLobbyWorld(p.getWorld()))return;
        if(canBypassLobbyProtection(p))return;
        if(e.getAction()==org.bukkit.event.block.Action.PHYSICAL){e.setCancelled(true);return;}
        if(e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null){
            String t=e.getClickedBlock().getType().name();
            if(t.endsWith("_BED")||t.equals("BED")||t.equals("BED_BLOCK")
                ||t.contains("CHEST")||t.equals("BARREL")
                ||t.endsWith("_DOOR")||t.endsWith("_TRAPDOOR")||t.endsWith("_FENCE_GATE")
                ||t.endsWith("_BUTTON")||t.equals("LEVER")
                ||t.equals("FLOWER_POT")||t.startsWith("POTTED_")
                ||t.endsWith("_PRESSURE_PLATE")){
                e.setCancelled(true);
            }
        }
    }
    private static boolean isAuthOrHubWorld(String name){
        return "hub_spawn".equalsIgnoreCase(name)||"auth_lobby".equalsIgnoreCase(name);
    }
    private void clearNonBedWarsPlayerState(Player p){
        if(p==null)return;
        try{p.getInventory().clear();}catch(Throwable ignored){}
        try{p.getInventory().setArmorContents(null);}catch(Throwable ignored){}
        try{
            Object inv=p.getInventory();
            inv.getClass().getMethod("setItemInOffHand",ItemStack.class).invoke(inv,new Object[]{null});
        }catch(Throwable ignored){}
        try{for(org.bukkit.potion.PotionEffect pe:new ArrayList<>(p.getActivePotionEffects()))p.removePotionEffect(pe.getType());}catch(Throwable ignored){}
        try{MatchFeedback.action(p,"");}catch(Throwable ignored){}
        try{p.setHealth(Math.min(20.0,p.getMaxHealth()));p.setFoodLevel(20);p.setSaturation(10.0f);p.setFireTicks(0);p.setFallDistance(0f);}catch(Throwable ignored){}
    }
    private void giveHubHotbar(Player p){
        if(p==null)return;
        clearNonBedWarsPlayerState(p);
        ItemStack compass=item(Material.COMPASS,"\u00a7eSelector de Modalidades","\u00a77Clic derecho para abrir");
        ItemStack head=new ItemStack(Studio.material("PLAYER_HEAD","SKULL_ITEM"),1);
        try{
            org.bukkit.inventory.meta.SkullMeta sm=(org.bukkit.inventory.meta.SkullMeta)head.getItemMeta();
            if(sm!=null){
                sm.setOwner(p.getName());
                sm.setDisplayName("\u00a7aOpciones de usuario");
                sm.setLore(Arrays.asList("\u00a77Premium, m\u00fasica y visibilidad"));
                head.setItemMeta(sm);
            }
        }catch(Throwable ignored){}
        ItemStack hopper=item(Material.HOPPER,"\u00a7eCambiar contrase\u00f1a","\u00a77Clic derecho para ver el comando");
        boolean snowOn=!hubSnowOff.contains(p.getUniqueId());
        ItemStack star=item(Material.NETHER_STAR,
            snowOn?"\u00a7bEfectos / Nieve: ON":"\u00a77Efectos / Nieve: OFF","\u00a77Clic derecho para alternar");
        p.getInventory().setItem(0,compass);
        p.getInventory().setItem(1,head);
        p.getInventory().setItem(2,hopper);
        if(getConfig().getBoolean("features.party-item-in-hub",false))p.getInventory().setItem(6,PartyManager.createHotbarItem());
        p.getInventory().setItem(8,star);
    }
    private String clientBrandBadge(Player p){
        String brand="";
        try{
            Object res=p.getClass().getMethod("getClientBrandName").invoke(p);
            if(res!=null)brand=String.valueOf(res).toLowerCase(Locale.ROOT);
        }catch(Throwable ignored){}
        if(brand.contains("lunar"))return "\u00a78[\u00a7bLC\u00a78]";
        if(brand.contains("badlion"))return "\u00a78[\u00a76BL\u00a78]";
        if(brand.contains("feather"))return "\u00a78[\u00a7fFT\u00a78]";
        if(brand.contains("fabric"))return "\u00a78[\u00a7aFB\u00a78]";
        if(brand.contains("forge"))return "\u00a78[\u00a76FG\u00a78]";
        return "\u00a78[\u00a77V\u00a78]";
    }
    private int ipShineFrame=0;
    private static String encodeShineSlice(String slice,int startIndex,int frame,int totalLen){
        boolean pause=frame>=totalLen+2;
        StringBuilder out=new StringBuilder();
        char prev=0;
        for(int k=0;k<slice.length();k++){
            int i=startIndex+k;
            char col;
            if(pause){
                col='e';
            }else{
                int d=Math.abs(i-(frame-1));
                col=d==0?'f':(d==1?'e':'6');
            }
            if(col!=prev){out.append('\u00a7').append(col);prev=col;}
            out.append(slice.charAt(k));
        }
        return safeTeamPrefix(out.toString());
    }
    private void applyIpShineToBoard(Scoreboard sb){
        if(sb==null)return;
        try{
            String ip=serverIpDisplay();
            int len=ip.length();
            int mid=Math.min(6,len);
            String pref=encodeShineSlice(ip.substring(0,mid),0,ipShineFrame,len);
            String suf=mid<len?encodeShineSlice(ip.substring(mid),mid,ipShineFrame,len):"";
            org.bukkit.scoreboard.Team t=sb.getTeam("emy_ip_shine");
            if(t==null)t=sb.registerNewTeam("emy_ip_shine");
            if(!t.hasEntry("\u00a79"))t.addEntry("\u00a79");
            t.setPrefix(pref);
            t.setSuffix(suf.length()<16?suf+" ":suf);
        }catch(Throwable ignored){}
    }
    private void tickIpShine(){
        if(Bukkit.getOnlinePlayers().isEmpty())return;
        String ip=serverIpDisplay();
        int cycle=ip.length()+14;
        ipShineFrame=(ipShineFrame+1)%cycle;
        for(Player p:Bukkit.getOnlinePlayers()){
            if(p==null||!p.isOnline()||p.getWorld()==null||arena(p)!=null)continue;
            String wn=p.getWorld().getName();
            if("hub_spawn".equalsIgnoreCase(wn)||"world".equalsIgnoreCase(wn)){
                try{
                    Scoreboard sb=p.getScoreboard();
                    if(sb!=null&&sb.getTeam("emy_ip_shine")!=null){
                        applyIpShineToBoard(sb);
                    }
                }catch(Throwable ignored){}
            }
        }
    }
    private void updateDomainTablist(Player p){
        if(p==null||!p.isOnline())return;
        String wn=p.getWorld()!=null?p.getWorld().getName():"";
        if("auth_lobby".equalsIgnoreCase(wn)){
            setTabHeaderFooter(p,"\u00a7b\u00a7lEMY \u00a78\u25b8 \u00a7fAutenticaci\u00f3n","\u00a77"+serverIpDisplay());
            try{p.setPlayerListName(p.getName());}catch(Throwable ignored){}
            removeFromRankTeams(p);
            return;
        }
        if("hub_spawn".equalsIgnoreCase(wn)||arena(p)==null){
            String label="hub_spawn".equalsIgnoreCase(wn)?"Hub":"BedWars";
            String hdr="\u00a76\u00a7lEMY \u00a78\u00b7 \u00a7f"+label;
            String ftr="\u00a77ping \u00a7a"+playerPingMs(p)+"ms \u00a78\u2502 \u00a77en l\u00ednea \u00a7f"+Bukkit.getOnlinePlayers().size()+" \u00a78\u2502 \u00a7e"+serverIpDisplay();
            setTabHeaderFooter(p,hdr,ftr);
            try{p.setPlayerListName(luckPermsPrefix(p)+p.getName()+" "+clientBrandBadge(p));}catch(Throwable ignored){}
            try{applyTabSortTeams(p.getScoreboard());}catch(Throwable ignored){}
        }
    }
    private void spawnHubSnow(Player p){
        if(p==null||!p.isOnline()||p.getWorld()==null)return;
        try{
            Class<?> partClass=Class.forName("org.bukkit.Particle");
            Object snow=Enum.valueOf((Class<Enum>)partClass.asSubclass(Enum.class),"SNOWFLAKE");
            java.lang.reflect.Method spawnM=p.getClass().getMethod("spawnParticle",partClass,Location.class,int.class,double.class,double.class,double.class,double.class);
            Location c=p.getLocation().clone().add(0,3.2,0);
            spawnM.invoke(p,snow,c,4,4.5,1.5,4.5,0.01);
            Object endRod=Enum.valueOf((Class<Enum>)partClass.asSubclass(Enum.class),"END_ROD");
            spawnM.invoke(p,endRod,new Location(p.getWorld(),-7.5,69.5,-3.5),2,1.6,2.2,1.6,0.01);
        }catch(Throwable ignored){}
    }
    private void spawnHubNpcAura(Player p){
        if(p==null||!p.isOnline()||p.getWorld()==null)return;
        try{
            Class<?> partClass=Class.forName("org.bukkit.Particle");
            Object ench=Enum.valueOf((Class<Enum>)partClass.asSubclass(Enum.class),"ENCHANT");
            Object hap=Enum.valueOf((Class<Enum>)partClass.asSubclass(Enum.class),"HAPPY_VILLAGER");
            java.lang.reflect.Method spawnM=p.getClass().getMethod("spawnParticle",partClass,Location.class,int.class,double.class,double.class,double.class,double.class);
            spawnM.invoke(p,ench,new Location(p.getWorld(),16.5,66.2,0.5),3,0.4,0.4,0.4,0.05);
            spawnM.invoke(p,hap,new Location(p.getWorld(),-16.5,66.2,0.5),2,0.4,0.4,0.4,0.02);
        }catch(Throwable ignored){}
    }
    private static final float[] XMAS_PITCH={
        0.943874f,0.943874f,0.943874f,0f,
        0.943874f,0.943874f,0.943874f,0f,
        0.943874f,1.122462f,0.749154f,0.840896f,
        0.943874f,0f,0f,0f,
        1.0f,1.0f,1.0f,1.0f,
        1.0f,0.943874f,0.943874f,0.943874f,
        0.943874f,0.840896f,0.840896f,0.943874f,
        0.840896f,0f,1.122462f,0f
    };
    private void playHubChristmasNote(Player p){
        if(p==null||!p.isOnline())return;
        float pitch=XMAS_PITCH[hubMusicStep%XMAS_PITCH.length];
        if(pitch<=0f)return;
        try{
            org.bukkit.Sound s=(hubMusicStep%4==0)?org.bukkit.Sound.valueOf("BLOCK_NOTE_BLOCK_BELL"):org.bukkit.Sound.valueOf("BLOCK_NOTE_BLOCK_CHIME");
            p.playSound(p.getLocation(),s,0.18f,pitch);
        }catch(Throwable ignored){}
    }
    private void handleSurvivalCommand(Player p){
        boolean transferred=false;
        int proto=-1;
        try{
            Class<?> viaClass=Class.forName("com.viaversion.viaversion.api.Via");
            Object api=viaClass.getMethod("getAPI").invoke(null);
            Object ver=api.getClass().getMethod("getPlayerVersion",UUID.class).invoke(api,p.getUniqueId());
            if(ver instanceof Integer)proto=(Integer)ver;
        }catch(Throwable ignored){}
        // 766 = Minecraft 1.20.5 (Transfer Packet introduced)
        if(proto>=766||proto==-1){
            try{
                java.lang.reflect.Method tr=p.getClass().getMethod("transfer",String.class,int.class);
                tr.invoke(p,"miamigc.zentexnode.com",25095);
                transferred=true;
            }catch(Throwable ignored){}
        }
        if(!transferred){
            msg(p,"\u00a7fSurvival (\u00a7b1.21.11\u00a7f): entra por \u00a7eemy.lat \u00a77(Java) \u00a7f| Puerto Bedrock: \u00a7e25096");
            MatchFeedback.title(p,"\u00a7a\u00a7lSURVIVAL","\u00a7fIP directa: \u00a7eemy.lat \u00a77(\u00a7b1.21.11\u00a77)");
        }
    }
    private void openHubModalitiesMenu(Player p){
        org.bukkit.inventory.Inventory inv=Bukkit.createInventory(null,27,"\u00a76EMY \u00a78- \u00a7fModalidades");
        ItemStack bw=item(Studio.material("RED_BED","BED"),"\u00a7e\u00a7lBEDWARS","\u00a77Clic para ir al Lobby de BedWars");
        ItemStack sv=item(Studio.material("GRASS_BLOCK","GRASS"),"\u00a7a\u00a7lSURVIVAL","\u00a77IP: \u00a7eemy.lat \u00a77(\u00a7b1.21.11\u00a77)","\u00a77Clic para conectar o ver IP");
        inv.setItem(11,bw);
        inv.setItem(15,sv);
        p.openInventory(inv);
    }
    private static final String ADMIN_MAIN_TITLE="\u00a76EMY \u00a78\u00b7 \u00a7fAdmin";
    private static final String ADMIN_FEAT_TITLE="\u00a76EMY Admin \u00a78\u00b7 \u00a7fFunciones";
    private static final String ADMIN_COS_TITLE="\u00a76EMY Admin \u00a78\u00b7 \u00a7fCosm\u00e9ticos";
    private static final String ADMIN_LOC_TITLE="\u00a76EMY Admin \u00a78\u00b7 \u00a7fUbicaciones";
    private static final String ADMIN_PLAYERS_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7eJugadores";
    private static final String ADMIN_PROFILE_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7bPerfil";
    private static final String ADMIN_PLAYER_BAL_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7dGlobos Jug.";
    private static final String ADMIN_PLAYER_HIST_TITLE="\u00a76Admin \u00a78\u00b7 \u00a77Partidas";
    private static final String ADMIN_ECO_GLOBAL_TITLE="\u00a76Admin \u00a78\u00b7 \u00a76Econom\u00eda";
    private static final String ADMIN_BALLOONS_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7dCat\u00e1logo";
    private static final String ADMIN_AUDIT_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7fAuditor\u00eda";
    private static final String ADMIN_ARENAS_ED_TITLE="\u00a76Admin \u00a78\u00b7 \u00a7aArenas/Edit";
    private static final String ADMIN_HIGH_CONF_TITLE="\u00a7cAdmin \u00a78\u00b7 \u00a74Confirmar";
    private final AdminPromptManager adminPrompts=new AdminPromptManager();
    private final PlayerRegistry playerRegistry=new PlayerRegistry();
    private final Map<UUID,Boolean> adminPlayersOnlineOnly=new HashMap<>();
    private final Map<UUID,Integer> adminPlayersPage=new HashMap<>();
    private final Map<UUID,String> adminPlayersQuery=new HashMap<>();
    private final Map<UUID,List<UUID>> adminPlayersSlots=new HashMap<>();
    private final Map<UUID,UUID> adminSelectedPlayer=new HashMap<>();
    private final Map<UUID,Integer> adminPlayerBalPage=new HashMap<>();
    private final Map<UUID,List<String>> adminPlayerBalSlots=new HashMap<>();
    private final Map<UUID,String> adminAuditCategory=new HashMap<>();
    private final Map<UUID,Integer> adminAuditPage=new HashMap<>();
    private final Map<UUID,String> adminAuditQuery=new HashMap<>();
    private final Map<UUID,Integer> adminBalloonsPage=new HashMap<>();
    private final Map<UUID,List<String>> adminBalloonsSlots=new HashMap<>();
    private final Map<UUID,List<String>> adminArenasEdSlots=new HashMap<>();
    private final Map<UUID,ItemStack> adminHeadCache=new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<UUID,Object[]> adminPendingHigh=new HashMap<>();
    private void clearAdminViewState(UUID id){
        if(id==null)return;
        adminPrompts.clearPlayer(id);
        adminPlayersOnlineOnly.remove(id);adminPlayersPage.remove(id);adminPlayersQuery.remove(id);adminPlayersSlots.remove(id);
        adminSelectedPlayer.remove(id);adminPlayerBalPage.remove(id);adminPlayerBalSlots.remove(id);
        adminAuditCategory.remove(id);adminAuditPage.remove(id);adminAuditQuery.remove(id);
        adminBalloonsPage.remove(id);adminBalloonsSlots.remove(id);adminArenasEdSlots.remove(id);
        adminPendingHigh.remove(id);
    }
    private boolean isSuperOp(CommandSender sender){
        if(sender instanceof org.bukkit.command.ConsoleCommandSender)return true;
        if(!(sender instanceof Player))return false;
        Player sp=(Player)sender;
        java.util.Set<UUID> owners=EconomyStatsGui.parseOwnerUuids(getConfig().getStringList("security.owner-uuids"));
        return EconomyStatsGui.isSuperOp(false,sp.isOp(),sp.getUniqueId(),owners);
    }
    private void appendAdminAuditStructured(String actor,String category,String target,String action,String before,String after){
        String line=AdminAuditLog.formatStructured(actor,category,target,action,before,after);
        AdminAuditLog.append(new File(getDataFolder(),"admin-audit.log").toPath(),line);
    }
    private void appendAdminAudit(String actor,String targetName,UUID targetId,String field,long before,long after,String origin){
        String cat=field!=null&&field.toLowerCase(Locale.ROOT).contains("coin")?AdminAuditLog.CAT_ECONOMY:AdminAuditLog.CAT_PLAYERS;
        appendAdminAuditStructured(actor,cat,targetName,field+" ("+origin+")",String.valueOf(before),String.valueOf(after));
    }
    private double economyMultiplier(){
        return Math.max(1.0,Math.min(10.0,getConfig().getDouble("economy.multiplier",1.0)));
    }
    private long applyEcoMult(long base){
        return Math.max(0L,Math.round(base*economyMultiplier()));
    }
    private void savePlayerRegistryAsync(){
        final File out=new File(getDataFolder(),"player_history.properties");
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            try{playerRegistry.saveAtomic(out.toPath());}catch(Throwable ignored){}
        });
    }
    private ItemStack cachedPlayerHead(UUID id,String nick){
        Material hm=Studio.material("PLAYER_HEAD","SKULL_ITEM");
        ItemStack cached=adminHeadCache.get(id);
        if(cached!=null)return cached.clone();
        ItemStack is=hm.name().equals("SKULL_ITEM")?new ItemStack(hm,1,(short)3):new ItemStack(hm,1);
        Player online=Bukkit.getPlayer(id);
        if(online!=null){
            try{
                org.bukkit.inventory.meta.SkullMeta sm=(org.bukkit.inventory.meta.SkullMeta)is.getItemMeta();
                if(sm!=null){
                    sm.setOwner(online.getName());
                    is.setItemMeta(sm);
                    adminHeadCache.put(id,is.clone());
                }
            }catch(Throwable ignored){}
            return is;
        }
        final String safeNick=(nick==null||nick.isEmpty())?id.toString().substring(0,8):nick;
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            try{
                ItemStack sk=hm.name().equals("SKULL_ITEM")?new ItemStack(hm,1,(short)3):new ItemStack(hm,1);
                org.bukkit.inventory.meta.SkullMeta sm=(org.bukkit.inventory.meta.SkullMeta)sk.getItemMeta();
                if(sm!=null){
                    boolean ok=false;
                    try{
                        java.lang.reflect.Method cp=Bukkit.class.getMethod("createPlayerProfile",String.class);
                        Object prof=cp.invoke(null,safeNick);
                        Class<?> ppCls=Class.forName("org.bukkit.profile.PlayerProfile");
                        sm.getClass().getMethod("setOwnerProfile",ppCls).invoke(sm,prof);
                        ok=true;
                    }catch(Throwable ignored){}
                    if(!ok)try{sm.setOwner(safeNick);}catch(Throwable ignored){}
                    sk.setItemMeta(sm);
                    adminHeadCache.put(id,sk);
                }
            }catch(Throwable ignored){}
        });
        return is;
    }
    private void openEconomyStatsHome(Player p){
        economyStatsGui.session(p.getUniqueId()).screen=EconomyStatsGui.Screen.HOME;
        Inventory inv=Bukkit.createInventory(null,27,EconomyStatsGui.TITLE_HOME);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        boolean sop=isSuperOp(p);
        inv.setItem(4,item(Material.BOOK,"\u00a7fEconom\u00eda y Stats","\u00a77Online: \u00a7f"+Bukkit.getOnlinePlayers().size()+" \u00a78| \u00a77Arenas: \u00a7f"+arenas.size(),sop?"\u00a7aAcceso: OP TOTAL":"\u00a7eAcceso: Solo lectura / Match"));
        inv.setItem(10,item(Material.COMPASS,"\u00a7bJugadores","\u00a77Ver tus stats y saldo actual"));
        inv.setItem(12,item(Material.GOLD_INGOT,"\u00a76Oro de Partida","\u00a77Temporal de la arena (BLITZ/Classic)"));
        inv.setItem(14,item(Material.EMERALD,"\u00a7aMonedas Globales","\u00a77Saldo persistente: \u00a7e"+(economyManager==null?0L:economyManager.balance(p.getUniqueId()))));
        inv.setItem(16,item(sop?Material.REDSTONE_BLOCK:Material.BARRIER,sop?"\u00a7cEditor Cr\u00edtico \u2699":"\u00a7cEditor Cr\u00edtico (Bloqueado)",sop?"\u00a77Solo OP TOTAL (con auditor\u00eda)":"\u00a7cRequiere OP TOTAL"));
        inv.setItem(18,item(Material.ARROW,"\u00a7e\u25c0 Volver"));
        inv.setItem(22,item(Material.PAPER,"\u00a7fEstado","\u00a77Auditor\u00eda: \u00a7eadmin-audit.log"));
        inv.setItem(26,item(Material.BARRIER,"\u00a7c\u2716 Cerrar"));
        p.openInventory(inv);
    }
    private void openEconomyCriticalOpScreen(Player p,UUID targetId,String targetName,EconomyStatsGui.StatField field){
        if(!isSuperOp(p)){p.closeInventory();msg(p,"\u00a7cSolo OP TOTAL puede abrir el Editor Cr\u00edtico.");return;}
        long cur=0L;
        if(field==EconomyStatsGui.StatField.WINS)cur=statsRepo.getOrCreate(targetId).wins;
        else if(field==EconomyStatsGui.StatField.KILLS)cur=statsRepo.getOrCreate(targetId).kills;
        else if(field==EconomyStatsGui.StatField.COINS)cur=economyManager==null?0L:economyManager.balance(targetId);
        economyStatsGui.startDraft(p.getUniqueId(),targetId,targetName,field,cur);
        renderEconomyCriticalOp(p);
    }
    private void renderEconomyCriticalOp(Player p){
        if(!isSuperOp(p)){p.closeInventory();return;}
        EconomyStatsGui.Session s=economyStatsGui.session(p.getUniqueId());
        Inventory inv=Bukkit.createInventory(null,36,EconomyStatsGui.TITLE_CRITICAL_OP);
        ItemStack pane=item(Studio.material("RED_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<36;i++)inv.setItem(i,pane);
        inv.setItem(4,item(Material.PAPER,"\u00a7f"+s.targetName,"\u00a77Campo: \u00a7e"+s.activeField.label,"\u00a77Se registra en \u00a7fadmin-audit.log"));
        inv.setItem(11,item(Material.GOLD_INGOT,(s.activeField==EconomyStatsGui.StatField.WINS?"\u00a7a\u2713 ":"\u00a7f")+"Victorias"));
        inv.setItem(13,item(Material.IRON_SWORD,(s.activeField==EconomyStatsGui.StatField.KILLS?"\u00a7a\u2713 ":"\u00a7f")+"Eliminaciones"));
        inv.setItem(15,item(Material.EMERALD,(s.activeField==EconomyStatsGui.StatField.COINS?"\u00a7a\u2713 ":"\u00a7f")+"Monedas"));
        inv.setItem(18,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c-100"));
        inv.setItem(19,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c-10"));
        inv.setItem(20,item(Studio.material("ORANGE_WOOL","WOOL"),"\u00a7e-1"));
        inv.setItem(22,item(Material.NETHER_STAR,"\u00a7f"+s.currentValue+" \u00a78\u2192 \u00a7a"+s.draftValue,"\u00a77Borrador sin guardar"));
        inv.setItem(24,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a+1"));
        inv.setItem(25,item(Studio.material("GREEN_WOOL","WOOL"),"\u00a7a+10"));
        inv.setItem(26,item(Studio.material("GREEN_WOOL","WOOL"),"\u00a72+100"));
        inv.setItem(27,item(Material.ARROW,"\u00a7e\u25c0 Volver"));
        inv.setItem(29,item(Material.TNT,"\u00a7cPoner en 0","\u00a77Solo prepara borrador"));
        inv.setItem(31,item(Material.EMERALD_BLOCK,"\u00a7a\u2714 Aplicar cambio","\u00a77Abre confirmaci\u00f3n obligatoria"));
        inv.setItem(33,item(Material.PAPER,"\u00a7eDescartar","\u00a77Restaurar valor actual"));
        inv.setItem(35,item(Material.BARRIER,"\u00a7c\u2716 Cerrar"));
        p.openInventory(inv);
    }
    private void applyEconomyCriticalChange(Player p){
        if(!isSuperOp(p)){p.closeInventory();return;}
        EconomyStatsGui.Session s=economyStatsGui.session(p.getUniqueId());
        if(s.targetId==null)return;
        long before=s.currentValue,after=EconomyStatsGui.clampStat(s.draftValue);
        if(s.activeField==EconomyStatsGui.StatField.WINS)statsRepo.getOrCreate(s.targetId).wins=(int)Math.min(Integer.MAX_VALUE,after);
        else if(s.activeField==EconomyStatsGui.StatField.KILLS)statsRepo.getOrCreate(s.targetId).kills=(int)Math.min(Integer.MAX_VALUE,after);
        else if(s.activeField==EconomyStatsGui.StatField.COINS&&economyManager!=null){economyManager.set(s.targetId,after);economyManager.save();}
        appendAdminAudit(p.getName(),s.targetName,s.targetId,s.activeField.name().toLowerCase(Locale.ROOT),before,after,"GUI");
        msg(p,"\u00a7a\u2713 "+s.targetName+" \u00b7 "+s.activeField.label+": \u00a7f"+before+" \u2192 \u00a7e"+after+" \u00a77(auditado).");
        openEconomyStatsHome(p);
    }
    private void openBedAdminRadiationScreen(Player p){
        bedAdminGui.open(p.getUniqueId(),BedAdminGui.Screen.RADIATION);
        Inventory inv=Bukkit.createInventory(null,27,BedAdminGui.Screen.RADIATION.rawTitle);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        boolean cOn=bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.CLASSIC);
        boolean bOn=bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.BLITZ);
        boolean fOn=bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.FRACTURE);
        inv.setItem(2,item(cOn?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),(cOn?"\u00a7a":"\u00a7c")+"CLASSIC Radiaci\u00f3n",cOn?"\u00a7aON \u2713":"\u00a7cOFF \u2717"));
        inv.setItem(4,item(bOn?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),(bOn?"\u00a7a":"\u00a7c")+"BLITZ Impuesto",bOn?"\u00a7aON \u2713":"\u00a7cOFF \u2717"));
        inv.setItem(6,item(fOn?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),(fOn?"\u00a7a":"\u00a7c")+"FRACTURE Corrupci\u00f3n",fOn?"\u00a7aON \u2713":"\u00a7cOFF \u2717"));
        int radBase=bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS);
        inv.setItem(BedAdminGui.SLOT_STEP_M10,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c-10 Radio"));
        inv.setItem(BedAdminGui.SLOT_STEP_M1,item(Studio.material("ORANGE_WOOL","WOOL"),"\u00a7e-1 Radio"));
        inv.setItem(BedAdminGui.SLOT_STEP_VALUE,item(Material.COMPASS,"\u00a7fRadio base: \u00a7e"+radBase,"\u00a77M\u00ednimo: \u00a7f"+bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_MIN_RADIUS),"\u00a77Techo +Y: \u00a7f"+bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_CEILING_OFFSET)));
        inv.setItem(BedAdminGui.SLOT_STEP_P1,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a+1 Radio"));
        inv.setItem(BedAdminGui.SLOT_STEP_P10,item(Studio.material("GREEN_WOOL","WOOL"),"\u00a72+10 Radio"));
        inv.setItem(BedAdminGui.SLOT_BACK,item(Material.ARROW,"\u00a7e\u25c0 Volver"));
        inv.setItem(BedAdminGui.SLOT_SAVE,item(Material.EMERALD,"\u00a7aGuardar config"+BedAdminGui.unsavedBadge(bedAdminGui.hasUnsavedChanges()),"\u00a77Persiste en config.yml"));
        inv.setItem(BedAdminGui.SLOT_SUB_CLOSE,item(Material.BARRIER,"\u00a7cCerrar"));
        p.openInventory(inv);
    }
    private void openBedAdminBlitzScreen(Player p){
        bedAdminGui.open(p.getUniqueId(),BedAdminGui.Screen.BLITZ);
        Inventory inv=Bukkit.createInventory(null,27,BedAdminGui.Screen.BLITZ.rawTitle);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        boolean mOn=bedAdminGui.isMillionaireEnabled();
        inv.setItem(3,item(mOn?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),(mOn?"\u00a7a":"\u00a7c")+"El Millonario",mOn?"\u00a7aON \u2713":"\u00a7cOFF \u2717"));
        inv.setItem(5,item(Material.GOLD_BLOCK,"\u00a76Pozo La Banca: \u00a7e"+blitzMillionaire.potGold()+"/"+blitzMillionaire.maxPotGold(),"\u00a77Clic para vaciar (confirmar)"));
        int stSec=bedAdminGui.getParam(BedAdminGui.NumericParam.MIL_START_SEC);
        inv.setItem(BedAdminGui.SLOT_STEP_M10,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c-10s Inicio"));
        inv.setItem(BedAdminGui.SLOT_STEP_M1,item(Studio.material("ORANGE_WOOL","WOOL"),"\u00a7e-1s Inicio"));
        inv.setItem(BedAdminGui.SLOT_STEP_VALUE,item(Material.GOLD_INGOT,"\u00a76Inicio: \u00a7e"+stSec+"s","\u00a77Ciclo: \u00a7f"+bedAdminGui.getParam(BedAdminGui.NumericParam.MIL_CYCLE_SEC)+"s"));
        inv.setItem(BedAdminGui.SLOT_STEP_P1,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a+1s Inicio"));
        inv.setItem(BedAdminGui.SLOT_STEP_P10,item(Studio.material("GREEN_WOOL","WOOL"),"\u00a72+10s Inicio"));
        inv.setItem(BedAdminGui.SLOT_BACK,item(Material.ARROW,"\u00a7e\u25c0 Volver"));
        inv.setItem(BedAdminGui.SLOT_SAVE,item(Material.EMERALD,"\u00a7aGuardar config"+BedAdminGui.unsavedBadge(bedAdminGui.hasUnsavedChanges()),"\u00a77Persiste en config.yml"));
        inv.setItem(BedAdminGui.SLOT_SUB_CLOSE,item(Material.BARRIER,"\u00a7cCerrar"));
        p.openInventory(inv);
    }
    private void openBedAdminConfirmScreen(Player p,BedAdminGui.DestructiveAction act,String targetArena){
        bedAdminGui.requestConfirm(p.getUniqueId(),act,targetArena);
        Inventory inv=Bukkit.createInventory(null,27,BedAdminGui.Screen.CONFIRM.rawTitle);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        inv.setItem(4,item(Material.PAPER,"\u00a7e"+act.label,targetArena==null?"\u00a77Acci\u00f3n global":"\u00a77Objetivo: \u00a7f"+targetArena));
        inv.setItem(BedAdminGui.SLOT_CONFIRM_YES,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a\u2714 Confirmar"));
        inv.setItem(BedAdminGui.SLOT_CONFIRM_NO,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c\u2716 Cancelar"));
        p.openInventory(inv);
    }
    private final Map<String,Long> lastMillionaireAnnounceMs=new HashMap<>();
    private void announceMillionaireCrowned(Arena a,Player pp,boolean isTest){
        if(a==null||pp==null)return;
        long nowMs=System.currentTimeMillis();
        Long prevAnn=lastMillionaireAnnounceMs.get(a.id);
        if(!isTest&&prevAnn!=null&&(nowMs-prevAnn)<2000L)return;
        lastMillionaireAnnounceMs.put(a.id,nowMs);
        effect(pp,"ABSORPTION","ABSORPTION",BlitzMillionaire.GRACE_SECONDS*20,0);
        int bounty=BlitzMillionaire.BASE_BOUNTY_GOLD;
        for(String ln:BlitzMillionaire.crownChatLines(pp.getName(),bounty)){
            broadcastRaw(a,ln+(isTest&&ln.contains("MILLONARIO")?" \u00a77(TEST)":""));
        }
        String sub=BlitzMillionaire.crownSubtitle(pp.getName(),bounty);
        for(Match.Member mm:a.match.members()){
            Player mp=Bukkit.getPlayer(mm.id);
            if(mp!=null&&mp.isOnline())MatchFeedback.title(mp,BlitzMillionaire.crownTitle(),sub);
        }
        msg(pp,"\u00a76\u2726 \u00a7eEscudo de Gracia ("+BlitzMillionaire.GRACE_SECONDS+"s) \u00a77y \u00a7fSeguro (\u2264 40% HP) activos.");
        String bbText=BlitzMillionaire.bossBarText(pp.getName(),bounty,BlitzMillionaire.CYCLE_SECONDS,blitzMillionaire.potGold());
        bossBarService.pushArenaAlert(a.id,bbText,1.0,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.EVENT,System.currentTimeMillis(),BlitzMillionaire.CYCLE_SECONDS*1000L);
    }
    private boolean hasInvisibility(Player p){
        if(p==null)return false;
        try{
            for(org.bukkit.potion.PotionEffect pe:p.getActivePotionEffects()){
                if(pe!=null&&pe.getType()!=null&&pe.getType().getName().contains("INVISIB"))return true;
            }
        }catch(Throwable ignored){}
        return false;
    }
    private void loadBedAdminConfig(){
        boolean rc=getConfig().getBoolean("radiation.classic-enabled",true);
        boolean rb=getConfig().getBoolean("radiation.blitz-enabled",true);
        boolean rf=getConfig().getBoolean("radiation.fracture-enabled",true);
        if(bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.CLASSIC)!=rc)bedAdminGui.toggleRadiation(RadialRadiation.Mode.CLASSIC);
        if(bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.BLITZ)!=rb)bedAdminGui.toggleRadiation(RadialRadiation.Mode.BLITZ);
        if(bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.FRACTURE)!=rf)bedAdminGui.toggleRadiation(RadialRadiation.Mode.FRACTURE);
        int baseRad=getConfig().getInt("radiation.base-radius",(int)RadialRadiation.DEFAULT_BASE_RADIUS);
        bedAdminGui.stepParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS,baseRad-bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS));
        boolean milOn=getConfig().getBoolean("millionaire.enabled",true);
        if(bedAdminGui.isMillionaireEnabled()!=milOn)bedAdminGui.toggleMillionaire();
        int milStart=getConfig().getInt("millionaire.start-seconds",BlitzMillionaire.START_DELAY_SEC);
        bedAdminGui.stepParam(BedAdminGui.NumericParam.MIL_START_SEC,milStart-bedAdminGui.getParam(BedAdminGui.NumericParam.MIL_START_SEC));
        bedAdminGui.markSaved();
    }
    private void openBedAdminFractureScreen(Player p){
        bedAdminGui.open(p.getUniqueId(),BedAdminGui.Screen.FRACTURE);
        Inventory inv=Bukkit.createInventory(null,27,BedAdminGui.Screen.FRACTURE.rawTitle);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        FractureEvents.EventType[] evs=FractureEvents.EventType.values();
        int[] slots={10,11,12,13,14,15,16};
        for(int i=0;i<evs.length&&i<slots.length;i++){
            inv.setItem(slots[i],item(Material.ENDER_PEARL,"\u00a7d"+evs[i].displayName,"\u00a77Clic para anunciar en sala"));
        }
        inv.setItem(BedAdminGui.SLOT_BACK,item(Material.ARROW,"\u00a7e\u25c0 Volver"));
        inv.setItem(BedAdminGui.SLOT_SUB_CLOSE,item(Material.BARRIER,"\u00a7cCerrar"));
        p.openInventory(inv);
    }
    private void saveBedAdminConfig(){
        getConfig().set("radiation.classic-enabled",bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.CLASSIC));
        getConfig().set("radiation.blitz-enabled",bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.BLITZ));
        getConfig().set("radiation.fracture-enabled",bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.FRACTURE));
        getConfig().set("radiation.base-radius",bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS));
        getConfig().set("millionaire.enabled",bedAdminGui.isMillionaireEnabled());
        getConfig().set("millionaire.start-seconds",bedAdminGui.getParam(BedAdminGui.NumericParam.MIL_START_SEC));
        saveConfig();
        bedAdminGui.markSaved();
    }
    private void openAdminMainPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,27,ADMIN_MAIN_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        boolean sop=isSuperOp(p);
        inv.setItem(10,item(Studio.material("PLAYER_HEAD","SKULL_ITEM"),"\u00a7e\u00a7lJugadores e Historial",
            "\u00a77Online: \u00a7a"+Bukkit.getOnlinePlayers().size()+" \u00a78| \u00a77Registrados: \u00a7f"+playerRegistry.totalCount(),
            "\u00a77Cabezas reales, saldos, stats y partidas",
            sop?"\u00a7eClic para abrir":"\u00a77Solo lectura (no OP Total)"));
        inv.setItem(12,item(Material.GOLD_INGOT,"\u00a76\u00a7lEconom\u00eda Global",
            "\u00a77Victoria: \u00a7e"+getConfig().getLong("economy.rewards.win",80L)+" \u00a78| \u00a77Baja: \u00a7e"+getConfig().getLong("economy.rewards.kill",10L),
            "\u00a77Cama: \u00a7e"+getConfig().getLong("economy.rewards.bed-break",40L)+" \u00a78| \u00a77Mult.: \u00a7bx"+economyMultiplier(),
            "\u00a7eClic para editar (+/-/digitar)"));
        inv.setItem(14,item(Material.NETHER_STAR,"\u00a7d\u00a7lCosm\u00e9ticos y Globos",
            "\u00a77Cat\u00e1logo: \u00a7f"+BalloonCatalog.all().size()+" globos \u00a78(inc. Tu Cabeza)",
            "\u00a77Precios digitables, toggle ON/OFF y preview",
            "\u00a7eClic para abrir"));
        inv.setItem(16,item(Studio.material("WRITABLE_BOOK","BOOK_AND_QUILL"),"\u00a7f\u00a7lLog de Auditor\u00eda",
            "\u00a77Historial visual de cambios admin",
            "\u00a77Filtros: Econom\u00eda, Jugadores, Cosm., Mapas",
            "\u00a7eClic para revisar"));
        inv.setItem(22,item(Material.COMPASS,"\u00a7a\u00a7lArenas y Editor",
            "\u00a77Arenas activas: \u00a7f"+arenas.size()+" \u00a78(1 clic -> /bed editor)",
            "\u00a77Incluye acceso a funciones, ubicaciones y BLITZ",
            "\u00a7eClic para abrir"));
        inv.setItem(26,item(Studio.material("BARRIER","REDSTONE_BLOCK"),"\u00a7cCerrar"));
        p.openInventory(inv);
    }
    private void openAdminPlayersPanel(Player p){
        boolean onlineOnly=adminPlayersOnlineOnly.getOrDefault(p.getUniqueId(),false);
        int pg=adminPlayersPage.getOrDefault(p.getUniqueId(),0);
        String query=adminPlayersQuery.getOrDefault(p.getUniqueId(),"");
        Set<UUID> onlineIds=new HashSet<>();
        for(Player op:Bukkit.getOnlinePlayers()){onlineIds.add(op.getUniqueId());playerRegistry.recordJoin(op.getUniqueId(),op.getName(),System.currentTimeMillis());}
        List<PlayerRegistry.PlayerEntry> list=playerRegistry.listSorted(onlineIds,onlineOnly,query);
        int totalP=AdminAuditLog.totalPages(list.size(),28);
        pg=Math.max(0,Math.min(totalP-1,pg));
        adminPlayersPage.put(p.getUniqueId(),pg);
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_PLAYERS_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        int from=pg*28,to=Math.min(list.size(),from+28);
        List<UUID> mapped=new ArrayList<>();
        long now=System.currentTimeMillis();
        for(int idx=from,si=0;idx<to&&si<CosmeticsManager.PAGED_SLOTS.length;idx++,si++){
            PlayerRegistry.PlayerEntry pe=list.get(idx);
            mapped.add(pe.uuid);
            boolean on=onlineIds.contains(pe.uuid);
            StatsRepository.Record rec=statsRepo.getOrCreate(pe.uuid);
            long coins=economyManager==null?0L:economyManager.balance(pe.uuid);
            ItemStack sk=cachedPlayerHead(pe.uuid,pe.nick);
            org.bukkit.inventory.meta.ItemMeta m=sk.getItemMeta();
            if(m!=null){
                m.setDisplayName((on?"\u00a7a":"\u00a77")+pe.nick+(on?" \u00a7a\u25cf":" \u00a78\u25cb"));
                m.setLore(Arrays.asList(
                    "\u00a77Estado: "+(on?"\u00a7aEn l\u00ednea":"\u00a77Desconectado \u00b7 "+PlayerRegistry.formatTimeAgo(pe.lastSeenMs,now)),
                    "\u00a76Monedas: \u00a7e"+coins,
                    "\u00a77Vic: \u00a7a"+rec.wins+" \u00a78| \u00a77Bajas: \u00a7b"+rec.kills+" \u00a78| \u00a77Camas: \u00a7d"+rec.bedsBroken,
                    "\u00a77\u00daltima: \u00a7f"+pe.lastArena+" \u00a78("+pe.lastMode+")",
                    "\u00a7eClic: gestionar jugador"
                ));
                sk.setItemMeta(m);
            }
            inv.setItem(CosmeticsManager.PAGED_SLOTS[si],sk);
        }
        adminPlayersSlots.put(p.getUniqueId(),mapped);
        if(pg>0)inv.setItem(45,item(Material.ARROW,"\u00a7e\u25c4 Anterior"));
        inv.setItem(47,item(onlineOnly?Studio.material("LIME_DYE","EMERALD"):Material.BOOK,
            "\u00a7eFiltro: "+(onlineOnly?"\u00a7aEn l\u00ednea":"\u00a7bTodos / Historial"),"\u00a77Clic para alternar"));
        inv.setItem(48,item(Material.COMPASS,"\u00a7bBuscar por nick",
            query.isEmpty()?"\u00a77Sin filtro":"\u00a7fActual: \u00a7e"+query,"\u00a77Clic izq.: digitar \u00b7 Clic der.: limpiar"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver"));
        if(pg+1<totalP)inv.setItem(53,item(Material.ARROW,"\u00a7eSiguiente \u25ba"));
        p.openInventory(inv);
    }
    private void openAdminPlayerProfile(Player p,UUID targetId){
        if(targetId==null){openAdminPlayersPanel(p);return;}
        adminSelectedPlayer.put(p.getUniqueId(),targetId);
        PlayerRegistry.PlayerEntry pe=playerRegistry.get(targetId);
        String nick=pe!=null?pe.nick:(Bukkit.getPlayer(targetId)!=null?Bukkit.getPlayer(targetId).getName():targetId.toString().substring(0,8));
        StatsRepository.Record rec=statsRepo.getOrCreate(targetId);
        long coins=economyManager==null?0L:economyManager.balance(targetId);
        boolean online=Bukkit.getPlayer(targetId)!=null;
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_PROFILE_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        ItemStack hd=cachedPlayerHead(targetId,nick);
        org.bukkit.inventory.meta.ItemMeta hm=hd.getItemMeta();
        if(hm!=null){
            hm.setDisplayName((online?"\u00a7a\u00a7l":"\u00a7f\u00a7l")+nick);
            hm.setLore(Arrays.asList(
                "\u00a78UUID: "+targetId,
                "\u00a76Monedas: \u00a7e"+coins,
                "\u00a77Victorias: \u00a7a"+rec.wins+" \u00a78| \u00a77Bajas: \u00a7b"+rec.kills+" \u00a78| \u00a77Camas: \u00a7d"+rec.bedsBroken,
                "\u00a77Globo activo: \u00a7e"+(cosmeticsManager!=null?CosmeticsManager.optionLabel(cosmeticsManager.get(targetId,CosmeticsManager.Category.BALLOON)):"-")
            ));
            hd.setItemMeta(hm);
        }
        inv.setItem(4,hd);
        inv.setItem(19,item(Material.GOLD_NUGGET,"\u00a7a+100 monedas"));
        inv.setItem(20,item(Material.GOLD_INGOT,"\u00a7a+500 monedas"));
        inv.setItem(21,item(Material.GOLD_BLOCK,"\u00a7a+1,000 monedas"));
        inv.setItem(22,item(Material.EMERALD,"\u00a7eDigitar saldo (+/-)","\u00a77Actual: \u00a76"+coins,"\u00a77Ej.: +2500, -300 o =5000"));
        inv.setItem(23,item(Studio.material("RED_DYE","REDSTONE"),"\u00a7c-100 monedas"));
        inv.setItem(24,item(Material.REDSTONE,"\u00a7c-500 monedas"));
        inv.setItem(25,item(Material.PAPER,"\u00a7bFijar saldo exacto","\u00a77Confirma si es \u2265 50,000"));
        inv.setItem(29,item(Material.DIAMOND,"\u00a7aVictorias: \u00a7f"+rec.wins,"\u00a77Clic izq.: +1 \u00b7 der.: -1 \u00b7 Shift: digitar"));
        inv.setItem(31,item(Material.IRON_SWORD,"\u00a7bBajas: \u00a7f"+rec.kills,"\u00a77Clic izq.: +1 \u00b7 der.: -1 \u00b7 Shift: digitar"));
        inv.setItem(33,item(Studio.material("RED_BED","BED"),"\u00a7dCamas rotas: \u00a7f"+rec.bedsBroken,"\u00a77Clic izq.: +1 \u00b7 der.: -1 \u00b7 Shift: digitar"));
        inv.setItem(38,item(Studio.material("LEAD","LEASH"),"\u00a7dGlobos del jugador","\u00a77Desbloquear, quitar o equipar"));
        inv.setItem(40,item(Material.BOOK,"\u00a77Historial de partidas","\u00a77\u00daltimas "+(pe==null?0:pe.history.size())+" partidas"));
        inv.setItem(42,item(Studio.material("WRITABLE_BOOK","BOOK_AND_QUILL"),"\u00a7fAuditor\u00eda de "+nick,"\u00a77Ver cambios admin sobre este jugador"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver a Jugadores"));
        p.openInventory(inv);
    }
    private void openAdminPlayerBalloons(Player p,UUID targetId){
        int pg=adminPlayerBalPage.getOrDefault(p.getUniqueId(),0);
        List<BalloonCatalog.BalloonDef> all=BalloonCatalog.all();
        int totalP=AdminAuditLog.totalPages(all.size(),28);
        pg=Math.max(0,Math.min(totalP-1,pg));
        adminPlayerBalPage.put(p.getUniqueId(),pg);
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_PLAYER_BAL_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        String active=cosmeticsManager!=null?cosmeticsManager.get(targetId,CosmeticsManager.Category.BALLOON):"NONE";
        int from=pg*28,to=Math.min(all.size(),from+28);
        List<String> mapped=new ArrayList<>();
        for(int idx=from,si=0;idx<to&&si<CosmeticsManager.PAGED_SLOTS.length;idx++,si++){
            BalloonCatalog.BalloonDef bd=all.get(idx);
            mapped.add(bd.id);
            boolean owned=cosmeticsManager!=null&&cosmeticsManager.isUnlocked(targetId,CosmeticsManager.Category.BALLOON,bd.id);
            boolean eq=bd.id.equalsIgnoreCase(active);
            ItemStack ic=CosmeticsManager.resolveBalloonItem(bd.id,0,null);
            if(ic==null)ic=new ItemStack(Studio.material("BARRIER","REDSTONE"),1);
            org.bukkit.inventory.meta.ItemMeta m=ic.getItemMeta();
            if(m!=null){
                m.setDisplayName(bd.rarity.color+bd.label+(eq?" \u00a7a\u2713":""));
                m.setLore(Arrays.asList(
                    "\u00a77Estado: "+(eq?"\u00a7aEquipado":(owned?"\u00a7bDesbloqueado":"\u00a7cBloqueado")),
                    "\u00a7eClic izq.: Desbloquear y equipar",
                    "\u00a7cClic der.: Quitar desbloqueo"
                ));
                ic.setItemMeta(m);
            }
            inv.setItem(CosmeticsManager.PAGED_SLOTS[si],ic);
        }
        adminPlayerBalSlots.put(p.getUniqueId(),mapped);
        if(pg>0)inv.setItem(45,item(Material.ARROW,"\u00a7e\u25c4 Anterior"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver al Perfil"));
        if(pg+1<totalP)inv.setItem(53,item(Material.ARROW,"\u00a7eSiguiente \u25ba"));
        p.openInventory(inv);
    }
    private void openAdminPlayerHistory(Player p,UUID targetId){
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_PLAYER_HIST_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        PlayerRegistry.PlayerEntry pe=playerRegistry.get(targetId);
        if(pe==null||pe.history.isEmpty()){
            inv.setItem(22,item(Material.PAPER,"\u00a77Sin partidas registradas a\u00fan."));
        }else{
            for(int i=0;i<pe.history.size()&&i<CosmeticsManager.PAGED_SLOTS.length;i++){
                PlayerRegistry.MatchLog ml=pe.history.get(i);
                boolean win=ml.result.toUpperCase(Locale.ROOT).contains("VIC");
                inv.setItem(CosmeticsManager.PAGED_SLOTS[i],item(win?Material.EMERALD:Material.PAPER,
                    (win?"\u00a7a":"\u00a77")+ml.result+" \u00a78\u00b7 \u00a7f"+ml.arena,
                    "\u00a77Fecha: \u00a7f"+ml.date,
                    "\u00a77Modo: \u00a7b"+ml.mode,
                    "\u00a76Monedas ganadas: \u00a7e+"+ml.coinsEarned));
            }
        }
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver al Perfil"));
        p.openInventory(inv);
    }
    private void openAdminEconomyGlobalPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_ECO_GLOBAL_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        String[] keys={"win","final-kill","bed-break","kill","participation","multiplier"};
        String[] labels={"Victoria","Baja Final","Cama Rota","Baja Normal","Participaci\u00f3n","Multiplicador Global"};
        Material[] mats={Material.GOLD_BLOCK,Material.DIAMOND_SWORD,Studio.material("RED_BED","BED"),Material.IRON_SWORD,Material.PAPER,Material.NETHER_STAR};
        int[] slots={10,12,14,16,28,30};
        for(int i=0;i<keys.length;i++){
            long val=keys[i].equals("multiplier")?(long)Math.round(economyMultiplier()):getConfig().getLong("economy.rewards."+keys[i],i==0?80L:i==1?25L:i==2?40L:i==3?10L:15L);
            inv.setItem(slots[i],item(mats[i],"\u00a7e\u00a7l"+labels[i],
                "\u00a77Actual: \u00a76"+(keys[i].equals("multiplier")?("x"+val):(val+" monedas")),
                "\u00a7aClic izq.: +5 \u00a78| \u00a7cClic der.: -5",
                "\u00a7bShift+clic: Digitar valor exacto"));
        }
        inv.setItem(32,item(Material.GOLD_INGOT,"\u00a76BLITZ Oro / Millonario",
            "\u00a77Pozo: \u00a76"+blitzMillionaire.potGold()+"/"+blitzMillionaire.maxPotGold(),
            "\u00a7eClic para abrir panel BLITZ"));
        inv.setItem(34,item(Studio.material("CLOCK","WATCH"),"\u00a7eAnti-farm (seg): \u00a7f"+getConfig().getInt("economy.anti-farm-seconds",10),
            "\u00a77Shift+clic: Digitar segundos (1-120)"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver a Admin"));
        p.openInventory(inv);
    }
    private void openAdminBalloonsCatalog(Player p){
        int pg=adminBalloonsPage.getOrDefault(p.getUniqueId(),0);
        List<BalloonCatalog.BalloonDef> all=BalloonCatalog.all();
        int totalP=AdminAuditLog.totalPages(all.size(),28);
        pg=Math.max(0,Math.min(totalP-1,pg));
        adminBalloonsPage.put(p.getUniqueId(),pg);
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_BALLOONS_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        int from=pg*28,to=Math.min(all.size(),from+28);
        List<String> mapped=new ArrayList<>();
        for(int idx=from,si=0;idx<to&&si<CosmeticsManager.PAGED_SLOTS.length;idx++,si++){
            BalloonCatalog.BalloonDef bd=all.get(idx);
            mapped.add(bd.id);
            long price=EconomyManager.priceOf(CosmeticsManager.Category.BALLOON,bd.id,getConfig(),cosmeticsManager!=null?cosmeticsManager.config():null);
            boolean on=cosmeticsManager==null||cosmeticsManager.isBalloonEnabled(bd.id);
            ItemStack ic=CosmeticsManager.resolveBalloonItem(bd.id,0,p.getName());
            if(ic==null)ic=new ItemStack(Studio.material("BARRIER","REDSTONE"),1);
            org.bukkit.inventory.meta.ItemMeta m=ic.getItemMeta();
            if(m!=null){
                m.setDisplayName(bd.rarity.color+bd.label+(on?"":" \u00a7c[OFF]"));
                m.setLore(Arrays.asList(
                    "\u00a77ID: \u00a7f"+bd.id+" \u00a78| "+bd.rarity.color+bd.rarity.label,
                    "\u00a77Precio: \u00a7e"+price+" monedas",
                    "\u00a77Activo: "+(on?"\u00a7aON":"\u00a7cOFF"),
                    "\u00a7bClic izq.: Digitar precio",
                    "\u00a7eClic der.: Toggle ON/OFF \u00b7 Shift+der.: Preview"
                ));
                ic.setItemMeta(m);
            }
            inv.setItem(CosmeticsManager.PAGED_SLOTS[si],ic);
        }
        adminBalloonsSlots.put(p.getUniqueId(),mapped);
        if(pg>0)inv.setItem(45,item(Material.ARROW,"\u00a7e\u25c4 Anterior"));
        inv.setItem(48,item(Material.LEVER,"\u00a7bToggles por Categor\u00eda","\u00a77Activar/desactivar categor\u00edas"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver a Admin"));
        if(pg+1<totalP)inv.setItem(53,item(Material.ARROW,"\u00a7eSiguiente \u25ba"));
        p.openInventory(inv);
    }
    private void openAdminAuditPanel(Player p){
        String cat=adminAuditCategory.getOrDefault(p.getUniqueId(),AdminAuditLog.CAT_ALL);
        String q=adminAuditQuery.getOrDefault(p.getUniqueId(),"");
        int pg=adminAuditPage.getOrDefault(p.getUniqueId(),0);
        List<AdminAuditLog.Entry> all=AdminAuditLog.readNewestFirst(new File(getDataFolder(),"admin-audit.log").toPath(),500);
        List<AdminAuditLog.Entry> flt=AdminAuditLog.filter(all,cat,q);
        int totalP=AdminAuditLog.totalPages(flt.size(),28);
        pg=Math.max(0,Math.min(totalP-1,pg));
        adminAuditPage.put(p.getUniqueId(),pg);
        List<AdminAuditLog.Entry> slice=AdminAuditLog.page(flt,pg,28);
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_AUDIT_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        for(int i=0;i<slice.size()&&i<CosmeticsManager.PAGED_SLOTS.length;i++){
            AdminAuditLog.Entry en=slice.get(i);
            Material mat=en.category.equals(AdminAuditLog.CAT_ECONOMY)?Material.GOLD_INGOT
                :(en.category.equals(AdminAuditLog.CAT_PLAYERS)?Studio.material("PLAYER_HEAD","SKULL_ITEM")
                :(en.category.equals(AdminAuditLog.CAT_COSMETICS)?Material.NETHER_STAR:Material.COMPASS));
            inv.setItem(CosmeticsManager.PAGED_SLOTS[i],item(mat,"\u00a7e"+en.action+" \u00a78\u00b7 \u00a7f"+en.target,
                "\u00a77Fecha: \u00a7f"+en.timestamp,
                "\u00a77Admin: \u00a7b"+en.admin+" \u00a78| \u00a77Cat.: \u00a7d"+AdminAuditLog.categoryLabel(en.category),
                "\u00a77Cambio: \u00a7a"+en.change));
        }
        if(pg>0)inv.setItem(45,item(Material.ARROW,"\u00a7e\u25c4 Anterior"));
        inv.setItem(47,item(Material.HOPPER,"\u00a7dFiltro: \u00a7f"+AdminAuditLog.categoryLabel(cat),"\u00a77Clic para cambiar categor\u00eda"));
        inv.setItem(48,item(Material.COMPASS,"\u00a7bBuscar objetivo",q.isEmpty()?"\u00a77Sin filtro":"\u00a7fActual: \u00a7e"+q,"\u00a77Clic para digitar"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver a Admin"));
        if(!q.isEmpty()||!AdminAuditLog.CAT_ALL.equals(cat))inv.setItem(50,item(Material.PAPER,"\u00a7cLimpiar filtros"));
        if(pg+1<totalP)inv.setItem(53,item(Material.ARROW,"\u00a7eSiguiente \u25ba"));
        p.openInventory(inv);
    }
    private void openAdminArenasEditorPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,54,ADMIN_ARENAS_ED_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<54;i++)inv.setItem(i,pane);
        List<String> mapped=new ArrayList<>();
        int si=0;
        for(Arena a:arenas.values()){
            if(si>=CosmeticsManager.PAGED_SLOTS.length)break;
            mapped.add(a.id);
            boolean pub=a.published;
            inv.setItem(CosmeticsManager.PAGED_SLOTS[si++],item(pub?Material.EMERALD_BLOCK:Material.REDSTONE_BLOCK,
                (pub?"\u00a7a":"\u00a7c")+a.id+" \u00a78("+a.mode.name()+")",
                "\u00a77Estado: \u00a7e"+a.match.state().name()+" \u00a78| \u00a77Eq.: \u00a7f"+a.spawn.length,
                "\u00a7eClic izq.: Abrir /bed editor "+a.id,
                "\u00a77Clic der.: Gestor avanzado"));
        }
        adminArenasEdSlots.put(p.getUniqueId(),mapped);
        inv.setItem(46,item(Material.LEVER,"\u00a7bFunciones","\u00a77Toggles globales ON/OFF"));
        inv.setItem(47,item(Material.ENDER_PEARL,"\u00a7aUbicaciones","\u00a77Lobby / Top 3D"));
        inv.setItem(48,item(Material.GOLD_INGOT,"\u00a76Rad. & Millonario","\u00a77Configurar BLITZ/Radiaci\u00f3n"));
        inv.setItem(49,item(Material.ARROW,"\u00a7eVolver a Admin"));
        inv.setItem(50,item(Material.NETHER_STAR,"\u00a76Recargar todo"));
        p.openInventory(inv);
    }
    private void startAdminPrompt(Player p,AdminPromptManager.PromptKind kind,String key,UUID targetId,String targetName,long cur,long min,long max,String label,String hint){
        p.closeInventory();
        adminPrompts.setPrompt(new AdminPromptManager.Prompt(p.getUniqueId(),kind,key,targetId,targetName,cur,min,max,System.currentTimeMillis()+AdminPromptManager.DEFAULT_TIMEOUT_MS,label));
        msg(p,"\u00a76\u270e \u00a7e"+label+" \u00a78(actual: \u00a7f"+cur+"\u00a78)");
        msg(p,"\u00a77"+hint+" \u00a78| Escribe \u00a7ccancelar \u00a78(30s).");
    }
    @EventHandler(priority=EventPriority.LOWEST) public void onAdminPromptChat(org.bukkit.event.player.AsyncPlayerChatEvent e){
        Player p=e.getPlayer();
        AdminPromptManager.Prompt pr=adminPrompts.getActive(p.getUniqueId(),System.currentTimeMillis());
        if(pr==null)return;
        e.setCancelled(true);
        adminPrompts.pop(p.getUniqueId(),System.currentTimeMillis());
        final String raw=e.getMessage();
        getServer().getScheduler().runTask(this,()->handleAdminPromptInput(p,pr,raw));
    }
    private void handleAdminPromptInput(Player p,AdminPromptManager.Prompt pr,String raw){
        if(!p.isOnline())return;
        if(AdminPromptManager.isCancelWord(raw)){
            msg(p,"\u00a77Acci\u00f3n cancelada.");
            reopenPromptReturnGui(p,pr);
            return;
        }
        if(pr.kind==AdminPromptManager.PromptKind.SEARCH_PLAYER){
            adminPlayersQuery.put(p.getUniqueId(),raw.trim());
            adminPlayersPage.put(p.getUniqueId(),0);
            openAdminPlayersPanel(p);
            return;
        }
        if(pr.kind==AdminPromptManager.PromptKind.SEARCH_AUDIT){
            adminAuditQuery.put(p.getUniqueId(),raw.trim());
            adminAuditPage.put(p.getUniqueId(),0);
            openAdminAuditPanel(p);
            return;
        }
        if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede modificar valores.");reopenPromptReturnGui(p,pr);return;}
        boolean allowDelta=pr.kind==AdminPromptManager.PromptKind.PLAYER_COINS_DELTA||pr.kind==AdminPromptManager.PromptKind.PLAYER_COINS_SET||pr.kind==AdminPromptManager.PromptKind.PLAYER_STAT_SET;
        boolean plainDelta=pr.kind==AdminPromptManager.PromptKind.PLAYER_COINS_DELTA;
        AdminPromptManager.ParseResult res=AdminPromptManager.parseAmount(raw,pr.currentValue,pr.minValue,pr.maxValue,allowDelta,plainDelta);
        if(!res.ok){
            msg(p,"\u00a7c\u2716 "+res.error);
            reopenPromptReturnGui(p,pr);
            return;
        }
        long after=res.value;
        if(pr.kind==AdminPromptManager.PromptKind.ECONOMY_PARAM){
            String path=pr.targetKey.equals("anti-farm-seconds")?"economy.anti-farm-seconds":(pr.targetKey.equals("multiplier")?"economy.multiplier":"economy.rewards."+pr.targetKey);
            getConfig().set(path,pr.targetKey.equals("multiplier")?(double)after:after);
            saveConfig();
            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_ECONOMY,"GLOBAL",pr.targetKey,String.valueOf(pr.currentValue),String.valueOf(after));
            msg(p,"\u00a7a\u2713 "+pr.label+": \u00a7f"+pr.currentValue+" \u2192 \u00a7e"+after);
            openAdminEconomyGlobalPanel(p);
            return;
        }
        if(pr.kind==AdminPromptManager.PromptKind.BALLOON_PRICE){
            if(cosmeticsManager!=null)cosmeticsManager.setBalloonPriceOverride(pr.targetKey,after);
            getConfig().set("economy.prices.balloon."+pr.targetKey.toLowerCase(Locale.ROOT),after);
            saveConfig();
            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_COSMETICS,pr.targetKey,"PRICE",String.valueOf(pr.currentValue),String.valueOf(after));
            msg(p,"\u00a7a\u2713 Precio de \u00a7e"+pr.targetName+"\u00a7a: \u00a7f"+pr.currentValue+" \u2192 \u00a7e"+after);
            openAdminBalloonsCatalog(p);
            return;
        }
        if((pr.kind==AdminPromptManager.PromptKind.PLAYER_COINS_DELTA||pr.kind==AdminPromptManager.PromptKind.PLAYER_COINS_SET)&&pr.targetUuid!=null){
            if(AdminPromptManager.needsHighValueConfirm(pr.currentValue,after)){
                adminPendingHigh.put(p.getUniqueId(),new Object[]{pr.targetUuid,pr.targetName,pr.currentValue,after});
                Inventory inv=Bukkit.createInventory(null,27,ADMIN_HIGH_CONF_TITLE);
                ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
                for(int i=0;i<27;i++)inv.setItem(i,pane);
                inv.setItem(11,item(Material.EMERALD_BLOCK,"\u00a7a\u2714 Confirmar ajuste alto",
                    "\u00a77Jugador: \u00a7f"+pr.targetName,"\u00a77Cambio: \u00a7e"+pr.currentValue+" \u2192 "+after));
                inv.setItem(15,item(Material.REDSTONE_BLOCK,"\u00a7c\u2716 Cancelar"));
                p.openInventory(inv);
                return;
            }
            if(economyManager!=null)economyManager.set(pr.targetUuid,after);
            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_ECONOMY,pr.targetName,"COINS_CHAT",String.valueOf(pr.currentValue),String.valueOf(after));
            msg(p,"\u00a7a\u2713 "+pr.targetName+" \u00b7 Monedas: \u00a7f"+pr.currentValue+" \u2192 \u00a7e"+after);
            openAdminPlayerProfile(p,pr.targetUuid);
            return;
        }
        if(pr.kind==AdminPromptManager.PromptKind.PLAYER_STAT_SET&&pr.targetUuid!=null){
            StatsRepository.Record rec=statsRepo.getOrCreate(pr.targetUuid);
            int iv=(int)Math.min(Integer.MAX_VALUE,after);
            if("wins".equals(pr.targetKey))rec.wins=iv;
            else if("kills".equals(pr.targetKey))rec.kills=iv;
            else if("beds".equals(pr.targetKey))rec.bedsBroken=iv;
            saveStatsAsync(pr.targetUuid);
            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_PLAYERS,pr.targetName,pr.targetKey.toUpperCase(Locale.ROOT),String.valueOf(pr.currentValue),String.valueOf(iv));
            msg(p,"\u00a7a\u2713 "+pr.targetName+" \u00b7 "+pr.label+": \u00a7f"+pr.currentValue+" \u2192 \u00a7e"+iv);
            openAdminPlayerProfile(p,pr.targetUuid);
        }
    }
    private void reopenPromptReturnGui(Player p,AdminPromptManager.Prompt pr){
        if(pr.kind==AdminPromptManager.PromptKind.ECONOMY_PARAM)openAdminEconomyGlobalPanel(p);
        else if(pr.kind==AdminPromptManager.PromptKind.BALLOON_PRICE)openAdminBalloonsCatalog(p);
        else if(pr.kind==AdminPromptManager.PromptKind.SEARCH_PLAYER)openAdminPlayersPanel(p);
        else if(pr.kind==AdminPromptManager.PromptKind.SEARCH_AUDIT)openAdminAuditPanel(p);
        else if(pr.targetUuid!=null)openAdminPlayerProfile(p,pr.targetUuid);
        else openAdminMainPanel(p);
    }
    private void openAdminFeaturesPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,27,ADMIN_FEAT_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        String[] keys={"features.party-item-in-hub","features.party-item-in-lobby","features.cosmetics-enabled","features.island-balloons-enabled","features.top-3d-enabled","features.announcements-enabled"};
        String[] labels={"Party en Hub","Party en Lobby BedWars","Cosm\u00e9ticos","Globos de Isla","Top 3D","Anuncios autom\u00e1ticos"};
        int[] slots={10,11,12,14,15,16};
        for(int i=0;i<keys.length;i++){
            boolean on=getConfig().getBoolean(keys[i],i!=0);
            inv.setItem(slots[i],item(on?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),
                (on?"\u00a7a":"\u00a7c")+labels[i],on?"\u00a7aON \u2713":"\u00a7cOFF \u2717","\u00a77Clic para alternar"));
        }
        inv.setItem(22,item(Material.ARROW,"\u00a7eVolver"));
        p.openInventory(inv);
    }
    private void openAdminCosmeticsPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,27,ADMIN_COS_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        String[] keys={"cosmetics.victory-effects","cosmetics.kill-effects","cosmetics.bed-break-effects","cosmetics.projectile-trails","cosmetics.final-kill-sounds","cosmetics.npc-skins","cosmetics.island-balloons"};
        String[] labels={"Victoria","Kill","Romper Cama","Flechas","Sonido Final","NPC Tienda/Mejoras","Globos de Isla"};
        int[] slots={10,11,12,13,14,15,16};
        for(int i=0;i<keys.length;i++){
            boolean on=getConfig().getBoolean(keys[i],true);
            inv.setItem(slots[i],item(on?Studio.material("LIME_DYE","EMERALD"):Studio.material("GRAY_DYE","REDSTONE"),
                (on?"\u00a7a":"\u00a7c")+labels[i],on?"\u00a7aON \u2713":"\u00a7cOFF \u2717","\u00a77Clic para alternar"));
        }
        inv.setItem(22,item(Material.ARROW,"\u00a7eVolver"));
        p.openInventory(inv);
    }
    private void openAdminLocationsPanel(Player p){
        Inventory inv=Bukkit.createInventory(null,27,ADMIN_LOC_TITLE);
        ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
        for(int i=0;i<27;i++)inv.setItem(i,pane);
        inv.setItem(11,item(Material.GOLD_BLOCK,"\u00a7eFijar Top 3D (/bed settop)","\u00a77Coloca el arco donde est\u00e1s parado"));
        inv.setItem(15,item(Studio.material("RED_BED","BED"),"\u00a7eFijar Lobby BedWars (/bed setlobby)","\u00a77Guarda el spawn del lobby aqu\u00ed"));
        inv.setItem(22,item(Material.ARROW,"\u00a7eVolver"));
        p.openInventory(inv);
    }
    private void handleAdminCommand(CommandSender s,String[] args)throws IOException{
        if(args.length<2){
            if(s instanceof Player)openAdminMainPanel((Player)s);
            else msg(s,"Uso: /bed admin <list|info|toggle|enable|disable|drain|rename|mode|category|clone|import|delete|reload|gui>");
            return;
        }
        String action=args[1].toLowerCase(Locale.ROOT);
        String who=s.getName();
        if(action.equals("help")||action.equals("ayuda")){
            msg(s,"\u00a76=== /bed admin ===");
            msg(s,"\u00a7e/bed admin \u00a77- Hub visual (Jugadores, Econom\u00eda, Globos, Log, Arenas)");
            msg(s,"\u00a7e/bed editor <arena> \u00a77- Editor in-game (NPCs, gens, Undo/Redo)");
            msg(s,"\u00a7e/bed admin list \u00a77- Lista r\u00e1pida de arenas");
            msg(s,"\u00a7e/bed opstats <ver|dar|quitar|fijar> ... \u00a77- Ajuste r\u00e1pido OP Total");
            msg(s,"\u00a7e/bed admin reload \u00a77- Recargar configuraci\u00f3n");
            return;
        }
        if(action.equals("gui")){
            if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
            int page=args.length>=3?Math.max(0,Integer.parseInt(args[2])):0;
            String filter=args.length>=4?args[3].toUpperCase(Locale.ROOT):"ALL";
            openAdminGui((Player)s,page,filter);
            return;
        }
        if(action.equals("list")){
            msg(s,"\u00a76=== ARENAS ("+arenas.size()+") ===");
            for(Arena a:arenas.values()){
                String st=AdminArenaManager.stateLabel(a.published,drainingArenas.contains(a.id.toLowerCase(Locale.ROOT)));
                String dn=a.displayName!=null?a.displayName:a.id;
                String cat=AdminArenaManager.categoryOf(a.capacity);
                boolean loaded=a.world!=null&&Bukkit.getWorld(a.world.getName())!=null;
                msg(s,"\u00a77- \u00a7f"+a.id+" \u00a78| \u00a7r"+dn+" \u00a78| \u00a7b"+a.mode.name()+" \u00a78| \u00a7e"+cat+" \u00a78| "+(st.equals("ON")?"\u00a7aON":(st.equals("DRAIN")?"\u00a76DRAIN":"\u00a7cOFF"))+" \u00a78| \u00a7f"+a.match.members().size()+" jug \u00a78| "+(loaded?"\u00a7aCargado":"\u00a77Descargado"));
            }
            return;
        }
        if(action.equals("setnpc")){
            if(!(s instanceof Player))throw new IllegalArgumentException("Solo jugadores");
            if(args.length<3)throw new IllegalArgumentException("Uso: /bed admin setnpc <CLASSIC|BLITZ|FRACTURE>");
            Match.Mode mm=AdminArenaManager.parseMode(args[2]);
            if(mm==null)throw new IllegalArgumentException("Modo inv\u00e1lido: CLASSIC | BLITZ | FRACTURE");
            if(lobbyModeNpcManager!=null)lobbyModeNpcManager.setNpcLocation(mm,((Player)s).getLocation(),arenas.values());
            msg(s,"\u00a7a\u2713 NPC de \u00a7e"+mm.name()+"\u00a7a guardado en tu ubicaci\u00f3n.");
            return;
        }
        if(action.equals("coins")){
            if(args.length<5)throw new IllegalArgumentException("Uso: /bed admin coins <give|set|take> <jugador> <cantidad>");
            String op=args[2].toLowerCase(Locale.ROOT);
            Player tgt=Bukkit.getPlayerExact(args[3]);
            UUID tid=tgt!=null?tgt.getUniqueId():Bukkit.getOfflinePlayer(args[3]).getUniqueId();
            long amt=Math.max(0L,Long.parseLong(args[4]));
            if(economyManager!=null){
                if(op.equals("give")){long nw=economyManager.give(tid,amt);msg(s,"\u00a7a\u2713 +"+amt+" monedas a \u00a7f"+args[3]+"\u00a7a (saldo: \u00a7e"+nw+"\u00a7a).");}
                else if(op.equals("set")){economyManager.set(tid,amt);msg(s,"\u00a7a\u2713 Saldo de \u00a7f"+args[3]+"\u00a7a \u2192 \u00a7e"+amt);}
                else if(op.equals("take")){boolean ok=economyManager.take(tid,amt);msg(s,ok?"\u00a7a\u2713 -"+amt+" monedas a \u00a7f"+args[3]:"\u00a7cSaldo insuficiente.");}
                else throw new IllegalArgumentException("Uso: /bed admin coins <give|set|take> <jugador> <cantidad>");
            }
            return;
        }
        if(action.equals("reload")){
            CommandSurface.ReloadResult rr=reloadAllConfigsAtomic();
            AdminArenaManager.appendAudit(getDataFolder(),who,"RELOAD","-",rr.format());
            msg(s,rr.format());
            return;
        }
        if(args.length<3)throw new IllegalArgumentException("Uso: /bed admin "+action+" <id> ...");
        String id=args[2].toLowerCase(Locale.ROOT);
        if(action.equals("info")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            sendAdminArenaInfo(s,a);
            return;
        }
        if(action.equals("toggle")||action.equals("enable")||action.equals("disable")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            if(action.equals("enable"))a.published=true;
            else if(action.equals("disable"))a.published=false;
            else a.published=!a.published;
            if(a.published)drainingArenas.remove(id);
            a.save();
            AdminArenaManager.appendAudit(getDataFolder(),who,action.toUpperCase(Locale.ROOT),a.id,a.published?"ON":"OFF");
            msg(s,"\u00a7a\u2713 Arena \u00a7f"+a.id+"\u00a7a \u2192 \u00a7e"+(a.published?"ON":"OFF"));
            return;
        }
        if(action.equals("drain")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            if(drainingArenas.contains(id)){
                drainingArenas.remove(id);
                AdminArenaManager.appendAudit(getDataFolder(),who,"DRAIN_OFF",a.id,"cancelled");
                msg(s,"\u00a7a\u2713 Drain desactivado en \u00a7f"+a.id);
            }else if(a.match.members().isEmpty()){
                a.published=false;a.save();
                AdminArenaManager.appendAudit(getDataFolder(),who,"DRAIN_OFF",a.id,"empty->OFF");
                msg(s,"\u00a76\u2713 \u00a7f"+a.id+"\u00a76 sin jugadores; pasada a \u00a7cOFF\u00a76.");
            }else{
                drainingArenas.add(id);
                AdminArenaManager.appendAudit(getDataFolder(),who,"DRAIN_ON",a.id,"players="+a.match.members().size());
                msg(s,"\u00a76\u2713 \u00a7f"+a.id+"\u00a76 en modo \u00a7eDRAIN\u00a76 (se apagar\u00e1 al terminar la partida).");
            }
            return;
        }
        if(action.equals("rename")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            if(args.length<4)throw new IllegalArgumentException("Uso: /bed admin rename <id> <nuevoNombre...>");
            String raw=String.join(" ",Arrays.copyOfRange(args,3,args.length));
            a.displayName=ChatColor.translateAlternateColorCodes('&',raw);
            a.save();
            AdminArenaManager.appendAudit(getDataFolder(),who,"RENAME",a.id,raw);
            msg(s,"\u00a7a\u2713 Renombrada \u00a7f"+a.id+"\u00a7a \u2192 \u00a7r"+a.displayName);
            return;
        }
        if(action.equals("mode")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            if(args.length<4)throw new IllegalArgumentException("Uso: /bed admin mode <id> <CLASSIC|BLITZ|FRACTURE>");
            Match.Mode nm=AdminArenaManager.parseMode(args[3]);
            if(nm==null)throw new IllegalArgumentException("Modo inv\u00e1lido: CLASSIC | BLITZ | FRACTURE");
            a.mode=nm;a.save();
            AdminArenaManager.appendAudit(getDataFolder(),who,"MODE",a.id,nm.name());
            msg(s,"\u00a7a\u2713 Modo de \u00a7f"+a.id+"\u00a7a \u2192 \u00a7e"+nm.name());
            return;
        }
        if(action.equals("category")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            if(args.length<4)throw new IllegalArgumentException("Uso: /bed admin category <id> <SOLO|DUOS|SQUADS>");
            int cap=AdminArenaManager.capacityFor(args[3]);
            if(cap<0)throw new IllegalArgumentException("Categor\u00eda inv\u00e1lida: SOLO | DUOS | SQUADS");
            a.capacity=cap;a.save();
            AdminArenaManager.appendAudit(getDataFolder(),who,"CATEGORY",a.id,AdminArenaManager.categoryOf(cap));
            msg(s,"\u00a7a\u2713 Categor\u00eda de \u00a7f"+a.id+"\u00a7a \u2192 \u00a7e"+AdminArenaManager.categoryOf(cap));
            return;
        }
        if(action.equals("clone")){
            Arena src=arenas.get(id);if(src==null)throw new IllegalArgumentException("Arena origen no encontrada: "+id);
            if(args.length<4)throw new IllegalArgumentException("Uso: /bed admin clone <origen> <nuevoId> [nombre...]");
            String dstId=args[3].toLowerCase(Locale.ROOT);
            if(arenas.containsKey(dstId))throw new IllegalArgumentException("Ya existe arena: "+dstId);
            String newName=args.length>=5?ChatColor.translateAlternateColorCodes('&',String.join(" ",Arrays.copyOfRange(args,4,args.length))):src.displayName;
            File srcYml=src.file;
            File dstYml=new File(srcYml.getParentFile(),dstId+".yml");
            File srcWorldDir=new File(Bukkit.getWorldContainer(),"rx_"+src.id);
            File dstWorldDir=new File(Bukkit.getWorldContainer(),"rx_"+dstId);
            msg(s,"\u00a7eClonando \u00a7f"+src.id+"\u00a7e \u2192 \u00a7f"+dstId+"\u00a7e en segundo plano...");
            getServer().getScheduler().runTaskAsynchronously(this,()->{
                try{
                    if(srcWorldDir.isDirectory())copyDirectory(srcWorldDir,dstWorldDir);
                    org.bukkit.configuration.file.YamlConfiguration y=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(srcYml);
                    y.set("published",false);
                    if(newName!=null&&!newName.trim().isEmpty())y.set("display-name",newName);
                    y.save(dstYml);
                    AdminArenaManager.appendAudit(getDataFolder(),who,"CLONE",dstId,"from="+src.id+" (OFF)");
                    getServer().getScheduler().runTask(this,()->msg(s,"\u00a7a\u2713 Clonado listo: \u00a7f"+dstId+"\u00a7a (en \u00a7cOFF\u00a7a). Usa \u00a7e/bed admin reload\u00a7a para cargarlo."));
                }catch(Exception ex){
                    getServer().getScheduler().runTask(this,()->msg(s,"\u00a7cError clonando "+dstId+": "+ex.getMessage()));
                }
            });
            return;
        }
        if(action.equals("import")){
            if(args.length<4)throw new IllegalArgumentException("Uso: /bed admin import <carpetaMundo> <id> [modo] [categoria]");
            String folder=args[2];
            String newId=args[3].toLowerCase(Locale.ROOT);
            File wDir=new File(Bukkit.getWorldContainer(),folder);
            if(!wDir.isDirectory())throw new IllegalArgumentException("Carpeta de mundo no encontrada: "+folder);
            Match.Mode m=args.length>=5?AdminArenaManager.parseMode(args[4]):Match.Mode.CLASSIC;
            if(m==null)m=Match.Mode.CLASSIC;
            int cap=args.length>=6?AdminArenaManager.capacityFor(args[5]):2;
            if(cap<0)cap=2;
            File ymlFile=new File(new File(getDataFolder(),"arenas"),newId+".yml");
            if(ymlFile.exists())throw new IllegalArgumentException("Ya existe arenas/"+newId+".yml");
            org.bukkit.configuration.file.YamlConfiguration y=new org.bukkit.configuration.file.YamlConfiguration();
            y.set("schema",1);y.set("teams",4);y.set("capacity",cap);y.set("radius",80);y.set("floor",38);
            y.set("mode",m.name());y.set("published",false);y.set("world-folder",folder);
            y.save(ymlFile);
            AdminArenaManager.appendAudit(getDataFolder(),who,"IMPORT",newId,"folder="+folder+" mode="+m.name()+" cap="+cap);
            msg(s,"\u00a7a\u2713 Importada \u00a7f"+newId+"\u00a7a desde \u00a7e"+folder+"\u00a7a (en \u00a7cOFF\u00a7a).");
            return;
        }
        if(action.equals("delete")){
            Arena a=arenas.get(id);if(a==null)throw new IllegalArgumentException("Arena no encontrada: "+id);
            boolean confirmed=args.length>=4&&args[3].equalsIgnoreCase("confirm")&&adminArenaManager.confirmDelete(who,id,System.currentTimeMillis());
            if(!confirmed){
                adminArenaManager.requestDelete(who,id,System.currentTimeMillis());
                msg(s,"\u00a7e\u26a0 Confirma en 15s con: \u00a7c/bed admin delete "+id+" confirm");
                return;
            }
            for(Player pl:new ArrayList<>(Bukkit.getOnlinePlayers())){
                if(arena(pl)==a||(a.world!=null&&pl.getWorld()==a.world)){
                    sendToBedWarsLobby(pl);
                }
            }
            World w=a.world;
            File wFolder=w!=null?w.getWorldFolder():new File(Bukkit.getWorldContainer(),"rx_"+a.id);
            if(w!=null){worlds.remove(w);Bukkit.unloadWorld(w,false);}
            arenas.remove(id);drainingArenas.remove(id);
            if(a.file!=null&&a.file.exists())a.file.delete();
            String ts=new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date());
            File backupDir=new File(new File(new File(getDataFolder(),"backups"),"deleted_arenas"),a.id+"_"+ts);
            AdminArenaManager.appendAudit(getDataFolder(),who,"DELETE",a.id,"backup="+backupDir.getName());
            msg(s,"\u00a7a\u2713 Arena \u00a7f"+a.id+"\u00a7a retirada. Respaldando carpeta en segundo plano...");
            getServer().getScheduler().runTaskAsynchronously(this,()->{
                if(!wFolder.exists())return;
                backupDir.getParentFile().mkdirs();
                for(int i=0;i<3;i++){
                    if(wFolder.renameTo(backupDir))return;
                    try{Thread.sleep(600L);}catch(InterruptedException ignored){}
                }
                getLogger().warning("[Admin] No se pudo mover "+wFolder.getName()+" (lock en Windows); quedó respaldado en disco.");
            });
            return;
        }
        throw new IllegalArgumentException("Subcomando admin desconocido: "+action);
    }
    private void sendAdminArenaInfo(CommandSender s,Arena a){
        String st=AdminArenaManager.stateLabel(a.published,drainingArenas.contains(a.id.toLowerCase(Locale.ROOT)));
        File wDir=a.world!=null?a.world.getWorldFolder():new File(Bukkit.getWorldContainer(),"rx_"+a.id);
        double mb=AdminArenaManager.folderSizeBytes(wDir)/(1024.0*1024.0);
        msg(s,"\u00a76=== INFO: \u00a7f"+a.id+"\u00a76 ===");
        msg(s,"\u00a77Nombre: \u00a7r"+(a.displayName!=null?a.displayName:a.id)+" \u00a78| \u00a77Estado: \u00a7e"+st);
        msg(s,"\u00a77Modo: \u00a7b"+a.mode.name()+" \u00a78| \u00a77Categor\u00eda: \u00a7e"+AdminArenaManager.categoryOf(a.capacity)+" \u00a78| \u00a77Jugadores: \u00a7f"+a.match.members().size());
        msg(s,"\u00a77Mundo en disco: \u00a7f"+(wDir.exists()?String.format(Locale.ROOT,"%.2f MB",mb):"No existe"));
    }
    private void openAdminGui(Player p,int page,String filter){
        String flt=filter==null?"ALL":filter.toUpperCase(Locale.ROOT);
        List<Arena> list=new ArrayList<>();
        for(Arena a:arenas.values()){
            if("ALL".equals(flt)||a.mode.name().equalsIgnoreCase(flt))list.add(a);
        }
        int perPage=45;
        int maxPage=Math.max(0,(list.size()-1)/perPage);
        int pg=Math.max(0,Math.min(page,maxPage));
        adminGuiPage.put(p.getUniqueId(),pg);
        adminGuiFilter.put(p.getUniqueId(),flt);
        List<String> slotMap=new ArrayList<>(Collections.nCopies(45,null));
        org.bukkit.inventory.Inventory inv=Bukkit.createInventory(null,54,"\u00a76EMY Admin - Mapas \u00a78("+flt+")");
        int start=pg*perPage;
        for(int i=0;i<perPage&&start+i<list.size();i++){
            Arena a=list.get(start+i);
            String st=AdminArenaManager.stateLabel(a.published,drainingArenas.contains(a.id.toLowerCase(Locale.ROOT)));
            Material mat=st.equals("ON")?Studio.material("LIME_WOOL","WOOL"):(st.equals("DRAIN")?Studio.material("ORANGE_WOOL","WOOL"):Studio.material("RED_WOOL","WOOL"));
            String cat=AdminArenaManager.categoryOf(a.capacity);
            ItemStack it=item(mat,(st.equals("ON")?"\u00a7a":"\u00a7c")+"\u00a7l"+a.id,
                "\u00a77Nombre: \u00a7r"+(a.displayName!=null?a.displayName:a.id),
                "\u00a77Modo: \u00a7b"+a.mode.name()+" \u00a78| \u00a77Cat: \u00a7e"+cat,
                "\u00a77Estado: \u00a7f"+st+" \u00a78| \u00a77Jug: \u00a7f"+a.match.members().size(),
                "\u00a78-----------------------",
                "\u00a7eClic izq: \u00a7fON/OFF",
                "\u00a7eClic der: \u00a7fRotar categor\u00eda",
                "\u00a7eShift+Der: \u00a7fRotar modo",
                "\u00a7eQ/Medio: \u00a7fInfo en chat");
            inv.setItem(i,it);
            slotMap.set(i,a.id);
        }
        adminGuiSlots.put(p.getUniqueId(),slotMap);
        if(pg>0)inv.setItem(45,item(Material.ARROW,"\u00a7eAnterior"));
        inv.setItem(49,item(Material.HOPPER,"\u00a7bFiltro: \u00a7f"+flt,"\u00a77Clic para cambiar"));
        if(pg<maxPage)inv.setItem(53,item(Material.ARROW,"\u00a7eSiguiente"));
        p.openInventory(inv);
    }
    private static void copyDirectory(File src,File dst)throws IOException{
        if(src.isDirectory()){
            if(!dst.exists())dst.mkdirs();
            String[] kids=src.list();
            if(kids!=null)for(String k:kids){
                if("session.lock".equalsIgnoreCase(k)||"uid.dat".equalsIgnoreCase(k))continue;
                copyDirectory(new File(src,k),new File(dst,k));
            }
        }else{
            java.nio.file.Files.copy(src.toPath(),dst.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }
    private void openHubUserOptionsMenu(Player p){
        org.bukkit.inventory.Inventory inv=Bukkit.createInventory(null,27,"\u00a7aEMY \u00a78- \u00a7fOpciones de usuario");
        ItemStack prem=item(Material.GOLD_INGOT,"\u00a76Opciones de cuenta (Premium)","\u00a77Activa/Desactiva el modo premium","\u00a77para evitar hacer /login.","\u00a7eSolo para cuentas originales.");
        boolean musicOn=!hubMusicOff.contains(p.getUniqueId());
        ItemStack music=item(Studio.material("MUSIC_DISC_CHIRP","GOLD_RECORD"),
            musicOn?"\u00a7bM\u00fasica navide\u00f1a: ON":"\u00a77M\u00fasica navide\u00f1a: OFF","\u00a77Clic para alternar");
        boolean hidden=hubHiddenPlayers.contains(p.getUniqueId());
        ItemStack vis=item(hidden?Studio.material("GRAY_DYE","INK_SACK"):Studio.material("ENDER_EYE","EYE_OF_ENDER"),
            hidden?"\u00a77Jugadores: Ocultos":"\u00a7aJugadores: Visibles","\u00a77Clic para alternar");
        inv.setItem(11,prem);
        inv.setItem(13,music);
        inv.setItem(15,vis);
        p.openInventory(inv);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void hubInteract(org.bukkit.event.player.PlayerInteractEvent e){
        Player p=e.getPlayer();
        if(p.getWorld()==null)return;
        String wn=p.getWorld().getName();
        boolean isHub=isHubWorldName(wn);
        boolean isBwLobby=isBedWarsLobbyName(wn)&&arena(p)==null;
        if(!isHub&&!isBwLobby)return;
        if(e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_AIR&&e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)return;
        ItemStack it=e.getItem();
        if(it==null)return;
        String name=it.hasItemMeta()&&it.getItemMeta().hasDisplayName()?it.getItemMeta().getDisplayName():"";
        if(name.contains("Fiesta")||it.getType()==Studio.material("CAKE","CAKE")){
            e.setCancelled(true);
            if(partyManager!=null)partyManager.openGui(p);
            return;
        }
        if(isBwLobby&&name.contains("Cosm\u00e9ticos")){
            e.setCancelled(true);
            if(cosmeticsManager!=null)cosmeticsManager.openMainGui(p,economyManager);
            return;
        }
        if(isBwLobby&&name.contains("Volver al Hub")){
            e.setCancelled(true);
            p.performCommand("hub");
            return;
        }
        if(!isHub)return;
        if(name.contains("Selector de Modalidades")){
            e.setCancelled(true);
            openHubModalitiesMenu(p);
        }else if(name.contains("Opciones de usuario")){
            e.setCancelled(true);
            openHubUserOptionsMenu(p);
        }else if(name.contains("Cambiar contrase")){
            e.setCancelled(true);
            msg(p,"\u00a7fUsa \u00a7a/changepassword <actual> <nueva> \u00a7fpara cambiar tu contrase\u00f1a.");
        }else if(name.contains("Efectos / Nieve")){
            e.setCancelled(true);
            if(hubSnowOff.contains(p.getUniqueId()))hubSnowOff.remove(p.getUniqueId());
            else hubSnowOff.add(p.getUniqueId());
            giveHubHotbar(p);
        }else if(name.contains("Fiesta")){
            e.setCancelled(true);
            if(partyManager!=null)partyManager.openGui(p);
        }
    }
    @EventHandler public void hubMenuClick(org.bukkit.event.inventory.InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player))return;
        Player p=(Player)e.getWhoClicked();
        String title=e.getView()!=null&&e.getView().getTitle()!=null?e.getView().getTitle():"";
        if(title.equals(PartyManager.GUI_TITLE)){
            e.setCancelled(true);
            if(partyManager==null)return;
            PartyManager.Party pt=partyManager.partyOf(p.getUniqueId());
            int slot=e.getRawSlot();
            if(pt==null){
                if(slot==13){partyManager.create(p);partyManager.openGui(p);}
                else if(slot>=19&&slot<=25&&e.getCurrentItem()!=null&&e.getCurrentItem().hasItemMeta()){
                    String dn=ChatColor.stripColor(e.getCurrentItem().getItemMeta().getDisplayName());
                    if(dn!=null&&dn.startsWith("Invitaci\u00f3n de ")){
                        String from=dn.substring("Invitaci\u00f3n de ".length()).trim();
                        partyManager.accept(p,from);
                        partyManager.openGui(p);
                    }
                }
            }else{
                if(slot==13)partyManager.startInvitePrompt(p);
                else if(slot==15){if(pt.leader.equals(p.getUniqueId()))partyManager.disband(p);else partyManager.leave(p);p.closeInventory();}
            }
            return;
        }
        if(title.equals(VictoryAnimationRegistry.GUI_TITLE)){
            e.setCancelled(true);
            VictoryAnimationRegistry.VictoryAnimationType[] all=VictoryAnimationRegistry.VictoryAnimationType.values();
            int[] sl={10,11,13,15,16};
            for(int vi=0;vi<all.length&&vi<sl.length;vi++){
                if(e.getRawSlot()==sl[vi]){
                    VictoryAnimationRegistry.VictoryAnimationType vt=all[vi];
                    if(victoryAnims.isUnlocked(p.getUniqueId(),vt)){
                        victoryAnims.equip(p.getUniqueId(),vt);
                        try{victoryAnims.save(new File(getDataFolder(),"victory_animations.properties").toPath());}catch(Throwable ignored){}
                        msg(p,"\u00a7a\u2714 Animaci\u00f3n equipada: \u00a76"+vt.displayName);
                    }else if(economyManager!=null&&economyManager.balance(p.getUniqueId())>=vt.price){
                        economyManager.take(p.getUniqueId(),vt.price);
                        victoryAnims.buy(p.getUniqueId(),vt,vt.price);
                        try{victoryAnims.save(new File(getDataFolder(),"victory_animations.properties").toPath());}catch(Throwable ignored){}
                        Sound okS=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                        if(okS!=null)p.playSound(p.getLocation(),okS,0.9f,1.3f);
                        msg(p,"\u00a7a\u2713 Compraste y equipaste \u00a76"+vt.displayName+" \u00a77(-"+vt.price+" Monedas)");
                    }else{
                        long need=vt.price-(economyManager==null?0L:economyManager.balance(p.getUniqueId()));
                        Sound errS=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                        if(errS!=null)p.playSound(p.getLocation(),errS,0.8f,0.6f);
                        msg(p,"\u00a7cNecesitas "+need+" Monedas m\u00e1s.");
                    }
                    openVictoryAnimationsGui(p);
                    return;
                }
            }
            if(e.getRawSlot()==22)p.closeInventory();
            return;
        }
        if(title.equals(BLITZ_CHESTS_TITLE)){
            e.setCancelled(true);
            BlitzChests.BlitzChestType[] all=BlitzChests.BlitzChestType.values();
            int[] sl={11,13,15};
            for(int ci=0;ci<all.length&&ci<sl.length;ci++){
                if(e.getRawSlot()==sl[ci]){
                    BlitzChests.BlitzChestType ct=all[ci];
                    if(blitzChests.isUnlocked(p.getUniqueId(),ct)){
                        msg(p,"\u00a7a\u2713 Ya tienes desbloqueado \u00a76"+ct.displayName+"\u00a7a. V\u00f3talo en el Prelobby de BLITZ.");
                    }else if(economyManager!=null&&economyManager.balance(p.getUniqueId())>=ct.price){
                        economyManager.take(p.getUniqueId(),ct.price);
                        blitzChests.buy(p.getUniqueId(),ct,ct.price);
                        try{blitzChests.save(new File(getDataFolder(),"blitz_chests.properties").toPath());}catch(Throwable ignored){}
                        msg(p,"\u00a7a\u2713 Desbloqueaste \u00a76"+ct.displayName+" \u00a77(-"+ct.price+" Monedas)");
                    }else{
                        msg(p,"\u00a7c\u2717 Necesitas \u00a76"+ct.price+" Monedas \u00a7cpara "+ct.displayName);
                    }
                    openBlitzChestsGui(p);
                    return;
                }
            }
            if(e.getRawSlot()==22)p.closeInventory();
            return;
        }
        if(title.equals(RIFT_DECK_TITLE)){
            e.setCancelled(true);
            PassiveRiftCards.Card[] all=PassiveRiftCards.Card.values();
            int[] sl={10,11,13,15,16};
            for(int ci=0;ci<all.length&&ci<sl.length;ci++){
                if(e.getRawSlot()==sl[ci]){
                    PassiveRiftCards.Card c=all[ci];
                    if(passiveRiftCards.isUnlocked(p.getUniqueId(),c)){
                        passiveRiftCards.equip(p.getUniqueId(),c);
                        msg(p,"\u00a7d\u2713 Carta equipada: \u00a7f"+c.displayName);
                    }else if(economyManager!=null&&economyManager.balance(p.getUniqueId())>=c.price){
                        economyManager.take(p.getUniqueId(),c.price);
                        passiveRiftCards.buy(p.getUniqueId(),c,c.price);
                        try{passiveRiftCards.save(new File(getDataFolder(),"rift_cards.properties").toPath());}catch(Throwable ignored){}
                        msg(p,"\u00a7a\u2713 Compraste y equipaste \u00a7d"+c.displayName+" \u00a77(-"+c.price+" monedas)");
                    }else{
                        msg(p,"\u00a7c\u2717 Necesitas "+c.price+" monedas para "+c.displayName);
                    }
                    openRiftDeckGui(p);
                    return;
                }
            }
            if(e.getRawSlot()==22)p.closeInventory();
            return;
        }
        if(title.equals(CosmeticsManager.GUI_MAIN_TITLE)){
            e.setCancelled(true);
            if(cosmeticsManager==null)return;
            if(e.getRawSlot()==49){p.closeInventory();return;}
            CosmeticsManager.Category[] cats=CosmeticsManager.Category.values();
            for(int i=0;i<cats.length&&i<CosmeticsManager.MAIN_SLOTS.length;i++){
                if(e.getRawSlot()==CosmeticsManager.MAIN_SLOTS[i]){cosmeticsManager.openCategoryGui(p,cats[i],economyManager,getConfig());return;}
            }
            return;
        }
        if(title.startsWith(CosmeticsManager.GUI_CAT_PREFIX)){
            e.setCancelled(true);
            if(cosmeticsManager==null)return;
            String catLabel=title.substring(CosmeticsManager.GUI_CAT_PREFIX.length());
            CosmeticsManager.Category cat=CosmeticsManager.categoryByLabel(catLabel);
            if(cat==null)return;
            int size=CosmeticsManager.sizeForCategory(cat);
            int backSlot=size==54?49:22;
            int curPg=cosmeticsManager.getCategoryPage(p.getUniqueId());
            if(e.getRawSlot()==backSlot){cosmeticsManager.openMainGui(p,economyManager);return;}
            if(size==54&&e.getRawSlot()==45&&curPg>0){cosmeticsManager.openCategoryGui(p,cat,economyManager,getConfig(),curPg-1);return;}
            if(size==54&&e.getRawSlot()==53){cosmeticsManager.openCategoryGui(p,cat,economyManager,getConfig(),curPg+1);return;}
            String opt=cosmeticsManager.optionAtSlot(p.getUniqueId(),e.getRawSlot());
            if(opt!=null){
                if(e.isRightClick()){
                    cosmeticsManager.previewOption(p,cat,opt);
                    return;
                }
                boolean owned=economyManager==null||cosmeticsManager.isUnlocked(p.getUniqueId(),cat,opt);
                long price=EconomyManager.priceOf(cat,opt,getConfig(),cosmeticsManager.config());
                if(!owned&&price>0L){
                    if(!economyManager.take(p.getUniqueId(),price)){
                        msg(p,"\u00a7cNecesitas \u00a7e"+price+" monedas \u00a7c(tienes \u00a7f"+economyManager.balance(p.getUniqueId())+"\u00a7c).");
                        return;
                    }
                    cosmeticsManager.unlock(p.getUniqueId(),cat,opt);
                    msg(p,"\u00a7a\u2713 Compraste y equipaste \u00a7e"+CosmeticsManager.optionLabel(opt)+"\u00a7a (-"+price+" monedas).");
                }
                cosmeticsManager.set(p.getUniqueId(),cat,opt);
                cosmeticsManager.openCategoryGui(p,cat,economyManager,getConfig(),curPg);
            }
            return;
        }
        if(title.startsWith(LobbyModeNpcManager.GUI_MAPS_PREFIX)){
            e.setCancelled(true);
            if(lobbyModeNpcManager==null)return;
            int slot=e.getRawSlot();
            Match.Mode titleMode=AdminArenaManager.parseMode(title.substring(LobbyModeNpcManager.GUI_MAPS_PREFIX.length()).trim());
            Match.Mode targetMode=titleMode!=null?titleMode:lobbyModeNpcManager.getViewerMode(p.getUniqueId());
            int cap=lobbyModeNpcManager.getViewerCap(p.getUniqueId());
            if(slot==45){
                p.closeInventory();
                if(targetMode!=null)joinRandomModeArena(p,targetMode,cap);
                return;
            }
            if(slot==49){
                if(targetMode!=null)lobbyModeNpcManager.openMethodGui(p,targetMode,cap);
                return;
            }
            if(slot==53){
                p.closeInventory();
                return;
            }
            if(slot>=0&&slot<45){
                List<String> ids=lobbyModeNpcManager.getViewerMapList(p.getUniqueId());
                if(slot<ids.size()){
                    Arena target=arenas.get(ids.get(slot));
                    if(target==null||!target.published||target.resetting){msg(p,"\u00a7cEse mapa ya no est\u00e1 disponible.");return;}
                    if(targetMode!=null&&!target.supportsMode(targetMode)){msg(p,"\u00a7cEse mapa no est\u00e1 habilitado para \u00a7e"+targetMode.name()+"\u00a7c.");return;}
                    if(target.match.state()==Match.State.LIVE){msg(p,"\u00a7cEsa partida ya est\u00e1 en curso.");return;}
                    if(targetMode!=null&&target.mode!=targetMode){
                        if(!target.match.members().isEmpty()){msg(p,"\u00a7cEsa sala est\u00e1 en uso en modo \u00a7e"+target.mode.name()+"\u00a7c.");return;}
                        if(!target.switchModeForQueue(targetMode)){msg(p,"\u00a7cNo se pudo cambiar la sala a \u00a7e"+targetMode.name()+"\u00a7c.");return;}
                    }
                    p.closeInventory();
                    joinWithParty(p,target);
                }
            }
            return;
        }
        if(title.startsWith(LobbyModeNpcManager.GUI_PREFIX)){
            String rest=title.substring(LobbyModeNpcManager.GUI_PREFIX.length()).trim();
            int sep=rest.indexOf(" \u00a78\u00b7 \u00a7f");
            if(sep>0&&lobbyModeNpcManager!=null){
                Match.Mode targetMode=AdminArenaManager.parseMode(rest.substring(0,sep).trim());
                if(targetMode!=null){
                    e.setCancelled(true);
                    int slot=e.getRawSlot();
                    int cap=lobbyModeNpcManager.getViewerCap(p.getUniqueId());
                    if(slot==11){
                        p.closeInventory();
                        joinRandomModeArena(p,targetMode,cap);
                    }else if(slot==15){
                        lobbyModeNpcManager.openMapPickerGui(p,targetMode,cap,arenas.values());
                    }else if(slot==22){
                        lobbyModeNpcManager.openModeGui(p,targetMode,arenas.values());
                    }
                    return;
                }
            }
            Match.Mode targetMode=AdminArenaManager.parseMode(rest);
            if(targetMode!=null){
                e.setCancelled(true);
                int slot=e.getRawSlot();
                int cap=slot==11?1:(slot==13?2:(slot==15?4:-1));
                if(cap<0||lobbyModeNpcManager==null)return;
                lobbyModeNpcManager.openMethodGui(p,targetMode,cap);
                return;
            }
        }
        if(title.equals(EconomyStatsGui.TITLE_HOME)){
            e.setCancelled(true);
            if(!economyStatsGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==16){
                if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede editar stats permanentes.");return;}
                openEconomyCriticalOpScreen(p,p.getUniqueId(),p.getName(),EconomyStatsGui.StatField.WINS);
            }else if(slot==18)openAdminMainPanel(p);
            else if(slot==26)p.closeInventory();
            return;
        }
        if(title.equals(EconomyStatsGui.TITLE_CRITICAL_OP)){
            e.setCancelled(true);
            if(!isSuperOp(p)){p.closeInventory();return;}
            if(!economyStatsGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            EconomyStatsGui.Session es=economyStatsGui.session(p.getUniqueId());
            int slot=e.getRawSlot();
            if(slot==11)openEconomyCriticalOpScreen(p,es.targetId,es.targetName,EconomyStatsGui.StatField.WINS);
            else if(slot==13)openEconomyCriticalOpScreen(p,es.targetId,es.targetName,EconomyStatsGui.StatField.KILLS);
            else if(slot==15)openEconomyCriticalOpScreen(p,es.targetId,es.targetName,EconomyStatsGui.StatField.COINS);
            else if(slot==18){economyStatsGui.stepDraft(p.getUniqueId(),-100L);renderEconomyCriticalOp(p);}
            else if(slot==19){economyStatsGui.stepDraft(p.getUniqueId(),-10L);renderEconomyCriticalOp(p);}
            else if(slot==20){economyStatsGui.stepDraft(p.getUniqueId(),-1L);renderEconomyCriticalOp(p);}
            else if(slot==24){economyStatsGui.stepDraft(p.getUniqueId(),1L);renderEconomyCriticalOp(p);}
            else if(slot==25){economyStatsGui.stepDraft(p.getUniqueId(),10L);renderEconomyCriticalOp(p);}
            else if(slot==26){economyStatsGui.stepDraft(p.getUniqueId(),100L);renderEconomyCriticalOp(p);}
            else if(slot==29){economyStatsGui.session(p.getUniqueId()).draftValue=0L;renderEconomyCriticalOp(p);}
            else if(slot==33){economyStatsGui.discardDraft(p.getUniqueId());renderEconomyCriticalOp(p);}
            else if(slot==31){
                economyStatsGui.requestConfirm(p.getUniqueId());
                Inventory cf=Bukkit.createInventory(null,27,EconomyStatsGui.TITLE_CONFIRM);
                ItemStack cp=item(Studio.material("RED_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");
                for(int i=0;i<27;i++)cf.setItem(i,cp);
                cf.setItem(4,item(Material.PAPER,"\u00a7e"+es.targetName+" \u00b7 "+es.activeField.label,"\u00a7f"+es.currentValue+" \u00a78\u2192 \u00a7a"+es.draftValue));
                cf.setItem(11,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a\u2714 Confirmar y guardar"));
                cf.setItem(15,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c\u2716 Cancelar"));
                p.openInventory(cf);
            }else if(slot==27)openEconomyStatsHome(p);
            else if(slot==35)p.closeInventory();
            return;
        }
        if(title.equals(EconomyStatsGui.TITLE_CONFIRM)){
            e.setCancelled(true);
            if(!isSuperOp(p)){p.closeInventory();return;}
            if(!economyStatsGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            if(e.getRawSlot()==11)applyEconomyCriticalChange(p);
            else if(e.getRawSlot()==15)renderEconomyCriticalOp(p);
            return;
        }
        if(title.equals(ADMIN_MAIN_TITLE)){
            e.setCancelled(true);
            if(!bedAdminGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==10)openAdminPlayersPanel(p);
            else if(slot==12)openAdminEconomyGlobalPanel(p);
            else if(slot==14)openAdminBalloonsCatalog(p);
            else if(slot==16)openAdminAuditPanel(p);
            else if(slot==22)openAdminArenasEditorPanel(p);
            else if(slot==26)p.closeInventory();
            return;
        }
        if(title.equals(ADMIN_PLAYERS_TITLE)){
            e.setCancelled(true);
            int s=e.getRawSlot();
            int pg=adminPlayersPage.getOrDefault(p.getUniqueId(),0);
            if(s==45&&pg>0){adminPlayersPage.put(p.getUniqueId(),pg-1);openAdminPlayersPanel(p);return;}
            if(s==53){adminPlayersPage.put(p.getUniqueId(),pg+1);openAdminPlayersPanel(p);return;}
            if(s==47){adminPlayersOnlineOnly.put(p.getUniqueId(),!adminPlayersOnlineOnly.getOrDefault(p.getUniqueId(),false));adminPlayersPage.put(p.getUniqueId(),0);openAdminPlayersPanel(p);return;}
            if(s==48){
                if(e.isRightClick()){adminPlayersQuery.remove(p.getUniqueId());openAdminPlayersPanel(p);}
                else startAdminPrompt(p,AdminPromptManager.PromptKind.SEARCH_PLAYER,"nick",null,"",0,0,0,"Buscar jugador","Escribe parte del nick.");
                return;
            }
            if(s==49){openAdminMainPanel(p);return;}
            List<UUID> mapped=adminPlayersSlots.get(p.getUniqueId());
            if(mapped!=null){
                for(int i=0;i<CosmeticsManager.PAGED_SLOTS.length&&i<mapped.size();i++){
                    if(s==CosmeticsManager.PAGED_SLOTS[i]){openAdminPlayerProfile(p,mapped.get(i));return;}
                }
            }
            return;
        }
        if(title.equals(ADMIN_PROFILE_TITLE)){
            e.setCancelled(true);
            UUID tid=adminSelectedPlayer.get(p.getUniqueId());
            if(tid==null){openAdminPlayersPanel(p);return;}
            PlayerRegistry.PlayerEntry pe=playerRegistry.get(tid);
            String tname=pe!=null?pe.nick:tid.toString().substring(0,8);
            int s=e.getRawSlot();
            if(s==49){openAdminPlayersPanel(p);return;}
            if(s==38){openAdminPlayerBalloons(p,tid);return;}
            if(s==40){openAdminPlayerHistory(p,tid);return;}
            if(s==42){adminAuditQuery.put(p.getUniqueId(),tname);adminAuditCategory.put(p.getUniqueId(),AdminAuditLog.CAT_ALL);adminAuditPage.put(p.getUniqueId(),0);openAdminAuditPanel(p);return;}
            if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede modificar jugadores.");return;}
            long curCoins=economyManager==null?0L:economyManager.balance(tid);
            if(s==19||s==20||s==21||s==23||s==24){
                long delta=s==19?100L:(s==20?500L:(s==21?1000L:(s==23?-100L:-500L)));
                long next=Math.max(0L,curCoins+delta);
                if(economyManager!=null)economyManager.set(tid,next);
                appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_ECONOMY,tname,"COINS_BTN",String.valueOf(curCoins),String.valueOf(next));
                openAdminPlayerProfile(p,tid);
                return;
            }
            if(s==22){startAdminPrompt(p,AdminPromptManager.PromptKind.PLAYER_COINS_DELTA,"coins",tid,tname,curCoins,0L,100_000_000L,"Ajustar monedas de "+tname,"Escribe +500, -200, =1000 o cantidad.");return;}
            if(s==25){startAdminPrompt(p,AdminPromptManager.PromptKind.PLAYER_COINS_SET,"coins",tid,tname,curCoins,0L,100_000_000L,"Fijar saldo de "+tname,"Escribe el saldo exacto (ej. 2500).");return;}
            StatsRepository.Record rec=statsRepo.getOrCreate(tid);
            if(s==29||s==31||s==33){
                String fld=s==29?"wins":(s==31?"kills":"beds");
                String lbl=s==29?"Victorias":(s==31?"Bajas":"Camas rotas");
                int cur=s==29?rec.wins:(s==31?rec.kills:rec.bedsBroken);
                if(e.isShiftClick()){startAdminPrompt(p,AdminPromptManager.PromptKind.PLAYER_STAT_SET,fld,tid,tname,cur,0L,1_000_000L,lbl+" de "+tname,"Escribe nuevo valor o +N/-N.");return;}
                int next=Math.max(0,cur+(e.isRightClick()?-1:1));
                if(s==29)rec.wins=next;else if(s==31)rec.kills=next;else rec.bedsBroken=next;
                saveStatsAsync(tid);
                appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_PLAYERS,tname,fld.toUpperCase(Locale.ROOT),String.valueOf(cur),String.valueOf(next));
                openAdminPlayerProfile(p,tid);
            }
            return;
        }
        if(title.equals(ADMIN_HIGH_CONF_TITLE)){
            e.setCancelled(true);
            Object[] pend=adminPendingHigh.remove(p.getUniqueId());
            if(pend==null){openAdminPlayersPanel(p);return;}
            UUID tid=(UUID)pend[0];String tname=(String)pend[1];long before=(Long)pend[2];long after=(Long)pend[3];
            if(e.getRawSlot()==11&&isSuperOp(p)){
                if(economyManager!=null)economyManager.set(tid,after);
                appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_ECONOMY,tname,"COINS_HIGH_CONF",String.valueOf(before),String.valueOf(after));
                msg(p,"\u00a7a\u2713 Ajuste confirmado: \u00a7e"+tname+" \u00a7f"+before+" \u2192 \u00a7a"+after);
            }else msg(p,"\u00a77Ajuste cancelado.");
            openAdminPlayerProfile(p,tid);
            return;
        }
        if(title.equals(ADMIN_PLAYER_BAL_TITLE)){
            e.setCancelled(true);
            UUID tid=adminSelectedPlayer.get(p.getUniqueId());
            if(tid==null){openAdminPlayersPanel(p);return;}
            int pg=adminPlayerBalPage.getOrDefault(p.getUniqueId(),0);
            int s=e.getRawSlot();
            if(s==45&&pg>0){adminPlayerBalPage.put(p.getUniqueId(),pg-1);openAdminPlayerBalloons(p,tid);return;}
            if(s==53){adminPlayerBalPage.put(p.getUniqueId(),pg+1);openAdminPlayerBalloons(p,tid);return;}
            if(s==49){openAdminPlayerProfile(p,tid);return;}
            if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede cambiar cosm\u00e9ticos.");return;}
            List<String> mapped=adminPlayerBalSlots.get(p.getUniqueId());
            if(mapped!=null&&cosmeticsManager!=null){
                for(int i=0;i<CosmeticsManager.PAGED_SLOTS.length&&i<mapped.size();i++){
                    if(s==CosmeticsManager.PAGED_SLOTS[i]){
                        String bid=mapped.get(i);
                        PlayerRegistry.PlayerEntry pe=playerRegistry.get(tid);
                        String tn=pe!=null?pe.nick:tid.toString().substring(0,8);
                        if(e.isRightClick()){
                            cosmeticsManager.revoke(tid,CosmeticsManager.Category.BALLOON,bid);
                            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_COSMETICS,tn,"REVOKE_BALLOON",bid,"LOCKED");
                        }else{
                            cosmeticsManager.unlock(tid,CosmeticsManager.Category.BALLOON,bid);
                            cosmeticsManager.set(tid,CosmeticsManager.Category.BALLOON,bid);
                            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_COSMETICS,tn,"EQUIP_BALLOON","-",bid);
                        }
                        openAdminPlayerBalloons(p,tid);
                        return;
                    }
                }
            }
            return;
        }
        if(title.equals(ADMIN_PLAYER_HIST_TITLE)){
            e.setCancelled(true);
            if(e.getRawSlot()==49)openAdminPlayerProfile(p,adminSelectedPlayer.get(p.getUniqueId()));
            return;
        }
        if(title.equals(ADMIN_ECO_GLOBAL_TITLE)){
            e.setCancelled(true);
            int s=e.getRawSlot();
            if(s==49){openAdminMainPanel(p);return;}
            if(s==32){openBedAdminBlitzScreen(p);return;}
            if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede editar econom\u00eda.");return;}
            if(s==34){
                long cur=getConfig().getInt("economy.anti-farm-seconds",10);
                startAdminPrompt(p,AdminPromptManager.PromptKind.ECONOMY_PARAM,"anti-farm-seconds",null,"GLOBAL",cur,1L,120L,"Anti-farm (segundos)","Escribe segundos (1-120).");
                return;
            }
            String[] keys={"win","final-kill","bed-break","kill","participation","multiplier"};
            int[] slots={10,12,14,16,28,30};
            for(int i=0;i<keys.length;i++){
                if(s==slots[i]){
                    boolean isMult=keys[i].equals("multiplier");
                    long cur=isMult?(long)Math.round(economyMultiplier()):getConfig().getLong("economy.rewards."+keys[i],10L);
                    if(e.isShiftClick()){
                        startAdminPrompt(p,AdminPromptManager.PromptKind.ECONOMY_PARAM,keys[i],null,"GLOBAL",cur,isMult?1L:0L,isMult?10L:100_000L,keys[i],"Escribe valor exacto.");
                        return;
                    }
                    long step=isMult?1L:5L;
                    long next=Math.max(isMult?1L:0L,Math.min(isMult?10L:100_000L,cur+(e.isRightClick()?-step:step)));
                    getConfig().set(isMult?"economy.multiplier":"economy.rewards."+keys[i],isMult?(double)next:next);
                    saveConfig();
                    appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_ECONOMY,"GLOBAL",keys[i],String.valueOf(cur),String.valueOf(next));
                    openAdminEconomyGlobalPanel(p);
                    return;
                }
            }
            return;
        }
        if(title.equals(ADMIN_BALLOONS_TITLE)){
            e.setCancelled(true);
            int s=e.getRawSlot();
            int pg=adminBalloonsPage.getOrDefault(p.getUniqueId(),0);
            if(s==45&&pg>0){adminBalloonsPage.put(p.getUniqueId(),pg-1);openAdminBalloonsCatalog(p);return;}
            if(s==53){adminBalloonsPage.put(p.getUniqueId(),pg+1);openAdminBalloonsCatalog(p);return;}
            if(s==48){openAdminCosmeticsPanel(p);return;}
            if(s==49){openAdminMainPanel(p);return;}
            List<String> mapped=adminBalloonsSlots.get(p.getUniqueId());
            if(mapped!=null){
                for(int i=0;i<CosmeticsManager.PAGED_SLOTS.length&&i<mapped.size();i++){
                    if(s==CosmeticsManager.PAGED_SLOTS[i]){
                        String bid=mapped.get(i);
                        BalloonCatalog.BalloonDef bd=BalloonCatalog.find(bid);
                        if(e.isRightClick()&&e.isShiftClick()&&cosmeticsManager!=null){cosmeticsManager.previewOption(p,CosmeticsManager.Category.BALLOON,bid);return;}
                        if(!isSuperOp(p)){msg(p,"\u00a7cSolo OP TOTAL puede editar globos.");return;}
                        if(e.isRightClick()){
                            boolean cur=cosmeticsManager==null||cosmeticsManager.isBalloonEnabled(bid);
                            if(cosmeticsManager!=null)cosmeticsManager.setBalloonEnabled(bid,!cur);
                            appendAdminAuditStructured(p.getName(),AdminAuditLog.CAT_COSMETICS,bid,"TOGGLE",cur?"ON":"OFF",(!cur)?"ON":"OFF");
                            openAdminBalloonsCatalog(p);
                        }else{
                            long curP=EconomyManager.priceOf(CosmeticsManager.Category.BALLOON,bid,getConfig(),cosmeticsManager!=null?cosmeticsManager.config():null);
                            startAdminPrompt(p,AdminPromptManager.PromptKind.BALLOON_PRICE,bid,null,bd!=null?bd.label:bid,curP,0L,1_000_000L,"Precio de "+(bd!=null?bd.label:bid),"Escribe nuevo precio en monedas (0 = gratis).");
                        }
                        return;
                    }
                }
            }
            return;
        }
        if(title.equals(ADMIN_AUDIT_TITLE)){
            e.setCancelled(true);
            int s=e.getRawSlot();
            int pg=adminAuditPage.getOrDefault(p.getUniqueId(),0);
            if(s==45&&pg>0){adminAuditPage.put(p.getUniqueId(),pg-1);openAdminAuditPanel(p);return;}
            if(s==53){adminAuditPage.put(p.getUniqueId(),pg+1);openAdminAuditPanel(p);return;}
            if(s==47){adminAuditCategory.put(p.getUniqueId(),AdminAuditLog.nextCategory(adminAuditCategory.getOrDefault(p.getUniqueId(),AdminAuditLog.CAT_ALL)));adminAuditPage.put(p.getUniqueId(),0);openAdminAuditPanel(p);return;}
            if(s==48){startAdminPrompt(p,AdminPromptManager.PromptKind.SEARCH_AUDIT,"audit",null,"",0,0,0,"Buscar en auditor\u00eda","Escribe nick, arena o acci\u00f3n.");return;}
            if(s==50){adminAuditCategory.put(p.getUniqueId(),AdminAuditLog.CAT_ALL);adminAuditQuery.remove(p.getUniqueId());adminAuditPage.put(p.getUniqueId(),0);openAdminAuditPanel(p);return;}
            if(s==49){openAdminMainPanel(p);return;}
            return;
        }
        if(title.equals(ADMIN_ARENAS_ED_TITLE)){
            e.setCancelled(true);
            int s=e.getRawSlot();
            if(s==46){openAdminFeaturesPanel(p);return;}
            if(s==47){openAdminLocationsPanel(p);return;}
            if(s==48){openBedAdminRadiationScreen(p);return;}
            if(s==49){openAdminMainPanel(p);return;}
            if(s==50){p.closeInventory();p.performCommand("bed admin reload");return;}
            List<String> mapped=adminArenasEdSlots.get(p.getUniqueId());
            if(mapped!=null){
                for(int i=0;i<CosmeticsManager.PAGED_SLOTS.length&&i<mapped.size();i++){
                    if(s==CosmeticsManager.PAGED_SLOTS[i]){
                        String aid=mapped.get(i);
                        p.closeInventory();
                        if(e.isRightClick())openAdminGui(p,0,"ALL");
                        else p.performCommand("bed editor "+aid);
                        return;
                    }
                }
            }
            return;
        }
        if(title.equals(BedAdminGui.Screen.RADIATION.rawTitle)){
            e.setCancelled(true);
            if(!bedAdminGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==2){bedAdminGui.toggleRadiation(RadialRadiation.Mode.CLASSIC);openBedAdminRadiationScreen(p);}
            else if(slot==4){bedAdminGui.toggleRadiation(RadialRadiation.Mode.BLITZ);openBedAdminRadiationScreen(p);}
            else if(slot==6){bedAdminGui.toggleRadiation(RadialRadiation.Mode.FRACTURE);openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_M10){bedAdminGui.stepParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS,-10);openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_M1){bedAdminGui.stepParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS,-1);openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_P1){bedAdminGui.stepParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS,1);openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_P10){bedAdminGui.stepParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS,10);openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_BACK)openBedAdminBlitzScreen(p);
            else if(slot==BedAdminGui.SLOT_SAVE){saveBedAdminConfig();msg(p,"\u00a7a\u2713 Configuraci\u00f3n de Radiaci\u00f3n y Millonario guardada.");openBedAdminRadiationScreen(p);}
            else if(slot==BedAdminGui.SLOT_SUB_CLOSE)p.closeInventory();
            return;
        }
        if(title.equals(BedAdminGui.Screen.BLITZ.rawTitle)){
            e.setCancelled(true);
            if(!bedAdminGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==3){bedAdminGui.toggleMillionaire();openBedAdminBlitzScreen(p);}
            else if(slot==5)openBedAdminConfirmScreen(p,BedAdminGui.DestructiveAction.EMPTY_POOL,null);
            else if(slot==BedAdminGui.SLOT_STEP_M10){bedAdminGui.stepParam(BedAdminGui.NumericParam.MIL_START_SEC,-10);openBedAdminBlitzScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_M1){bedAdminGui.stepParam(BedAdminGui.NumericParam.MIL_START_SEC,-1);openBedAdminBlitzScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_P1){bedAdminGui.stepParam(BedAdminGui.NumericParam.MIL_START_SEC,1);openBedAdminBlitzScreen(p);}
            else if(slot==BedAdminGui.SLOT_STEP_P10){bedAdminGui.stepParam(BedAdminGui.NumericParam.MIL_START_SEC,10);openBedAdminBlitzScreen(p);}
            else if(slot==BedAdminGui.SLOT_BACK)openAdminMainPanel(p);
            else if(slot==BedAdminGui.SLOT_SAVE){saveBedAdminConfig();msg(p,"\u00a7a\u2713 Configuraci\u00f3n guardada.");openBedAdminBlitzScreen(p);}
            else if(slot==BedAdminGui.SLOT_SUB_CLOSE)p.closeInventory();
            return;
        }
        if(title.equals(BedAdminGui.Screen.FRACTURE.rawTitle)){
            e.setCancelled(true);
            if(!bedAdminGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==BedAdminGui.SLOT_BACK){openAdminMainPanel(p);return;}
            if(slot==BedAdminGui.SLOT_SUB_CLOSE){p.closeInventory();return;}
            FractureEvents.EventType[] evs=FractureEvents.EventType.values();
            int[] slots={10,11,12,13,14,15,16};
            for(int i=0;i<evs.length&&i<slots.length;i++){
                if(slot==slots[i]){
                    Arena fa=arena(p);
                    if(fa!=null&&fa.mode==Match.Mode.FRACTURE){
                        broadcastRaw(fa,evs[i].title+" \u00a78\u00b7 "+evs[i].subtitle);
                        bossBarService.pushArenaAlert(fa.id,FractureEvents.bossBarText(evs[i],evs[i].durationSeconds),1.0,FractureEvents.bossBarColor(evs[i]),BossBarService.Style.SEGMENTED_10,BossBarService.Priority.EVENT,System.currentTimeMillis(),evs[i].durationSeconds*1000L);
                    }else{
                        msg(p,"\u00a7d\u2726 "+evs[i].displayName+" \u00a77(entra a una arena FRACTURE para dispararlo)");
                    }
                    return;
                }
            }
            return;
        }
        if(title.equals(BedAdminGui.Screen.CONFIRM.rawTitle)){
            e.setCancelled(true);
            if(!bedAdminGui.allowClick(p.getUniqueId(),System.currentTimeMillis()))return;
            int slot=e.getRawSlot();
            if(slot==BedAdminGui.SLOT_CONFIRM_YES){
                BedAdminGui.DestructiveAction act=bedAdminGui.consumeConfirm(p.getUniqueId());
                if(act==BedAdminGui.DestructiveAction.EMPTY_POOL){blitzBank.resetPool();msg(p,"\u00a7a\u2713 Pozo de La Banca reiniciado.");}
                else if(act==BedAdminGui.DestructiveAction.REBUILD_LOBBY){p.closeInventory();p.performCommand("bed buildlobby");return;}
                openAdminMainPanel(p);
            }else if(slot==BedAdminGui.SLOT_CONFIRM_NO){
                bedAdminGui.open(p.getUniqueId(),BedAdminGui.Screen.MAIN);
                openAdminMainPanel(p);
            }
            return;
        }
        if(title.equals(ADMIN_FEAT_TITLE)){
            e.setCancelled(true);
            if(e.getRawSlot()==22){openAdminMainPanel(p);return;}
            String[] keys={"features.party-item-in-hub","features.party-item-in-lobby","features.cosmetics-enabled","features.island-balloons-enabled","features.top-3d-enabled","features.announcements-enabled"};
            int[] slots={10,11,12,14,15,16};
            for(int i=0;i<keys.length;i++){
                if(e.getRawSlot()==slots[i]){
                    boolean cur=getConfig().getBoolean(keys[i],i!=0);
                    getConfig().set(keys[i],!cur);saveConfig();
                    if("features.top-3d-enabled".equals(keys[i])&&legendTop!=null){
                        if(!cur)legendTop.respawnBalloons();else legendTop.cleanupWorldEntities();
                    }
                    openAdminFeaturesPanel(p);
                    return;
                }
            }
            return;
        }
        if(title.equals(ADMIN_COS_TITLE)){
            e.setCancelled(true);
            if(e.getRawSlot()==22){openAdminMainPanel(p);return;}
            String[] keys={"cosmetics.victory-effects","cosmetics.kill-effects","cosmetics.bed-break-effects","cosmetics.projectile-trails","cosmetics.final-kill-sounds","cosmetics.npc-skins","cosmetics.island-balloons"};
            int[] slots={10,11,12,13,14,15,16};
            for(int i=0;i<keys.length;i++){
                if(e.getRawSlot()==slots[i]){
                    boolean cur=getConfig().getBoolean(keys[i],true);
                    getConfig().set(keys[i],!cur);saveConfig();
                    openAdminCosmeticsPanel(p);
                    return;
                }
            }
            return;
        }
        if(title.equals(ADMIN_LOC_TITLE)){
            e.setCancelled(true);
            if(e.getRawSlot()==22){openAdminMainPanel(p);return;}
            if(e.getRawSlot()==11){p.closeInventory();p.performCommand("bed settop");}
            else if(e.getRawSlot()==15){p.closeInventory();p.performCommand("bed setlobby");}
            return;
        }
        if(title.equals(LegendBalloonsTop.GUI_TITLE)){
            e.setCancelled(true);
            if(legendTop!=null)legendTop.handleGuiClick(p,e.getRawSlot());
            return;
        }
        if(title.contains("Modalidades")){
            e.setCancelled(true);
            if(e.getRawSlot()==11||e.getRawSlot()==13){
                p.closeInventory();
                p.performCommand("bed lobby");
            }else if(e.getRawSlot()==15){
                p.closeInventory();
                handleSurvivalCommand(p);
            }
            return;
        }
        if(title.contains("EMY Admin - Mapas")){
            e.setCancelled(true);
            int slot=e.getRawSlot();
            if(slot==45){openAdminGui(p,Math.max(0,adminGuiPage.getOrDefault(p.getUniqueId(),0)-1),adminGuiFilter.getOrDefault(p.getUniqueId(),"ALL"));return;}
            if(slot==53){openAdminGui(p,adminGuiPage.getOrDefault(p.getUniqueId(),0)+1,adminGuiFilter.getOrDefault(p.getUniqueId(),"ALL"));return;}
            if(slot==49){openAdminGui(p,0,AdminArenaManager.nextFilter(adminGuiFilter.getOrDefault(p.getUniqueId(),"ALL")));return;}
            List<String> mapped=adminGuiSlots.get(p.getUniqueId());
            if(mapped==null||slot<0||slot>=mapped.size())return;
            String aid=mapped.get(slot);
            if(aid==null)return;
            Arena a=arenas.get(aid);
            if(a==null)return;
            String ct=e.getClick().name();
            if(ct.equals("DROP")||ct.equals("CONTROL_DROP")||ct.equals("MIDDLE")){
                sendAdminArenaInfo(p,a);
            }else if(ct.equals("SHIFT_RIGHT")){
                a.mode=AdminArenaManager.nextMode(a.mode);
                try{a.save();}catch(IOException ex){msg(p,"\u00a7cError guardando: "+ex.getMessage());}
                AdminArenaManager.appendAudit(getDataFolder(),p.getName(),"MODE",a.id,a.mode.name());
                msg(p,"\u00a7a\u2713 Modo de \u00a7f"+a.id+"\u00a7a: \u00a7e"+a.mode.name());
            }else if(ct.equals("RIGHT")){
                a.capacity=AdminArenaManager.nextCapacity(a.capacity);
                try{a.save();}catch(IOException ex){msg(p,"\u00a7cError guardando: "+ex.getMessage());}
                AdminArenaManager.appendAudit(getDataFolder(),p.getName(),"CATEGORY",a.id,AdminArenaManager.categoryOf(a.capacity));
                msg(p,"\u00a7a\u2713 Categor\u00eda de \u00a7f"+a.id+"\u00a7a: \u00a7e"+AdminArenaManager.categoryOf(a.capacity));
            }else{
                a.published=!a.published;
                if(a.published)drainingArenas.remove(a.id.toLowerCase(Locale.ROOT));
                try{a.save();}catch(IOException ex){msg(p,"\u00a7cError guardando: "+ex.getMessage());}
                AdminArenaManager.appendAudit(getDataFolder(),p.getName(),"TOGGLE",a.id,a.published?"ON":"OFF");
                msg(p,"\u00a7a\u2713 Arena \u00a7f"+a.id+"\u00a7a ahora est\u00e1 \u00a7e"+(a.published?"ON":"OFF"));
            }
            openAdminGui(p,adminGuiPage.getOrDefault(p.getUniqueId(),0),adminGuiFilter.getOrDefault(p.getUniqueId(),"ALL"));
            return;
        }
        if(title.contains("Opciones de usuario")){
            e.setCancelled(true);
            if(e.getRawSlot()==11){
                p.closeInventory();
                p.performCommand("premium");
            }else if(e.getRawSlot()==13){
                if(hubMusicOff.contains(p.getUniqueId()))hubMusicOff.remove(p.getUniqueId());
                else hubMusicOff.add(p.getUniqueId());
                openHubUserOptionsMenu(p);
            }else if(e.getRawSlot()==15){
                if(hubHiddenPlayers.contains(p.getUniqueId()))hubHiddenPlayers.remove(p.getUniqueId());
                else hubHiddenPlayers.add(p.getUniqueId());
                syncVisibilityFor(p);
                openHubUserOptionsMenu(p);
            }
            return;
        }
        if(p.getWorld()!=null&&isAuthOrHubWorld(p.getWorld().getName())&&p.getGameMode()!=GameMode.CREATIVE){
            e.setCancelled(true);
        }
    }
    private void applyHubScoreboard(Player p){
        if(p==null||!p.isOnline())return;
        try{
            ScoreboardManager mgr=Bukkit.getScoreboardManager();
            if(mgr==null)return;
            Scoreboard sb=mgr.getNewScoreboard();
            Objective obj=sb.registerNewObjective("emy_hub","dummy");
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            obj.setDisplayName("\u00a76\u00a7lEMY \u00a78\u00b7 \u00a7fHUB");
            String[] lines={
                "\u00a77"+shortFullDate()+" ",
                "\u00a71",
                "\u00a7fJugador: \u00a7e"+p.getName()+" ",
                "\u00a7fRol: "+roleDisplayName(p)+" ",
                "\u00a7fPing: \u00a7a"+playerPingMs(p)+"ms ",
                "\u00a7fEn l\u00ednea: \u00a7f"+Bukkit.getOnlinePlayers().size()+" ",
                "\u00a72",
                "\u00a79"
            };
            int score=lines.length;
            for(String line:lines){
                obj.getScore(line).setScore(score--);
            }
            applyIpShineToBoard(sb);
            applyTabSortTeams(sb);
            p.setScoreboard(sb);
        }catch(Throwable ignored){}
    }
    private void exitBedWarsLobby(Player p){
        if(p==null)return;
        activeLobbyPlayers.remove(p.getUniqueId());
        bossBarService.removePlayer(p.getUniqueId());
        BossBarAdapter.remove(p.getUniqueId());
        CarrierFeedback.clear(p);
        clearTablist(p);
        Hud hud=huds.remove(p.getUniqueId());
        if(hud!=null){
            hud.notifications.clearAll();hud.lastNotification=null;hud.lobbyBarLabel=null;hud.lobbyBarFraction=-1;
            try{p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());}catch(Throwable ignored){}
        }
        clearNonBedWarsPlayerState(p);
    }
    /** Lobby/prelobby HUD for players outside arenas: real counts only (standalone-lobby or explicit /bed lobby session). */
    private void updateLobbyHud(Player p){
        if((!isStandaloneLobby()&&!activeLobbyPlayers.contains(p.getUniqueId()))||p==null||arena(p)!=null||worlds.containsKey(p.getWorld()))return;
        Hud hud=huds.get(p.getUniqueId());if(hud==null)return;
        int classic=0,blitz=0,fracture=0;
        for(Arena a:arenas.values()) if(a.published){
            if(a.mode==Match.Mode.CLASSIC)classic++;
            else if(a.mode==Match.Mode.BLITZ)blitz++;
            else if(a.mode==Match.Mode.FRACTURE)fracture++;
        }
        int online=Bukkit.getOnlinePlayers().size();
        io.recodex.bedwars.platform.hud.HudDirector director=experience.directorFor(p.getUniqueId(),40);
        director.setProfile(visual(p));
        double fraction=Math.min(1.0,(double)online/Math.max(1,getServer().getMaxPlayers()));
        long nowMs=System.currentTimeMillis();
        Map<String,String> lv=new HashMap<>();
        lv.put("players",String.valueOf(online));
        lv.put("online",String.valueOf(online));
        lv.put("max",String.valueOf(Math.max(1,getServer().getMaxPlayers())));
        if(!bossBarService.isSectionEnabled(BossBarService.Section.LOBBY)){
            bossBarService.removePlayer(p.getUniqueId());
            BossBarAdapter.remove(p.getUniqueId());
            CarrierFeedback.clear(p);
        }else{
            BossBarService.BarState lobbyBar=bossBarService.resolveLobbyIfDirty(p.getUniqueId(),nowMs,fraction,lv);
            if(lobbyBar!=null)BossBarAdapter.apply(p,lobbyBar);
        }
        List<String> lbLines=new ArrayList<>(ExperienceService.lobbySidebar(online,classic,blitz,fracture,ticks,results==null?0L:results.entryOf(p.getUniqueId()).wins,results==null?0L:results.entryOf(p.getUniqueId()).kills));
        lbLines.add(0,"\u00a77"+shortFullDate()+" ");
        int roleIdx=Math.min(2,lbLines.size());
        lbLines.add(roleIdx,"\u00a7fRol: "+roleDisplayName(p)+" ");
        if(economyManager!=null)lbLines.add(Math.min(lbLines.size()-2,lbLines.size()),"\u00a7fMonedas: \u00a7e"+economyManager.balance(p.getUniqueId())+" ");
        if(!lbLines.isEmpty())lbLines.remove(lbLines.size()-1);
        hud.updateLobby(p,director,lbLines,"",fraction,scoreboardTitleAnim());
        try{hud.obj.getScore("\u00a79").setScore(0);}catch(Throwable ignored){}
        applyIpShineToBoard(hud.board);
        applyTabSortTeams(hud.board);
    }
    private void updateArena(Arena a)throws IOException{
        List<UUID> expiredReconnects=new ArrayList<>();
        Iterator<Map.Entry<UUID,Long>> disconnected=a.reconnectUntil.entrySet().iterator();
        while(disconnected.hasNext()){
            Map.Entry<UUID,Long> entry=disconnected.next();
            if(ticks<entry.getValue()&&a.match.state()==Match.State.LIVE)continue;
            UUID id=entry.getKey();
            disconnected.remove();
            players.remove(id,a);
            expiredReconnects.add(id);
        }
        if(!expiredReconnects.isEmpty())a.match.leaveTogether(expiredReconnects);
        if(a.resetting||a.match.members().isEmpty()&&a.match.state()==Match.State.WAITING)return;
        if(a.match.test()&&a.match.members().isEmpty()){abort(a);return;}
        Match.State old=a.match.state();Match.Flux oldFlux=a.match.flux();boolean expired=a.match.anchorsExpired();
        Match.ClassicPhase oldClassicPhase=a.match.classicPhase();
        Fracture.Phase oldPhase=a.match.fracture()==null?null:a.match.fracture().phase();
        if(a.mode==Match.Mode.BLITZ&&a.match.state()==Match.State.LIVE){
            int mSec=a.match.seconds();
            long nowMs=System.currentTimeMillis();
            if(mSec>=Blitz2Rules.GRACE_SECONDS&&blitzDrainAnnounced.add(a.id)){
                for(Match.Member pm:a.match.members()){
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl!=null&&pl.isOnline())actionBarRouter.pushAlert(pm.id,BlitzMessages.DRAIN_ACTIVE,ActionBarRouter.P2_ALERT,nowMs,2200L);
                }
            }
            if(mSec>0&&mSec%45==0){
                int tipIdx=blitzTipIndex.merge(a.id,1,Integer::sum)-1;
                String tip=BlitzMessages.tipAt(tipIdx);
                for(Match.Member pm:a.match.members()){
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl!=null&&pl.isOnline())actionBarRouter.pushAlert(pm.id,tip,ActionBarRouter.P3_INFO,nowMs,2500L);
                }
            }
            if(mSec>=Blitz2Rules.GRACE_SECONDS){
                for(Match.Member pm:a.match.members()){
                    if(!pm.alive())continue;
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl==null||!pl.isOnline())continue;
                    boolean inVault=a.relay!=null&&pl.getWorld()==a.world&&pl.getLocation().distanceSquared(a.relay)<=25.0;
                    if(inVault){
                        blitz2Rules.freezeDrain(pm.id,nowMs,blitz2Rules.vaultFreezeMs(pm.team));
                        actionBarRouter.pushAlert(pm.id,BlitzMessages.VAULT_ACTION,ActionBarRouter.P3_INFO,nowMs,1400L);
                        if(mSec%3==0)a.match.rewardIncursion(pm.id,4);
                        continue;
                    }
                    if(blitz2Rules.isDrainFrozen(pm.id,nowMs)){
                        blitz2Rules.updateIslandTimer(pm.id,false,mSec,nowMs);
                        continue;
                    }
                    boolean onOwnIsland=pm.team>=0&&pm.team<a.spawn.length&&a.spawn[pm.team]!=null&&pl.getWorld()==a.world&&pl.getLocation().distanceSquared(a.spawn[pm.team])<=144.0;
                    boolean antiCamper=blitz2Rules.updateIslandTimer(pm.id,onOwnIsland,mSec,nowMs);
                    int drain=blitz2Rules.pollDrain(pm.id,mSec,nowMs,blitz2Rules.isDoubleDrain(pm.id,nowMs),antiCamper);
                    if(drain>0&&pm.credits()>0){
                        a.match.spend(pm.id,Math.min(drain,pm.credits()));
                        if(antiCamper)actionBarRouter.pushAlert(pm.id,BlitzMessages.ANTI_CAMPER_WARN,ActionBarRouter.P2_ALERT,nowMs,1800L);
                    }
                    // RadialRadiation tick (BLITZ "Impuesto de Cobardía")
                    if(a.relay!=null&&pl.getWorld()==a.world){
                        double rxC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getX();
                        double rzC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getZ();
                        double ryC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?FalloutMapBuilder.MID_Y:a.relay.getY();
                        double rBase=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?Math.max(RadialRadiation.DEFAULT_BASE_RADIUS,FalloutMapBuilder.RADIAL_BASE_RADIUS):RadialRadiation.DEFAULT_BASE_RADIUS;
                        double rSafe=radialRadiation.safeRadiusFor(rBase,mSec);
                        double rCeil=radialRadiation.ceilingYFor(ryC);
                        RadialRadiation.TickResult rrRes=radialRadiation.tickPlayer(
                            pm.id,RadialRadiation.Mode.BLITZ,true,
                            pl.getLocation().getX(),pl.getLocation().getY(),pl.getLocation().getZ(),
                            rxC,rzC,rSafe,rCeil,
                            pm.credits(),blitzMillionaire.isMillionaire(pm.id),nowMs);
                        if(rrRes.outsideSafeCylinder){
                            if(rrRes.goldDrainedToBank>0){
                                a.match.spend(pm.id,rrRes.goldDrainedToBank);
                                blitzBank.addToPool(rrRes.goldDrainedToBank);
                            }
                            if(rrRes.damage>0.0){
                                double nh=Math.max(0.0,pl.getHealth()-rrRes.damage);
                                if(nh<=0.0)defeat(pl,a,rrRes.killAttribution);
                                else pl.setHealth(nh);
                            }
                            if(rrRes.actionBar!=null)actionBarRouter.pushAlert(pm.id,rrRes.actionBar,ActionBarRouter.P1_CRITICAL,nowMs,1400L);
                        }
                    }
                    // BlitzMillionaire activity tracking & automatic 40s draw / 90s cycle dividend
                    if(bedAdminGui.isMillionaireEnabled()){
                        if(!onOwnIsland&&blitzMillionaire.isMillionaire(pm.id)){
                            blitzMillionaire.markActivity(pm.id);
                        }
                        if(blitzMillionaire.currentId()==null&&blitzMillionaire.canAssignNow(mSec,a.match.members().size(),a.match.test())){
                            java.util.List<UUID> aliveList=new java.util.ArrayList<>();
                            for(Match.Member am:a.match.members())if(am.alive())aliveList.add(am.id);
                            UUID picked=blitzMillionaire.pickCandidate(aliveList,mSec,a.match.test(),mSec);
                            if(picked!=null){
                                Match.Member pickedM=a.match.member(picked);
                                blitzMillionaire.crown(picked,pickedM==null?0:pickedM.team,mSec);
                                Player pp=Bukkit.getPlayer(picked);
                                if(pp!=null){
                                    announceMillionaireCrowned(a,pp,a.match.test());
                                }
                            }
                        }else if(blitzMillionaire.isMillionaire(pm.id)){
                            int remCycle=blitzMillionaire.remainingCycleSeconds(mSec);
                            double progC=Math.max(0.0,Math.min(1.0,(double)remCycle/Math.max(1,BlitzMillionaire.CYCLE_SECONDS)));
                            bossBarService.pushArenaAlert(a.id,BlitzMillionaire.bossBarText(pl.getName(),BlitzMillionaire.BASE_BOUNTY_GOLD,remCycle,blitzMillionaire.potGold()),progC,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.EVENT,nowMs,1800L);
                            if(!hasInvisibility(pl)){
                                try{if(a.world!=null)a.world.playEffect(pl.getLocation().add(0,0.25,0),Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
                            }
                            boolean bedAlive=pm.team>=0&&blitz2Rules.getBedCharges(pm.team)>0;
                            int div=blitzMillionaire.collectCycleDividend(mSec,bedAlive,pm.credits());
                            if(div>0){
                                int divBoosted=blitzAbilityVote.applyGoldBonus(a.id,div);
                                a.match.grantBlitzGold(pm.id,divBoosted);
                                MatchFeedback.action(pl,"\u00a76\u2726 Dividendo Millonario \u00a7e+"+divBoosted+" Oro");
                            }
                        }
                    }
                    if(pm.credits()>=Blitz2Rules.DEBT_RESET_GOLD)blitz2Rules.resetDebtFalls(pm.id);
                    if(pm.credits()<Blitz2Rules.LOW_GOLD_WARNING&&pm.credits()>0){
                        Sound low=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                        if(low!=null)pl.playSound(pl.getLocation(),low,0.35f,0.6f);
                        if(drain>0)actionBarRouter.pushAlert(pm.id,BlitzMessages.lowGoldWarning(pm.credits()),ActionBarRouter.P2_ALERT,nowMs,1500L);
                    }else if(Blitz2Rules.hasBounty(pm.credits(),0)){
                        try{if(a.world!=null)a.world.playEffect(pl.getLocation().add(0,0.6,0),Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
                        if(mSec%10==0)actionBarRouter.pushAlert(pm.id,BlitzMessages.BOUNTY_ALERT,ActionBarRouter.P3_INFO,nowMs,1600L);
                    }
                    int bk=blitz2Rules.checkBankruptcy(pm.id,pm.credits(),nowMs);
                    if(bk>0){
                        a.match.rewardIncursion(pm.id,bk);
                        actionBarRouter.pushAlert(pm.id,BlitzMessages.insuranceSaved(bk),ActionBarRouter.P2_ALERT,nowMs,2000L);
                    }else if(bk<0){
                        int livesNow=blitz2Rules.getBedCharges(pm.team);
                        Blitz2Rules.BankruptcyOutcome outcome=Blitz2Rules.resolveBankruptcy(livesNow);
                        if(outcome==Blitz2Rules.BankruptcyOutcome.RESCUE_LIFE_LOST){
                            int rem=blitz2Rules.applyDebtBedPenalty(pm.team);
                            a.match.grantBlitzGold(pm.id,Blitz2Rules.BANKRUPTCY_RESCUE_GOLD);
                            nemesisFeed.markBankruptcySurvivor(a.id,pm.id);
                            pl.sendMessage(Blitz2Rules.BANKRUPTCY_RESCUE_CHAT);
                            Sound penSnd=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                            if(penSnd!=null)pl.playSound(pl.getLocation(),penSnd,1.0f,0.6f);
                            String tNameB=ExperienceService.teamName(pm.team);
                            if(rem<=0){
                                if(a.usesBeds()&&a.beds[pm.team]!=null)a.beds[pm.team].remove();
                                if(a.anchor[pm.team]!=null)a.anchor[pm.team].getBlock().setType(Material.AIR,false);
                                a.match.destroy(null,pm.team);
                                signal(a,"blitz-event",95,ChatColor.RED+""+ChatColor.BOLD+"\u2715 CAMA DESTRUIDA \u2022 "+tNameB,1.0,4000L);
                                broadcastRaw(a,BlitzMessages.bedDestroyed(teamColorCode(pm.team)+tNameB,"Quiebra"));
                            }else{
                                String chB=Blitz2Rules.formatNexusCharges(rem);
                                signal(a,"blitz-event",85,ChatColor.RED+"Quiebra \u2022 "+tNameB+" "+chB,((double)rem)/Blitz2Rules.BED_MAX_CHARGES,3000L);
                            }
                            actionBarRouter.pushAlert(pm.id,ChatColor.RED+"\u2716 \u00a1Quiebra! -1 vida \u00b7 \u00a76+30 Oro",ActionBarRouter.P1_CRITICAL,nowMs,2400L);
                        }else{
                            blitzBank.addToPool(BlitzBank.BANKRUPTCY_POOL_BONUS);
                            pl.sendMessage(Blitz2Rules.BANKRUPTCY_FINAL_CHAT);
                            actionBarRouter.pushAlert(pm.id,BlitzMessages.BANKRUPTCY_DEAD,ActionBarRouter.P1_CRITICAL,nowMs,2200L);
                            defeat(pl,a,null,true);
                        }
                    }else if(pm.credits()==0){
                        actionBarRouter.pushAlert(pm.id,BlitzMessages.BANKRUPTCY_GRACE,ActionBarRouter.P1_CRITICAL,nowMs,1800L);
                    }
                }
            }
            for(int win:BlitzMiniEvents.WINDOW_SECONDS){
                String wk=a.id+":"+win;
                if(mSec>=win&&!blitzWindowTriggered.contains(wk)){
                    blitzWindowTriggered.add(wk);
                    BlitzMiniEvents.MiniEvent picked=BlitzMiniEvents.rollEvent(mSec,blitzLastCommonEvent.get(a.id),blitzNightGoldUsed.contains(a.id),new java.util.Random());
                    triggerBlitzMiniEvent(a,picked);
                    break;
                }
            }
            BlitzMiniEvents.MiniEvent active=blitzActiveMiniEvent.get(a.id);
            long ends=blitzMiniEventEndsMs.getOrDefault(a.id,0L);
            if(active!=null&&nowMs>=ends){
                blitzActiveMiniEvent.remove(a.id);blitzMiniEventEndsMs.remove(a.id);
                if(active==BlitzMiniEvents.MiniEvent.NIGHT_GOLD){
                    for(Match.Member pm:a.match.members()){
                        Player pl=Bukkit.getPlayer(pm.id);
                        if(pl!=null&&pl.isOnline()){
                            try{pl.resetPlayerTime();}catch(Throwable ignored){}
                            actionBarRouter.pushAlert(pm.id,BlitzMessages.nightGoldEndAlert(),ActionBarRouter.P2_ALERT,nowMs,1600L);
                        }
                    }
                }
            }
            if(a.world!=null&&a.relay!=null&&mSec%2==0){
                int ringPts=Blitz2Rules.phaseAt(mSec)==Blitz2Rules.Phase.BOVEDA_ABIERTA?6:3;
                for(int ri=0;ri<ringPts;ri++){
                    double ang=(mSec*0.4)+ri*(2*Math.PI/ringPts);
                    Location rl=a.relay.clone().add(Math.cos(ang)*3.5,0.4,Math.sin(ang)*3.5);
                    try{a.world.playEffect(rl,studioEffect("FLAME",Effect.MOBSPAWNER_FLAMES),0);}catch(Throwable ignored){}
                }
                long lastUntil=blitzBankLastUntil.getOrDefault(a.id,0L);
                for(org.bukkit.entity.Entity en:a.world.getNearbyEntities(a.relay,6,6,6)){
                    if(en instanceof ArmorStand&&en.getCustomName()!=null&&en.getCustomName().contains("LA BANCA")){
                        if(nowMs>=lastUntil)en.setCustomName(ChatColor.GOLD+""+ChatColor.BOLD+"LA BANCA \u00a78\u2022 \u00a7ePozo: "+blitzBank.pool()+" Oro");
                        try{a.world.playEffect(en.getLocation().add(0,0.4,0),blitzBank.pool()>=150?studioEffect("FLAME",Effect.MOBSPAWNER_FLAMES):studioEffect("HAPPY_VILLAGER",Effect.MOBSPAWNER_FLAMES),0);}catch(Throwable ignored){}
                    }else if(en instanceof org.bukkit.entity.Villager){
                        Player nearest=null;double best=25.0;
                        for(Match.Member pm:a.match.members()){
                            Player pl=Bukkit.getPlayer(pm.id);
                            if(pl!=null&&pl.isOnline()&&pl.getWorld()==a.world){
                                double d=pl.getLocation().distanceSquared(en.getLocation());
                                if(d<=best){best=d;nearest=pl;}
                            }
                        }
                        if(nearest!=null){
                            Location el=en.getLocation(),nl=nearest.getLocation();
                            double dx=nl.getX()-el.getX(),dz=nl.getZ()-el.getZ();
                            float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
                            el.setYaw(yaw);try{en.teleport(el);}catch(Throwable ignored){}
                        }
                    }
                }
            }
            if(active==BlitzMiniEvents.MiniEvent.NIGHT_GOLD){
                for(Match.Member pm:a.match.members()){
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl!=null&&pl.isOnline()&&a.world!=null){
                        try{a.world.playEffect(pl.getLocation().add(0,1.6,0),Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
                    }
                }
            }
            if(active==BlitzMiniEvents.MiniEvent.CENTER_SPARKS&&mSec%3==0&&a.relay!=null){
                for(Match.Member pm:a.match.members()){
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl!=null&&pl.isOnline()&&pm.alive()&&pl.getWorld()==a.world&&pl.getLocation().distanceSquared(a.relay)<=25.0){
                        a.match.rewardIncursion(pm.id,3);
                        actionBarRouter.pushAlert(pm.id,ChatColor.GOLD+"\u2726 Chispas del Centro: +3 Oro",ActionBarRouter.P3_INFO,nowMs,1400L);
                    }
                }
            }
        }
        if(a.mode==Match.Mode.CLASSIC&&a.match.state()==Match.State.LIVE){
            int mSec=a.match.seconds();
            long nowMs=System.currentTimeMillis();
            if(TacticalEmyRules.isPulseWarning(mSec,TacticalEmyRules.PULSE_FIRST_SEC)
                    ||TacticalEmyRules.isPulseWarning(mSec,TacticalEmyRules.PULSE_SECOND_SEC)){
                String warnMsg=ChatColor.AQUA+"\u26a1 Suministro en el Centro en breve";
                for(Match.Member pm:a.match.members()){
                    Player pl=Bukkit.getPlayer(pm.id);
                    if(pl!=null&&pl.isOnline()){
                        actionBarRouter.pushAlert(pm.id,warnMsg,ActionBarRouter.P2_ALERT,nowMs,1800L);
                    }
                }
            }
            // Captura real de Suministro Central (P1, 2.5s) y Regreso a Base (P1, 3.0s)
            boolean pulseOpen=(mSec>=TacticalEmyRules.PULSE_FIRST_SEC&&mSec<TacticalEmyRules.PULSE_FIRST_SEC+45)
                    ||(mSec>=TacticalEmyRules.PULSE_SECOND_SEC&&mSec<TacticalEmyRules.PULSE_SECOND_SEC+45);
            String pulseKey=a.id+":"+(mSec>=TacticalEmyRules.PULSE_SECOND_SEC?"2":"1");
            for(Match.Member pm:a.match.members()){
                Player pl=Bukkit.getPlayer(pm.id);
                if(pl==null||!pl.isOnline())continue;
                if(pm.alive()&&pulseOpen&&!pulseClaimed.contains(pulseKey)&&a.relay!=null&&pl.getWorld()==a.world
                        &&pl.getLocation().distanceSquared(a.relay)<=12.25){
                    Long st=pulseCaptureStart.computeIfAbsent(pm.id,k->nowMs);
                    if(TacticalEmyRules.isPulseCaptureComplete(st,nowMs,false)){
                        pulseClaimed.add(pulseKey);pulseCaptureStart.remove(pm.id);
                        PotionEffectType spd=effectType("SPEED","SPEED");
                        for(Match.Member tm:a.match.members())if(tm.team==pm.team&&tm.alive()){
                            Player tp=Bukkit.getPlayer(tm.id);
                            if(tp!=null&&tp.isOnline()){
                                tp.getInventory().addItem(new ItemStack(Material.EMERALD,TacticalEmyRules.PULSE_REWARD_EMERALDS));
                                if(spd!=null)tp.addPotionEffect(new PotionEffect(spd,TacticalEmyRules.PULSE_SPEED_SECONDS*20,0,true),true);
                                actionBarRouter.pushAlert(tm.id,ChatColor.GREEN+"\u2713 Suministro Central capturado (+2 Esmeraldas)",ActionBarRouter.P1_CRITICAL,nowMs,2000L);
                            }
                        }
                    }else{
                        actionBarRouter.pushAlert(pm.id,ChatColor.AQUA+"\u26a1 Capturando Suministro Central...",ActionBarRouter.P1_CRITICAL,nowMs,1000L);
                    }
                }else{
                    pulseCaptureStart.remove(pm.id);
                }
                if(pm.alive()&&activeRecallStart.containsKey(pm.id)){
                    if(TacticalEmyRules.isRecallComplete(activeRecallStart.get(pm.id),nowMs,false,false)){
                        activeRecallStart.remove(pm.id);
                        if(pm.team>=0&&pm.team<a.spawn.length&&a.spawn[pm.team]!=null)teleport(pl,a.spawn[pm.team]);
                        actionBarRouter.pushAlert(pm.id,ChatColor.GREEN+"\u2713 Regreso a Base completado",ActionBarRouter.P1_CRITICAL,nowMs,1800L);
                    }else{
                        actionBarRouter.pushAlert(pm.id,ChatColor.YELLOW+"\u231b Regresando a base... no te muevas",ActionBarRouter.P1_CRITICAL,nowMs,1000L);
                    }
                }
                String nextAb=actionBarRouter.nextToSend(pm.id,nowMs);
                if(nextAb!=null)MatchFeedback.action(pl,nextAb);
            }
        }
        Set<UUID> near=new HashSet<>();int relay=-1;
        Iterator<Map.Entry<Arena.Cell,Long>> temp=a.temporary.entrySet().iterator();
        while(temp.hasNext()){Map.Entry<Arena.Cell,Long> e=temp.next();if(e.getValue()<=ticks){Block b=e.getKey().block(a.world);if(b.getType()==Material.GLASS)b.setType(Material.AIR,false);temp.remove();}}
        if(old==Match.State.LIVE){
            for(Match.Member m:new ArrayList<>(a.match.members())){
                Player p=Bukkit.getPlayer(m.id);if(p==null||!m.active())continue;
                Long rUntil=respawningUntil.get(m.id);
                if(rUntil!=null){
                    if(ticks<rUntil){
                        long left=rUntil-ticks;
                        MatchFeedback.action(p,ChatColor.YELLOW+"Reapareces en "+ChatColor.WHITE+left+"s"+ChatColor.YELLOW+"...");
                        playCue(p,io.recodex.bedwars.platform.audio.SoundCue.COUNTDOWN_TICK);
                    }else{
                        respawningUntil.remove(m.id);
                        if(a.match.team(m.team).anchor()){
                            p.setGameMode(GameMode.SURVIVAL);
                            p.setCanPickupItems(true);
                            kit(p,a,m);
                            if(a.mode==Match.Mode.BLITZ){
                                BlitzAbilityVote.Ability rAb=blitzAbilityVote.activeOf(a.id);
                                if(rAb==BlitzAbilityVote.Ability.LIGHT_STEP)effect(p,"SPEED","SPEED",12000,0);
                                else if(rAb==BlitzAbilityVote.Ability.SAFE_VAULT)effect(p,"RESISTANCE","DAMAGE_RESISTANCE",BlitzAbilityVote.SAFE_VAULT_RESPAWN_RES_TICKS,0);
                                else if(rAb==BlitzAbilityVote.Ability.VIGOR)effect(p,"ABSORPTION","ABSORPTION",BlitzAbilityVote.VIGOR_ABSORPTION_TICKS,0);
                            }
                            if(a.mode==Match.Mode.FRACTURE){
                                effect(p,"SPEED","SPEED",passiveRiftCards.respawnSpeedTicks(m.id),0);
                                if(passiveRiftCards.activeCard(m.id)==PassiveRiftCards.Card.SUPPLY_FAST)p.getInventory().addItem(teamBlock(false,m.team,PassiveRiftCards.RESPAWN_EXTRA_WOOL));
                            }
                            getServer().getScheduler().runTaskLater(this,()->{if(p.isOnline()&&arena(p)==a&&live(p,a))p.setCanPickupItems(true);},1L);
                            MatchFeedback.action(p,ChatColor.GREEN+"\u00a1De vuelta en tu base!");
                        }else{
                            finishElimination(p,a);
                        }
                    }
                    continue;
                }
                Location loc=p.getLocation();
                if(!a.inside(loc)){
                    if(a.match.state()==Match.State.FINISHED){
                        p.setFallDistance(0f);p.setVelocity(new org.bukkit.util.Vector(0,0,0));
                        Location safe=(m.team>=0&&m.team<a.spawn.length&&a.spawn[m.team]!=null)?a.spawn[m.team]:a.relay;
                        if(safe!=null)teleport(p,safe);
                        continue;
                    }
                    defeat(p,a,null);continue;
                }
                if(!a.physical()&&loc.distanceSquared(a.generator[m.team])<=36)near.add(m.id);
                if(loc.distanceSquared(a.relay)<=16){if(relay==-1)relay=m.team;else if(relay!=m.team)relay=-2;}
            }
        }
        Iterator<Map.Entry<Projectile,Long>> arrows=a.projectiles.entrySet().iterator();
        while(arrows.hasNext()){Map.Entry<Projectile,Long> arrow=arrows.next();
            if(!arrow.getKey().isValid()||ticks>=arrow.getValue()||a.match.state()!=Match.State.LIVE){arrow.getKey().remove();arrows.remove();}}
        a.match.tick(near,a.physical()?-1:relay);
        incursions.tick(a);
        if(a.economy!=null&&a.mode!=Match.Mode.BLITZ&&a.match.state()==Match.State.LIVE){
            Map<Integer,Integer> fm=new HashMap<>();
            for(int ti=0;ti<a.spawn.length;ti++)fm.put(ti,teamForgeLevel.getOrDefault(tKey(a,ti),0));
            boolean turbo=classicPlus()&&getConfig().getBoolean("classic.plus.turbo-gens",true);
            a.economy.tick(a.match.seconds(),fm,turbo);
        }
        if(a.mode==Match.Mode.CLASSIC&&a.match.state()==Match.State.LIVE)tickClassicUpgradesAndTraps(a);
        if(a.mode==Match.Mode.BLITZ&&a.match.state()==Match.State.LIVE){
            int pulseInt=getConfig().getInt("modes.blitz.resource-pulse.pulse-interval-seconds",35);
            int elapsed=a.match.seconds();
            long nowMs=System.currentTimeMillis();
            boolean incOn=getConfig().getBoolean("modes.blitz.incursion.enabled",true);
            int incStart=getConfig().getInt("modes.blitz.incursion.incursion-start-seconds",120);
            double incRad=getConfig().getDouble("modes.blitz.incursion.radius",12.0);
            double incRadSq=incRad*incRad;
            boolean regOn=getConfig().getBoolean("modes.blitz.inner-regen.enabled",true)&&!io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzFlow.isRegenDisabled(elapsed);
            Blitz2Rules.Phase b2Phase=Blitz2Rules.phaseAt(elapsed);
            Blitz2Rules.Phase prevB2Phase=lastBlitz2Phase.put(a.id,b2Phase);
            String b2Color=BlitzMessages.phaseColor(b2Phase);
            String b2Display=BlitzMessages.phaseDisplay(b2Phase);
            if(prevB2Phase!=null&&prevB2Phase!=b2Phase){
                String pTitle=b2Color+""+ChatColor.BOLD+b2Display;
                String pEff=BlitzMessages.phaseEffect(b2Phase);
                String barTxt=b2Phase==Blitz2Rules.Phase.BOVEDA_ABIERTA?BlitzMessages.VAULT_BOSSBAR:(pTitle+" \u00a78\u25b8 \u00a7f"+pEff);
                long barTtl=b2Phase==Blitz2Rules.Phase.MUERTE_SUBITA?5000L:4000L;
                signal(a,"blitz-event",70,barTxt,1.0,barTtl);
                Sound phSnd=b2Phase==Blitz2Rules.Phase.MUERTE_SUBITA?resolveSound("ENTITY_LIGHTNING_BOLT_THUNDER","AMBIENCE_THUNDER"):resolveSound("BLOCK_NOTE_BLOCK_PLING","NOTE_PLING");
                if(b2Phase==Blitz2Rules.Phase.MUERTE_SUBITA&&a.world!=null){
                    for(Location al:a.anchor)if(al!=null)try{a.world.playEffect(al.clone().add(0,1.0,0),studioEffect("EXPLOSION_LARGE",Effect.MOBSPAWNER_FLAMES),0);}catch(Throwable ignored){}
                }
                for(Match.Member m:a.match.members()){
                    Player pl=Bukkit.getPlayer(m.id);
                    if(pl!=null&&pl.isOnline()){
                        if(phSnd!=null)pl.playSound(pl.getLocation(),phSnd,0.8f,b2Phase==Blitz2Rules.Phase.MUERTE_SUBITA?0.85f:1.25f);
                        MatchFeedback.titleDuration(pl,pTitle,ChatColor.WHITE+pEff,5,35,10);
                        actionBarRouter.pushAlert(m.id,barTxt,ActionBarRouter.P2_ALERT,nowMs,2400L);
                    }
                }
            }
            org.bukkit.configuration.file.YamlConfiguration blitzEvCfg=yaml("events/blitz.yml");
            int hardCloseSec=blitzEvCfg!=null?blitzEvCfg.getInt("hard-close-seconds",io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzFlow.HARD_CLOSE_SEC):io.recodex.bedwars.platform.blitz.BlitzMechanics.BlitzFlow.HARD_CLOSE_SEC;
            if(elapsed>=hardCloseSec){
                broadcast(a,BlitzMessages.hardCloseMessage(ExperienceService.formatTime(hardCloseSec)));
                abort(a);return;
            }
            double regRad=getConfig().getDouble("modes.blitz.inner-regen.radius",10.0);
            double regRadSq=regRad*regRad;
            long lockMs=getConfig().getLong("modes.blitz.inner-regen.combat-lock-seconds",4L)*1000L;
            boolean anyIncursion=false;
            PotionEffectType haste=effectType("HASTE","FAST_DIGGING");
            for(Match.Member m:a.match.members()){
                if(!m.active())continue;
                Player pl=Bukkit.getPlayer(m.id);
                if(pl==null||!pl.isOnline()||pl.isDead())continue;
                Location loc=pl.getLocation();
                boolean invis=invisHidden.contains(m.id);
                if(incOn&&elapsed>=incStart){
                    for(int t=0;t<a.anchor.length;t++){
                        if(t==m.team||a.anchor[t]==null||!a.match.team(t).anchor())continue;
                        if(io.recodex.bedwars.platform.blitz.BlitzMechanics.IncursionPolicy.isIncursionActive(true,elapsed,incStart,true,invis,loc.distanceSquared(a.anchor[t]),incRadSq)){
                            anyIncursion=true;
                            if(haste!=null)pl.addPotionEffect(new PotionEffect(haste,60,0));
                        }
                    }
                }
                if(regOn&&m.team>=0&&m.team<a.spawn.length&&a.spawn[m.team]!=null){
                    boolean bedAlive=a.match.team(m.team).anchor();
                    long msDmg=blitzState.msSinceLastDamage(m.id,nowMs);
                    if(io.recodex.bedwars.platform.blitz.BlitzMechanics.InnerRegenPolicy.canRegen(true,bedAlive,false,loc.distanceSquared(a.spawn[m.team]),regRadSq,msDmg,lockMs)){
                        double maxHp=20.0;
                        try{maxHp=pl.getMaxHealth();}catch(Throwable ignored){}
                        if(pl.getHealth()<maxHp)pl.setHealth(Math.min(maxHp,pl.getHealth()+1.0));
                    }
                }
            }
            blitzState.setIncursion(a.id,anyIncursion);
            if(anyIncursion)signal(a,"blitz",60,blitzState.hudStatusLine(a.id,elapsed,pulseInt,false),1.0,2500L);
        }
        if(a.match.fracture()!=null&&a.match.state()==Match.State.LIVE)updateFracture(a,oldPhase);
        if(activeIntroTasks.containsKey(a.id))return;
        if(old!=Match.State.LIVE&&a.match.state()==Match.State.LIVE){
            if(introAlreadyPlayed.remove(a.id)||!getConfig().getBoolean("cameras.intro.enabled",true)||a.relay==null||a.world==null||a.match.members().isEmpty()){
                if(!getConfig().getBoolean("cameras.intro.enabled",true)||a.relay==null||a.world==null||a.match.members().isEmpty())
                    getLogger().info("[EMY-BED] Intro omitida en "+a.id+" (transicion automatica): enabled="+getConfig().getBoolean("cameras.intro.enabled",true));
                startPlayers(a);
            }else{
                runIntroThenStart(a,()->startPlayers(a));
                return;
            }
        }
        if(a.mode!=Match.Mode.BLITZ&&a.match.flux()!=oldFlux)broadcast(a,"Pulso: "+a.match.flux()+" · "+fluxInfo(a.match.flux()));
        if(a.mode==Match.Mode.CLASSIC)updateClassicEndgame(a,oldClassicPhase);
        else if(!expired&&a.match.anchorsExpired()){
            if(a.lastBreath())for(ClassicBed bed:a.beds)if(bed!=null)bed.remove();
            if(a.mode!=Match.Mode.BLITZ)broadcast(a,a.usesBeds()?"\u00a7c\u2726 COLAPSO \u00a78\u25b8 \u00a7fTodas las camas pierden su poder de reaparici\u00f3n.":"COLAPSO: todos los nexos pierden su poder de reaparicion.");
        }
        if(a.match.state()==Match.State.LIVE){
            // Grand Final announcement when exactly 2 teams remain alive
            if(!grandFinalAnnounced.contains(a.id)){
                List<Integer> aliveTeams=new ArrayList<>();
                for(int ti=0;ti<a.spawn.length;ti++){
                    for(Match.Member mm:a.match.members())if(mm.team==ti&&mm.alive()){aliveTeams.add(ti);break;}
                }
                if(aliveTeams.size()==2){
                    grandFinalAnnounced.add(a.id);
                    EndgameAndTieBreak.EndMessages em=EndgameAndTieBreak.messagesFor(a.mode);
                    String tA=teamColorCode(aliveTeams.get(0))+ExperienceService.teamName(aliveTeams.get(0));
                    String tB=teamColorCode(aliveTeams.get(1))+ExperienceService.teamName(aliveTeams.get(1));
                    String gfSub=em.grandFinalSubtitle(tA,tB);
                    for(Match.Member mm:a.match.members()){
                        Player pl=Bukkit.getPlayer(mm.id);
                        if(pl!=null&&pl.isOnline()){
                            MatchFeedback.titleDuration(pl,em.grandFinalTitle,gfSub,5,55,10);
                            playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
                        }
                    }
                }
            }
            // Sudden Death (last 90s): destroy remaining beds + center pressure zone (r <= 22)
            if(EndgameAndTieBreak.isSuddenDeathTime(a.match.seconds(),a.match.duration())){
                if(suddenDeathAnnounced.add(a.id)){
                    for(int ti=0;ti<a.spawn.length;ti++){
                        if(a.usesBeds()&&a.beds[ti]!=null)try{a.beds[ti].remove();}catch(Throwable ignored){}
                        if(a.mode==Match.Mode.BLITZ)try{blitz2Rules.applyDebtBedPenalty(ti);blitz2Rules.applyDebtBedPenalty(ti);blitz2Rules.applyDebtBedPenalty(ti);}catch(Throwable ignored){}
                        a.match.destroy(null,ti);
                    }
                    broadcastRaw(a,EndgameAndTieBreak.SUDDEN_DEATH_CHAT);
                    for(Match.Member mm:a.match.members()){
                        Player pl=Bukkit.getPlayer(mm.id);
                        if(pl!=null&&pl.isOnline())playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.BED_DESTROYED);
                    }
                }
                if(a.relay!=null&&a.world!=null){
                    long nowMsSd=System.currentTimeMillis();
                    for(Match.Member mm:a.match.members()){
                        if(!mm.alive())continue;
                        Player pl=Bukkit.getPlayer(mm.id);
                        if(pl==null||!pl.isOnline()||!pl.getWorld().equals(a.world))continue;
                        double d=Math.hypot(pl.getLocation().getX()-a.relay.getX(),pl.getLocation().getZ()-a.relay.getZ());
                        boolean outside=d>EndgameAndTieBreak.CENTER_PRESSURE_RADIUS;
                        if(outside){
                            actionBarRouter.pushAlert(mm.id,EndgameAndTieBreak.OUTSIDE_ACTION_BAR,ActionBarRouter.P1_CRITICAL,nowMsSd,1500L);
                            if(outsideZoneTracker.tickPlayer(mm.id,true)){
                                double hp=pl.getHealth();
                                if(hp<=EndgameAndTieBreak.OUTSIDE_DAMAGE_HP)defeat(pl,a,null,true);
                                else try{pl.setHealth(Math.max(0.5,hp-EndgameAndTieBreak.OUTSIDE_DAMAGE_HP));}catch(Throwable ignored){}
                            }
                        }else{
                            outsideZoneTracker.clear(mm.id);
                        }
                    }
                }
            }
            // Deterministic tie-break before Match.tick() can emit a draw at 00:00
            if(a.match.seconds()>=a.match.duration()-1){
                List<EndgameAndTieBreak.TeamSnapshot> snaps=new ArrayList<>();
                for(int ti=0;ti<a.spawn.length;ti++){
                    int alive=0,gold=0,fks=0,ks=0;double hpSum=0.0;
                    for(Match.Member mm:a.match.members()){
                        if(mm.team!=ti)continue;
                        gold+=mm.credits();fks+=mm.finals();ks+=mm.kills();
                        if(mm.alive()){
                            alive++;
                            Player pl=Bukkit.getPlayer(mm.id);
                            if(pl!=null&&pl.isOnline())hpSum+=Math.max(0.0,pl.getHealth());
                        }
                    }
                    if(alive>0){
                        boolean bedAlive=a.match.team(ti).anchor();
                        int bedLives=a.mode==Match.Mode.BLITZ?blitz2Rules.getBedCharges(ti):(bedAlive?1:0);
                        snaps.add(new EndgameAndTieBreak.TeamSnapshot(ti,bedAlive,bedLives,alive,gold,fks,ks,hpSum));
                    }
                }
                if(!snaps.isEmpty()){
                    EndgameAndTieBreak.TieBreakResult tb=EndgameAndTieBreak.resolveTieBreak(a.mode,snaps);
                    tieBreakReason.put(a.id,tb.reason);
                    a.match.forceFinish(tb.winnerTeam);
                }
            }
        }
        if(a.match.state()==Match.State.FINISHED){
            if(a.match.winner()<0){
                List<EndgameAndTieBreak.TeamSnapshot> snaps=new ArrayList<>();
                for(int ti=0;ti<a.spawn.length;ti++){
                    int alive=0,gold=0,fks=0,ks=0;double hpSum=0.0;
                    for(Match.Member mm:a.match.members()){
                        if(mm.team!=ti)continue;
                        gold+=mm.credits();fks+=mm.finals();ks+=mm.kills();
                        if(mm.alive()){alive++;Player pl=Bukkit.getPlayer(mm.id);if(pl!=null&&pl.isOnline())hpSum+=Math.max(0.0,pl.getHealth());}
                    }
                    if(alive>0)snaps.add(new EndgameAndTieBreak.TeamSnapshot(ti,a.match.team(ti).anchor(),a.mode==Match.Mode.BLITZ?blitz2Rules.getBedCharges(ti):1,alive,gold,fks,ks,hpSum));
                }
                if(!snaps.isEmpty()){
                    EndgameAndTieBreak.TieBreakResult tb=EndgameAndTieBreak.resolveTieBreak(a.mode,snaps);
                    tieBreakReason.put(a.id,tb.reason);
                    a.match.forceFinish(tb.winnerTeam);
                }
            }
            if(a.finishAt<0){
                if(!a.match.test()&&a.match.winner()>=0){
                    for(Match.Member mm:a.match.members()){
                        if(mm.team==a.match.winner())statsRepo.recordWin(mm.id);
                        else statsRepo.recordLoss(mm.id);
                        saveStatsAsync(mm.id);
                    }
                }
                clearIslandNpcs(a);
                a.clearEconomy();
                a.finishAt=ticks+7;if(results!=null&&!a.match.test())try{results.record(a.match);}catch(IOException ex){getLogger().warning("Resultado no guardado: "+ex.getMessage());}
                if(!a.match.test()){
                    int wt=a.match.winner();
                    long winCoins=applyEcoMult(getConfig().getLong("economy.rewards.win",80L));
                    long partCoins=applyEcoMult(getConfig().getLong("economy.rewards.participation",15L));
                    for(Match.Member mm:a.match.members()){
                        Player pl=Bukkit.getPlayer(mm.id);
                        String nm=pl!=null?pl.getName():null;
                        long reward=(wt>=0&&mm.team==wt)?winCoins:partCoins;
                        if(economyManager!=null){
                            economyManager.give(mm.id,reward);
                            if(pl!=null)msg(pl,"\u00a76+"+reward+" monedas \u00a77("+(wt>=0&&mm.team==wt?"Victoria":"Participaci\u00f3n")+")");
                        }
                        playerRegistry.recordMatch(mm.id,nm,a.id,a.mode.name(),(wt>=0&&mm.team==wt)?"VICTORIA":"DERROTA",reward,System.currentTimeMillis());
                        if(legendTop!=null&&wt>=0&&mm.team==wt)legendTop.recordStat(mm.id,nm,LegendBalloonsTop.Metric.WINS,1);
                        if(cosmeticsManager!=null&&wt>=0&&mm.team==wt&&pl!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)&&getConfig().getBoolean("cosmetics.victory-effects",true)){cosmeticsManager.playVictoryEffect(mm.id,pl.getLocation());playVictoryAnimation(a,pl,wt);}
                    }
                    savePlayerRegistryAsync();
                }
                for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null){
                    playCue(pl,a.match.winner()==m.team?io.recodex.bedwars.platform.audio.SoundCue.VICTORY:io.recodex.bedwars.platform.audio.SoundCue.DEFEAT);
                    int wt=a.match.winner();
                    EndgameAndTieBreak.EndMessages em=EndgameAndTieBreak.messagesFor(a.mode);
                    String wtName=wt<0?"":(teamColorCode(wt)+ExperienceService.teamName(wt));
                    if(wt==m.team)MatchFeedback.title(pl,em.winTitle,em.winSubtitle);
                    else MatchFeedback.title(pl,em.loseTitle,em.loseSubtitle(wtName));
                    if(visual(pl)!=VisualProfile.COMPETITIVE&&pl.getGameMode()==GameMode.SPECTATOR&&a.relay!=null&&!studioTours.containsKey(pl.getUniqueId())){
                        try{beginTour(pl,a,true);}catch(IllegalArgumentException ignored){}
                    }
                }}
                String tbWhy=tieBreakReason.remove(a.id);
                if(a.match.winner()>=0&&tbWhy!=null){
                    broadcastRaw(a,EndgameAndTieBreak.formatTieBreakLine(ExperienceService.teamName(a.match.winner()),tbWhy));
                }else if(a.match.winner()>=0){
                    broadcastRaw(a,EndgameAndTieBreak.messagesFor(a.mode).winTitle+" \u00a78\u00b7 \u00a7f"+teamColorCode(a.match.winner())+ExperienceService.teamName(a.match.winner()));
                }
                if((a.mode==Match.Mode.CLASSIC||a.mode==Match.Mode.BLITZ)&&a.match.winner()>=0)launchVictoryFireworks(a,a.match.winner());
                if(a.mode==Match.Mode.CLASSIC){
                    for(Match.Member m:a.match.members()){lastPlayedArena.put(m.id,a.id);Player pl=Bukkit.getPlayer(m.id);if(pl!=null)sendPostMatchButtons(pl);}
                }
            }
            if(ticks>=a.finishAt){abort(a);return;}
        }
        if(a.mode==Match.Mode.CLASSIC)classicBar(a);
        else renderBossBar(a);
        for(Match.Member m:a.match.members()){
            Player p=Bukkit.getPlayer(m.id);if(p==null)continue;
            if(a.mode==Match.Mode.CLASSIC&&a.match.state()==Match.State.LIVE&&m.alive()){
                UUID tid=trackerTargets.get(m.id);
                if(tid!=null){
                    Player tp=Bukkit.getPlayer(tid);
                    Match.Member tmm=a.match.member(tid);
                    if(tp==null||!tp.isOnline()||tmm==null||!tmm.active()||!tp.getWorld().equals(a.world)){
                        trackerTargets.remove(m.id);
                    }else{
                        p.setCompassTarget(tp.getLocation());
                        ItemStack inHand=p.getItemInHand();
                        if(inHand!=null&&inHand.getType()==Material.COMPASS){
                            int dist=(int)Math.round(Math.sqrt(tp.getLocation().distanceSquared(p.getLocation())));
                            actionBarRouter.pushAlert(m.id,ChatColor.AQUA+"\u27a4 "+tp.getName()+" \u00b7 "+teamColorCode(tmm.team)+ExperienceService.teamName(tmm.team)+ChatColor.GRAY+" \u00b7 "+dist+"m",ActionBarRouter.P3_INFO,System.currentTimeMillis(),1500L);
                        }
                    }
                }
            }
            if(old==Match.State.COUNTDOWN&&!a.inside(p.getLocation()))teleport(p,a.relay);
            if(a.mode==Match.Mode.CLASSIC&&a.match.state()==Match.State.COUNTDOWN){
                int cd=a.match.countdown();
                if(cd==10||(cd>=1&&cd<=5)){
                    String col=cd==1?"\u00a7c":cd<=3?"\u00a76":"\u00a7e";
                    MatchFeedback.title(p,col+"\u00a7l"+cd,"\u00a77La partida est\u00e1 por iniciar");
                }
            }
            InventoryHolder holder=p.getOpenInventory().getTopInventory().getHolder();
            if(holder instanceof Shop&&validShop(p,(Shop)holder))renderShop(p,(Shop)holder);
            Hud h=huds.get(m.id);if(h!=null){
                io.recodex.bedwars.platform.hud.HudDirector director=experience.directorFor(m.id,40);
                director.setProfile(visual(p));
                if(a.mode==Match.Mode.BLITZ&&a.match.state()==Match.State.LIVE&&m.alive()){
                    long nowHud=System.currentTimeMillis();
                    int[] ch=new int[a.spawn.length];
                    for(int i=0;i<ch.length;i++)ch[i]=blitz2Rules.getBedCharges(i);
                    boolean ngHud=blitzActiveMiniEvent.get(a.id)==BlitzMiniEvents.MiniEvent.NIGHT_GOLD&&nowHud<blitzMiniEventEndsMs.getOrDefault(a.id,0L);
                    String dTag=Blitz2Rules.drainLabel(a.match.seconds(),m.credits(),blitz2Rules.isDrainFrozen(m.id,nowHud),blitz2Rules.isDoubleDrain(m.id,nowHud),blitz2Rules.isAntiCamper(m.id,nowHud));
                    h.updateBlitz(p,a,m,director,scoreboardTitleAnim(),blitzBank.pool(),dTag,ch,0,ngHud);
                }else{
                    h.update(p,a,m,director,scoreboardTitleAnim());
                }
            }
            if(a.mode==Match.Mode.CLASSIC)updateClassicTablist(p,a,m);
            else if(a.mode==Match.Mode.BLITZ)updateBlitzTablist(p,a,m);
            if(a.mode==Match.Mode.CLASSIC&&a.match.state()==Match.State.LIVE&&m.alive()&&ticks%2==0){
                int defCount=bedDefenseCount.getOrDefault(tKey(a,m.team),0);
                boolean exposed=io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicBedGuard.isExposed(a.match.team(m.team).anchor(),defCount,a.match.seconds());
                if(exposed&&(h==null||h.notifications.active(System.currentTimeMillis())==null)){
                    MatchFeedback.action(p,io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicBedGuard.EXPOSED_ACTION_BAR);
                }
            }
            if(a.match.state()==Match.State.LIVE&&!m.alive()&&p.getGameMode()==GameMode.SPECTATOR){
                enforceSpectatorTeamCam(p,a,m);
            }
            if(live(p,a)){
                if(a.match.fracture()==null&&a.match.team(m.team).path()==Match.Path.SURGE)p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,50,0),true);
                if(a.match.fracture()!=null)cardEffects(p,a,m);
            }
        }
    }
    private final Set<String> bedsDestroyedArenas=new HashSet<>();
    private void destroyAllClassicBeds(Arena a){
        if(a==null||!bedsDestroyedArenas.add(a.id))return;
        for(int t=0;t<a.beds.length;t++){
            if(a.beds[t]!=null)a.beds[t].remove();
            removeTeamIslandBalloon(a,t);
            removeBedHolo(a,t);
        }
        clearBedHolos(a);
        broadcast(a,"\u00a7c\u00a7l\u00a1CAMAS DESTRUIDAS! \u00a77Ya no podr\u00e1s reaparecer.");
        notifyHud(a,-1,"phase",io.recodex.bedwars.platform.hud.NotificationQueue.Priority.CRITICAL,"\u00a1Camas destruidas!",5000);
        Sound cue=resolveSound("ENTITY_ENDER_DRAGON_GROAN","ENDERDRAGON_GROWL");
        for(Match.Member m:a.match.members()){
            Player pl=Bukkit.getPlayer(m.id);
            if(pl==null)continue;
            MatchFeedback.title(pl,"\u00a7c\u00a7l\u00a1CAMAS DESTRUIDAS!","\u00a77Ya no reaparecer\u00e1s");
            if(cue!=null)pl.playSound(pl.getLocation(),cue,0.6f,1.0f);
            else playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.BED_DESTROYED);
        }
    }
    private void updateClassicEndgame(Arena a,Match.ClassicPhase previous){
        Match match=a.match;
        if(match.state()!=Match.State.LIVE)return;
        Match.ClassicPhase phase=match.classicPhase();
        if(bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.CLASSIC)&&a.relay!=null){
            double cxC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getX();
            double czC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getZ();
            double cyC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?FalloutMapBuilder.MID_Y:a.relay.getY();
            double cBase=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?Math.max(bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS),FalloutMapBuilder.RADIAL_BASE_RADIUS):bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS);
            double cRad=radialRadiation.safeRadiusFor(cBase,match.seconds());
            double cCeil=radialRadiation.ceilingYFor(cyC);
            long cNowMs=System.currentTimeMillis();
            for(Match.Member cm:match.members()){
                if(!cm.alive())continue;
                Player cp=Bukkit.getPlayer(cm.id);
                if(cp==null||!cp.isOnline()||cp.getWorld()!=a.world)continue;
                RadialRadiation.TickResult cr=radialRadiation.tickPlayer(
                    cm.id,RadialRadiation.Mode.CLASSIC,true,
                    cp.getLocation().getX(),cp.getLocation().getY(),cp.getLocation().getZ(),
                    cxC,czC,cRad,cCeil,0,false,cNowMs);
                if(cr.outsideSafeCylinder){
                    if(cr.damage>0.0){
                        double nh=Math.max(0.0,cp.getHealth()-cr.damage);
                        if(nh<=0.0)defeat(cp,a,cr.killAttribution);
                        else cp.setHealth(nh);
                    }
                    if(cr.actionBar!=null)actionBarRouter.pushAlert(cm.id,cr.actionBar,ActionBarRouter.P1_CRITICAL,cNowMs,1400L);
                }
            }
        }
        // Idempotent guard: destroy all beds even if a tick skipped directly past NO_RESPAWN.
        if(match.anchorsExpired()||phase==Match.ClassicPhase.NO_RESPAWN||phase==Match.ClassicPhase.SHRINKING||phase==Match.ClassicPhase.FINAL){
            destroyAllClassicBeds(a);
        }
        if(phase!=previous){
            switch(phase){
                case SHRINKING: broadcast(a,"El borde de la arena se cierra hacia el centro.");notifyHud(a,-1,"phase",io.recodex.bedwars.platform.hud.NotificationQueue.Priority.ALERT,"Borde cerr\u00e1ndose",4000);break;
                case FINAL: broadcast(a,"Fase final: quedan 30 segundos.");notifyHud(a,-1,"phase",io.recodex.bedwars.platform.hud.NotificationQueue.Priority.CRITICAL,"Fase final: 30 s",5000);break;
                default: break;
            }
            if(phase!=Match.ClassicPhase.NO_RESPAWN){
                for(Match.Member member:match.members()){Player player=Bukkit.getPlayer(member.id);if(player!=null)playCue(player,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);}
            }
        }
        if(phase!=Match.ClassicPhase.SHRINKING&&phase!=Match.ClassicPhase.FINAL)return;
        if(a.mode==Match.Mode.CLASSIC&&match.state()==Match.State.LIVE){
            boolean uav=io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicEndgame.isUavActive(match.seconds());
            applyUavRadarPulse(a,uav);
        }
        a.classicBorderView.update(a,2*a.radius*match.classicBorderScale());
        for(Match.Member member:match.members()){
            if(match.state()!=Match.State.LIVE)break;
            Player player=Bukkit.getPlayer(member.id);
            if(player!=null&&member.alive()&&!a.insideClassicBorder(player.getLocation()))player.damage(2.0);
        }
    }
    private void classicBar(Arena a){
        boolean always=getConfig().getBoolean("classic.hud.bossbar-always-visible",false);
        io.recodex.bedwars.platform.hud.BossBarArbiter.Entry entry=ExperienceService.classicBossBar(a.match,always);
        if(entry!=null)signal(a,entry.channel,entry.priority,entry.title,entry.progress,0);
        else experience.arbiterFor(a.id).clearAll();
        renderBossBar(a);
    }
    private void signal(Arena a,String channel,int priority,String title,double progress,long ttlMillis){
        experience.arbiterFor(a.id).put(channel,priority,title,progress,ttlMillis);
    }
    private void keepPlayersInPrelobby(Arena a){
        if(a==null||a.world==null||(a.match.state()!=Match.State.WAITING&&a.match.state()!=Match.State.COUNTDOWN))return;
        Location center=findPrelobbyPlatform(a);
        if(center==null)return;
        org.bukkit.configuration.file.YamlConfiguration preYaml=yaml("prelobby.yml");
        double pRad=preYaml!=null?preYaml.getDouble("max-radius",io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_RADIUS):io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_RADIUS;
        double pDrop=preYaml!=null?preYaml.getDouble("anti-void-drop",io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_DROP):io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_DROP;
        double pRise=preYaml!=null?preYaml.getDouble("max-rise",io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_RISE):io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.DEFAULT_MAX_RISE;
        for(Match.Member m:a.match.members()){
            if(introActivePlayers.contains(m.id))continue;
            Player pl=Bukkit.getPlayer(m.id);
            if(pl==null||!pl.isOnline())continue;
            Location l=pl.getLocation();
            if(l.getWorld()!=a.world||io.recodex.bedwars.platform.shop.ClassicMechanics.PrelobbyBounds.isOutOfBounds(
                    l.getX(),l.getY(),l.getZ(),center.getX(),center.getY(),center.getZ(),pRad,pDrop,pRise)){
                pl.setFallDistance(0f);
                teleport(pl,center);
            }
        }
    }
    private void renderBossBar(Arena a){
        keepPlayersInPrelobby(a);
        if(!introActivePlayers.isEmpty()){
            for(Match.Member m:a.match.members()){if(introActivePlayers.contains(m.id)){CarrierFeedback.clear(a);return;}}
        }
        if(a.mode==Match.Mode.BLITZ&&a.match.state()==Match.State.WAITING&&blitzBedsEnsured.add(a.id)){
            ensureBlitzBedsInWorld(a);
        }
        long nowMs=System.currentTimeMillis();
        if(!bossBarService.isGlobalEnabled()){
            bossBarService.clearArena(a.id);
            for(Match.Member m:a.match.members())BossBarAdapter.remove(m.id);
            CarrierFeedback.clear(a);
            return;
        }
        io.recodex.bedwars.platform.hud.BossBarArbiter.Entry top=experience.arbiterFor(a.id).active(nowMs);
        if(top!=null){
            String t=top.title==null?"":top.title;
            BossBarService.Section sec;
            BossBarService.Priority prio;
            if(t.contains("CAMA DESTRUIDA")||t.contains("MUERTE")||t.contains("TRAMPA")||t.contains("SIN REAPARICI")){
                sec=BossBarService.Section.CRITICAL;prio=BossBarService.Priority.CRITICAL;
            }else if(t.contains("DIAMANTE")||t.contains("ESMERALDA")||t.contains("TACTICO")||t.contains("CAMAS EXPUESTAS")||t.contains("DESTRUIDA")){
                sec=BossBarService.Section.EVENT;prio=BossBarService.Priority.EVENT;
            }else if(a.match.state()==Match.State.COUNTDOWN||t.contains("Inicio en")){
                sec=BossBarService.Section.STARTING;prio=BossBarService.Priority.START;
            }else if(a.match.state()==Match.State.WAITING){
                sec=BossBarService.Section.WAITING;prio=BossBarService.Priority.START;
            }else{
                sec=BossBarService.Section.BASE;prio=BossBarService.Priority.BASE;
            }
            BossBarService.SectionConfig cfg=bossBarService.configFor(sec);
            if(!cfg.enabled){
                bossBarService.clearArena(a.id);
                for(Match.Member m:a.match.members())BossBarAdapter.remove(m.id);
                return;
            }
            BossBarService.Color col=cfg.resolveColor(nowMs);
            BossBarService.Style sty=cfg.style;
            String renderedTitle=t;
            if(sec==BossBarService.Section.WAITING||sec==BossBarService.Section.STARTING){
                Map<String,String> mv=new HashMap<>();
                mv.put("arena",a.id);
                mv.put("players",String.valueOf(a.match.members().size()));
                mv.put("max",String.valueOf(a.capacity*a.spawn.length));
                mv.put("countdown",String.valueOf(a.match.countdown()));
                mv.put("mode",a.mode.name());
                renderedTitle=BossBarService.formatPlaceholders(cfg.title,mv);
            }
            if(VaultTecPrelobbyBuilder.isFalloutArena(a.id)){
                renderedTitle=FalloutIntroCamera.formatBossBar(renderedTitle);
            }
            if(prio.weight>=BossBarService.Priority.EVENT.weight)bossBarService.pushArenaAlert(a.id,renderedTitle,top.progress,col,sty,prio,nowMs,cfg.durationMs);
            else bossBarService.setArenaBase(a.id,renderedTitle,top.progress,col,sty,prio);
            for(Match.Member m:a.match.members()){
                BossBarService.BarState dirty=bossBarService.resolveIfDirty(m.id,a.id,nowMs);
                if(dirty!=null){Player pl=Bukkit.getPlayer(m.id);if(pl!=null)BossBarAdapter.apply(pl,dirty);}
            }
        }else{
            bossBarService.clearArena(a.id);
            for(Match.Member m:a.match.members())BossBarAdapter.remove(m.id);
            CarrierFeedback.clear(a);
        }
    }
    private void notifyHud(Arena a,int team,String channel,io.recodex.bedwars.platform.hud.NotificationQueue.Priority priority,String text,long ttlMillis){
        for(Match.Member member:a.match.members()){
            if(team>=0&&member.team!=team)continue;
            Player player=Bukkit.getPlayer(member.id);
            if(player==null)continue;
            Hud hud=huds.get(member.id);
            if(hud!=null)hud.notify(channel,priority,text,ttlMillis);
        }
    }
    private void pressDefense(Arena a,int team){
        a.lastDefenseAttack.put(team,ticks);
        notifyHud(a,team,"defense",io.recodex.bedwars.platform.hud.NotificationQueue.Priority.ALERT,"Defensa bajo ataque",2500);
    }
    private void startTest(Arena a)throws IOException{
        if(a.resetting)throw new IllegalArgumentException("Arena en reinicio");
        Match.State state=a.match.state();
        if(state==Match.State.LIVE||state==Match.State.FINISHED)throw new IllegalArgumentException("Arena ocupada o en partida");
        if(a.match.members().isEmpty())throw new IllegalArgumentException("Entra primero a la arena (/bed jugar "+a.id+")");
        if(!a.match.startTest())throw new IllegalArgumentException("No se pudo iniciar TEST");
        startPlayers(a);
        broadcast(a,"\u00a7e\u2699 Partida TEST iniciada: \u00a7fsin estad\u00edsticas ni recompensas.");
        getLogger().info("TEST iniciado en "+a.id+" con "+a.match.members().size()+" jugador(es)");
    }
    private void finishTest(Arena a){
        if(a.resetting)throw new IllegalArgumentException("Arena en reinicio");
        if(a.match.state()==Match.State.WAITING)throw new IllegalArgumentException("No hay partida en "+a.id);
        if(!a.match.test())throw new IllegalArgumentException("Solo se finalizan partidas TEST");
        abort(a);
        getLogger().info("TEST finalizado en "+a.id);
    }
    private void permissionsCommand(CommandSender s,String[] args){
        if(args.length==1||args[1].equalsIgnoreCase("info")){
            msg(s,"Proveedor: "+permissions.provider()+(permissions.external()?" (externo, via Bukkit)":" (respaldo nativo)"));
            msg(s,"Nodos: play/admin/setup/arena/test/bypass/stats/top/reload");
            msg(s,"Concesiones nativas: "+permissions.grantCount());
            return;
        }
        String action=args[1].toLowerCase(Locale.ROOT);
        if(action.equals("proveedor")){msg(s,"Proveedor activo: "+permissions.provider());return;}
        if(action.equals("diagnostico")){
            msg(s,"Proveedor: "+permissions.provider()+(permissions.external()?" (efectivo via Bukkit)":" (respaldo nativo)"));
            if(s instanceof Player){
                for(String node:PermissionService.KNOWN)msg(s,"- "+node+": "+(permissions.has(s,node)?"si":"no"));
                msg(s,"Nativas: "+(permissions.granted(((Player)s).getUniqueId()).isEmpty()?"ninguna":String.join(", ",permissions.granted(((Player)s).getUniqueId()))));
            }else msg(s,"Consola: acceso total");
            return;
        }
        if(action.equals("grant")||action.equals("revoke")||action.equals("conceder")||action.equals("revocar")){
            if(args.length!=4)throw new IllegalArgumentException("/bed permisos grant|revoke <jugador> <permiso>");
            Player target=Bukkit.getPlayerExact(args[2]);
            if(target==null)throw new IllegalArgumentException("Jugador no conectado");
            boolean granting=action.equals("grant")||action.equals("conceder");
            if(granting){permissions.grant(target,args[3]);msg(s,"Concedido "+args[3]+" a "+target.getName());}
            else msg(s,permissions.revoke(target,args[3])?"Revocado "+args[3]+" de "+target.getName():"No tenia ese permiso");
            return;
        }
        throw new IllegalArgumentException("/bed permisos [info|proveedor|diagnostico|grant|revoke]");
    }
    private static final class Menu implements InventoryHolder {
        enum Kind { MAIN, MODES, ARENAS, ADMIN, PREFS, HELP }
        final Kind kind;
        Match.Mode mode;
        final List<String> arenaIds=new ArrayList<>();
        Inventory inv;
        Menu(Kind kind){this.kind=kind;}
        @Override public Inventory getInventory(){return inv;}
    }
    private VisualProfile visual(Player p){return playerVisual.getOrDefault(p.getUniqueId(),visualProfile);}
    private io.recodex.bedwars.platform.audio.SoundDirector.Profile sound(Player p){return playerSound.getOrDefault(p.getUniqueId(),soundProfile);}
    private void openMenu(Player p,Menu.Kind kind){openMenu(p,kind,null);}
    private void openMenu(Player p,Menu.Kind kind,Match.Mode mode){
        if(kind==Menu.Kind.ADMIN&&!permissions.has(p,PermissionService.ADMIN)){msg(p,ChatColor.RED+"Sin permiso");return;}
        Menu menu=new Menu(kind);menu.mode=mode;
        int size=kind==Menu.Kind.ARENAS?54:27;
        String title;
        switch(kind){
            case MODES: title="Elegir modalidad";break;
            case ARENAS: title="Arenas"+(mode==null?"":" "+mode);break;
            case ADMIN: title="Administraci\u00f3n";break;
            case PREFS: title="Preferencias";break;
            case HELP: title="Ayuda";break;
            default: title="Men\u00fa";break;
        }
        menu.inv=Bukkit.createInventory(menu,size,ChatColor.DARK_AQUA+"EMY-BED | "+title);if(size==27){ItemStack pane=item(Studio.material("GRAY_STAINED_GLASS_PANE","STAINED_GLASS_PANE")," ");for(int s=0;s<27;s++)if(s<9||s>=18||s%9==0||s%9==8)menu.inv.setItem(s,pane);}
        switch(kind){
            case MAIN:
                menu.inv.setItem(10,item(Material.COMPASS,"Jugar","Elige modalidad y arena"));
                menu.inv.setItem(12,item(Studio.material("GRASS_BLOCK","GRASS"),"Arenas","Todas las arenas publicadas"));
                menu.inv.setItem(14,item(Material.REDSTONE,"Preferencias","HUD y sonido"));
                menu.inv.setItem(16,item(Material.BOOK,"Ayuda","Comandos y guia rapida"));
                menu.inv.setItem(22,permissions.has(p,PermissionService.ADMIN)
                        ?item(Material.NETHER_STAR,"Administracion","Arenas y modo TEST")
                        :item(Material.BARRIER,"Cerrar",""));
                break;
            case MODES:
                menu.inv.setItem(10,item(Material.DIAMOND_SWORD,"CLASSIC","Camas reales, econom\u00eda f\u00edsica"));
                menu.inv.setItem(13,item(Material.BLAZE_ROD,"BLITZ","Ritmo r\u00e1pido, incursiones"));
                menu.inv.setItem(16,item(Material.SEA_LANTERN,"FRACTURE","N\u00facleo m\u00f3vil, tres fases"));
                menu.inv.setItem(22,item(Material.ARROW,"Volver","Al menu principal"));
                break;
            case ARENAS:
                for(Arena a:arenas.values()){
                    if(!a.published||menu.arenaIds.size()>=45)continue;
                    if(mode!=null&&a.mode!=mode)continue;
                    menu.arenaIds.add(a.id);
                    String friendlyState;
                    switch(a.match.state()){
                        case WAITING: friendlyState="\u00a7eESPERANDO";break;
                        case COUNTDOWN: friendlyState="\u00a7aINICIANDO";break;
                        case LIVE: friendlyState="\u00a7cEN JUEGO";break;
                        default: friendlyState="\u00a77FINALIZADA";break;
                    }
                    String cta=a.match.state()==Match.State.LIVE||a.match.state()==Match.State.FINISHED?"\u00a77Partida en curso":"\u00a7aClic para entrar";
                    int slot=menu.arenaIds.size()-1;
                    menu.inv.setItem(slot,item(modeIcon(a.mode),ExperienceService.prettyArenaName(a.id)+" ("+a.id+")",
                            a.mode+" \u00b7 "+friendlyState+(a.match.test()?" \u00a7cTEST":""),
                            "Jugadores: "+a.match.members().size()+"/"+(a.capacity*a.spawn.length),
                            cta));
                }
                if(menu.arenaIds.isEmpty())menu.inv.setItem(22,item(Material.BARRIER,"Sin arenas publicadas",permissions.has(p,PermissionService.ADMIN)?"Crea una con /bed studio classic <id> <n>":"Vuelve en unos minutos"));
                menu.inv.setItem(45,item(Material.COMPASS,"Actualizar","Recargar la lista"));
                menu.inv.setItem(49,item(Material.ARROW,"Volver",mode==null?"Al menu principal":"A modalidades"));
                menu.inv.setItem(53,item(Material.BARRIER,"Cerrar",""));
                break;
            case ADMIN:
                for(Arena a:arenas.values()){
                    if(menu.arenaIds.size()>=18)break;
                    menu.arenaIds.add(a.id);
                    menu.inv.setItem(menu.arenaIds.size()-1,item(modeIcon(a.mode),"TEST: "+a.id,
                            a.mode+" \u00b7 "+a.match.state()+" \u00b7 "+a.match.members().size()+" jugador(es)",
                            "Izq: iniciar TEST", "Der: finalizar TEST"));
                }
                menu.inv.setItem(22,item(Material.BOOK,"Validar arenas","Comprueba todas las arenas"));
                menu.inv.setItem(26,item(Material.ARROW,"Volver","Al menu principal"));
                break;
            case PREFS:
                menu.inv.setItem(10,item(Material.PAPER,"HUD: "+visual(p),"Clic: cambiar perfil visual"));
                menu.inv.setItem(12,item(Material.NOTE_BLOCK,"Sonido: "+sound(p),"Clic: cambiar perfil de sonido"));
                menu.inv.setItem(14,item(Material.ENDER_PEARL,"C\u00e1mara / Efectos: "+(visual(p)==VisualProfile.COMPETITIVE?"Reducidos":"Activos"),"Clic: alternar efectos"));
                menu.inv.setItem(26,item(Material.ARROW,"Volver","Al menu principal"));
                break;
            case HELP:
                menu.inv.setItem(10,item(Material.BOOK,"Comandos","Lista completa"));
                menu.inv.setItem(12,item(Material.COMPASS,"Guia rapida","Como empezar"));
                if(permissions.has(p,PermissionService.ADMIN))menu.inv.setItem(14,item(Material.NETHER_STAR,"Administracion","Studio y modo TEST"));
                menu.inv.setItem(26,item(Material.ARROW,"Volver","Al menu principal"));
                break;
        }
        p.openInventory(menu.inv);
    }
    private static Material modeIcon(Match.Mode mode){
        switch(mode){
            case CLASSIC: return Material.DIAMOND_SWORD;
            case BLITZ: return Material.BLAZE_ROD;
            case FRACTURE: return Material.SEA_LANTERN;
            default: return Material.STONE;
        }
    }
    private void menuClick(Player p,Menu menu,int slot,ClickType click){
        // Ignore double-click/shift variants and debounce repeated clicks.
        if(click!=ClickType.LEFT&&click!=ClickType.RIGHT)return;
        long now=System.nanoTime();Long last=menuActions.get(p.getUniqueId());
        if(last!=null&&now-last<200_000_000L)return;
        menuActions.put(p.getUniqueId(),now);
        switch(menu.kind){
            case MAIN:
                if(slot==10)openMenu(p,Menu.Kind.MODES);
                else if(slot==12)openMenu(p,Menu.Kind.ARENAS);
                else if(slot==14)openMenu(p,Menu.Kind.PREFS);
                else if(slot==16)openMenu(p,Menu.Kind.HELP);
                else if(slot==22&&permissions.has(p,PermissionService.ADMIN))openMenu(p,Menu.Kind.ADMIN);
                else if(slot==22||slot==26)p.closeInventory();
                break;
            case MODES:
                if(slot==10)openMenu(p,Menu.Kind.ARENAS,Match.Mode.CLASSIC);
                else if(slot==13)openMenu(p,Menu.Kind.ARENAS,Match.Mode.BLITZ);
                else if(slot==16)openMenu(p,Menu.Kind.ARENAS,Match.Mode.FRACTURE);
                else if(slot==22)openMenu(p,Menu.Kind.MAIN);
                break;
            case ARENAS:
                if(slot==45)openMenu(p,Menu.Kind.ARENAS,menu.mode);
                else if(slot==49)openMenu(p,menu.mode==null?Menu.Kind.MAIN:Menu.Kind.MODES);
                else if(slot==53)p.closeInventory();
                else if(slot>=0&&slot<menu.arenaIds.size()){
                    try{join(p,required(menu.arenaIds.get(slot)));p.closeInventory();}
                    catch(Exception e){p.closeInventory();msg(p,ChatColor.RED+String.valueOf(e.getMessage()));}
                }
                break;
            case ADMIN:
                if(slot==22){
                    p.closeInventory();
                    for(Arena a:arenas.values()){
                        String error=a.validate();
                        msg(p,a.id+": "+(error==null?"OK":error));
                    }
                }else if(slot==14){
                    VisualProfile next=visual(p)==VisualProfile.COMPETITIVE?VisualProfile.FULL:VisualProfile.COMPETITIVE;
                    playerVisual.put(p.getUniqueId(),next);
                    preferences.save(p.getUniqueId(),next,sound(p));
                    experience.directorFor(p.getUniqueId(),40).setProfile(next);
                    openMenu(p,Menu.Kind.PREFS);
                }else if(slot==26)openMenu(p,Menu.Kind.MAIN);
                else if(slot>=0&&slot<menu.arenaIds.size()){
                    Arena a=arenas.get(menu.arenaIds.get(slot));
                    if(a==null)return;
                    try{
                        if(click==ClickType.RIGHT)finishTest(a);
                        else if(isFalloutArena(a)&&getConfig().getBoolean("cameras.intro.enabled",true)){
                            introAlreadyPlayed.add(a.id);
                            runIntroThenStart(a,()->{try{startTest(a);}catch(Exception ex){msg(p,ChatColor.RED+String.valueOf(ex.getMessage()));}});
                        }else startTest(a);
                        p.closeInventory();
                        msg(p,a.id+": "+(click==ClickType.RIGHT?"TEST finalizado":"TEST iniciado"));
                    }catch(Exception e){msg(p,ChatColor.RED+String.valueOf(e.getMessage()));}
                }
                break;
            case PREFS:
                if(slot==10){
                    VisualProfile[] all=VisualProfile.values();
                    VisualProfile next=all[(visual(p).ordinal()+1)%all.length];
                    playerVisual.put(p.getUniqueId(),next);
                    preferences.save(p.getUniqueId(),visual(p),sound(p));
                    experience.directorFor(p.getUniqueId(),40).setProfile(next);
                    openMenu(p,Menu.Kind.PREFS);
                }else if(slot==12){
                    io.recodex.bedwars.platform.audio.SoundDirector.Profile[] all=io.recodex.bedwars.platform.audio.SoundDirector.Profile.values();
                    io.recodex.bedwars.platform.audio.SoundDirector.Profile next=all[(sound(p).ordinal()+1)%all.length];
                    playerSound.put(p.getUniqueId(),next);
                    preferences.save(p.getUniqueId(),visual(p),sound(p));
                    io.recodex.bedwars.platform.audio.SoundDirector director=soundDirectors.get(p.getUniqueId());
                    if(director!=null)director.setProfile(next);
                    openMenu(p,Menu.Kind.PREFS);
                }else if(slot==14){
                    VisualProfile next=visual(p)==VisualProfile.COMPETITIVE?VisualProfile.FULL:VisualProfile.COMPETITIVE;
                    playerVisual.put(p.getUniqueId(),next);
                    preferences.save(p.getUniqueId(),next,sound(p));
                    experience.directorFor(p.getUniqueId(),40).setProfile(next);
                    openMenu(p,Menu.Kind.PREFS);
                }else if(slot==26)openMenu(p,Menu.Kind.MAIN);
                break;
            case HELP:
                if(slot==10){
                    p.closeInventory();
                    onCommand(p,getCommand("rx"),"bed",new String[]{"ayuda"});
                }else if(slot==12){
                    p.closeInventory();
                    msg(p,"1) /bed arenas y clic en una arena para entrar.");
                    msg(p,"2) Dentro: /bed tienda, /bed defensa y /bed estado.");
                    msg(p,"3) Al salir: /bed salir devuelve tu inventario.");
                }else if(slot==14&&permissions.has(p,PermissionService.ADMIN)){
                    p.closeInventory();
                    msg(p,"Admin: /bed admin abre el panel; /bed test iniciar <arena> prueba solo o con pocos.");
                    msg(p,"Studio: /bed studio classic <id> <n> crea una arena jugable.");
                }else if(slot==14){
                    VisualProfile next=visual(p)==VisualProfile.COMPETITIVE?VisualProfile.FULL:VisualProfile.COMPETITIVE;
                    playerVisual.put(p.getUniqueId(),next);
                    preferences.save(p.getUniqueId(),next,sound(p));
                    experience.directorFor(p.getUniqueId(),40).setProfile(next);
                    openMenu(p,Menu.Kind.PREFS);
                }else if(slot==26)openMenu(p,Menu.Kind.MAIN);
                break;
        }
    }
    private static String fluxInfo(Match.Flux f){switch(f){case FOUNDRY:return "mas creditos en bases";case RELAY:return "doble resonancia en el centro";case ASCENSION:return "descuento de bloques";default:return "economia normal";}}
    private void broadcast(Arena a,String s){for(Match.Member m:a.match.members()){Player p=Bukkit.getPlayer(m.id);if(p!=null)msg(p,s);}}
    private static String teamColorCode(int t){
        String[] c={ChatColor.RED+"",ChatColor.BLUE+"",ChatColor.GREEN+"",ChatColor.YELLOW+"",ChatColor.AQUA+"",ChatColor.WHITE+"",ChatColor.LIGHT_PURPLE+"",ChatColor.GRAY+""};
        return (t>=0&&t<c.length)?c[t]:ChatColor.WHITE+"";
    }
    private void broadcastRaw(Arena a,String s){for(Match.Member m:a.match.members()){Player p=Bukkit.getPlayer(m.id);if(p!=null)p.sendMessage(s);}}
    private void tickClassicUpgradesAndTraps(Arena a){
        PotionEffectType hasteType=effectType("HASTE","FAST_DIGGING");
        PotionEffectType regenType=effectType("REGENERATION","REGENERATION");
        PotionEffectType blindType=effectType("BLINDNESS","BLINDNESS");
        PotionEffectType slowType=effectType("SLOWNESS","SLOW");
        PotionEffectType fatigueType=effectType("MINING_FATIGUE","SLOW_DIGGING");
        PotionEffectType speedType=effectType("SPEED","SPEED");
        PotionEffectType jumpType=effectType("JUMP_BOOST","JUMP");
        PotionEffectType invisType=effectType("INVISIBILITY","INVISIBILITY");
        if(invisType!=null){
            for(UUID hid:new ArrayList<>(invisHidden)){
                Player hp=Bukkit.getPlayer(hid);
                if(hp==null||!hp.hasPotionEffect(invisType))revealInvisArmor(hp,arena(hp));
            }
        }
        // Gentle NPC look-at closest live player (<= 6 blocks, 1x/sec)
        for(UUID npcId:arenaNpcs.keySet()){
            Entity npc=null;
            for(Entity e:a.world.getEntities())if(e.getUniqueId().equals(npcId)){npc=e;break;}
            if(npc==null||!npc.isValid())continue;
            Location nl=npc.getLocation();
            Player nearest=null;double best=36.0;
            for(Match.Member mm:a.match.members()){
                if(!mm.active())continue;
                Player pl=Bukkit.getPlayer(mm.id);
                if(pl==null||!pl.isOnline()||!pl.getWorld().equals(a.world))continue;
                double d=pl.getLocation().distanceSquared(nl);
                if(d<best){best=d;nearest=pl;}
            }
            if(nearest!=null){
                org.bukkit.util.Vector dir=nearest.getLocation().toVector().subtract(nl.toVector());
                nl.setDirection(dir);
                npc.teleport(nl);
            }
        }
        for(Match.Member m:a.match.members()){
            if(!m.active()||respawningUntil.containsKey(m.id))continue;
            Player p=Bukkit.getPlayer(m.id);if(p==null||!p.isOnline())continue;
            String tk=tKey(a,m.team);
            int hl=teamHasteLevel.getOrDefault(tk,0);
            if(hl>0&&hasteType!=null)p.addPotionEffect(new PotionEffect(hasteType,40,hl-1,true),true);
            if(Boolean.TRUE.equals(teamHealPool.get(tk))&&regenType!=null&&a.anchor[m.team]!=null&&p.getLocation().distanceSquared(a.anchor[m.team])<=144){
                p.addPotionEffect(new PotionEffect(regenType,40,0,true),true);
            }
            // Idea 5: Auto-Collect gentle pull on team base forge (~2.2 blocks)
            if(a.economy!=null&&a.economy.autoCollect(p,m.team)){
                Sound pickup=resolveSound("ENTITY_ITEM_PICKUP","ITEM_PICKUP");
                if(pickup!=null)p.playSound(p.getLocation(),pickup,0.35f,1.3f);
            }
            // Trigger enemy base FIFO traps (respect Magic Milk 30s immunity)
            Long milk=magicMilkUntil.get(m.id);
            if(milk!=null&&ticks<milk)continue;
            for(int t=0;t<a.anchor.length;t++){
                if(t==m.team||a.anchor[t]==null||!a.match.team(t).anchor())continue;
                if(p.getLocation().distanceSquared(a.anchor[t])>100)continue;
                String ek=tKey(a,t);
                List<String> q=teamTraps.get(ek);
                if(q==null||q.isEmpty())continue;
                String trap=ClassicPolishRules.consumeTrapFifo(new java.util.LinkedList<>(q),System.currentTimeMillis(),0L,ClassicPolishRules.DEFAULT_TRAP_COOLDOWN_MS);
                if(trap==null)continue;
                q.remove(0);
                if(trap.contains("trampa")){
                    if(blindType!=null)p.addPotionEffect(new PotionEffect(blindType,160,0,false),true);
                    if(slowType!=null)p.addPotionEffect(new PotionEffect(slowType,160,0,false),true);
                }else if(trap.contains("Fatiga")){
                    if(fatigueType!=null)p.addPotionEffect(new PotionEffect(fatigueType,200,0,false),true);
                }else if(trap.contains("Alarma")){
                    revealInvisArmor(p,a);
                }else if(trap.contains("Contraataque")){
                    for(Match.Member def:a.match.members())if(def.team==t&&def.active()){
                        Player dp=Bukkit.getPlayer(def.id);
                        if(dp!=null){
                            if(speedType!=null)dp.addPotionEffect(new PotionEffect(speedType,200,0,true),true);
                            if(jumpType!=null)dp.addPotionEffect(new PotionEffect(jumpType,200,1,true),true);
                        }
                    }
                }
                for(Match.Member def:a.match.members())if(def.team==t){
                    Player dp=Bukkit.getPlayer(def.id);
                    if(dp!=null){
                        playCue(dp,io.recodex.bedwars.platform.audio.SoundCue.BED_BREACH);
                        MatchFeedback.titleDuration(dp,ChatColor.RED+"\u26a0 "+trap,ChatColor.YELLOW+"Intruso en tu base",5,50,10);
                    }
                }
                MatchFeedback.action(p,ChatColor.RED+"\u26a0 Activaste una trampa enemiga");
                break;
            }
        }
    }
    private void abort(Arena a){
        cancelVictoryEffects(a.id);introAlreadyPlayed.remove(a.id);lastBlitzPhase.remove(a.id);clearPrelobby(a);clearFractureEventState(a);bossBarService.clearArena(a.id);
        for(Match.Member bm:a.match.members()){bossBarService.removePlayer(bm.id);BossBarAdapter.remove(bm.id);}
        deltaRollback.clearArena(a.id);rejoinService.clearArena(a.id);
        for(int t=0;t<a.spawn.length;t++){String k=tKey(a,t);teamProtLevel.remove(k);teamSharpness.remove(k);teamHasteLevel.remove(k);teamForgeLevel.remove(k);teamHealPool.remove(k);teamTraps.remove(k);teamShopTheme.remove(k);teamUpgradeTheme.remove(k);teamBridgeAnchors.remove(k);siegePulse.clearTeam(k);teamSlimePads.remove(k);List<Entity> al=teamAllies.remove(k);if(al!=null)for(Entity en:al)if(en!=null&&en.isValid()){allyTeam.remove(en.getUniqueId());en.remove();}}
        clearArenaTrapWebs(a);
        clearBedHolos(a);
        bedsDestroyedArenas.remove(a.id);
        deathDropGuard.clearAll();
        applyUavRadarPulse(a,false);
        golemCooldowns.clearAll();silverfishCooldowns.clearAll();slimePadCooldowns.clearAll();
        for(Map.Entry<Arena.Cell,ArmorStand> en:new ArrayList<>(slimePadHolos.entrySet())){if(en.getValue()!=null&&en.getValue().isValid())en.getValue().remove();}
        slimePadHolos.clear();slimePadOwners.clear();bridgeAnchors.clear();firstBloodDone.remove(a.id);firstBedDone.remove(a.id);
        cancelIntro(a);awardsTracker.clearAll();teamPings.clearAll();teamPingService.clearAll();clutchPulse.clearAll();underdogBalance.clearArena(a.id);cameraService.clearArena(a.id);blitzState.clearArena(a.id);blitz2Rules.clearAll();blitzBank.clearAll();clearBlitzChestHolos(a.id);blitzChests.clearArena(a.id);blitzAbilityVote.clearArena(a.id);suddenDeathAnnounced.remove(a.id);grandFinalAnnounced.remove(a.id);tieBreakReason.remove(a.id);nemesisFeed.clearArena(a.id);for(Match.Member omm:a.match.members())outsideZoneTracker.clear(omm.id);blitzActiveMiniEvent.remove(a.id);blitzMiniEventEndsMs.remove(a.id);blitzLastCommonEvent.remove(a.id);blitzNightGoldUsed.remove(a.id);blitzWindowTriggered.removeIf(k->k.startsWith(a.id+":"));spectatorSocial.clearAll();spectatorTargets.clear();prelobbies.remove(a.id);activeMatchMode.remove(a.id);activeMatchCombat.remove(a.id);activeMatchPace.remove(a.id);activeMatchFragile.remove(a.id);activeMatchAtmosphere.remove(a.id);fragileBridges.clearArena(a.id);restoreVisualAtmosphere(a);
        for(Match.Member tm:a.match.members()){tacticalEmyRules.clearPlayer(tm.id);trackerTargets.remove(tm.id);}
        if(a.resetting)return;a.resetting=true;incursions.finish(a);experience.removeArena(a.id);clearProjectiles(a);clearArenaTnts(a);clearArenaUtilities(a);clearIslandNpcs(a);a.clearEconomy();CarrierFeedback.clear(a);
        for(Match.Member m:new ArrayList<>(a.match.members())){clearClassicPlayerState(m.id);Player p=Bukkit.getPlayer(m.id);if(p!=null){try{p.resetPlayerTime();}catch(Throwable ignored){}leave(p);}else{players.remove(m.id,a);a.reconnectUntil.remove(m.id);a.match.leave(m.id);}}
        pulseClaimed.remove(a.id+":1");pulseClaimed.remove(a.id+":2");
        if(a.world!=null&&new File(getDataFolder(),"world_templates/"+a.id).isDirectory()){
            enqueueWorldTemplateReset(a);
            return;
        }
        resets.put(a,a.placed.iterator());
        if(resetTask==null)resetTask=getServer().getScheduler().runTaskTimer(this,this::resetSlice,1L,1L);
    }
    private void resetSlice(){
        // One shared task only while there is work. World manipulation remains on server thread.
        long deadline=System.nanoTime()+2_000_000L;int budget=256;
        Iterator<Map.Entry<Arena,Iterator<Arena.Cell>>> jobs=resets.entrySet().iterator();
        while(jobs.hasNext()&&budget>0&&System.nanoTime()<deadline){
            Map.Entry<Arena,Iterator<Arena.Cell>> job=jobs.next();Arena a=job.getKey();Iterator<Arena.Cell> blocks=job.getValue();
            try{
                while(blocks.hasNext()&&budget-->0&&System.nanoTime()<deadline)blocks.next().block(a.world).setType(Material.AIR,false);
                if(!blocks.hasNext()){
                    long t0=System.currentTimeMillis();
                    int blockCount=a.placed.size();
                    int entCount=sweepTemporaryEntities(a);
                    a.restoreBeds();
                    for(int bt=0;bt<a.beds.length;bt++){
                        ClassicBed cbed=a.beds[bt];
                        if(cbed==null||a.world==null)continue;
                        String bColor=yamlBedColor(bt);
                        Material bMat=Material.matchMaterial(BedMaterialAdapter.modernBedMaterial(bColor));
                        if(bMat!=null){
                            for(Block blk:new Block[]{cbed.head,cbed.foot}){
                                if(blk!=null&&blk.getType().name().endsWith("_BED")&&blk.getType()!=bMat){
                                    try{
                                        Object oldData=blk.getClass().getMethod("getBlockData").invoke(blk);
                                        Object newData=bMat.getClass().getMethod("createBlockData").invoke(bMat);
                                        if(oldData!=null&&newData!=null){
                                            Object part=oldData.getClass().getMethod("getPart").invoke(oldData);
                                            Object facing=oldData.getClass().getMethod("getFacing").invoke(oldData);
                                            newData.getClass().getMethod("setPart",part.getClass()).invoke(newData,part);
                                            newData.getClass().getMethod("setFacing",facing.getClass()).invoke(newData,facing);
                                            blk.getClass().getMethod("setBlockData",newData.getClass().getInterfaces()[0],boolean.class).invoke(blk,newData,false);
                                        }
                                    }catch(Throwable ignored){/* 1.8.8 uses single BED_BLOCK */}
                                }
                            }
                        }
                    }
                    if(a.mode==Match.Mode.FRACTURE&&a.geometry!=null)a.geometry.restore(a);
                    Journal.finish(a);
                    int clearedContainers=purgeArenaContainers(a);
                    if(a.defaultMode!=null)a.mode=a.defaultMode;
                    a.resetMatch();
                    getLogger().info(ArenaWorldResetter.formatResetLog(a.id,System.currentTimeMillis()-t0)+" (bloques="+blockCount+", entidades="+entCount+", contenedores="+clearedContainers+")");
                    jobs.remove();break;
                }
            }catch(Exception e){a.published=false;getLogger().severe("Bloqueo por restauracion: "+a.id+" "+e.getMessage());jobs.remove();break;}
        }
        if(resets.isEmpty()){resetTask.cancel();resetTask=null;}
    }
    private Location lobbySpawnLocation(){
        String wn=getConfig().getString("lobby.world","");
        World lw=(wn!=null&&!wn.isEmpty())?Bukkit.getWorld(wn):null;
        if(lw==null)lw=Bukkit.getWorlds().isEmpty()?null:Bukkit.getWorlds().get(0);
        if(lw==null)return null;
        if(getConfig().contains("lobby.x")){
            double lx=getConfig().getDouble("lobby.x"),ly=getConfig().getDouble("lobby.y"),lz=getConfig().getDouble("lobby.z");
            float yaw=(float)getConfig().getDouble("lobby.yaw",0.0),pitch=(float)getConfig().getDouble("lobby.pitch",0.0);
            if(ly<16.0){
                Location safe=new Location(lw,0.5,65.0,0.5,yaw,pitch);
                saveLobbyConfig(safe);
                return safe;
            }
            return new Location(lw,lx,ly,lz,yaw,pitch);
        }
        Location sp=lw.getSpawnLocation();
        if(sp.getY()<16.0){
            Location safe=new Location(lw,0.5,65.0,0.5,sp.getYaw(),sp.getPitch());
            saveLobbyConfig(safe);
            return safe;
        }
        return new Location(lw,sp.getBlockX()+0.5,sp.getBlockY()+0.1,sp.getBlockZ()+0.5,sp.getYaw(),sp.getPitch());
    }
    private void saveLobbyConfig(Location loc){
        if(loc==null||loc.getWorld()==null)return;
        getConfig().set("lobby.world",loc.getWorld().getName());
        getConfig().set("lobby.x",loc.getBlockX()+0.5);
        getConfig().set("lobby.y",loc.getY());
        getConfig().set("lobby.z",loc.getBlockZ()+0.5);
        getConfig().set("lobby.yaw",loc.getYaw());
        getConfig().set("lobby.pitch",loc.getPitch());
        saveConfig();
        try{loc.getWorld().setSpawnLocation(loc.getBlockX(),loc.getBlockY(),loc.getBlockZ());}catch(Throwable ignored){}
    }
    private static void ensureLobbyPlatform(World lw,Location sp){
        ensureLobbyPlatform(lw,sp,false);
    }
    private static void ensureLobbyPlatform(World lw,Location sp,boolean force){
        if(lw==null||sp==null||!force)return;
        int cy=sp.getBlockY()-1,cx=sp.getBlockX(),cz=sp.getBlockZ();
        if(cy<15){cx=0;cy=64;cz=0;}
        try{if(!lw.isChunkLoaded(cx>>4,cz>>4))lw.loadChunk(cx>>4,cz>>4);}catch(Throwable ignored){}
        Block below=lw.getBlockAt(cx,cy,cz);
        if(!force&&below.getType()!=Material.AIR)return;
        Material baseMat=Studio.material("SMOOTH_STONE","STONE");
        Material trimMat=Studio.material("QUARTZ_BLOCK","QUARTZ_BLOCK");
        Material lightMat=Studio.material("SEA_LANTERN","GLOWSTONE");
        Material fenceMat=Studio.material("OAK_FENCE","FENCE");
        for(int dx=-10;dx<=10;dx++)for(int dz=-10;dz<=10;dz++){
            Block b=lw.getBlockAt(cx+dx,cy,cz+dz);
            boolean edge=Math.abs(dx)==10||Math.abs(dz)==10;
            boolean light=(Math.abs(dx)==9&&Math.abs(dz)==9)||(dx==0&&dz==0);
            if(force||b.getType()==Material.AIR)b.setType(light?lightMat:(edge?trimMat:baseMat),false);
            if(edge){
                Block rail=lw.getBlockAt(cx+dx,cy+1,cz+dz);
                if(force||rail.getType()==Material.AIR)rail.setType(fenceMat,false);
            }
        }
    }
    private int availableCurrency(Player p,Arena a,Material curMat){
        if(a!=null&&a.mode==Match.Mode.BLITZ){
            Match.Member m=a.match.member(p.getUniqueId());
            return m==null?0:m.credits();
        }
        return curMat==null?0:ShopPurchase.available(p.getInventory(),curMat);
    }
    private boolean chargeCurrency(Player p,Arena a,Material curMat,int cost){
        if(a!=null&&a.mode==Match.Mode.BLITZ)return a.match.spend(p.getUniqueId(),cost);
        if(curMat==null||ShopPurchase.available(p.getInventory(),curMat)<cost)return false;
        takeCurrencyExact(p.getInventory(),curMat,cost);
        return true;
    }
    private String currencyLabel(Arena a,Material curMat){
        return (a!=null&&a.mode==Match.Mode.BLITZ)?"Oro":currencyDisplay(curMat);
    }
    private ArenaLiveAuditor.Report runLiveAudit(Arena a){
        ArenaLiveAuditor.Report rep=new ArenaLiveAuditor.Report();
        if(a==null||a.world==null){rep.add(ArenaLiveAuditor.Status.BLOQUEANTE,"Mundo no cargado");return rep;}
        Location c=a.relay;
        ArenaLiveAuditor.checkCenter(rep,c!=null,c==null?0:c.getBlockX(),c==null?0:c.getBlockY(),c==null?0:c.getBlockZ());
        for(int t=0;t<a.spawn.length;t++){
            Location sp=a.spawn[t];
            if(sp!=null){
                Block feet=sp.getBlock(),head=feet.getRelative(0,1,0),ground=feet.getRelative(0,-1,0);
                ArenaLiveAuditor.checkSpawn(rep,t,feet.getX(),feet.getY(),feet.getZ(),ground.getType().isSolid(),head.getType().name(),feet.getType().name());
            }
            ClassicBed bed=t<a.beds.length?a.beds[t]:null;
            if(bed!=null&&bed.head!=null){
                ArenaLiveAuditor.checkBed(rep,t,bed.head.getX(),bed.head.getY(),bed.head.getZ(),bed.head.getType().name(),a.inside(bed.head.getLocation()));
            }
        }
        return rep;
    }
    private static void consumeOneInHand(Player p,ItemStack h){
        if(h==null)return;
        if(h.getAmount()>1)h.setAmount(h.getAmount()-1);
        else p.setItemInHand(null);
    }
    private static boolean isTacticalItem(ItemStack it){
        return tacticalItemForStack(it)!=null;
    }
    private static TacticalEmyRules.TacticalItem tacticalItemForStack(ItemStack it){
        if(it==null||!it.hasItemMeta()||!it.getItemMeta().hasDisplayName())return null;
        return tacticalItemForTitle(it.getItemMeta().getDisplayName());
    }
    private static TacticalEmyRules.TacticalItem tacticalItemForTitle(String t){
        if(t==null)return null;
        if(t.contains("Cristal de Emergencia"))return TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL;
        if(t.contains("Regreso a Base"))return TacticalEmyRules.TacticalItem.BASE_RETURN;
        if(t.contains("Br\u00fajula Rastreadora")||t.contains("Brujula"))return TacticalEmyRules.TacticalItem.TRACKER_COMPASS;
        if(t.contains("Red de Retenci\u00f3n")||t.contains("Retenci"))return TacticalEmyRules.TacticalItem.RETENTION_NET;
        if(t.contains("Slime Pad"))return TacticalEmyRules.TacticalItem.SLIME_PAD;
        if(t.contains("Ancla de Puente")||t.contains("Ancla Puente"))return TacticalEmyRules.TacticalItem.BRIDGE_ANCHOR;
        if(t.contains("Se\u00f1uelo de Sonido")||t.contains("Senuelo"))return TacticalEmyRules.TacticalItem.SOUND_DECOY;
        return null;
    }
    private static int countTacticalInInv(org.bukkit.inventory.PlayerInventory inv,TacticalEmyRules.TacticalItem target){
        if(inv==null||target==null)return 0;
        int total=0;
        for(ItemStack it:inv.getContents()){
            if(tacticalItemForStack(it)==target)total+=Math.max(1,it.getAmount());
        }
        return total;
    }
    private void clearPlayerFullState(Player p){
        if(p==null)return;
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        try{p.getInventory().getClass().getMethod("setItemInOffHand",ItemStack.class).invoke(p.getInventory(),(ItemStack)null);}catch(Throwable ignored){}
        p.getEnderChest().clear();
        for(PotionEffect pe:new ArrayList<>(p.getActivePotionEffects()))p.removePotionEffect(pe.getType());
        p.setFireTicks(0);p.setFallDistance(0f);p.setFoodLevel(20);p.setSaturation(5f);p.setExp(0f);p.setLevel(0);
        try{p.resetPlayerTime();}catch(Throwable ignored){}
        try{p.setHealth(Math.min(20.0,p.getMaxHealth()));}catch(Throwable ignored){}
    }
    private void enqueueWorldTemplateReset(Arena a){
        if(a==null||worldResetQueue.contains(a))return;
        worldResetQueue.add(a);
        if(!worldResetBusy)drainWorldResetQueue();
    }
    private void drainWorldResetQueue(){
        Arena a=worldResetQueue.poll();
        if(a==null){worldResetBusy=false;return;}
        worldResetBusy=true;
        World w=a.world;
        File tpl=new File(getDataFolder(),"world_templates/"+a.id);
        if(w==null||!tpl.isDirectory()){
            resets.put(a,a.placed.iterator());
            if(resetTask==null)resetTask=getServer().getScheduler().runTaskTimer(this,this::resetSlice,1L,1L);
            worldResetBusy=false;drainWorldResetQueue();return;
        }
        World lobby=Bukkit.getWorlds().isEmpty()?null:Bukkit.getWorlds().get(0);
        for(Player pl:new ArrayList<>(w.getPlayers())){
            clearPlayerFullState(pl);
            if(lobby!=null&&lobby!=w)teleport(pl,lobby.getSpawnLocation().clone().add(0.5,0.1,0.5));
        }
        File worldDir=w.getWorldFolder();
        worlds.remove(w);
        boolean unloaded=Bukkit.unloadWorld(w,false);
        if(!unloaded){
            worlds.put(w,a);
            getLogger().warning("[ArenaReset] No se pudo descargar "+a.id+", usando fallback de contenedores");
            purgeArenaContainers(a);a.resetMatch();
            worldResetBusy=false;drainWorldResetQueue();return;
        }
        getServer().getScheduler().runTaskAsynchronously(this,()->{
            long elapsed=-1L;
            try{elapsed=ArenaWorldResetter.restoreFromTemplate(tpl.toPath(),worldDir.toPath());}catch(Throwable ex){getLogger().severe("[ArenaReset] Error restaurando "+a.id+": "+ex.getMessage());}
            final long finalElapsed=elapsed;
            getServer().getScheduler().runTask(this,()->{
                try{
                    World nw=Studio.open(a.id,false);
                    try{nw.setAutoSave(false);nw.setKeepSpawnInMemory(false);}catch(Throwable ignored){}
                    File ymlFile=new File(new File(getDataFolder(),"arenas"),a.id+".yml");
                    if(ymlFile.isFile()){
                        Arena fresh=Arena.load(a.id,nw,ymlFile);
                        register(fresh);
                        if(fresh.published)fresh.restoreBeds();
                    }else{
                        a.world=nw;worlds.put(nw,a);
                        if(a.published)a.restoreBeds();
                        a.resetMatch();
                    }
                    getLogger().info(ArenaWorldResetter.formatResetLog(a.id,finalElapsed));
                }catch(Throwable ex){
                    a.published=false;getLogger().severe("[ArenaReset] Error recargando "+a.id+": "+ex.getMessage());
                }finally{
                    worldResetBusy=false;drainWorldResetQueue();
                }
            });
        });
    }
    private int purgeArenaContainers(Arena a){
        if(a==null||a.world==null)return 0;
        int cleared=0;
        for(org.bukkit.Chunk ch:a.world.getLoadedChunks()){
            for(org.bukkit.block.BlockState st:ch.getTileEntities()){
                String tn=st.getType().name();
                if("CHEST".equals(tn)||"TRAPPED_CHEST".equals(tn)||"BARREL".equals(tn)
                        ||"FURNACE".equals(tn)||"SMOKER".equals(tn)||"BLAST_FURNACE".equals(tn)
                        ||"HOPPER".equals(tn)||"DISPENSER".equals(tn)||"DROPPER".equals(tn)){
                    try{
                        Object inv=st.getClass().getMethod("getInventory").invoke(st);
                        if(inv instanceof org.bukkit.inventory.Inventory){
                            ((org.bukkit.inventory.Inventory)inv).clear();
                            cleared++;
                        }
                    }catch(Throwable ignored){}
                }
            }
        }
        return cleared;
    }
    private boolean downed(Player player,Arena a){
        Match.Member member=a==null?null:a.match.member(player.getUniqueId());
        return member!=null&&member.downed();
    }
    private io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer transferAutoLoot(Player victim,Player killer){
        int iron=0,gold=0,diamond=0,emerald=0,blocks=0,utilities=0;
        org.bukkit.inventory.PlayerInventory vInv=victim.getInventory();
        int maxSlot=Math.min(36,vInv.getSize());
        for(int i=0;i<maxSlot;i++){
            ItemStack st=vInv.getItem(i);
            if(st==null)continue;
            String n=st.getType().name();
            if(!io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer.isLootMaterial(n))continue;
            int amt=st.getAmount();
            if("IRON_INGOT".equals(n))iron+=amt;
            else if("GOLD_INGOT".equals(n))gold+=amt;
            else if("DIAMOND".equals(n))diamond+=amt;
            else if("EMERALD".equals(n))emerald+=amt;
            else if(io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer.isBlock(n))blocks+=amt;
            else utilities+=amt;
            giveOrDropLootItem(killer,st.clone());
            vInv.setItem(i,null);
        }
        ItemStack cursor=victim.getItemOnCursor();
        if(cursor!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer.isLootMaterial(cursor.getType().name())){
            String n=cursor.getType().name();
            int amt=cursor.getAmount();
            if("IRON_INGOT".equals(n))iron+=amt;
            else if("GOLD_INGOT".equals(n))gold+=amt;
            else if("DIAMOND".equals(n))diamond+=amt;
            else if("EMERALD".equals(n))emerald+=amt;
            else if(io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer.isBlock(n))blocks+=amt;
            else utilities+=amt;
            giveOrDropLootItem(killer,cursor.clone());
            victim.setItemOnCursor(null);
        }
        return new io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer(iron,gold,diamond,emerald,blocks,utilities);
    }
    private void giveOrDropLootItem(Player killer,ItemStack item){
        if(item==null||item.getAmount()<=0)return;
        Map<Integer,ItemStack> overflow=killer.getInventory().addItem(item);
        for(ItemStack extra:overflow.values()){
            if(extra!=null&&extra.getAmount()>0)killer.getWorld().dropItemNaturally(killer.getLocation(),extra);
        }
    }
    private void defeat(Player p,Arena a,UUID killer){
        defeat(p,a,killer,true);
    }
    private void defeat(Player p,Arena a,UUID killer,boolean terminal){
        if(!live(p,a)&&!downed(p,a))return;
        if(respawningUntil.containsKey(p.getUniqueId()))return;
        cancelRegen(p,a);
        UUID resolvedKiller=killer;
        if(resolvedKiller==null&&a.mode==Match.Mode.CLASSIC){
            UUID ld=lastDamager.get(p.getUniqueId());
            Long ldt=lastDamagerTick.get(p.getUniqueId());
            if(ld!=null&&ldt!=null&&ticks-ldt<=12)resolvedKiller=ld;
        }
        lastDamager.remove(p.getUniqueId());lastDamagerTick.remove(p.getUniqueId());
        radialRadiation.clearPlayer(p.getUniqueId());
        if(a.mode==Match.Mode.BLITZ&&blitzMillionaire.isMillionaire(p.getUniqueId())){
            Match.Member vm=a.match.member(p.getUniqueId());
            Match.Member km=resolvedKiller==null?null:a.match.member(resolvedKiller);
            boolean sameTeam=vm!=null&&km!=null&&vm.team==km.team;
            int carried=vm==null?0:vm.credits();
            boolean bedGone=vm!=null&&blitz2Rules.getBedCharges(vm.team)<=0;
            BlitzMillionaire.Resolution bRes=blitzMillionaire.resolveDeath(p.getUniqueId(),carried,a.match.seconds(),resolvedKiller,sameTeam,bedGone,System.currentTimeMillis());
            if(bRes.resolved){
                if(bRes.victimLoss>0&&carried>0)a.match.spend(p.getUniqueId(),Math.min(bRes.victimLoss,carried));
                if(bRes.poolAdded>0)blitzBank.addToPool(bRes.poolAdded);
                if(resolvedKiller!=null&&bRes.killerGold>0){
                    int bountyPayout=blitzAbilityVote.applyGoldBonus(a.id,blitzMillionaire.applyMultiplier(resolvedKiller,BlitzMillionaire.GoldSource.POOL_PAYOUT,bRes.killerGold));
                    a.match.grantBlitzGold(resolvedKiller,bountyPayout);
                    Player kp=Bukkit.getPlayer(resolvedKiller);
                    if(kp!=null)MatchFeedback.action(kp,"\u00a76\u2726 \u00a1Caza del Millonario! \u00a7e+"+bountyPayout+" Oro");
                }
                if(bRes.assistId!=null&&bRes.assistGold>0){
                    a.match.grantBlitzGold(bRes.assistId,bRes.assistGold);
                    Player ap=Bukkit.getPlayer(bRes.assistId);
                    if(ap!=null)MatchFeedback.action(ap,"\u00a76\u2726 Asistencia Millonario \u00a7e+"+bRes.assistGold+" Oro");
                }
                broadcastRaw(a,"\u00a76\u2726 \u00a7f"+p.getName()+" perdi\u00f3 la corona \u00a76"+BlitzMillionaire.TAG_BADGE+" \u00a77("+(resolvedKiller!=null?"caza":"ca\u00edda")+").");
            }
        }
        // First Blood (once per match) + Clean Defense (<= 10 blocks from own living bed)
        if(a.mode==Match.Mode.CLASSIC&&resolvedKiller!=null&&!resolvedKiller.equals(p.getUniqueId())){
            Player kp=Bukkit.getPlayer(resolvedKiller);
            if(kp!=null&&kp.isOnline()){
                io.recodex.bedwars.platform.shop.ClassicMechanics.AutoLootTransfer loot=transferAutoLoot(p,kp);
                if(!loot.isEmpty()){
                    MatchFeedback.action(kp,loot.formatActionBar());
                    kp.sendMessage(loot.formatChat());
                }
            }
            if(firstBloodDone.add(a.id)){
                String kn=kp!=null?kp.getName():"?";
                broadcastRaw(a,ChatColor.RED+"\u2694 Primera sangre: "+ChatColor.WHITE+kn+ChatColor.GRAY+" ("+ExperienceService.formatTime(a.match.seconds())+")");
            }
            Match.Member km=a.match.member(resolvedKiller);
            if(kp!=null&&km!=null&&a.match.team(km.team).anchor()&&a.anchor[km.team]!=null){
                if(io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker.isCleanDefense(p.getLocation().distanceSquared(a.anchor[km.team]))){
                    Sound ping=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                    if(ping!=null)kp.playSound(kp.getLocation(),ping,0.7f,1.7f);
                    MatchFeedback.action(kp,ChatColor.AQUA+"\u2726 Defensa limpia");
                }
            }
        }
        // Eco de Herramientas al morir
        int oldPick=loadouts.get(p.getUniqueId()).pickaxeTier(),oldAxe=loadouts.get(p.getUniqueId()).axeTier();
        if(a.mode==Match.Mode.CLASSIC){
            loadouts.get(p.getUniqueId()).onDeath();
            int newPick=ClassicPolishRules.downgradeToolTier(oldPick),newAxe=ClassicPolishRules.downgradeToolTier(oldAxe);
            if(newPick<oldPick||newAxe<oldAxe){
                String which=newPick<oldPick?"Pico":"Hacha";
                MatchFeedback.action(p,ChatColor.GRAY+"Equipamiento: "+ChatColor.YELLOW+which+ChatColor.DARK_GRAY+" (-1 nivel)");
            }
        }
        if(a.mode==Match.Mode.CLASSIC&&classicPlus()){
            boolean hadBounty=bounties.onDeath(p.getUniqueId());
            try{p.setPlayerListName(p.getName());}catch(Throwable ignored){}
            if(resolvedKiller!=null&&!resolvedKiller.equals(p.getUniqueId())){
                Player kp=Bukkit.getPlayer(resolvedKiller);
                if(killer==null)awardsTracker.recordVoidKill(resolvedKiller);
                if(kp!=null&&io.recodex.bedwars.platform.shop.AlmaEmy.isClutchKill(kp.getHealth())){
                    awardsTracker.recordClutch(resolvedKiller);
                    MatchFeedback.action(kp,ChatColor.LIGHT_PURPLE+"\u2726 \u00a1CLUTCH!");
                }
                if(hadBounty&&kp!=null&&kp.isOnline()){
                    int goldReward=Math.max(1,getConfig().getInt("classic.bounty-gold",4));
                    kp.getInventory().addItem(new ItemStack(Material.GOLD_INGOT,goldReward));
                    playCue(kp,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
                    MatchFeedback.action(kp,ChatColor.GOLD+"\u2605 \u00a1Recompensa! +"+goldReward+" Oro");
                }
                int streak=bounties.onKill(resolvedKiller);
                if(streak>=io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker.THRESHOLD&&kp!=null&&kp.isOnline()){
                    try{kp.setPlayerListName(ChatColor.GOLD+"\u2605 "+ChatColor.RESET+kp.getName());}catch(Throwable ignored){}
                    broadcastRaw(a,ChatColor.GOLD+"\u2605 "+kp.getName()+" lleva racha de "+streak+" bajas");
                }
            }
        }
        Match.Member member=a.match.member(p.getUniqueId());
        int vBefore=member==null?0:member.credits();
        Match.Member kMem=resolvedKiller==null?null:a.match.member(resolvedKiller);
        int kBefore=kMem==null?0:kMem.credits();
        Match.Defeat result=a.match.defeat(p.getUniqueId(),resolvedKiller,abilityTick,
                a.lastBreath()&&a.beds[member.team]!=null,terminal);
        if(!a.match.test()&&resolvedKiller!=null&&(result==Match.Defeat.RESPAWN||result==Match.Defeat.ELIMINATED)){
            Player kp=Bukkit.getPlayer(resolvedKiller);
            String kn=kp!=null?kp.getName():null;
            if(legendTop!=null){
                legendTop.recordStat(resolvedKiller,kn,LegendBalloonsTop.Metric.KILLS,1);
                if(result==Match.Defeat.ELIMINATED)legendTop.recordStat(resolvedKiller,kn,LegendBalloonsTop.Metric.FINAL_KILLS,1);
            }
            if(kp!=null){
                long nemNow=System.currentTimeMillis();
                NemesisAndEpicFeed.KillOrBedOutcome nOut=nemesisFeed.recordHostileAction(a.id,resolvedKiller,kp.getName(),p.getUniqueId(),p.getName());
                if(nOut.rivalryCreated&&nOut.victimNotice!=null){
                    p.sendMessage(nOut.victimNotice);
                    Sound rv=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                    if(rv!=null)p.playSound(p.getLocation(),rv,0.8f,0.75f);
                }
                if(nOut.revengeCompleted&&nOut.roomBroadcast!=null){
                    broadcastRaw(a,nOut.roomBroadcast);
                    if(economyManager!=null&&nOut.coinBonus>0L){
                        economyManager.give(resolvedKiller,nOut.coinBonus);
                        msg(kp,"\u00a76+"+nOut.coinBonus+" monedas \u00a77(Venganza)");
                    }
                    Sound bell=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                    if(bell!=null)kp.playSound(kp.getLocation(),bell,1.0f,1.4f);
                }
                String rapidMsg=nemesisFeed.recordRapidKill(a.id,resolvedKiller,kp.getName(),nemNow);
                if(rapidMsg!=null){broadcastRaw(a,rapidMsg);playCue(kp,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);}
                if(a.mode==Match.Mode.BLITZ&&member!=null){
                    String comMsg=nemesisFeed.consumeBankruptcyComeback(a.id,resolvedKiller,kp.getName(),ExperienceService.teamName(member.team),nemNow);
                    if(comMsg!=null)broadcastRaw(a,comMsg);
                }
            }
            if(economyManager!=null){
                int af=getConfig().getInt("economy.anti-farm-seconds",10);
                if(economyManager.canClaimKillReward(resolvedKiller,p.getUniqueId(),af)){
                    long cAmt=applyEcoMult(result==Match.Defeat.ELIMINATED?getConfig().getLong("economy.rewards.final-kill",25L):getConfig().getLong("economy.rewards.kill",10L));
                    economyManager.give(resolvedKiller,cAmt);
                    if(kp!=null)msg(kp,"\u00a76+"+cAmt+" monedas \u00a77("+(result==Match.Defeat.ELIMINATED?"Kill final":"Kill")+")");
                }
            }
            if(cosmeticsManager!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)){
                if(getConfig().getBoolean("cosmetics.kill-effects",true))cosmeticsManager.playKillEffect(resolvedKiller,p.getLocation());
                if(result==Match.Defeat.ELIMINATED&&kp!=null&&getConfig().getBoolean("cosmetics.final-kill-sounds",true))cosmeticsManager.playFinalKillSound(resolvedKiller,kp);
            }
        }
        if(a.mode==Match.Mode.BLITZ&&(result==Match.Defeat.RESPAWN||result==Match.Defeat.ELIMINATED)){
            long nowMs=System.currentTimeMillis();
            if(kMem!=null){
                blitz2Rules.resetDebtFalls(kMem.id);
                int lost=member==null?0:Math.max(0,vBefore-member.credits());
                if(lost>0)actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"-"+lost+" Oro",ActionBarRouter.P2_ALERT,nowMs,1800L);
                if(blitz2Rules.claimFirstBlood())a.match.rewardIncursion(kMem.id,Blitz2Rules.FIRST_BONUS_GOLD);
                int abKillBonus=blitzAbilityVote.killGoldBonus(a.id);
                if(abKillBonus>0)a.match.grantBlitzGold(kMem.id,abKillBonus);
                if(blitzAbilityVote.isActive(a.id,BlitzAbilityVote.Ability.VIGOR)){
                    Player kpv=Bukkit.getPlayer(kMem.id);
                    if(kpv!=null&&kpv.isOnline())effect(kpv,"ABSORPTION","ABSORPTION",BlitzAbilityVote.VIGOR_ABSORPTION_TICKS,0);
                }
                int gained=Math.max(0,kMem.credits()-kBefore);
                if(gained>0)actionBarRouter.pushAlert(kMem.id,ChatColor.GOLD+"+"+gained+" Oro",ActionBarRouter.P2_ALERT,nowMs,1800L);
            }else if(member!=null){
                int debt=blitz2Rules.recordDebtFall(p.getUniqueId(),vBefore);
                if(debt==1||debt==2){
                    actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.debtFallWarning(debt),ActionBarRouter.P1_CRITICAL,nowMs,2400L);
                }else if(debt>=Blitz2Rules.DEBT_FALL_LIMIT){
                    int remTeam=blitz2Rules.applyDebtBedPenalty(member.team);
                    String tNameD=ExperienceService.teamName(member.team);
                    Sound penSnd=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                    if(penSnd!=null)p.playSound(p.getLocation(),penSnd,1.0f,0.6f);
                    if(remTeam>0){
                        String chD=Blitz2Rules.formatNexusCharges(remTeam);
                        if(a.usesBeds()&&a.beds[member.team]!=null)a.beds[member.team].restore();
                        signal(a,"blitz-event",85,BlitzMessages.debtBedPenalty(tNameD,chD),((double)remTeam)/Blitz2Rules.BED_MAX_CHARGES,4000L);
                        actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.debtBedPenalty(tNameD,chD),ActionBarRouter.P1_CRITICAL,nowMs,2500L);
                    }else if(remTeam==0){
                        if(a.usesBeds()&&a.beds[member.team]!=null)a.beds[member.team].remove();
                        if(a.anchor[member.team]!=null)a.anchor[member.team].getBlock().setType(Material.AIR,false);
                        a.match.destroy(null,member.team);
                        signal(a,"blitz-event",95,ChatColor.RED+""+ChatColor.BOLD+"\u2715 CAMA DESTRUIDA POR DEUDA \u2022 "+tNameD,1.0,4000L);
                        broadcastRaw(a,BlitzMessages.bedDestroyed(teamColorCode(member.team)+tNameD,"Deuda"));
                    }
                }
                int targetLoss=blitzAbilityVote.applyDeathLoss(a.id,Blitz2Rules.fallLossAmount(vBefore));
                int alreadyLost=Math.max(0,vBefore-member.credits());
                int extra=Math.max(0,targetLoss-alreadyLost);
                if(extra>0&&member.credits()>0){
                    if(member.credits()<=extra&&blitz2Rules.consumeInsurance(p.getUniqueId())){
                        actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.insuranceSaved(Blitz2Rules.INSURANCE_SAVE_GOLD),ActionBarRouter.P2_ALERT,nowMs,2000L);
                        a.match.rewardIncursion(p.getUniqueId(),Math.max(0,Blitz2Rules.INSURANCE_SAVE_GOLD-member.credits()));
                    }else{
                        a.match.spend(p.getUniqueId(),Math.min(extra,member.credits()));
                    }
                }
                int totalLost=Math.max(0,vBefore-member.credits());
                if(totalLost>0){
                    blitzBank.addToPool(totalLost);
                    actionBarRouter.pushAlert(p.getUniqueId(),"\u00a7c\u2717 Ca\u00edda: -"+totalLost+" Oro \u00a77(al Pozo)",ActionBarRouter.P2_ALERT,nowMs,2000L);
                }
            }
        }
        syncGeometry(a);
        if(a.mode==Match.Mode.CLASSIC&&(result==Match.Defeat.RESPAWN||result==Match.Defeat.ELIMINATED)){
            boolean finalKill=(result==Match.Defeat.ELIMINATED);
            String victimDisp=teamColorCode(member.team)+p.getName();
            String deathMsg;
            if(resolvedKiller!=null&&!resolvedKiller.equals(p.getUniqueId())){
                Player kp=Bukkit.getPlayer(resolvedKiller);
                Match.Member km=a.match.member(resolvedKiller);
                String killerDisp=(km!=null?teamColorCode(km.team):ChatColor.WHITE)+(kp!=null?kp.getName():"?");
                String customStyle=(cosmeticsManager!=null&&kp!=null)?cosmeticsManager.get(resolvedKiller,CosmeticsManager.Category.KILL_MESSAGE):"CLASSIC";
                if(customStyle!=null&&!"CLASSIC".equalsIgnoreCase(customStyle)&&killer!=null){
                    deathMsg=CosmeticsManager.formatKillMessage(customStyle,p.getName(),kp!=null?kp.getName():"?");
                }else{
                    deathMsg=(killer==null)
                            ?epicMessages.voidPush(victimDisp,killerDisp,finalKill)
                            :epicMessages.pvpKill(victimDisp,killerDisp,finalKill);
                }
            }else{
                deathMsg=epicMessages.voidSolo(victimDisp,finalKill);
            }
            broadcastRaw(a,deathMsg);
        }
        switch(result){
            case RESPAWN:
                a.combatUntil.remove(p.getUniqueId());
                a.regenSessions.remove(p.getUniqueId());
                if(a.mode==Match.Mode.CLASSIC||a.mode==Match.Mode.FRACTURE){
                    long waitSec=a.mode==Match.Mode.FRACTURE?3L:5L;
                    respawningUntil.put(p.getUniqueId(),ticks+waitSec);
                    Sessions.clear(p);
                    p.setFallDistance(0f);p.setFireTicks(0);p.setVelocity(new org.bukkit.util.Vector());
                    p.setGameMode(GameMode.SPECTATOR);
                    if(a.relay!=null)teleport(p,a.relay.clone().add(0,4,0));
                    playCue(p,io.recodex.bedwars.platform.audio.SoundCue.DEFEAT);
                    MatchFeedback.titleDuration(p,ChatColor.RED+""+ChatColor.BOLD+"\u00a1HAS MUERTO!",ChatColor.GRAY+(a.mode==Match.Mode.FRACTURE?"Reapareces en 3s":"Ca\u00edste al vac\u00edo"),5,a.mode==Match.Mode.FRACTURE?55:90,10);
                    MatchFeedback.action(p,ChatColor.YELLOW+"Reapareces en "+ChatColor.WHITE+ChatColor.BOLD+"5s"+ChatColor.YELLOW+"...");
                }else{
                    kit(p,a,member);
                    playCue(p,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
                    if(a.mode==Match.Mode.BLITZ){
                        MatchFeedback.titleDuration(p,BlitzMessages.RESPAWN_TITLE,BlitzMessages.RESPAWN_SUBTITLE,3,22,8);
                        long nowR=System.currentTimeMillis();
                        Long prevR=lastBlitzRespawnMsgMs.get(p.getUniqueId());
                        if(prevR==null||nowR-prevR>=1500L){
                            lastBlitzRespawnMsgMs.put(p.getUniqueId(),nowR);
                            actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.RESPAWN_ACTION,ActionBarRouter.P2_ALERT,nowR,1800L);
                        }
                    }else{
                        MatchFeedback.titleDuration(p,ChatColor.RED+"Has ca\u00eddo",ChatColor.GRAY+(a.mode==Match.Mode.FRACTURE?"Cama activa \u00b7 Reapareciendo":"Nexo activo \u00b7 Reapareciendo"),3,22,8);
                        long nowR=System.currentTimeMillis();
                        Long prevR=lastBlitzRespawnMsgMs.get(p.getUniqueId());
                        if(prevR==null||nowR-prevR>=1500L){
                            lastBlitzRespawnMsgMs.put(p.getUniqueId(),nowR);
                            actionBarRouter.pushAlert(p.getUniqueId(),"\u00a7aCama activa \u00b7 Reapareciendo",ActionBarRouter.P2_ALERT,nowR,1800L);
                        }
                    }
                }
                break;
            case DOWNED:
                a.downedPlayers.add(p.getUniqueId());
                a.shield.remove(p.getUniqueId());
                p.closeInventory();
                p.setHealth(Math.min(p.getMaxHealth(),Match.LAST_BREATH_REVIVE_HEALTH));
                p.setNoDamageTicks(0);
                effect(p,"SLOWNESS","SLOW",a.match.downedDurationTicks()+20,4);
                msg(p,"\u00a7d\u2726 \u00a7c\u00a1Has ca\u00eddo en El \u00daltimo Aliento! \u00a7fUn compa\u00f1ero puede reanimarte (Shift o clic derecho, "+(a.match.downedDurationTicks()/20)+"s).");
                break;
            case ELIMINATED:
                a.downedPlayers.remove(p.getUniqueId());
                a.rescueOrigins.remove(p.getUniqueId());
                finishElimination(p,a);
                break;
            default: break;
        }
    }
    private void finishElimination(Player p,Arena a){
        a.combatUntil.remove(p.getUniqueId());
        Sessions.clear(p);
        p.setGameMode(GameMode.SPECTATOR);
        giveSpectatorHotbar(p,a);
        Match.Member elimMember=a.match.member(p.getUniqueId());
        List<Player> allies=elimMember==null?Collections.emptyList():aliveAllies(a,elimMember.team);
        if(io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.mustLockTeamCam(allies.size())){
            Player target=allies.get(0);
            spectatorTargets.put(p.getUniqueId(),target.getUniqueId());
            teleport(p,target.getLocation());
            try{p.setSpectatorTarget(target);}catch(Throwable ignored){}
            MatchFeedback.action(p,"\u00a7bTeam Cam \u00a78\u25b8 \u00a7f"+target.getName()+" \u00a78(\u00a7eBr\u00fajula para cambiar\u00a78)");
        }else{
            spectatorTargets.remove(p.getUniqueId());
            teleport(p,a.relay);
        }
        try{p.getWorld().strikeLightningEffect(p.getLocation());}catch(Throwable ignored){}
        playCue(p,io.recodex.bedwars.platform.audio.SoundCue.FINAL_ELIM);
        MatchFeedback.title(p,ChatColor.RED+"Eliminado",a.mode==Match.Mode.CLASSIC?ChatColor.GRAY+"Tu cama fue destruida":ChatColor.GRAY+"Observando la partida");
        msg(p,io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.mustLockTeamCam(allies.size())
                ?"Eliminado. Equipo activo: vista restringida a tus aliados (anti-ghosting)."
                :"Eliminado. Usa tu hotbar para volver al lobby o jugar de nuevo.");
        if(!io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.mustLockTeamCam(allies.size())&&visual(p)!=VisualProfile.COMPETITIVE&&a.relay!=null&&!studioTours.containsKey(p.getUniqueId())){
            try{beginTour(p,a,true);}catch(IllegalArgumentException ignored){}
        }
    }
    private boolean canRescue(Player helper,Player target,Arena a){
        return helper!=null&&target!=null&&helper.isOnline()&&target.isOnline()
                &&arena(helper)==a&&arena(target)==a&&live(helper,a)&&downed(target,a)
                &&helper.getWorld().equals(a.world)&&target.getWorld().equals(a.world)
                &&helper.getLocation().distanceSquared(target.getLocation())<=6.25
                &&helper.hasLineOfSight(target);
    }
    private void updateAbilities(){
        abilityTick++;
        for(Arena a:arenas.values()){
            updateLastBreath(a);
            if(a.innerRegen())updateRegen(a);
        }
    }
    private void updateLastBreath(Arena a){
        if(a.downedPlayers.isEmpty())return;
        Iterator<UUID> pending=a.downedPlayers.iterator();
        while(pending.hasNext()){
            UUID id=pending.next();
            Player target=Bukkit.getPlayer(id);
            Match.Member member=a.match.member(id);
            if(member==null||!member.alive()){
                if(member!=null&&target!=null&&arena(target)==a&&!target.isDead())finishElimination(target,a);
                a.rescueOrigins.remove(id);
                pending.remove();
                continue;
            }
            if(target!=null&&arena(target)==a&&!a.inside(target.getLocation())&&member.downed()){
                a.match.defeat(id,null,abilityTick,false,true);
                finishElimination(target,a);
                a.rescueOrigins.remove(id);
                pending.remove();
                continue;
            }
            UUID helperId=a.match.rescuer(id);
            if(helperId==null){
                a.rescueOrigins.remove(id);
                if(target!=null&&abilityTick%10==0){
                    int remSec=Math.max(0,(int)Math.ceil((a.match.downUntil(id)-abilityTick)/20.0));
                    MatchFeedback.action(target,"\u00a7c\u2620 Derribado \u2022 \u00a7e"+remSec+"s \u00a77(esperando aliado)");
                    CosmeticsManager.spawnParticle(target.getLocation().add(0,1.6,0),"SPELL_WITCH","PORTAL",4,0.25);
                }
                if(target!=null&&a.lastBreath()){
                    for(Match.Member mm:a.match.members()){
                        if(mm.team!=member.team||mm.id.equals(id)||!mm.active())continue;
                        Player cand=Bukkit.getPlayer(mm.id);
                        int rTicks=a.mode==Match.Mode.FRACTURE?passiveRiftCards.reviveTicksFor(cand.getUniqueId()):60;
                        if(cand!=null&&cand.isSneaking()&&canRescue(cand,target,a)&&a.match.beginRescue(cand.getUniqueId(),id,abilityTick,rTicks)){
                            a.rescueOrigins.put(id,cand.getLocation().clone());
                            helperId=cand.getUniqueId();
                            break;
                        }
                    }
                }
                if(helperId==null)continue;
            }
            Player helper=Bukkit.getPlayer(helperId);
            Location origin=a.rescueOrigins.get(id);
            if(!canRescue(helper,target,a)||origin==null||helper.getLocation().distanceSquared(origin)>.0625){
                a.match.interruptRescue(id);
                a.rescueOrigins.remove(id);
                continue;
            }
            if(a.mode==Match.Mode.FRACTURE)a.match.pauseDownedTick(id);
            if(abilityTick%5==0){
                long rAt=a.match.rescueAt(id);
                double totalR=a.mode==Match.Mode.FRACTURE?passiveRiftCards.reviveTicksFor(helperId):60.0;
                double pct=Math.max(0.0,Math.min(1.0,1.0-(rAt-abilityTick)/totalR));
                int filled=(int)Math.round(pct*5.0);
                StringBuilder bar=new StringBuilder("\u00a7a");
                for(int bi=0;bi<5;bi++)bar.append(bi<filled?"\u2588":"\u00a78\u2591");
                String pTxt="\u00a7d\u2726 Reanimando ["+bar+"\u00a7d] \u00a7f"+Math.round(pct*100)+"%";
                MatchFeedback.action(helper,pTxt);
                if(target!=null)MatchFeedback.action(target,pTxt);
            }
            if(a.match.completeRescue(id,abilityTick)){
                if(a.mode==Match.Mode.FRACTURE){
                    long remMs=Math.max(0L,(a.match.downUntil(id)-abilityTick)*50L);
                    String mMsg=nemesisFeed.checkMiracleRevive(a.id,helper.getName(),target.getName(),remMs,System.currentTimeMillis());
                    if(mMsg!=null){broadcastRaw(a,mMsg);playCue(target,io.recodex.bedwars.platform.audio.SoundCue.VICTORY);}
                }
                target.setHealth(Math.min(target.getMaxHealth(),Match.LAST_BREATH_REVIVE_HEALTH));
                target.setFoodLevel(Match.LAST_BREATH_REVIVE_FOOD);
                effect(target,"SLOWNESS","SLOW",Match.LAST_BREATH_SLOW_SECONDS*20,0);
                target.setNoDamageTicks(0);
                target.sendMessage(Match.LAST_BREATH_REVIVED_MSG);
                MatchFeedback.title(target,"\u00a7d\u00a1Reanimado!","\u00a771 coraz\u00f3n \u2022 Lentitud 60s");
                Sound rSnd=resolveSound("BLOCK_BEACON_ACTIVATE","LEVEL_UP");
                if(rSnd!=null)try{target.playSound(target.getLocation(),rSnd,0.85f,1.25f);}catch(Throwable ignored){}
                a.rescueOrigins.remove(id);
                pending.remove();
            }
        }
        a.match.expireDowned(abilityTick);
    }
    private void cancelRegen(Player player,Arena a){
        if(a==null)return;
        RegenSession session=a.regenSessions.get(player.getUniqueId());
        if(session!=null)session.state.cancel(abilityTick);
    }
    private void updateRegen(Arena a){
        for(Map.Entry<UUID,RegenSession> entry:a.regenSessions.entrySet()){
            RegenSession session=entry.getValue();
            if(!session.state.active())continue;
            Player player=Bukkit.getPlayer(entry.getKey());
            if(player==null||arena(player)!=a||!live(player,a)||!session.sneaking
                    ||(!modernRegenInput&&!player.isSneaking())
                    ||!a.inside(player.getLocation())||a.match.rescuing(entry.getKey())
                    ||player.getLocation().distanceSquared(session.origin)>1e-8){
                session.state.cancel(abilityTick);
                continue;
            }
            if(session.state.pulse(abilityTick,player.getFoodLevel(),player.getHealth(),player.getMaxHealth())){
                int food=player.getFoodLevel()-InnerRegen.FOOD_COST;
                player.setFoodLevel(food);
                player.setSaturation(Math.min(player.getSaturation(),food));
                player.setHealth(Math.min(player.getMaxHealth(),player.getHealth()+InnerRegen.HEALTH_PER_PULSE));
            }
            // A short effect expires on cancellation without removing another plugin's effect.
            if(session.state.active()&&abilityTick%3==0){
                PotionEffectType slow=effectType("SLOWNESS","SLOW");
                if(slow==null)continue;
                boolean stronger=false;
                for(PotionEffect effect:player.getActivePotionEffects())
                    if(effect.getType().equals(slow)
                            &&(effect.getAmplifier()>1||effect.getAmplifier()==1&&effect.getDuration()>4))
                        stronger=true;
                if(!stronger)player.addPotionEffect(new PotionEffect(slow,4,1,true),true);
            }
        }
    }
    private boolean registerRegenInput(){
        try{
            Class<? extends Event> eventType=Class.forName("org.bukkit.event.player.PlayerInputEvent").asSubclass(Event.class);
            java.lang.reflect.Method input=eventType.getMethod("getInput");
            java.lang.reflect.Method sneak=input.getReturnType().getMethod("isSneak");
            java.lang.reflect.Method jump=input.getReturnType().getMethod("isJump");
            getServer().getPluginManager().registerEvent(eventType,this,EventPriority.MONITOR,(listener,event)->{
                Player player=((PlayerEvent)event).getPlayer();
                Arena a=arena(player);
                if(a==null||!a.innerRegen())return;
                try{
                    Object state=input.invoke(event);
                    concentrate(player,a,(Boolean)sneak.invoke(state),(Boolean)jump.invoke(state));
                }catch(ReflectiveOperationException ex){throw new EventException(ex);}
            },this);
            return true;
        }catch(ClassNotFoundException legacy){
            return false;
        }catch(ReflectiveOperationException unavailable){
            getLogger().warning("Entrada moderna de Inner Regen no disponible: "+unavailable);
            return false;
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=false)
    public void concentrate(PlayerToggleSneakEvent event){
        if(introActivePlayers.contains(event.getPlayer().getUniqueId())){event.setCancelled(true);return;}
        if(modernRegenInput)return;
        Player player=event.getPlayer();
        Arena a=arena(player);
        if(a!=null&&a.innerRegen())concentrate(player,a,event.isSneaking(),false);
    }
    private void concentrate(Player player,Arena a,boolean sneaking,boolean jumping){
        RegenSession session=a.regenSessions.computeIfAbsent(player.getUniqueId(),id->new RegenSession());
        boolean alreadyHeld=session.sneaking;
        session.sneaking=sneaking;
        if(!sneaking||jumping){session.state.cancel(abilityTick);return;}
        if(alreadyHeld||!live(player,a)||a.match.rescuing(player.getUniqueId()))return;
        if(session.state.start(abilityTick,player.getFoodLevel(),player.getHealth(),player.getMaxHealth())){
            session.origin=player.getLocation();
            msg(player,"Concentracion: mantente quieto y agachado durante 3 s.");
        }
    }
    private void sendArenaShout(Player p,Arena a,String text){
        Match.Member m=a.match.member(p.getUniqueId());
        String teamLabel=m==null?"":ExperienceService.teamName(m.team)+" ";
        String line="\u00a76[GLOBAL] \u00a7e"+teamLabel+"\u00a7f"+p.getName()+"\u00a77: \u00a7f"+text;
        for(Match.Member tm:a.match.members()){
            Player pl=Bukkit.getPlayer(tm.id);
            if(pl!=null&&pl.isOnline())pl.sendMessage(line);
        }
    }
    private void setPlayerVisible(Player viewer,Player target,boolean visible){
        if(viewer==null||target==null||viewer.equals(target))return;
        try{
            String mName=visible?"showPlayer":"hidePlayer";
            try{Player.class.getMethod(mName,org.bukkit.plugin.Plugin.class,Player.class).invoke(viewer,this,target);}
            catch(NoSuchMethodException legacy){Player.class.getMethod(mName,Player.class).invoke(viewer,target);}
        }catch(Throwable ignored){}
    }
    private String visibilityScope(Player p){
        Arena a=arena(p);
        String wn=p.getWorld()!=null?p.getWorld().getName():"";
        if("auth_lobby".equalsIgnoreCase(wn))return "AUTH";
        if("hub_spawn".equalsIgnoreCase(wn))return "HUB";
        return a==null?"LOBBY":a.id;
    }
    private void syncVisibilityFor(Player p){
        if(p==null||!p.isOnline())return;
        String pScope=visibilityScope(p);
        boolean pSpec=p.getGameMode()==GameMode.SPECTATOR;
        boolean pInvis=invisHidden.contains(p.getUniqueId());
        for(Player o:Bukkit.getOnlinePlayers()){
            if(o.equals(p))continue;
            String oScope=visibilityScope(o);
            boolean pSeesO;
            boolean oSeesP;
            if("AUTH".equals(pScope)||"AUTH".equals(oScope)){
                pSeesO=false;oSeesP=false;
            }else if("HUB".equals(pScope)&&"HUB".equals(oScope)){
                pSeesO=!hubHiddenPlayers.contains(p.getUniqueId());
                oSeesP=!hubHiddenPlayers.contains(o.getUniqueId());
            }else{
                boolean oSpec=o.getGameMode()==GameMode.SPECTATOR;
                boolean oInvis=invisHidden.contains(o.getUniqueId());
                pSeesO=io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaVisibilityService.canSee(pScope,oScope,oInvis,oSpec,pSpec);
                oSeesP=io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaVisibilityService.canSee(oScope,pScope,pInvis,pSpec,oSpec);
            }
            setPlayerVisible(p,o,pSeesO);
            setPlayerVisible(o,p,oSeesP);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void teamChat(org.bukkit.event.player.AsyncPlayerChatEvent e){
        Player p=e.getPlayer();Arena a=arena(p);
        if(partyManager!=null&&partyManager.handleChatPrompt(p,e.getMessage())){e.setCancelled(true);return;}
        String senderScope=visibilityScope(p);
        if("AUTH".equals(senderScope)){
            e.setCancelled(true);
            return;
        }
        if(a==null||a.mode!=Match.Mode.CLASSIC||a.match.state()!=Match.State.LIVE){
            e.getRecipients().removeIf(r->{
                String rs=visibilityScope(r);
                if("AUTH".equals(rs))return true;
                return !io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaVisibilityService.canReceiveChat(senderScope,rs);
            });
            if("HUB".equals(senderScope)||"LOBBY".equals(senderScope)){
                String msgBody=e.getMessage();
                List<UUID> mentioned=new ArrayList<>();
                for(Player r:e.getRecipients()){
                    String rs=visibilityScope(r);
                    if(!io.recodex.bedwars.platform.shop.ClassicMechanics.ArenaVisibilityService.canReceiveChat(senderScope,rs))continue;
                    String token="@"+r.getName();
                    if(msgBody.toLowerCase(Locale.ROOT).contains(token.toLowerCase(Locale.ROOT))){
                        msgBody=msgBody.replaceAll("(?i)"+java.util.regex.Pattern.quote(token),"\u00a7e@"+r.getName()+"\u00a7f");
                        mentioned.add(r.getUniqueId());
                    }
                }
                e.setMessage(msgBody);
                if(!mentioned.isEmpty()){
                    getServer().getScheduler().runTask(this,()->{
                        for(UUID mid:mentioned){Player mp=Bukkit.getPlayer(mid);if(mp!=null)playMentionPing(mp);}
                    });
                }
                boolean showHead121=getConfig().getBoolean("chat.show-head-121",false)&&playerProtocolVersion(p)>=767;
                String headTag=showHead121?"":"";
                e.setFormat(headTag+luckPermsPrefix(p)+"\u00a77%1$s "+clientBrandBadge(p)+" \u00a78\u25b8 \u00a7f%2$s");
            }
            return;
        }
        String msgText=e.getMessage();
        boolean isShout=io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicChat.isBangShout(msgText);
        if(!io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicChat.shouldRouteToTeam(a.capacity,isShout)){
            String clean=isShout?io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicChat.stripBangShout(msgText):msgText;
            e.setCancelled(true);
            getServer().getScheduler().runTask(this,()->sendArenaShout(p,a,clean));
            return;
        }
        Match.Member sender=a.match.member(p.getUniqueId());
        if(sender==null)return;
        e.setCancelled(true);
        String line="\u00a7b[EQUIPO] \u00a7f"+p.getName()+"\u00a77: \u00a7f"+msgText;
        getServer().getScheduler().runTask(this,()->{
            for(Match.Member tm:a.match.members()){
                if(tm.team!=sender.team)continue;
                Player pl=Bukkit.getPlayer(tm.id);
                if(pl!=null&&pl.isOnline())pl.sendMessage(line);
            }
        });
    }
    private void applyUavRadarPulse(Arena a,boolean active){
        for(Match.Member m:a.match.members()){
            Player pl=Bukkit.getPlayer(m.id);
            if(pl==null||!pl.isOnline()||!m.alive())continue;
            try{Entity.class.getMethod("setGlowing",boolean.class).invoke(pl,active);}catch(Throwable ignored){}
            if(active&&!io.recodex.bedwars.platform.ClassicBed.supported()){
                try{pl.getWorld().playEffect(pl.getLocation().add(0,2.2,0),Effect.SMOKE,0);}catch(Throwable ignored){}
            }
        }
    }
    @EventHandler(ignoreCancelled=true) public void swing(PlayerAnimationEvent event){
        Player player=event.getPlayer();
        cancelRegen(player,arena(player));
    }
    private void clearProjectiles(Arena a){for(Projectile projectile:a.projectiles.keySet())projectile.remove();a.projectiles.clear();}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void launch(ProjectileLaunchEvent e){
        Arena a=worlds.get(e.getEntity().getWorld());if(a==null||!a.published)return;
        Player shooter=attacker(e.getEntity());
        boolean allowedClassic=Blitz2Rules.supportsTntAndFireball(a.mode)&&(e.getEntity() instanceof EnderPearl||e.getEntity() instanceof Egg||e.getEntity() instanceof Fireball||e.getEntity() instanceof Snowball);
        if(shooter==null||!live(shooter,a)||(!(e.getEntity() instanceof Arrow)&&!allowedClassic)||a.projectiles.size()>=32){e.setCancelled(true);return;}
        try{Entity.class.getMethod("setPersistent",boolean.class).invoke(e.getEntity(),false);}
        catch(ReflectiveOperationException unavailable){
            // 1.8.8 fallback: keep arrow/projectile tracked in a.projectiles for cleanup in abort()/onDisable().
        }
        if(e.getEntity() instanceof Egg&&a.mode==Match.Mode.CLASSIC){
            startBridgeEgg(shooter,a,(Egg)e.getEntity());
        }
        if(e.getEntity() instanceof Arrow&&cosmeticsManager!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)){
            String aOpt=cosmeticsManager.get(shooter.getUniqueId(),CosmeticsManager.Category.ARROW);
            if(aOpt!=null&&!"NONE".equalsIgnoreCase(aOpt)){
                final Arrow arr=(Arrow)e.getEntity();
                final UUID sid=shooter.getUniqueId();
                final org.bukkit.scheduler.BukkitTask[] trRef=new org.bukkit.scheduler.BukkitTask[1];
                trRef[0]=getServer().getScheduler().runTaskTimer(this,()->{
                    if(!arr.isValid()||arr.isOnGround()||arr.getTicksLived()>45||!a.published){if(trRef[0]!=null)trRef[0].cancel();return;}
                    cosmeticsManager.playArrowTrail(sid,arr.getLocation());
                },1L,2L);
            }
        }
        cancelRegen(shooter,a);a.projectiles.put(e.getEntity(),ticks+20);
    }
    private void startBridgeEgg(Player shooter,Arena a,Egg egg){
        int team=a.match.member(shooter.getUniqueId()).team;
        ItemStack sample=teamBlock(false,team,1);
        final int[] count={0};
        final org.bukkit.scheduler.BukkitTask[] ref=new org.bukkit.scheduler.BukkitTask[1];
        ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
            if(!egg.isValid()||!a.published||a.match.state()!=Match.State.LIVE||count[0]>=16||egg.getTicksLived()>60){
                if(ref[0]!=null)ref[0].cancel();
                return;
            }
            Location base=egg.getLocation().clone().add(0,-2,0);
            if(!a.inside(base))return;
            Block b=base.getBlock();
            if(b.getType()!=Material.AIR)return;
            Arena.Cell cell=new Arena.Cell(b);
            if(a.bedSpace(cell)||a.placed.size()>=maxPlaced)return;
            if(a.placed.add(cell)){
                try{Journal.record(a,cell);b.setType(sample.getType(),false);count[0]++;}
                catch(IOException ignored){a.placed.remove(cell);}
            }
        },2L,1L);
    }
    @EventHandler public void projectileHit(ProjectileHitEvent e){
        Arena a=worlds.get(e.getEntity().getWorld());if(a==null)return;
        if(e.getEntity() instanceof Fireball&&Blitz2Rules.supportsTntAndFireball(a.mode)){
            Player shooter=attacker(e.getEntity());
            customBlast(a,e.getEntity().getLocation(),shooter,true);
            e.getEntity().remove();
        }
        if(e.getEntity() instanceof Snowball&&a.mode==Match.Mode.CLASSIC){
            int[] meta=trapWebProjectiles.remove(e.getEntity().getUniqueId());
            trapWebArenas.remove(e.getEntity().getUniqueId());
            if(meta!=null){
                deployTrapWeb(a,meta[0],e.getEntity().getLocation());
                e.getEntity().remove();
            }
        }
        if(a.projectiles.containsKey(e.getEntity()))a.projectiles.put(e.getEntity(),ticks+1);
    }
    private io.recodex.bedwars.platform.shop.ClassicMechanics.JumpProfile jumpProfile(boolean isFireball){
        String p=isFireball?"classic.fireball.":"classic.tnt-jump.";
        io.recodex.bedwars.platform.shop.ClassicMechanics.JumpProfile d=isFireball
                ?io.recodex.bedwars.platform.shop.ClassicMechanics.FIREBALL_JUMP_DEFAULT
                :io.recodex.bedwars.platform.shop.ClassicMechanics.TNT_JUMP_DEFAULT;
        return new io.recodex.bedwars.platform.shop.ClassicMechanics.JumpProfile(
                getConfig().getDouble(p+"radius",d.radius),
                getConfig().getDouble(p+"min-falloff",d.minFalloff),
                getConfig().getDouble(p+"horizontal",getConfig().getDouble(p+"horizontal-power",d.horizontalPower)),
                getConfig().getDouble(p+"vertical",getConfig().getDouble(p+"vertical-boost",d.verticalBoost)),
                getConfig().getDouble(p+"max-horizontal",d.maxHorizontal),
                getConfig().getDouble(p+"max-vertical",d.maxVertical),
                getConfig().getDouble(p+"self-damage-cap",d.selfDamageCap),
                getConfig().getDouble(p+"airborne-bonus",d.airborneBonus),
                getConfig().getBoolean(p+"use-look-under-feet",d.useLookWhenUnderFeet));
    }
    private void customBlast(Arena a,Location center,Player source,boolean isFireball){
        if(a==null||center==null||center.getWorld()==null)return;
        double blockRadius=isFireball?2.4:3.6;
        int r=(int)Math.ceil(blockRadius);
        // Water dampens block destruction (Anti-TNT mechanic)
        boolean inWater=center.getBlock().getType().name().contains("WATER");
        if(!inWater){
            for(int dx=-r;dx<=r;dx++)for(int dy=-r;dy<=r;dy++)for(int dz=-r;dz<=r;dz++){
                if(dx*dx+dy*dy+dz*dz>blockRadius*blockRadius)continue;
                Block b=center.getWorld().getBlockAt(center.getBlockX()+dx,center.getBlockY()+dy,center.getBlockZ()+dz);
                Arena.Cell cell=new Arena.Cell(b);
                if(!a.placed.contains(cell)||bridgeAnchors.contains(cell)||ClassicPolishRules.isBlastProofGlass(b.getType().name()))continue;
                if(io.recodex.bedwars.platform.shop.ShopCatalog.explosionBreaks(isFireball,b.getType().name())){
                    b.setType(Material.AIR,false);a.placed.remove(cell);a.temporary.remove(cell);
                }
            }
        }
        try{center.getWorld().playSound(center,resolveSound("ENTITY_GENERIC_EXPLODE","EXPLODE"),1.0f,1.0f);}catch(Throwable ignored){}
        io.recodex.bedwars.platform.shop.ClassicMechanics.JumpProfile profile=jumpProfile(isFireball);
        double knockRadius=profile.radius;
        int sourceTeam=source!=null&&a.match.member(source.getUniqueId())!=null?a.match.member(source.getUniqueId()).team:-1;
        for(Entity en:center.getWorld().getNearbyEntities(center,knockRadius,knockRadius,knockRadius)){
            if(!(en instanceof Player))continue;
            Player victim=(Player)en;
            if(!live(victim,a)||respawningUntil.containsKey(victim.getUniqueId()))continue;
            boolean isSelf=source!=null&&source.getUniqueId().equals(victim.getUniqueId());
            boolean isAlly=!isSelf&&sourceTeam>=0&&a.match.member(victim.getUniqueId()).team==sourceTeam;
            if(isAlly)continue;
            Location vLoc=victim.getLocation();
            org.bukkit.util.Vector look=vLoc.getDirection();
            boolean onGround=victim.isOnGround();
            io.recodex.bedwars.platform.shop.ClassicMechanics.BlastVelocity bv=io.recodex.bedwars.platform.shop.ClassicMechanics.computeBlastVelocity(
                    profile,vLoc.getX()-center.getX(),vLoc.getY()-center.getY(),vLoc.getZ()-center.getZ(),
                    look.getX(),look.getZ(),onGround,isSelf);
            if(!bv.hit)continue;
            if(source!=null&&!isSelf){
                lastDamager.put(victim.getUniqueId(),source.getUniqueId());
                lastDamagerTick.put(victim.getUniqueId(),ticks);
            }
            double blastDamage=isSelf?ClassicPolishRules.capSelfExplosionDamage(bv.damage):bv.damage;
            boolean killed=blastDamage>=victim.getHealth();
            if(killed){
                defeat(victim,a,isSelf?null:(source==null?null:source.getUniqueId()),false);
            }else{
                victim.damage(blastDamage);
                // Apply impulse 1 tick after damage so vanilla knockback never overrides calibrated jump arc
                final org.bukkit.util.Vector vel=new org.bukkit.util.Vector(bv.vx,bv.vy,bv.vz);
                getServer().getScheduler().runTask(this,()->{
                    if(victim.isOnline()&&live(victim,a)&&!respawningUntil.containsKey(victim.getUniqueId()))victim.setVelocity(vel);
                });
            }
        }
    }
    private static Sound resolveSound(String modern,String legacy){
        try{return Sound.valueOf(modern);}catch(Throwable ignored){}
        try{return Sound.valueOf(legacy);}catch(Throwable ignored){}
        return null;
    }
    private Player attacker(Entity e){if(e instanceof Player)return (Player)e;if(e instanceof Projectile&&((Projectile)e).getShooter() instanceof Player)return (Player)((Projectile)e).getShooter();return null;}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false) public void damage(EntityDamageEvent e){
        if(balloonEntityIds.contains(e.getEntity().getUniqueId())){e.setCancelled(true);return;}
        if(e.getEntity() instanceof Player&&introActivePlayers.contains(e.getEntity().getUniqueId())){e.setCancelled(true);return;}
        if(e.getEntity() instanceof Player){Arena da=arena((Player)e.getEntity());if(da==null&&!worlds.containsKey(e.getEntity().getWorld())){e.setCancelled(true);return;}if(da!=null&&(da.match.state()==Match.State.WAITING||da.match.state()==Match.State.COUNTDOWN||da.match.state()==Match.State.FINISHED)){e.setCancelled(true);return;}}
        if("SWEEP_ATTACK".equals(e.getCause().name())&&e.getEntity() instanceof Player){Arena sa=arena((Player)e.getEntity());if(sa!=null&&sa.match.state()==Match.State.LIVE){e.setCancelled(true);return;}}
        if(e.getEntity() instanceof Player)blitzState.recordDamage(e.getEntity().getUniqueId(),System.currentTimeMillis());
        if(e instanceof EntityDamageByEntityEvent&&victoryFireworkIds.contains(((EntityDamageByEntityEvent)e).getDamager().getUniqueId())){e.setCancelled(true);return;}
        if(e instanceof EntityDamageByEntityEvent&&e.getEntity() instanceof Player&&((EntityDamageByEntityEvent)e).getDamager() instanceof Player){
            Player vic=(Player)e.getEntity(),atk=(Player)((EntityDamageByEntityEvent)e).getDamager();
            Arena pa=arena(vic);
            if(pa!=null&&pa==arena(atk)&&pa.match.state()==Match.State.LIVE&&live(vic,pa)&&live(atk,pa)){
                PotionEffectType invDmg=effectType("INVISIBILITY","INVISIBILITY");
                boolean isEnemy=pa.match.member(vic.getUniqueId()).team!=pa.match.member(atk.getUniqueId()).team;
                if(invDmg!=null&&ClassicPolishRules.shouldRevealInvisibilityOnDamage(vic.hasPotionEffect(invDmg),isEnemy)){
                    vic.removePotionEffect(invDmg);
                    revealInvisArmor(vic,pa);
                }
                ItemStack hand=atk.getItemInHand();
                boolean isKbStick=hand!=null&&hand.getType()==Material.STICK;
                if(!isKbStick){
                    final io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.Profile prof=currentPvpProfile();
                    try{vic.setMaximumNoDamageTicks(prof.noDamageTicks);}catch(Throwable ignored){}
                    final double dx=vic.getLocation().getX()-atk.getLocation().getX();
                    final double dz=vic.getLocation().getZ()-atk.getLocation().getZ();
                    final boolean sprint=atk.isSprinting();
                    getServer().getScheduler().runTask(this,()->{
                        if(!vic.isOnline()||vic.isDead())return;
                        // Neutralize accumulated vanilla knockback before applying single tuned 1.8 vector
                        double[] next=io.recodex.bedwars.platform.shop.PvpKnockbackPolicy.computeVelocity(dx,dz,0.0,0.0,0.0,sprint,prof);
                        vic.setVelocity(new org.bukkit.util.Vector(next[0],next[1],next[2]));
                    });
                }
            }
        }
        UUID clickedNpc=resolveArenaNpcId(e.getEntity().getUniqueId());
        if(clickedNpc!=null){
            e.setCancelled(true);
            if(e instanceof EntityDamageByEntityEvent){
                Entity damager=((EntityDamageByEntityEvent)e).getDamager();
                if(damager instanceof Player)handleArenaNpcClick((Player)damager,e.getEntity(),clickedNpc,false);
            }
            return;
        }
        if(e.isCancelled())return;
        if(lobbyNpcs!=null&&lobbyNpcs.isNpc(e.getEntity())){e.setCancelled(true);return;}
        Entity source=e instanceof EntityDamageByEntityEvent?((EntityDamageByEntityEvent)e).getDamager():null;
        Player k=source==null?null:attacker(source);
        if(k!=null)cancelRegen(k,arena(k));
        if(incursions.hasMobs()&&incursions.damage(e,source,k))return;
        // Fireball deflect on left-click
        if(e.getEntity() instanceof Fireball&&k!=null){
            Arena fa=worlds.get(e.getEntity().getWorld());
            if(fa!=null&&fa.mode==Match.Mode.CLASSIC&&live(k,fa)){
                e.setCancelled(true);
                Fireball fb=(Fireball)e.getEntity();
                fb.setShooter(k);
                fb.setVelocity(k.getLocation().getDirection().normalize().multiply(1.45));
                playCue(k,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
                return;
            }
        }
        // Ally mob friendly-fire guard
        Integer srcAlly=source==null?null:allyTeam.get(source.getUniqueId());
        if(srcAlly!=null&&e.getEntity() instanceof Player){
            Arena ma=worlds.get(e.getEntity().getWorld());
            Match.Member vm=ma==null?null:ma.match.member(e.getEntity().getUniqueId());
            if(vm!=null&&vm.team==srcAlly){e.setCancelled(true);return;}
        }
        if(!(e.getEntity() instanceof Player))return;Player p=(Player)e.getEntity();Arena a=worlds.get(p.getWorld());if(a==null)return;
        if(!live(p,a)&&!downed(p,a)){e.setCancelled(true);return;}
        if(k!=null&&(!live(k,a)||a.match.member(k.getUniqueId()).team==a.match.member(p.getUniqueId()).team)){e.setCancelled(true);return;}
        if(a.shield.getOrDefault(p.getUniqueId(),0L)>ticks){e.setCancelled(true);return;}
        Match.Member victim=a.match.member(p.getUniqueId());
        if(a.match.fracture()!=null){
            Fracture f=a.match.fracture();LivingCore core=f.core(victim.team);
            if(core.state()==LivingCore.State.RELOCATING&&victim.id.equals(core.carrier())){a.match.interruptCore(victim.id);syncGeometry(a);broadcast(a,"Anclaje interrumpido; nucleo restaurado");}
            double reduction=a.match.team(victim.team).path()==Match.Path.AEGIS?.05*f.level(victim.team):0;
            if(a.match.card(victim.id,PowerDraft.Card.BULWARK))reduction+=.10;
            double bonus=0;if(k!=null){Match.Member attacker=a.match.member(k.getUniqueId());if(attacker!=null&&a.match.team(attacker.team).path()==Match.Path.SURGE)bonus=.03*f.level(attacker.team);if(a.match.card(k.getUniqueId(),PowerDraft.Card.EDGE))bonus+=.08;}
            e.setDamage(e.getDamage()*(1-Math.min(.25,reduction))*(1+Math.min(.15,bonus)));
        }else if(a.match.team(victim.team).path()==Match.Path.AEGIS)e.setDamage(e.getDamage()*.85);
        if(k!=null&&e.getFinalDamage()>0&&a.anchor[victim.team]!=null&&p.getLocation().distanceSquared(a.anchor[victim.team])<=144)
            pressDefense(a,victim.team);
        if(k!=null){
            long nowMsD=System.currentTimeMillis();
            radialRadiation.recordEnemyHit(p.getUniqueId(),k.getUniqueId(),nowMsD);
            Match.Member kmD=a.match.member(k.getUniqueId());
            boolean sameTeamD=kmD!=null&&kmD.team==victim.team;
            if(a.mode==Match.Mode.BLITZ&&!sameTeamD){
                blitzMillionaire.recordEnemyHit(p.getUniqueId(),k.getUniqueId(),false,nowMsD);
                if(blitzMillionaire.isMillionaire(p.getUniqueId())){
                    double adj=blitzMillionaire.adjustIncomingDamage(p.getUniqueId(),e.getDamage(),a.match.seconds(),false);
                    if(adj!=e.getDamage())e.setDamage(adj);
                    double maxHp=p.getMaxHealth()>0?p.getMaxHealth():20.0;
                    double ratioAfter=Math.max(0.0,(p.getHealth()-e.getFinalDamage())/maxHp);
                    boolean sudden=Blitz2Rules.phaseAt(a.match.seconds())==Blitz2Rules.Phase.MUERTE_SUBITA;
                    if(blitzMillionaire.shouldTriggerInsurance(p.getUniqueId(),ratioAfter,false,sudden,nowMsD)){
                        effect(p,"RESISTANCE","DAMAGE_RESISTANCE",70,0);
                        effect(p,"ABSORPTION","ABSORPTION",120,0);
                        MatchFeedback.action(p,"\u00a7e\u26e8 Seguro de La Banca activado");
                    }
                }
            }
        }
        if(a.mode==Match.Mode.CLASSIC&&k!=null){
            long until=ticks+COMBAT_RECONNECT_LOCK_SECONDS;
            a.combatUntil.put(p.getUniqueId(),until);
            a.combatUntil.put(k.getUniqueId(),until);
            lastDamager.put(p.getUniqueId(),k.getUniqueId());
            lastDamagerTick.put(p.getUniqueId(),ticks);
        }
        if(e.getCause()==EntityDamageEvent.DamageCause.FALL&&fallImmuneUntil.getOrDefault(p.getUniqueId(),0L)>System.currentTimeMillis()){
            e.setCancelled(true);return;
        }
        if(e.getCause()==EntityDamageEvent.DamageCause.FALL&&a.mode==Match.Mode.FRACTURE){
            double mult=passiveRiftCards.fallDamageMultiplier(p.getUniqueId());
            if(fractureEvents.isVoidPulseProtected(p.getUniqueId()))mult=Math.min(mult,FractureEvents.FALL_DAMAGE_FACTOR_1_8);
            if(mult<1.0)e.setDamage(e.getDamage()*mult);
        }
        boolean voidFall=e.getCause()==EntityDamageEvent.DamageCause.VOID;
        if(e.getFinalDamage()>=0.5&&recalls.containsKey(p.getUniqueId())){
            recalls.remove(p.getUniqueId());
            MatchFeedback.action(p,ChatColor.RED+"\u2717 Recall cancelado por da\u00f1o");
        }
        if(e.getFinalDamage()>=0.5&&invisHidden.contains(p.getUniqueId()))revealInvisArmor(p,a);
        if(k!=null&&invisHidden.contains(k.getUniqueId()))revealInvisArmor(k,a);
        if(e.getFinalDamage()>0||voidFall){
            cancelRegen(p,a);
            if(a.lastBreath())a.match.interruptRescue(p.getUniqueId());
        }
        if(e.getFinalDamage()>=1.0&&recalls.containsKey(p.getUniqueId())){
            recalls.remove(p.getUniqueId());
            MatchFeedback.action(p,ChatColor.RED+"\u2717 Regreso cancelado por da\u00f1o");
        }
        if(e.getFinalDamage()>=p.getHealth()||voidFall){
            e.setCancelled(true);
            boolean terminal=voidFall&&a.mode!=Match.Mode.CLASSIC;
            defeat(p,a,k==null?null:k.getUniqueId(),terminal);
        }
    }
    @EventHandler(priority=EventPriority.MONITOR) public void tntSpawnMonitor(EntitySpawnEvent e){
        if(e.getEntity() instanceof TNTPrimed&&e.isCancelled()&&worlds.containsKey(e.getLocation().getWorld())){
            getLogger().warning("[EMY-BED] TNT cancelada por un listener externo en "+e.getLocation().getWorld().getName());
        }
    }
    private void startTntTracker(){
        if(tntTask!=null)return;
        tntTask=getServer().getScheduler().runTaskTimer(this,()->{
            Iterator<ActiveTnt> it=activeTnts.iterator();
            Sound fuse=resolveSound("ENTITY_TNT_PRIMED","FUSE");
            while(it.hasNext()){
                ActiveTnt at=it.next();
                if(at.tnt==null||!at.tnt.isValid()||at.tnt.isDead()||!at.arena.published){
                    if(at.label!=null&&at.label.isValid())at.label.remove();
                    it.remove();
                    continue;
                }
                int rem=at.tnt.getFuseTicks();
                if(at.label!=null&&at.label.isValid()){
                    Location target=at.tnt.getLocation().add(0,1.0,0);
                    if(at.label.getLocation().distanceSquared(target)>1e-4)at.label.teleport(target);
                    at.label.setCustomName(io.recodex.bedwars.platform.shop.ClassicMechanics.tntCountdownLabel(rem));
                }
                if(fuse!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.isTntFuseMilestone(rem)){
                    at.tnt.getWorld().playSound(at.tnt.getLocation(),fuse,0.4f,1.25f);
                }
            }
            if(activeTnts.isEmpty()&&tntTask!=null){tntTask.cancel();tntTask=null;}
        },1L,1L);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void place(BlockPlaceEvent e){
        Arena a=worlds.get(e.getBlock().getWorld());
        if(a==null){
            if(isStandaloneLobby()&&!Bukkit.getWorlds().isEmpty()&&e.getBlock().getWorld()==Bukkit.getWorlds().get(0)&&!studioProRegistry.isEditing(e.getPlayer().getUniqueId())&&e.getPlayer().getGameMode()!=GameMode.CREATIVE)e.setCancelled(true);
            return;
        }
        boolean isEdit=editor(e.getPlayer(),a)||studioProRegistry.isEditing(e.getPlayer().getUniqueId())||mapEditor.isEditing(e.getPlayer().getUniqueId());
        if(mapEditor.isEditing(e.getPlayer().getUniqueId())){
            MapEditorSession.Session ms=mapEditor.get(e.getPlayer().getUniqueId());
            if(ms!=null&&ms.markersVisible){e.setCancelled(true);return;}
            if(ms!=null){
                Block nb=e.getBlock();
                org.bukkit.block.BlockState oldSt=e.getBlockReplacedState();
                String oMat=oldSt!=null?oldSt.getType().name():"AIR";
                byte oLeg=0;String oBd=null;
                try{if(oldSt!=null)oLeg=oldSt.getRawData();}catch(Throwable ignored){}
                try{if(oldSt!=null){Object bd=oldSt.getClass().getMethod("getBlockData").invoke(oldSt);if(bd!=null)oBd=(String)bd.getClass().getMethod("getAsString").invoke(bd);}}catch(Throwable ignored){}
                String nMat=nb.getType().name();
                byte nLeg=0;String nBd=null;
                try{nLeg=nb.getData();}catch(Throwable ignored){}
                try{Object bd=nb.getClass().getMethod("getBlockData").invoke(nb);if(bd!=null)nBd=(String)bd.getClass().getMethod("getAsString").invoke(bd);}catch(Throwable ignored){}
                mapEditor.recordBlockChange(e.getPlayer().getUniqueId(),new MapEditorSession.BlockDelta(nb.getX(),nb.getY(),nb.getZ(),oMat,oBd,oLeg,nMat,nBd,nLeg),"Poner bloque ("+nMat+")");
                refreshEditorSlot5(e.getPlayer(),ms);
            }
            return;
        }
        if(io.recodex.bedwars.platform.shop.ClassicMechanics.isPrelobbyProtected(a.match.state().name(),introActivePlayers.contains(e.getPlayer().getUniqueId()),isEdit)){e.setCancelled(true);return;}
        if(editor(e.getPlayer(),a))return;
        if(live(e.getPlayer(),a)&&isInsideGeneratorNoBuild(a,e.getBlock())){e.setCancelled(true);warnGeneratorNoBuild(e.getPlayer());return;}
        if(a.mode==Match.Mode.BLITZ&&live(e.getPlayer(),a)&&e.getBlockReplacedState()!=null&&e.getBlockReplacedState().getType().name().contains("CARPET")){
            // Allow building directly over decorative Casino carpets (tracked for arena reset)
            a.placed.add(new Arena.Cell(e.getBlock()));
        }
        if(Blitz2Rules.supportsTntAndFireball(a.mode)&&live(e.getPlayer(),a)&&e.getBlock().getType()==Material.TNT){
            if(!a.inside(e.getBlock().getLocation())){e.setCancelled(true);return;}
            e.setCancelled(true);
            Player p=e.getPlayer();
            ItemStack placed=e.getItemInHand();
            if(placed!=null&&placed.getType()==Material.TNT){
                if(placed.getAmount()<=1)p.setItemInHand(null);
                else{ItemStack next=placed.clone();next.setAmount(placed.getAmount()-1);p.setItemInHand(next);}
                getServer().getScheduler().runTask(this,()->{if(p.isOnline())p.updateInventory();});
            }
            Location spawnLoc=e.getBlock().getLocation().add(0.5,0.0,0.5);
            spawningPluginEntity=true;
            try{
                int fuseTicks=Math.max(10,Math.min(200,getConfig().getInt("classic.tnt-jump.fuse-ticks",50)));
                TNTPrimed tnt=spawnLoc.getWorld().spawn(spawnLoc,TNTPrimed.class);
                tnt.setFuseTicks(fuseTicks);
                tnt.setYield(2.8f);
                try{tnt.getClass().getMethod("setSource",Entity.class).invoke(tnt,p);}catch(Throwable ignored){}
                ArmorStand label=null;
                try{
                    label=(ArmorStand)spawnLoc.getWorld().spawnEntity(spawnLoc.clone().add(0,1.0,0),EntityType.ARMOR_STAND);
                    label.setVisible(false);label.setGravity(false);label.setSmall(true);
                    label.setCustomNameVisible(true);
                    label.setCustomName(io.recodex.bedwars.platform.shop.ClassicMechanics.tntCountdownLabel(fuseTicks));
                    try{label.getClass().getMethod("setMarker",boolean.class).invoke(label,Boolean.TRUE);}catch(Throwable ignored){}
                    try{label.getClass().getMethod("setPersistent",boolean.class).invoke(label,Boolean.FALSE);}catch(Throwable ignored){}
                }catch(Throwable ignored){}
                activeTnts.add(new ActiveTnt(a,tnt,label,p,ticks));
                arenaUtilities.computeIfAbsent(a,x->new HashSet<>()).add(tnt);
                startTntTracker();
            }finally{spawningPluginEntity=false;}
            return;
        }
        if(!live(e.getPlayer(),a)||!a.inside(e.getBlock().getLocation())||e.getBlockReplacedState().getType()!=Material.AIR||!buildMaterial(e.getBlock().getType())||a.placed.size()>=maxPlaced){e.setCancelled(true);return;}
        Arena.Cell cell=new Arena.Cell(e.getBlock());
        if(a.bedSpace(cell)||a.geometry!=null&&a.geometry.reserved(cell)){e.setCancelled(true);return;}
        if(e.getBlock().getType()==Material.SPONGE&&a.mode==Match.Mode.CLASSIC){
            for(int dx=-2;dx<=2;dx++)for(int dy=-2;dy<=2;dy++)for(int dz=-2;dz<=2;dz++){
                Block nb=e.getBlock().getRelative(dx,dy,dz);
                if(nb.getType().name().contains("WATER"))nb.setType(Material.AIR,false);
            }
        }
        try{
            if(a.placed.add(cell)){
                Journal.record(a,cell);
                deltaRollback.recordBlock(a.id,cell.x,cell.y,cell.z,"AIR");
                if(a.mode==Match.Mode.CLASSIC){
                    if(activeMatchFragile.get(a.id)==io.recodex.bedwars.platform.shop.PrelobbyState.FragileBridges.ON&&!isFragileExcludedSpot(a,e.getBlock())){
                        boolean frenetic=activeMatchPace.get(a.id)==io.recodex.bedwars.platform.shop.PrelobbyState.MatchPace.FRENETIC;
                        fragileBridges.track(a.id,cell.x,cell.y,cell.z,e.getBlock().getType().name(),System.currentTimeMillis(),FragileBridgeTracker.ttlMsForPace(frenetic));
                        startFragileTask();
                    }
                    Location bl=e.getBlock().getLocation();
                    for(int i=0;i<a.anchor.length;i++){
                        if(a.anchor[i]!=null&&a.anchor[i].getWorld().equals(a.world)&&a.anchor[i].distanceSquared(bl)<=9.0){
                            String dk=tKey(a,i);bedDefenseCount.put(dk,bedDefenseCount.getOrDefault(dk,0)+1);
                        }
                    }
                }
            }
        }catch(IOException ex){a.placed.remove(cell);e.setCancelled(true);msg(e.getPlayer(),"Colocacion bloqueada: error de journal");}
    }
    @EventHandler(ignoreCancelled=true) public void defensePressure(BlockDamageEvent e){
        Arena a=arena(e.getPlayer());if(a==null||!live(e.getPlayer(),a)||!e.getBlock().getWorld().equals(a.world))return;
        int team=a.match.member(e.getPlayer().getUniqueId()).team;
        for(int i=0;i<a.anchor.length;i++)if(i!=team&&a.anchor[i]!=null&&e.getBlock().getLocation().distanceSquared(a.anchor[i])<=25){
            pressDefense(a,i);
            // Idea 2: Siege Pulse (always active in CLASSIC, 2.5s cooldown per team)
            if(a.mode==Match.Mode.CLASSIC&&a.anchorAt(e.getBlock())==i&&siegePulse.allow(tKey(a,i),System.currentTimeMillis())){
                Sound beat=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");
                for(Match.Member dm:a.match.members()){
                    if(dm.team!=i||!dm.active())continue;
                    Player dp=Bukkit.getPlayer(dm.id);
                    if(dp==null||!dp.isOnline())continue;
                    if(beat!=null)dp.playSound(dp.getLocation(),beat,0.9f,0.75f);
                    MatchFeedback.action(dp,ChatColor.RED+"\u2665 \u00a1Est\u00e1n picando tu cama!");
                }
            }
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void blockBreak(BlockBreakEvent e){
        Arena a=worlds.get(e.getBlock().getWorld());
        if(a==null){
            if(isStandaloneLobby()&&!Bukkit.getWorlds().isEmpty()&&e.getBlock().getWorld()==Bukkit.getWorlds().get(0)&&!studioProRegistry.isEditing(e.getPlayer().getUniqueId())&&e.getPlayer().getGameMode()!=GameMode.CREATIVE)e.setCancelled(true);
            return;
        }
        boolean isEdit=editor(e.getPlayer(),a)||studioProRegistry.isEditing(e.getPlayer().getUniqueId())||mapEditor.isEditing(e.getPlayer().getUniqueId());
        if(mapEditor.isEditing(e.getPlayer().getUniqueId())){
            MapEditorSession.Session ms=mapEditor.get(e.getPlayer().getUniqueId());
            if(ms!=null&&ms.markersVisible){e.setCancelled(true);return;}
            if(ms!=null){
                Block ob=e.getBlock();
                String oMat=ob.getType().name();
                byte oLeg=0;String oBd=null;
                try{oLeg=ob.getData();}catch(Throwable ignored){}
                try{Object bd=ob.getClass().getMethod("getBlockData").invoke(ob);if(bd!=null)oBd=(String)bd.getClass().getMethod("getAsString").invoke(bd);}catch(Throwable ignored){}
                mapEditor.recordBlockChange(e.getPlayer().getUniqueId(),new MapEditorSession.BlockDelta(ob.getX(),ob.getY(),ob.getZ(),oMat,oBd,oLeg,"AIR",null,(byte)0),"Romper bloque ("+oMat+")");
                refreshEditorSlot5(e.getPlayer(),ms);
            }
            return;
        }
        if(io.recodex.bedwars.platform.shop.ClassicMechanics.isPrelobbyProtected(a.match.state().name(),introActivePlayers.contains(e.getPlayer().getUniqueId()),isEdit)){e.setCancelled(true);return;}
        if(editor(e.getPlayer(),a))return;
        e.setCancelled(true);Player p=e.getPlayer();if(!live(p,a))return;
        if(a.geometry!=null&&a.match.fracture()!=null){int socket=a.geometry.socket(new Arena.Cell(e.getBlock()));if(socket>=0){attackCore(p,a,socket);return;}}
        int t=a.anchorAt(e.getBlock());if(t>=0){
            if(a.mode==Match.Mode.BLITZ){
                Match.Member bm=a.match.member(p.getUniqueId());
                if(bm!=null&&bm.team!=t&&a.match.team(t).anchor()){
                    long nowMs=System.currentTimeMillis();
                    int dmg=1;
                    if(Blitz2Rules.phaseAt(a.match.seconds())==Blitz2Rules.Phase.CAZA&&a.anchor[t]!=null&&a.world!=null){
                        boolean defended=false;
                        for(Match.Member dm:a.match.members()){
                            if(dm.team==t&&dm.alive()){
                                Player dp=Bukkit.getPlayer(dm.id);
                                if(dp!=null&&dp.isOnline()&&dp.getWorld()==a.world&&dp.getLocation().distanceSquared(a.anchor[t])<=64.0){defended=true;break;}
                            }
                        }
                        if(!defended)dmg=2;
                    }
                    int rem=blitz2Rules.hitBed(t,nowMs,dmg);
                    if(rem<0){
                        long cdMs=blitz2Rules.remainingCooldownMs(t,nowMs);
                        actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.bedCooldown(cdMs),ActionBarRouter.P2_ALERT,nowMs,1200L);
                        return;
                    }
                    int siegeBonus=blitzAbilityVote.applyGoldBonus(a.id,blitzMillionaire.claimSiegeBonus(t,rem,false,true)+blitzAbilityVote.bedChargeGoldBonus(a.id));
                    if(siegeBonus>0)a.match.grantBlitzGold(p.getUniqueId(),siegeBonus);
                    int hitBonus=blitz2Rules.claimFirstNexusHit()?Blitz2Rules.FIRST_BONUS_GOLD:0;
                    blitz2Rules.resetDebtFalls(p.getUniqueId());
                    String tNameB=ExperienceService.teamName(t);
                    if(rem>0){
                        a.match.rewardIncursion(p.getUniqueId(),Blitz2Rules.BED_HIT_REWARD_GOLD+hitBonus);
                        blitz2Rules.freezeDrain(p.getUniqueId(),nowMs,Blitz2Rules.BED_HIT_FREEZE_MS);
                        String charges=Blitz2Rules.formatNexusCharges(rem);
                        if(hitBonus>0)p.sendMessage(BlitzMessages.FIRST_BED_HIT);
                        actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.bedHitAttacker(tNameB,charges,hitBonus),ActionBarRouter.P1_CRITICAL,nowMs,2000L);
                        signal(a,"blitz-event",75,ChatColor.YELLOW+"Cama "+tNameB+" "+charges,((double)rem)/Blitz2Rules.BED_MAX_CHARGES,4000L);
                        Sound hitSnd=resolveSound("BLOCK_NOTE_BLOCK_PLING","NOTE_PLING");
                        if(hitSnd!=null)p.playSound(p.getLocation(),hitSnd,0.9f,rem==1?0.75f:1.25f);
                        for(Match.Member dm:a.match.members())if(dm.team==t&&dm.alive()){
                            Player dp=Bukkit.getPlayer(dm.id);
                            if(dp!=null&&dp.isOnline())actionBarRouter.pushAlert(dm.id,BlitzMessages.bedHitDefender(charges),ActionBarRouter.P1_CRITICAL,nowMs,2200L);
                        }
                        try{
                            if(a.world!=null&&a.anchor[t]!=null){
                                a.world.playEffect(a.anchor[t].clone().add(0,1.0,0),rem==1?studioEffect("FLAME",Effect.MOBSPAWNER_FLAMES):studioEffect("HAPPY_VILLAGER",Effect.MOBSPAWNER_FLAMES),0);
                                final ArmorStand pulse=(ArmorStand)a.world.spawnEntity(a.anchor[t].clone().add(0.5,1.25,0.5),EntityType.ARMOR_STAND);
                                pulse.setVisible(false);pulse.setGravity(false);pulse.setSmall(true);pulse.setCustomNameVisible(true);
                                pulse.setCustomName(charges);
                                getServer().getScheduler().runTaskLater(this,()->{if(pulse.isValid())pulse.remove();},50L);
                            }
                        }catch(Throwable ignored){}
                        if(a.usesBeds()&&a.beds[t]!=null)a.beds[t].restore();
                        return;
                    }
                    int grandHeist=blitzMillionaire.resolveBedDestroyedWhileRespawning(t,a.match.seconds());
                    if(grandHeist>0)a.match.grantBlitzGold(p.getUniqueId(),grandHeist);
                    a.match.rewardIncursion(p.getUniqueId(),Blitz2Rules.BED_DESTROY_REWARD_GOLD+hitBonus);
                    if(a.usesBeds()&&a.beds[t]!=null)a.beds[t].remove();
                    e.getBlock().setType(Material.AIR,false);
                    if(a.anchor[t]!=null)a.anchor[t].getBlock().setType(Material.AIR,false);
                    Sound exSnd=resolveSound("ENTITY_LIGHTNING_BOLT_THUNDER","AMBIENCE_THUNDER");
                    if(exSnd!=null&&a.world!=null&&a.anchor[t]!=null)a.world.playSound(a.anchor[t],exSnd,1.0f,0.9f);
                    try{if(a.world!=null)a.world.playEffect(e.getBlock().getLocation().add(0.5,0.8,0.5),studioEffect("EXPLOSION_LARGE",Effect.MOBSPAWNER_FLAMES),0);}catch(Throwable ignored){}
                    broadcastRaw(a,BlitzMessages.bedDestroyed(teamColorCode(t)+tNameB,p.getName()));
                    signal(a,"blitz-event",90,ChatColor.RED+""+ChatColor.BOLD+"\u2715 CAMA DESTRUIDA \u2022 "+tNameB,1.0,4000L);
                }
            }
            boolean bedMode=a.usesBeds()||a.mode==Match.Mode.CLASSIC||(a.mode==Match.Mode.FRACTURE&&a.beds!=null&&a.beds.length>0);String tName=ExperienceService.teamName(t);if(a.match.destroy(p.getUniqueId(),t)){statsRepo.recordBedBreak(p.getUniqueId());if(a.match.state()==Match.State.LIVE){long bNow=System.currentTimeMillis();String cMsg=nemesisFeed.checkClutchBedBreak(a.id,p.getName(),tName,p.getHealth(),bNow);if(cMsg!=null){broadcastRaw(a,cMsg);playCue(p,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);}if(a.mode==Match.Mode.BLITZ){String comMsg=nemesisFeed.consumeBankruptcyComeback(a.id,p.getUniqueId(),p.getName(),tName,bNow);if(comMsg!=null)broadcastRaw(a,comMsg);}for(Match.Member tmB:a.match.members()){if(tmB.team!=t)continue;Player vp=Bukkit.getPlayer(tmB.id);if(vp==null)continue;NemesisAndEpicFeed.KillOrBedOutcome bOut=nemesisFeed.recordHostileAction(a.id,p.getUniqueId(),p.getName(),tmB.id,vp.getName());if(bOut.rivalryCreated&&bOut.victimNotice!=null){vp.sendMessage(bOut.victimNotice);Sound rv=resolveSound("BLOCK_NOTE_BLOCK_BASS","NOTE_BASS");if(rv!=null)vp.playSound(vp.getLocation(),rv,0.8f,0.75f);}if(bOut.revengeCompleted&&bOut.roomBroadcast!=null){broadcastRaw(a,bOut.roomBroadcast);if(!a.match.test()&&economyManager!=null&&bOut.coinBonus>0L){economyManager.give(p.getUniqueId(),bOut.coinBonus);msg(p,"\u00a76+"+bOut.coinBonus+" monedas \u00a77(Venganza)");}Sound bell=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");if(bell!=null)p.playSound(p.getLocation(),bell,1.0f,1.4f);}break;}}if(!a.match.test()&&economyManager!=null){long bc=getConfig().getLong("economy.rewards.bed-break",40L);economyManager.give(p.getUniqueId(),bc);msg(p,"\u00a76+"+bc+" monedas \u00a77(Cama destruida)");}if(!a.match.test()&&legendTop!=null)legendTop.recordStat(p.getUniqueId(),p.getName(),LegendBalloonsTop.Metric.BEDS,1);if(cosmeticsManager!=null&&a.anchor[t]!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)&&getConfig().getBoolean("cosmetics.bed-break-effects",true))cosmeticsManager.playBedBreakEffect(p.getUniqueId(),a.anchor[t],t);if(cosmeticsManager!=null&&getConfig().getBoolean("features.cosmetics-enabled",true)&&getConfig().getBoolean("cosmetics.war-cries",true))cosmeticsManager.playWarCry(p.getUniqueId(),p);removeTeamIslandBalloon(a,t);removeBedHolo(a,t);if(a.usesBeds()&&a.beds[t]!=null)a.beds[t].remove();if(bedMode&&a.mode==Match.Mode.CLASSIC)spawnBedMemorial(a,t,p.getName());awardsTracker.recordBed(p.getUniqueId());for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null){playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.BED_DESTROYED);if(bedMode&&m.team==t){MatchFeedback.title(pl,ChatColor.RED+"\u00a1Cama destruida!",ChatColor.GRAY+"Ya no reaparecer\u00e1s");pl.sendMessage(epicMessages.bedDestroyedOwn());if(a.mode==Match.Mode.BLITZ&&getConfig().getBoolean("modes.blitz.last-breath.enabled",true)&&blitzState.lastBreath.triggerOnce(a.id,t,System.currentTimeMillis(),getConfig().getLong("modes.blitz.last-breath.last-breath-seconds",6L)*1000L)){int lbTicks=(int)(getConfig().getLong("modes.blitz.last-breath.last-breath-seconds",6L)*20L);PotionEffectType spd=effectType("SPEED","SPEED");if(spd!=null)pl.addPotionEffect(new PotionEffect(spd,lbTicks,0));PotionEffectType abs=effectType("ABSORPTION","ABSORPTION");if(abs!=null)pl.addPotionEffect(new PotionEffect(abs,lbTicks,0));MatchFeedback.action(pl,io.recodex.bedwars.platform.blitz.BlitzMechanics.LastBreathPolicy.ACTION_BAR);}}}}if(bedMode)signal(a,"event",80,"\u00a7c\u00a7l\u2715 CAMA DESTRUIDA \u00a78| \u00a7f"+tName,1.0,4000L);broadcastRaw(a,bedMode?epicMessages.bedDestroyed(teamColorCode(t)+tName,p.getName()):"Nexo de "+tName+" destruido por "+p.getName());notifyHud(a,-1,"bed",io.recodex.bedwars.platform.hud.NotificationQueue.Priority.ALERT,(bedMode?"Cama ":"Nexo ")+tName+" destruida",4000);}else if(a.mode==Match.Mode.BLITZ){long nw=System.currentTimeMillis();if(nw>=blitzNexusWarnUntil.getOrDefault(p.getUniqueId(),0L)){blitzNexusWarnUntil.put(p.getUniqueId(),nw+2000L);actionBarRouter.pushAlert(p.getUniqueId(),BlitzMessages.BED_PROTECTED,ActionBarRouter.P2_ALERT,nw,1600L);}}else msg(p,bedMode?"No puedes romper tu propia cama o ya cay\u00f3":"Nexo propio, inactivo o ya destruido");return;}
        if(a.mode==Match.Mode.CLASSIC&&trapWebCells.contains(new Arena.Cell(e.getBlock()))){
            e.getBlock().setType(Material.AIR,false);
            trapWebCells.remove(new Arena.Cell(e.getBlock()));
            return;
        }
        if(a.mode==Match.Mode.CLASSIC&&isBoundChestBlock(a,e.getBlock())){msg(p,ChatColor.RED+"Este cofre est\u00e1 protegido.");return;}
        if(a.mode==Match.Mode.CLASSIC&&trapWebCells.contains(new Arena.Cell(e.getBlock()))){
            e.getBlock().setType(Material.AIR,false);
            trapWebCells.remove(new Arena.Cell(e.getBlock()));
            return;
        }
        if(a.mode==Match.Mode.CLASSIC&&isBoundChestBlock(a,e.getBlock())){msg(p,ChatColor.RED+"Este cofre est\u00e1 protegido.");return;}
        Arena.Cell cell=new Arena.Cell(e.getBlock());
        if(a.placed.contains(cell)&&(buildMaterial(e.getBlock().getType())||a.temporary.containsKey(cell))){
            Match.Member breaker=a.match.member(p.getUniqueId());
            if(breaker!=null){
                for(int i=0;i<a.anchor.length;i++){
                    if(i!=breaker.team&&a.anchor[i]!=null&&e.getBlock().getLocation().distanceSquared(a.anchor[i])<=25){
                        pressDefense(a,i);
                    }
                }
            }
            ItemStack dropStack=null;
            if(a.mode==Match.Mode.CLASSIC){
                Collection<ItemStack> drops=e.getBlock().getDrops();
                if(drops!=null&&!drops.isEmpty())dropStack=drops.iterator().next().clone();
                if(dropStack==null)dropStack=new ItemStack(e.getBlock().getType(),1);
            }
            e.getBlock().setType(Material.AIR,false);a.temporary.remove(cell);a.placed.remove(cell);
            if(dropStack!=null&&dropStack.getType()!=Material.AIR){
                e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(0.5,0.5,0.5),dropStack);
            }
            if(a.mode==Match.Mode.CLASSIC){
                Location bl=e.getBlock().getLocation();
                for(int i=0;i<a.anchor.length;i++){
                    if(a.anchor[i]!=null&&a.anchor[i].getWorld().equals(a.world)&&a.anchor[i].distanceSquared(bl)<=9.0){
                        String dk=tKey(a,i);int cur=bedDefenseCount.getOrDefault(dk,0);if(cur>0)bedDefenseCount.put(dk,cur-1);
                    }
                }
            }
        }
    }
    @EventHandler(ignoreCancelled=true) public void explode(EntityExplodeEvent e){
        Arena a=worlds.get(e.getLocation().getWorld());if(a==null)return;
        e.setCancelled(true);
        if(Blitz2Rules.supportsTntAndFireball(a.mode)&&e.getEntity() instanceof TNTPrimed){
            TNTPrimed tnt=(TNTPrimed)e.getEntity();
            Player src=null;
            try{Object o=tnt.getClass().getMethod("getSource").invoke(tnt);if(o instanceof Player)src=(Player)o;}catch(Throwable ignored){}
            customBlast(a,e.getLocation(),src,false);
            Set<Entity> ents=arenaUtilities.get(a);if(ents!=null)ents.remove(tnt);
        }
    }
    @EventHandler(ignoreCancelled=true) public void blockExplode(BlockExplodeEvent e){if(worlds.containsKey(e.getBlock().getWorld()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void flow(BlockFromToEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void burn(BlockBurnEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void ignite(BlockIgniteEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void physics(BlockPhysicsEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void piston(BlockPistonExtendEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a==null)return;if(a.published){e.setCancelled(true);return;}for(Block moved:e.getBlocks())if(isInsideGeneratorNoBuild(a,moved.getRelative(e.getDirection()))){e.setCancelled(true);return;}}
    @EventHandler(ignoreCancelled=true) public void piston(BlockPistonRetractEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a==null)return;if(a.published){e.setCancelled(true);return;}for(Block moved:e.getBlocks())if(isInsideGeneratorNoBuild(a,moved.getRelative(e.getDirection()))){e.setCancelled(true);return;}}
    @EventHandler(ignoreCancelled=true) public void mob(CreatureSpawnEvent e){if(spawningPluginEntity)return;Arena a=worlds.get(e.getLocation().getWorld());if(a!=null&&a.published&&!incursions.permitSpawn(e))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void bucket(PlayerBucketEmptyEvent e){
        Arena a=worlds.get(e.getPlayer().getWorld());if(a==null||editor(e.getPlayer(),a))return;
        Block target=e.getBlockClicked().getRelative(e.getBlockFace());
        if(live(e.getPlayer(),a)&&isInsideGeneratorNoBuild(a,target)){e.setCancelled(true);warnGeneratorNoBuild(e.getPlayer());return;}
        if(a.mode==Match.Mode.CLASSIC&&live(e.getPlayer(),a)&&e.getBucket()==Material.WATER_BUCKET){
            if(a.inside(target.getLocation())&&target.getType()==Material.AIR){
                Arena.Cell cell=new Arena.Cell(target);
                if(!a.bedSpace(cell)&&a.placed.size()<maxPlaced&&a.placed.add(cell)){
                    try{Journal.record(a,cell);return;}catch(IOException ex){a.placed.remove(cell);}
                }
            }
        }
        e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void bucket(PlayerBucketFillEvent e){Arena a=worlds.get(e.getPlayer().getWorld());if(a!=null&&!editor(e.getPlayer(),a))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void blockEntity(EntityChangeBlockEvent e){Arena a=worlds.get(e.getBlock().getWorld());if((a!=null&&a.published)||incursions.owns(e.getEntity()))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void npcCombust(EntityCombustEvent e){
        if(arenaNpcs.containsKey(e.getEntity().getUniqueId()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void incursionTarget(EntityTargetEvent e){
        if(arenaNpcs.containsKey(e.getEntity().getUniqueId())){e.setCancelled(true);return;}
        Integer at=allyTeam.get(e.getEntity().getUniqueId());
        if(at!=null&&e.getTarget() instanceof Player){
            Arena ar=worlds.get(e.getEntity().getWorld());
            Match.Member tm=ar==null?null:ar.match.member(e.getTarget().getUniqueId());
            if(tm!=null&&tm.team==at){e.setCancelled(true);return;}
        }
        if(incursions.hasMobs())incursions.target(e);
    }
    @EventHandler(priority=EventPriority.HIGHEST) public void incursionDeath(EntityDeathEvent e){
        if(incursions.hasMobs())incursions.death(e);
    }
    @EventHandler public void incursionSignal(IncursionPhaseEvent e){
        Arena a=arenas.get(e.arenaId());
        if(a==null)return;
        if(e.phase()!=Incursion.Phase.FINISHED&&a.match.state()!=Match.State.LIVE)return;
        io.recodex.bedwars.platform.hud.BossBarArbiter bar=experience.arbiterFor(e.arenaId());
        switch(e.phase()){
            case WARNING:
                signal(a,"incursion",70,"Incursion inminente",1.0,8000);
                for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null)playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.COUNTDOWN_TICK);}
                broadcast(a,"Incursion inminente en zona neutral.");
                break;
            case ACTIVE:
                signal(a,"incursion",70,"Incursion activa ("+e.entities()+")",1.0,0);
                for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null)playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.BED_BREACH);}
                broadcast(a,"Incursion activa: "+e.entities()+" criaturas.");
                break;
            case RETREAT:
                signal(a,"incursion",70,"Incursion en retirada",0.35,6000);
                for(Match.Member m:a.match.members()){Player pl=Bukkit.getPlayer(m.id);if(pl!=null)playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.DEFENSE_COMPLETE);}
                broadcast(a,"Incursion en retirada.");
                break;
            case FINISHED:
                bar.clear("incursion");
                break;
            default: break;
        }
        renderBossBar(a);
    }
    @EventHandler(ignoreCancelled=true) public void onLeavesDecay(org.bukkit.event.block.LeavesDecayEvent e){
        World w=e.getBlock().getWorld();
        if(w!=null&&(worlds.containsKey(w)||w.getName().toLowerCase(Locale.ROOT).startsWith("rx_")))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void blockFade(BlockFadeEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void blockForm(BlockFormEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void blockSpread(BlockSpreadEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setCancelled(true);}
    @EventHandler public void redstone(BlockRedstoneEvent e){Arena a=worlds.get(e.getBlock().getWorld());if(a!=null&&a.published)e.setNewCurrent(e.getOldCurrent());}
    @EventHandler(ignoreCancelled=true) public void food(FoodLevelChangeEvent e){if(e.getEntity() instanceof Player&&(arena((Player)e.getEntity())!=null||mapEditor.isEditing(e.getEntity().getUniqueId())))e.setCancelled(true);}
    @EventHandler(ignoreCancelled=true) public void drop(PlayerDropItemEvent e){
        Player p=e.getPlayer();
        if(mapEditor.isEditing(p.getUniqueId())){e.setCancelled(true);return;}
        if(p.getWorld()!=null&&isAuthOrHubWorld(p.getWorld().getName())){
            e.setCancelled(true);
            return;
        }
        Arena a=arena(p);
        boolean isStudio=studioProRegistry.isEditing(p.getUniqueId());
        if(!ZentexIsolation.shouldHandlePlayerEvent(isStandaloneLobby(),a!=null,isBedWarsWorld(p.getWorld()),isStudio))return;
        ItemStack dropped=e.getItemDrop().getItemStack();
        boolean isLobby=isLobbyItem(dropped);
        boolean isSpec=a!=null&&p.getGameMode()==GameMode.SPECTATOR;
        boolean inLive=a!=null&&live(p,a);
        boolean baseSword=dropped!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.isSwordMaterial(dropped.getType().name());
        if(isTacticalItem(dropped)){
            e.setCancelled(true);
            actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.YELLOW+"\u26a0 No puedes soltar herramientas t\u00e1cticas",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1500L);
            return;
        }
        if(!io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicDropPolicy.canDrop(inLive,isSpec,isStudio,isLobby,baseSword)){
            e.setCancelled(true);
            return;
        }
    }
    @EventHandler(ignoreCancelled=true) public void pickup(PlayerPickupItemEvent e){
        if(introActivePlayers.contains(e.getPlayer().getUniqueId())){e.setCancelled(true);return;}
        Arena a=worlds.get(e.getPlayer().getWorld());if(a==null)return;
        if(e.getItem().hasMetadata("emy_fracture_shard")){
            e.setCancelled(true);
            if(a.mode!=Match.Mode.FRACTURE||!live(e.getPlayer(),a))return;
            e.getItem().remove();
            FractureEvents.ShardReward rw=FractureEvents.rollShardReward(fractureRng);
            if(rw==FractureEvents.ShardReward.EMERALD_1){
                if(a.physical())e.getPlayer().getInventory().addItem(new ItemStack(Material.EMERALD,1));
                else a.match.rewardIncursion(e.getPlayer().getUniqueId(),8);
            }else{
                if(a.physical())e.getPlayer().getInventory().addItem(new ItemStack(Material.GOLD_INGOT,2));
                else a.match.rewardIncursion(e.getPlayer().getUniqueId(),4);
            }
            Sound shSnd=resolveSound("BLOCK_AMETHYST_BLOCK_CHIME","ORB_PICKUP");
            if(shSnd!=null)try{e.getPlayer().playSound(e.getPlayer().getLocation(),shSnd,0.8f,1.4f);}catch(Throwable ignored){}
            actionBarRouter.pushAlert(e.getPlayer().getUniqueId(),rw.actionBar,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),2200L);
            MatchFeedback.action(e.getPlayer(),rw.actionBar);
            return;
        }
        boolean isVisual=e.getItem().hasMetadata("emy_visual")||e.getItem().getPickupDelay()>=1000;
        if(!Blitz2Rules.allowPickupInMode(a.mode,a.economy!=null,isVisual)){if(arena(e.getPlayer())!=null)e.setCancelled(true);return;}
        if(!io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicPickupPolicy.canPickup(arena(e.getPlayer())==a,live(e.getPlayer(),a),true)){e.setCancelled(true);return;}
        if(a.mode==Match.Mode.CLASSIC){
            ItemStack st=e.getItem().getItemStack();
            String pop=io.recodex.bedwars.platform.shop.AlmaEmy.lootPopText(st.getType().name(),st.getAmount());
            if(!pop.isEmpty())MatchFeedback.action(e.getPlayer(),pop);
            if(st.getType()==Material.DIAMOND||st.getType()==Material.EMERALD){
                Sound chime=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                if(chime!=null)e.getPlayer().playSound(e.getPlayer().getLocation(),chime,0.6f,1.5f);
            }
        }
    }
    @EventHandler(ignoreCancelled=true) public void mergeCurrency(ItemMergeEvent e){
        Arena a=worlds.get(e.getEntity().getWorld());
        if(a!=null&&a.economy!=null&&(a.economy.owns(e.getEntity())||a.economy.owns(e.getTarget())))e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true) public void hopperCurrency(InventoryPickupItemEvent e){
        Arena a=worlds.get(e.getItem().getWorld());
        if(a!=null&&a.economy!=null&&a.economy.owns(e.getItem()))e.setCancelled(true);
    }
    private void startRecallTask(){
        if(recallTask!=null)return;
        recallTask=getServer().getScheduler().runTaskTimer(this,()->{
            Iterator<Map.Entry<UUID,io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel>> it=recalls.entrySet().iterator();
            long nowMs=System.currentTimeMillis();
            while(it.hasNext()){
                Map.Entry<UUID,io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel> en=it.next();
                Player pl=Bukkit.getPlayer(en.getKey());
                Arena ar=pl==null?null:arena(pl);
                if(pl==null||ar==null||!live(pl,ar)||!ar.match.team(ar.match.member(en.getKey()).team).anchor()){
                    it.remove();continue;
                }
                Location l=pl.getLocation();
                io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel.Status st=en.getValue().check(nowMs,l.getX(),l.getY(),l.getZ(),false);
                if(st==io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel.Status.CANCELLED_MOVE){
                    MatchFeedback.action(pl,ChatColor.RED+"\u2717 Regreso cancelado (te moviste)");
                    it.remove();
                }else if(st==io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel.Status.COMPLETE){
                    Match.Member m=ar.match.member(en.getKey());
                    teleport(pl,spawnAt(ar,m));
                    playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
                    MatchFeedback.action(pl,ChatColor.GREEN+"\u2713 De vuelta en tu base");
                    it.remove();
                }else{
                    int remSec=Math.max(1,(int)Math.ceil((io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel.DURATION_MS-(nowMs-en.getValue().startMs))/1000.0));
                    MatchFeedback.action(pl,ChatColor.AQUA+"\u23f3 Regresando en "+remSec+"s... (no te muevas)");
                    try{pl.getWorld().playEffect(pl.getLocation().add(0,0.8,0),Effect.ENDER_SIGNAL,0);}catch(Throwable ignored){}
                }
            }
            if(recalls.isEmpty()&&recallTask!=null){recallTask.cancel();recallTask=null;}
        },4L,4L);
    }
    private boolean isClutchPad(ItemStack it){return it!=null&&it.getType()==Material.GLASS&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Emergencia");}
    private boolean isRecallItem(ItemStack it){return it!=null&&it.getType()==Material.FEATHER&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Regreso");}
    @EventHandler public void interact(PlayerInteractEvent e){
        Player p=e.getPlayer();
        if(handleMapEditorInteract(e))return;
        if(handleStudioInteract(e))return;
        if(handleSpectatorInteract(e))return;
        Arena a=worlds.get(p.getWorld());
        if((e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)){
            ItemStack hand=p.getItemInHand();
            if(hand!=null&&hand.getType()==Material.BOOK&&hand.hasItemMeta()&&hand.getItemMeta().hasDisplayName()&&hand.getItemMeta().getDisplayName().contains("Mazo de Cartas")){
                e.setCancelled(true);openRiftDeckGui(p);return;
            }
            if(isLobbyItem(hand)){
                String name=hand.getItemMeta().getDisplayName();
                if(a!=null&&(a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)){
                    e.setCancelled(true);
                    e.setUseInteractedBlock(Event.Result.DENY);
                    e.setUseItemInHand(Event.Result.DENY);
                    if(name.contains("Salir")){leave(p);return;}
                    if(name.contains("Equipo")){openTeamsMenu(p,a);return;}
                    if(name.contains("Votar Habilidad")){openBlitzAbilityVoteGui(p,a);return;}
                    if(name.contains("Votaciones")){openVotesMenu(p,a);return;}
                    if(isDebug())getLogger().info("[EMY-BED] Prelobby item click: "+name+" action="+e.getAction()+" arena="+a.id);
                    return;
                }
                if(a==null){
                    e.setCancelled(true);
                    if(name.contains("Jugar"))openMenu(p,Menu.Kind.MODES,null);
                    else if(name.contains("Arenas"))openMenu(p,Menu.Kind.ARENAS,null);
                    else if(name.contains("Preferencias"))openMenu(p,Menu.Kind.PREFS,null);
                    return;
                }
            }
        }
        if(a==null||editor(p,a))return;
        if(a.mode==Match.Mode.BLITZ&&a.match.state()==Match.State.LIVE&&live(p,a)
                &&(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)){
            ItemStack h=p.getItemInHand();
            if(h!=null&&h.hasItemMeta()&&h.getItemMeta().hasDisplayName()&&h.getItemMeta().getDisplayName().contains("Tienda Express")){
                consumeOneInHand(p,h);
                openBlitzShopMenu(p,a,0);
                e.setCancelled(true);return;
            }
        }
        if(e.getAction()==Action.PHYSICAL){
            if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&hasThematicPrelobby(a)&&e.getClickedBlock()!=null){
                String pn=e.getClickedBlock().getType().name();
                if(pn.equals("LIGHT_WEIGHTED_PRESSURE_PLATE")||pn.equals("GOLD_PLATE")){
                    long nw=System.currentTimeMillis();
                    if("blitz_citadel_8t".equalsIgnoreCase(a.id)){
                        String msgP=vaultRules.finishParkour(p.getUniqueId(),p.getName(),nw);
                        if(msgP!=null){
                            broadcastRaw(a,msgP);
                            Sound snd=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                            if(snd!=null)p.playSound(p.getLocation(),snd,0.9f,1.3f);
                            CosmeticsManager.spawnParticle(p.getLocation().add(0,1.0,0),"FIREWORKS_SPARK","END_ROD",10,0.4);
                        }
                    }else if(nw>=parkourCooldownMs.getOrDefault(p.getUniqueId(),0L)){
                        parkourCooldownMs.put(p.getUniqueId(),nw+4000L);
                        Sound snd=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
                        if(snd!=null)p.playSound(p.getLocation(),snd,0.9f,1.3f);
                        actionBarRouter.pushAlert(p.getUniqueId(),"\u00a7a\u2726 \u00a1Completaste el Mini-Parkour del Observatorio!",ActionBarRouter.P2_ALERT,nw,2600L);
                    }
                }else if(pn.equals("STONE_PRESSURE_PLATE")||pn.equals("STONE_PLATE")){
                    vaultRules.startParkour(p.getUniqueId(),System.currentTimeMillis());
                    actionBarRouter.pushAlert(p.getUniqueId(),"\u00a7e\u2726 Parkour iniciado \u00b7 \u00a77Sube al Balc\u00f3n Dorado",ActionBarRouter.P3_INFO,System.currentTimeMillis(),1800L);
                }else if(pn.equals("HEAVY_WEIGHTED_PRESSURE_PLATE")||pn.equals("IRON_PLATE")){
                    fallImmuneUntil.put(p.getUniqueId(),System.currentTimeMillis()+3000L);
                    p.setVelocity(new org.bukkit.util.Vector(0,0.95,0));
                    Sound sl=resolveSound("ENTITY_FIREWORK_ROCKET_LAUNCH","FIREWORK_LAUNCH");
                    if(sl!=null)p.playSound(p.getLocation(),sl,0.75f,1.25f);
                    actionBarRouter.pushAlert(p.getUniqueId(),"\u00a76\u25b2 Impulsor de Espejismo",ActionBarRouter.P3_INFO,System.currentTimeMillis(),1400L);
                }
            }
            e.setCancelled(true);return;
        }
        if(e.isCancelled()&&e.getAction()!=Action.RIGHT_CLICK_AIR)return;
        if(live(p,a)&&a.match.fracture()!=null){
            if((e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)&&isDraftToken(p.getItemInHand())){
                e.setCancelled(true);PowerDraft.Offer o=a.match.fracture().offer(p.getUniqueId(),a.match.seconds());if(o==null)msg(p,"No hay carta pendiente");else openDraft(p,a,o);return;
            }
            if((e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)&&p.getItemInHand()!=null&&p.getItemInHand().getType()==Material.PAPER&&p.getItemInHand().hasItemMeta()&&p.getItemInHand().getItemMeta().hasDisplayName()){
                FractureCards.Card fc=FractureCards.Card.fromDisplayName(p.getItemInHand().getItemMeta().getDisplayName());
                if(fc!=null){
                    e.setCancelled(true);
                    useFractureCard(p,a,fc,p.getItemInHand());
                    return;
                }
            }
            if(e.getClickedBlock()!=null&&a.geometry!=null){int socket=a.geometry.socket(new Arena.Cell(e.getClickedBlock()));if(socket>=0){
                e.setCancelled(true);if(e.getAction()==Action.LEFT_CLICK_BLOCK)attackCore(p,a,socket);
                else if(e.getAction()==Action.RIGHT_CLICK_BLOCK&&p.isSneaking())interactCore(p,a,socket);return;
            }}
        }
        if(live(p,a)&&(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)&&isPhase(p.getItemInHand())){
            e.setCancelled(true);phaseBridge(p,a);return;
        }
        if(live(p,a)&&Blitz2Rules.supportsTntAndFireball(a.mode)&&(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)&&e.getItem()!=null){
            Material it=e.getItem().getType();
            if(it.name().equals("FIRE_CHARGE")||it.name().equals("FIREBALL")){
                e.setCancelled(true);
                long nowMs=System.currentTimeMillis();
                long lastMs=fireballCooldownMs.getOrDefault(p.getUniqueId(),0L);
                if(nowMs-lastMs<600L){
                    long remMs=600L-(nowMs-lastMs);
                    MatchFeedback.action(p,ChatColor.RED+"\u23f1 Fireball "+io.recodex.bedwars.platform.shop.ShopCatalog.progressBar((int)(600L-remMs),600,6));
                    return;
                }
                fireballCooldownMs.put(p.getUniqueId(),nowMs);
                ItemStack h=p.getItemInHand();
                if(h.getAmount()<=1)p.setItemInHand(null);
                else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                spawningPluginEntity=true;
                try{
                    Fireball fb=p.launchProjectile(Fireball.class);
                    fb.setIsIncendiary(false);
                    fb.setYield(0f);
                    fb.setVelocity(p.getLocation().getDirection().normalize().multiply(1.45));
                    a.projectiles.put(fb,ticks+6);
                }finally{spawningPluginEntity=false;}
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
                return;
            }
            if(it==Material.COMPASS){
                e.setCancelled(true);
                int myTeam=a.match.member(p.getUniqueId()).team;
                if(a.mode==Match.Mode.CLASSIC){
                    if(a.match.team(myTeam).anchor()){
                        actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.YELLOW+"\u26a0 Disponible cuando pierdas tu cama",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),2000L);
                        return;
                    }
                    openTrackerMenu(p,a);
                    return;
                }
                Player best=null;double bestDist=Double.MAX_VALUE;
                for(Match.Member mm:a.match.members()){
                    if(mm.team==myTeam||!mm.active())continue;
                    Player en=Bukkit.getPlayer(mm.id);
                    if(en==null||!en.getWorld().equals(a.world))continue;
                    double d=en.getLocation().distanceSquared(p.getLocation());
                    if(d<bestDist){bestDist=d;best=en;}
                }
                if(best!=null){p.setCompassTarget(best.getLocation());MatchFeedback.action(p,ChatColor.AQUA+"\u27a4 "+best.getName()+" \u00b7 "+(int)Math.sqrt(bestDist)+"m");}
                else MatchFeedback.action(p,ChatColor.GRAY+"Sin enemigos rastreables");
                return;
            }
            // All 7 CLASSIC tactical tools enabled by default (no vote gate required).
            if(isClutchPad(e.getItem())){
                e.setCancelled(true);
                ItemStack h=p.getItemInHand();
                if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                triggerClutchPad(p,a);
                return;
            }
            if(isRecallItem(e.getItem())){
                e.setCancelled(true);
                long nowMs=System.currentTimeMillis();
                long cdEnd=recallCooldownMs.getOrDefault(p.getUniqueId(),0L);
                if(nowMs<cdEnd){
                    MatchFeedback.action(p,ChatColor.RED+"Recall en recarga: "+ChatColor.YELLOW+((cdEnd-nowMs+999)/1000)+"s");return;
                }
                if(!a.match.team(a.match.member(p.getUniqueId()).team).anchor()){
                    MatchFeedback.action(p,ChatColor.RED+"\u2717 Tu cama ya cay\u00f3");return;
                }
                if(a.relay!=null&&p.getLocation().getY()<a.relay.getY()-18){
                    MatchFeedback.action(p,ChatColor.RED+"\u2717 No puedes usar Recall cayendo al vac\u00edo");return;
                }
                ItemStack h=p.getItemInHand();
                if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                recallCooldownMs.put(p.getUniqueId(),nowMs+io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel.COOLDOWN_MS);
                Location l=p.getLocation();
                recalls.put(p.getUniqueId(),new io.recodex.bedwars.platform.shop.ClassicMechanics.RecallChannel(l.getX(),l.getY(),l.getZ(),nowMs));
                MatchFeedback.action(p,yamlText("messages.yml","actionbars.recall-start",ChatColor.AQUA+"Mantente quieto (5 s) para volver a la base."));
                startRecallTask();
                return;
            }
            if(isPopupTower(e.getItem())){
                e.setCancelled(true);
                ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                deployCompactTower(p,a);
                MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Desplegando Torre Compacta");
                return;
            }
            if(isBedBugBall(e.getItem())){
                e.setCancelled(true);
                int team=a.match.member(p.getUniqueId()).team;
                int cur=0;for(Map.Entry<UUID,Integer> en:allyTeam.entrySet())if(en.getValue()!=null&&en.getValue()==team){org.bukkit.entity.Entity ent=resolveEntity(a,en.getKey());if(ent instanceof org.bukkit.entity.Silverfish&&ent.isValid())cur++;}
                if(!io.recodex.bedwars.platform.shop.AlmaEmy.canSpawnForTeam(cur,io.recodex.bedwars.platform.shop.AlmaEmy.MAX_SILVERFISH_PER_TEAM)){
                    MatchFeedback.action(p,"\u00a7eL\u00edmite de Peces ("+cur+"/3).");return;
                }
                long sfNow=System.currentTimeMillis();
                if(!silverfishCooldowns.allow(p.getUniqueId(),sfNow)){
                    MatchFeedback.action(p,"\u00a7ePez recargando ("+silverfishCooldowns.remainingSec(p.getUniqueId(),sfNow)+"s)");return;
                }
                ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                spawnTeamAlly(p,a,EntityType.SILVERFISH,io.recodex.bedwars.platform.shop.AlmaEmy.MAX_SILVERFISH_PER_TEAM,io.recodex.bedwars.platform.shop.AlmaEmy.SILVERFISH_TTL_SEC,"Pez");
                return;
            }
            if(isGolemEgg(e.getItem())){
                e.setCancelled(true);
                int team=a.match.member(p.getUniqueId()).team;
                int cur=0;for(Map.Entry<UUID,Integer> en:allyTeam.entrySet())if(en.getValue()!=null&&en.getValue()==team){org.bukkit.entity.Entity ent=resolveEntity(a,en.getKey());if(ent instanceof org.bukkit.entity.IronGolem&&ent.isValid())cur++;}
                if(!io.recodex.bedwars.platform.shop.AlmaEmy.canSpawnForTeam(cur,io.recodex.bedwars.platform.shop.AlmaEmy.MAX_GOLEM_PER_TEAM)){
                    MatchFeedback.action(p,"\u00a7eEscuadr\u00f3n lleno (3/3 Golems). Espera a que caiga uno.");return;
                }
                long gNow=System.currentTimeMillis();
                if(!golemCooldowns.allow(p.getUniqueId(),gNow)){
                    MatchFeedback.action(p,"\u00a7eGolem recargando ("+golemCooldowns.remainingSec(p.getUniqueId(),gNow)+"s)");return;
                }
                ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                spawnTeamAlly(p,a,EntityType.IRON_GOLEM,io.recodex.bedwars.platform.shop.AlmaEmy.MAX_GOLEM_PER_TEAM,io.recodex.bedwars.platform.shop.AlmaEmy.GOLEM_TTL_SEC,"Golem");
                return;
            }
            if(isTrapWeb(e.getItem())){
                e.setCancelled(true);
                int team=a.match.member(p.getUniqueId()).team;
                int cur=0;for(ActiveTrapWeb tw:activeTrapWebs)if(tw.arena==a&&tw.team==team)cur++;
                long now=System.currentTimeMillis();
                if(cur>=io.recodex.bedwars.platform.shop.ClassicMechanics.TrapWebTracker.MAX_ACTIVE_PER_TEAM){
                    MatchFeedback.action(p,"\u00a7eM\u00e1ximo de redes activas (4/4).");
                    return;
                }
                if(!trapWebTracker.recordThrow(p.getUniqueId(),cur,now)){
                    long rem=trapWebTracker.remainingCooldownSec(p.getUniqueId(),now);
                    MatchFeedback.action(p,"\u00a7eRed recargando ("+rem+"s)");
                    return;
                }
                ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                Snowball ball=p.launchProjectile(Snowball.class);
                trapWebProjectiles.put(ball.getUniqueId(),new int[]{team});
                trapWebArenas.put(ball.getUniqueId(),a);
                MatchFeedback.action(p,"\u00a7f\u2713 Red de Retenci\u00f3n lanzada");
                return;
            }
            if(isSlimePad(e.getItem())){
                e.setCancelled(true);
                Block target=e.getClickedBlock()!=null&&e.getAction()==Action.RIGHT_CLICK_BLOCK
                        ?e.getClickedBlock().getRelative(e.getBlockFace())
                        :p.getLocation().getBlock();
                if(tryPlaceSlimePad(p,a,target)){
                    ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                }
                return;
            }
            if(isBridgeAnchor(e.getItem())){
                e.setCancelled(true);
                int team=a.match.member(p.getUniqueId()).team;
                String k=tKey(a,team);
                int cur=teamBridgeAnchors.getOrDefault(k,0);
                if(cur>=io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker.MAX_BRIDGE_ANCHORS_PER_TEAM){
                    MatchFeedback.action(p,ChatColor.RED+"\u2717 L\u00edmite Ancla de Puente ("+cur+"/2)");return;
                }
                Block target=e.getClickedBlock()!=null&&e.getAction()==Action.RIGHT_CLICK_BLOCK
                        ?e.getClickedBlock().getRelative(e.getBlockFace())
                        :p.getLocation().clone().add(0,-1,0).getBlock();
                if(a.inside(target.getLocation())&&target.getType()==Material.AIR&&!a.bedSpace(new Arena.Cell(target))){
                    ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                    Arena.Cell cell=new Arena.Cell(target);
                    target.setType(Material.OBSIDIAN,false);
                    a.placed.add(cell);bridgeAnchors.add(cell);teamBridgeAnchors.put(k,cur+1);
                    getServer().getScheduler().runTaskLater(this,()->{
                        if(bridgeAnchors.remove(cell)){
                            if(a.world!=null&&cell.block(a.world).getType()==Material.OBSIDIAN)cell.block(a.world).setType(Material.AIR,false);
                            a.placed.remove(cell);
                            int n=teamBridgeAnchors.getOrDefault(k,1)-1;if(n<=0)teamBridgeAnchors.remove(k);else teamBridgeAnchors.put(k,n);
                        }
                    },400L);
                    MatchFeedback.action(p,ChatColor.AQUA+"\u2713 Ancla de Puente (20s anti-TNT/FB)");
                }
                return;
            }
            if(isDecoyBell(e.getItem())){
                e.setCancelled(true);
                long nowMs=System.currentTimeMillis();
                long cdEnd=decoyCooldownMs.getOrDefault(p.getUniqueId(),0L);
                if(nowMs<cdEnd){
                    MatchFeedback.action(p,ChatColor.RED+"Se\u00f1uelo en recarga: "+((cdEnd-nowMs+999)/1000)+"s");return;
                }
                ItemStack h=p.getItemInHand();if(h.getAmount()<=1)p.setItemInHand(null);else{h=h.clone();h.setAmount(h.getAmount()-1);p.setItemInHand(h);}
                decoyCooldownMs.put(p.getUniqueId(),nowMs+io.recodex.bedwars.platform.shop.ClassicMechanics.BountyTracker.DECOY_COOLDOWN_MS);
                Location decoyLoc=p.getLocation().add(p.getLocation().getDirection().normalize().multiply(4));
                Sound step=resolveSound("BLOCK_STONE_BREAK","DIG_STONE");
                for(int i=0;i<6;i++){
                    getServer().getScheduler().runTaskLater(this,()->{
                        if(a.published&&step!=null)decoyLoc.getWorld().playSound(decoyLoc,step,0.9f,1.0f);
                    },i*10L);
                }
                MatchFeedback.action(p,ChatColor.YELLOW+"\u2713 Se\u00f1uelo activo (3s)");
                return;
            }
        }
        if(e.getClickedBlock()!=null&&e.getAction()==Action.RIGHT_CLICK_BLOCK){
            Material ct=e.getClickedBlock().getType();
            if(live(p,a)&&io.recodex.bedwars.platform.shop.ClassicMechanics.isContainerMaterial(ct.name())){
                boolean holdBlock=e.getItem()!=null&&buildMaterial(e.getItem().getType());
                if(!(p.isSneaking()&&holdBlock)){
                    e.setCancelled(false);
                    e.setUseInteractedBlock(Event.Result.ALLOW);
                    return;
                }
            }
            e.setUseInteractedBlock(Event.Result.DENY);
            String bName=ct.name();
            boolean clickedBed=bName.endsWith("_BED")||"BED_BLOCK".equals(bName)||"BED".equals(bName);
            if(clickedBed){
                boolean holdingBlock=e.getItem()!=null&&(buildMaterial(e.getItem().getType())||e.getItem().getType()==Material.TNT||e.getItem().getType().isBlock());
                if(live(p,a)&&p.isSneaking()&&holdingBlock){
                    e.setCancelled(false);
                    e.setUseItemInHand(Event.Result.ALLOW);
                }else{
                    e.setCancelled(true);
                    e.setUseItemInHand(Event.Result.DENY);
                }
                return;
            }
            if(live(p,a)&&e.getItem()!=null&&(buildMaterial(e.getItem().getType())||e.getItem().getType()==Material.TNT)){
                if(passiveSupport(e.getClickedBlock().getType()))e.setUseInteractedBlock(Event.Result.DEFAULT);
                e.setUseItemInHand(Event.Result.ALLOW);
            }
            else if(live(p,a)&&e.getItem()!=null&&(e.getItem().getType()==Material.BOW||e.getItem().getType()==Material.GOLDEN_APPLE||e.getItem().getType()==Material.POTION||e.getItem().getType()==Material.MILK_BUCKET||e.getItem().getType()==Material.ENDER_PEARL||e.getItem().getType()==Material.EGG))e.setUseItemInHand(Event.Result.ALLOW);
            else e.setUseItemInHand(Event.Result.DENY);
        }
        if(!live(p,a))e.setCancelled(true);
    }
    private UUID resolveArenaNpcId(UUID entityId){
        if(entityId==null)return null;
        if(arenaNpcs.containsKey(entityId))return entityId;
        UUID mapped=arenaNpcHoloToNpc.get(entityId);
        return (mapped!=null&&arenaNpcs.containsKey(mapped))?mapped:null;
    }
    private void handleArenaNpcClick(Player clicker,Entity rawEntity,UUID npcId,boolean wasCancelled){
        Arena ar=arena(clicker);
        Match.Member cm=ar==null?null:ar.match.member(clicker.getUniqueId());
        int pTeam=cm==null?-1:cm.team;
        int nTeam=arenaNpcTeams.getOrDefault(npcId,-1);
        boolean isUpgrades=Boolean.TRUE.equals(arenaNpcs.get(npcId));
        String state=ar==null?"NONE":ar.match.state().name();
        if(ar!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.NpcAccessPolicy.canInteract(ar.match.state()==Match.State.LIVE,live(clicker,ar))){
            if(ar.mode==Match.Mode.BLITZ&&nTeam==-99){openBlitzBankMenu(clicker,ar);return;}
            if(isUpgrades)upgradesMenu(clicker,ar);
            else shop(clicker,ar);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false) public void entityInteract(PlayerInteractEntityEvent e){
        if(mapEditor.isEditing(e.getPlayer().getUniqueId())){e.setCancelled(true);handleMapEditorEntityClick(e.getPlayer(),e.getRightClicked());return;}
        if(hallOfLegends!=null&&hallOfLegends.handleEntityClick(e.getRightClicked(),e.getPlayer())){e.setCancelled(true);return;}
        UUID npcId=resolveArenaNpcId(e.getRightClicked().getUniqueId());
        if(npcId!=null){
            boolean wasCancelled=e.isCancelled();
            e.setCancelled(true);
            handleArenaNpcClick(e.getPlayer(),e.getRightClicked(),npcId,wasCancelled);
            return;
        }
        if(e.isCancelled())return;
        if(lobbyNpcs!=null){LobbyNpc.Role role=lobbyNpcs.roleOf(e.getRightClicked());if(role!=null){e.setCancelled(true);Player clicker=e.getPlayer();if(role==LobbyNpc.Role.MODES)openMenu(clicker,Menu.Kind.MODES,null);else if(role==LobbyNpc.Role.ARENAS)openMenu(clicker,Menu.Kind.ARENAS,null);else showTop(clicker);return;}}
        Player helper=e.getPlayer();
        Arena a=worlds.get(helper.getWorld());
        if(a==null||editor(helper,a))return;
        e.setCancelled(true);
        if(!(e.getRightClicked() instanceof Player))return;
        Player target=(Player)e.getRightClicked();
        if(a.lastBreath()&&canRescue(helper,target,a)
                &&a.match.beginRescue(helper.getUniqueId(),target.getUniqueId(),abilityTick,a.mode==Match.Mode.FRACTURE?passiveRiftCards.reviveTicksFor(helper.getUniqueId()):60)){
            cancelRegen(helper,a);
            a.rescueOrigins.put(target.getUniqueId(),helper.getLocation());
            msg(helper,"Rescatando. Mantente quieto y evita da�o durante 3 s.");
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=false) public void entityInteractAt(PlayerInteractAtEntityEvent e){
        if(lobbyModeNpcManager!=null){
            Match.Mode mm=lobbyModeNpcManager.modeOfEntity(e.getRightClicked());
            if(mm!=null){e.setCancelled(true);lobbyModeNpcManager.openModeGui(e.getPlayer(),mm,arenas.values());return;}
        }
        if(legendTop!=null&&legendTop.isTopEntity(e.getRightClicked())){
            e.setCancelled(true);
            Player lp=e.getPlayer();
            if(lp.isSneaking())legendTop.cycleViewerFilter(lp);
            else legendTop.openTopGui(lp);
            return;
        }
        UUID npcId=resolveArenaNpcId(e.getRightClicked().getUniqueId());
        if(npcId!=null){entityInteract(e);return;}
        if(e.isCancelled())return;
        Arena a=arena(e.getPlayer());
        if(a!=null&&a.lastBreath())entityInteract(e);
    }
    @EventHandler(ignoreCancelled=true) public void regain(EntityRegainHealthEvent e){
        if(e.getEntity() instanceof Player){
            Player p=(Player)e.getEntity();
            Arena a=arena(p);
            if(downed(p,a)||a!=null&&a.innerRegen()
                    &&(e.getRegainReason()==EntityRegainHealthEvent.RegainReason.SATIATED
                    ||e.getRegainReason()==EntityRegainHealthEvent.RegainReason.REGEN))e.setCancelled(true);
        }
    }
    @EventHandler(ignoreCancelled=true) public void consume(PlayerItemConsumeEvent e){
        Player p=e.getPlayer();Arena a=arena(p);
        if(downed(p,a)){e.setCancelled(true);return;}
        if(a!=null&&a.mode==Match.Mode.CLASSIC&&e.getItem()!=null&&e.getItem().getType()==Material.POTION){
            if(e.getItem().hasItemMeta()&&e.getItem().getItemMeta().hasDisplayName()&&e.getItem().getItemMeta().getDisplayName().contains("Invis")){
                hideInvisArmor(p);
                MatchFeedback.action(p,ChatColor.AQUA+"\u2713 Invisible (armadura oculta 4/4)");
            }
        }
        if(a!=null&&a.mode==Match.Mode.CLASSIC&&e.getItem()!=null&&e.getItem().getType()==Material.MILK_BUCKET){
            magicMilkUntil.put(p.getUniqueId(),ticks+30);
            MatchFeedback.action(p,ChatColor.AQUA+"\u2713 Inmune a trampas (30s)");
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
        }
    }
    @EventHandler(ignoreCancelled=true) public void shoot(EntityShootBowEvent e){
        if(e.getEntity() instanceof Player){
            Player p=(Player)e.getEntity();
            Arena a=arena(p);
            cancelRegen(p,a);
            if(downed(p,a))e.setCancelled(true);
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void tp(PlayerTeleportEvent e){
        Player p=e.getPlayer();cancelRegen(p,arena(p));if(internal.contains(p.getUniqueId()))return;
        Arena to=e.getTo()==null?null:worlds.get(e.getTo().getWorld());Arena from=worlds.get(e.getFrom().getWorld());
        MapEditorSession.Session mes=mapEditor.get(p.getUniqueId());
        if(mes!=null&&((to!=null&&to.id.equalsIgnoreCase(mes.arenaId))||(from!=null&&from.id.equalsIgnoreCase(mes.arenaId))))return;
        if(arena(p)!=null||(to!=null&&!editor(p,to))||(from!=null&&!editor(p,from)))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void move(PlayerMoveEvent e){
        if(e instanceof PlayerTeleportEvent||e.getTo()==null)return;
        Arena a=arena(e.getPlayer());
        if(a==null){
            if(!isStandaloneLobby())return;
            World lw=Bukkit.getWorlds().isEmpty()?null:Bukkit.getWorlds().get(0);
            if(lw!=null&&e.getTo().getWorld()==lw&&!worlds.containsKey(lw)){
                Location sp=lobbySpawnLocation();
                if(sp!=null&&e.getTo().getY()<sp.getY()-5.0){
                    e.getPlayer().setFallDistance(0f);
                    e.getPlayer().setVelocity(new org.bukkit.util.Vector(0,0,0));
                    ensureLobbyPlatform(lw,sp,false);
                    teleport(e.getPlayer(),sp);
                }
            }
            return;
        }
        if(!e.getFrom().getWorld().equals(e.getTo().getWorld())
                ||e.getFrom().distanceSquared(e.getTo())>1e-8){
            cancelRegen(e.getPlayer(),a);
            if(activeRecallStart.remove(e.getPlayer().getUniqueId())!=null){
                actionBarRouter.pushAlert(e.getPlayer().getUniqueId(),ChatColor.RED+"\u2717 Regreso a Base cancelado por movimiento",System.currentTimeMillis(),1800L);
            }
        }
        if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&VaultTecPrelobbyBuilder.isFalloutArena(a.id)){
            Location to=e.getTo();
            if(to!=null&&VaultTecPrelobbyBuilder.needsFallRescue(to.getX(),to.getY(),to.getZ(),0,VaultTecPrelobbyBuilder.DEFAULT_Y,0)){
                long nowR=System.currentTimeMillis();
                UUID pid=e.getPlayer().getUniqueId();
                Long lastR=prelobbyRescueCooldownMs.get(pid);
                if(lastR==null||(nowR-lastR)>=VaultTecPrelobbyBuilder.FALL_RESCUE_COOLDOWN_MS){
                    prelobbyRescueCooldownMs.put(pid,nowR);
                    Location back=new Location(a.world,0.5,VaultTecPrelobbyBuilder.DEFAULT_Y+1.0,0.5,to.getYaw(),to.getPitch());
                    e.getPlayer().setFallDistance(0f);
                    e.getPlayer().setVelocity(new org.bukkit.util.Vector(0,0,0));
                    teleport(e.getPlayer(),back);
                }
            }
            return;
        }
        if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&PenthousePrelobbyBuilder.usesPenthouse(a.mode==Match.Mode.BLITZ,a.id)){
            Location to=e.getTo();
            if(to!=null&&PenthousePrelobbyBuilder.needsFallRescue(to.getX(),to.getY(),to.getZ(),0,PenthousePrelobbyBuilder.DEFAULT_Y,0)){
                long nowR=System.currentTimeMillis();
                UUID pid=e.getPlayer().getUniqueId();
                Long lastR=prelobbyRescueCooldownMs.get(pid);
                if(lastR==null||(nowR-lastR)>=PenthousePrelobbyBuilder.FALL_RESCUE_COOLDOWN_MS){
                    prelobbyRescueCooldownMs.put(pid,nowR);
                    Location back=new Location(a.world,0.5,PenthousePrelobbyBuilder.DEFAULT_Y+1.0,0.5,to.getYaw(),to.getPitch());
                    e.getPlayer().setFallDistance(0f);
                    e.getPlayer().setVelocity(new org.bukkit.util.Vector(0,0,0));
                    teleport(e.getPlayer(),back);
                }
            }
            return;
        }
        if(downed(e.getPlayer(),a)){
            // Logical containment barrier for closed Y=95 thematic prelobbies (radius > 10 or Y < 94)
        if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&hasThematicPrelobby(a)){
            Location to=e.getTo();
            if(to!=null&&a.world!=null&&a.world.getBlockAt(0,95,0).getType().isSolid()){
                boolean out="blitz_citadel_8t".equalsIgnoreCase(a.id)?VaultActivitiesRules.shouldRescueFromVault(to.getX(),to.getY(),to.getZ()):(Math.hypot(to.getX()-0.5,to.getZ()-0.5)>10.0||to.getY()<94.0);
                if(out){
                    e.setCancelled(true);
                    e.getPlayer().setFallDistance(0f);
                    teleport(e.getPlayer(),findPrelobbyPlatform(a));
                    return;
                }
            }
        }
        if(!a.inside(e.getTo())){e.setCancelled(true);defeat(e.getPlayer(),a,null);}
            else if(e.getFrom().getX()!=e.getTo().getX()||e.getFrom().getZ()!=e.getTo().getZ()){
                Location restricted=e.getTo().clone();
                restricted.setX(e.getFrom().getX());
                restricted.setZ(e.getFrom().getZ());
                e.setTo(restricted);
            }
            return;
        }
        if(e.getFrom().getBlockX()==e.getTo().getBlockX()&&e.getFrom().getBlockY()==e.getTo().getBlockY()&&e.getFrom().getBlockZ()==e.getTo().getBlockZ())return;
        if(!slimePadOwners.isEmpty()&&live(e.getPlayer(),a)){
            Block below=e.getTo().clone().add(0,-0.2,0).getBlock();
            if(below.getType()==Material.SLIME_BLOCK){
                Arena.Cell padCell=new Arena.Cell(below);
                Integer ownerTeam=slimePadOwners.get(padCell);
                if(ownerTeam!=null&&a.match.member(e.getPlayer().getUniqueId()).team==ownerTeam){
                    Player pl=e.getPlayer();
                    removeSlimePad(a,padCell,tKey(a,ownerTeam));
                    org.bukkit.util.Vector dir=pl.getLocation().getDirection().setY(0);
                    if(dir.lengthSquared()>1e-4)dir.normalize().multiply(1.15);
                    double vx=Math.max(-1.25,Math.min(1.25,dir.getX()));
                    double vz=Math.max(-1.25,Math.min(1.25,dir.getZ()));
                    pl.setVelocity(new org.bukkit.util.Vector(vx,0.88,vz));
                    fallImmuneUntil.put(pl.getUniqueId(),System.currentTimeMillis()+3000L);
                    Sound sl=resolveSound("ENTITY_SLIME_JUMP","SLIME_WALK");
                    if(sl!=null)pl.playSound(pl.getLocation(),sl,1.0f,1.2f);
                    MatchFeedback.action(pl,ChatColor.GREEN+"\u25b2 \u00a1Impulso!");
                }
            }
        }
        // Logical containment barrier for closed Y=95 thematic prelobbies (radius > 10 or Y < 94)
        if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&hasThematicPrelobby(a)){
            Location to=e.getTo();
            if(to!=null&&a.world!=null&&a.world.getBlockAt(0,95,0).getType().isSolid()){
                boolean out="blitz_citadel_8t".equalsIgnoreCase(a.id)?VaultActivitiesRules.shouldRescueFromVault(to.getX(),to.getY(),to.getZ()):(Math.hypot(to.getX()-0.5,to.getZ()-0.5)>10.0||to.getY()<94.0);
                if(out){
                    e.setCancelled(true);
                    e.getPlayer().setFallDistance(0f);
                    teleport(e.getPlayer(),findPrelobbyPlatform(a));
                    return;
                }
            }
        }
        if(!a.inside(e.getTo())){
            Player p=e.getPlayer();
            if(a.match.state()==Match.State.FINISHED){
                e.setCancelled(true);p.setFallDistance(0f);p.setVelocity(new org.bukkit.util.Vector(0,0,0));
                Match.Member wm=a.match.member(p.getUniqueId());
                Location safe=(wm!=null&&wm.team>=0&&wm.team<a.spawn.length&&a.spawn[wm.team]!=null)?a.spawn[wm.team]:a.relay;
                if(safe!=null)teleport(p,safe);
                return;
            }
            if(respawningUntil.containsKey(p.getUniqueId())){e.setCancelled(true);if(a.relay!=null)teleport(p,a.relay.clone().add(0,4,0));return;}
            if((a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN)&&a.relay!=null&&VoidGuard.shouldRescueWaiting(e.getTo().getY(),findPrelobbyPlatform(a).getY(),a.floor)){
                e.setCancelled(true);p.setFallDistance(0f);teleport(p,findPrelobbyPlatform(a));return;
            }
            if(live(p,a)){
                if(!voidGuard.tryTriggerVoidDeath(p.getUniqueId(),ticks))return;
                p.setFallDistance(0f);
                getServer().getScheduler().runTask(this,()->{if(arena(p)==a&&live(p,a)&&!respawningUntil.containsKey(p.getUniqueId())&&!a.inside(p.getLocation()))defeat(p,a,null,false);});
            }else{
                e.setCancelled(true);
                teleport(p,a.relay);
            }
        }
    }
    @EventHandler public void changedWorld(org.bukkit.event.player.PlayerChangedWorldEvent e){
        Player p=e.getPlayer();
        Arena a=arena(p);
        String wn=p.getWorld()!=null?p.getWorld().getName():"";
        if(isAuthOrHubWorld(wn)){
            if(a!=null)leave(p);
            exitBedWarsLobby(p);
            if(!canBypassLobbyProtection(p))p.setGameMode(GameMode.ADVENTURE);
            if("hub_spawn".equalsIgnoreCase(wn)){
                applyHubScoreboard(p);
                giveHubHotbar(p);
            }else{
                disableFlightInProtectedArea(p);
                try{p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());}catch(Throwable ignored){}
            }
            updateDomainTablist(p);
            syncVisibilityFor(p);
            return;
        }
        if(a==null&&"world".equalsIgnoreCase(wn)&&!canBypassLobbyProtection(p)){
            p.setGameMode(GameMode.ADVENTURE);
        }
        if(ZentexIsolation.shouldExitSessionOnWorldChange(a!=null,isBedWarsWorld(p.getWorld()))){
            leave(p);
            return;
        }
        syncVisibilityFor(p);
    }
    @EventHandler public void kick(org.bukkit.event.player.PlayerKickEvent e){
        Player p=e.getPlayer();Arena a=arena(p);
        exitMapEditor(p,true);
        clearAdminViewState(p.getUniqueId());
        if(a!=null)leave(p);
    }
    @EventHandler public void quit(PlayerQuitEvent e){
        Player p=e.getPlayer();UUID id=p.getUniqueId();Arena a=arena(p);
        exitMapEditor(p,true);
        clearAdminViewState(id);
        playerRegistry.recordJoin(id,p.getName(),System.currentTimeMillis());
        savePlayerRegistryAsync();
        bedAdminGui.clearPlayer(id);economyStatsGui.clearPlayer(id);prelobbyRescueCooldownMs.remove(id);falloutIntroCamera.clearViewer(id);
        if(a!=null){
            radialRadiation.clearPlayer(id);
            if(a.mode==Match.Mode.BLITZ&&blitzMillionaire.isMillionaire(id)){
                Match.Member qbm=a.match.member(id);
                int qCarried=qbm==null?0:qbm.credits();
                BlitzMillionaire.Resolution qRes=blitzMillionaire.handleQuit(id,qCarried,a.match.seconds(),System.currentTimeMillis());
                if(qRes.resolved){
                    if(qRes.victimLoss>0&&qCarried>0)a.match.spend(id,Math.min(qRes.victimLoss,qCarried));
                    if(qRes.poolAdded>0)blitzBank.addToPool(qRes.poolAdded);
                }
            }
        }
        String qwn=p.getWorld()!=null?p.getWorld().getName():"";
        if("auth_lobby".equalsIgnoreCase(qwn))e.setQuitMessage(null);
        else if("hub_spawn".equalsIgnoreCase(qwn))e.setQuitMessage("\u00a78[\u00a7c-\u00a78] \u00a77"+p.getName());
        buildModePlayers.remove(id);
        playerVisual.remove(id);playerSound.remove(id);menuActions.remove(id);actionLimiter.clearPlayer(id);
        CarrierFeedback.clear(p);
        bossBarService.removePlayer(id);BossBarAdapter.remove(id);
        stopTour(p,true);soundDirectors.remove(id);experience.removePlayer(id);respawningUntil.remove(id);
        if(studioSessions!=null)studioSessions.release(id);
        if(studioTemplates!=null)studioTemplates.release(id);
        io.recodex.bedwars.platform.studio.StudioSession ss=studioProRegistry.close(id);
        if(ss!=null){restoreStudioPlayerState(p,ss);if(studioProRegistry.isEmpty()&&studioPreviewTask!=null){studioPreviewTask.cancel();studioPreviewTask=null;}}
        studioMatchEnderChests.remove(id);
        spectatorSocial.remove(id);spectatorTargets.remove(id);
        if(a==null){clearClassicPlayerState(id);Hud lobbyHud=huds.remove(id);if(lobbyHud!=null)lobbyHud.notifications.clearAll();return;}
        a.classicBorderView.detach(p);
        if(a.mode==Match.Mode.CLASSIC&&live(p,a)&&safeReconnectPosition(p,a)
                &&a.combatUntil.getOrDefault(id,0L)<=ticks&&a.reconnectUsed.add(id)){
            p.closeInventory();Hud hud=huds.remove(id);if(hud!=null)hud.notifications.clearAll();CarrierFeedback.clear(a);
            int rWin=Math.max(5,getConfig().getInt("rejoin.window-seconds",RejoinAndSpectatorService.DEFAULT_WINDOW_SECONDS));
            Match.Member qm=a.match.member(id);
            int othersOnlineOnTeam=0;
            if(qm!=null){
                for(Match.Member tm:a.match.members()){
                    if(tm.team!=qm.team||tm.id.equals(id)||a.reconnectUntil.containsKey(tm.id))continue;
                    Player tp=Bukkit.getPlayer(tm.id);
                    if(tp!=null&&tp.isOnline())othersOnlineOnTeam++;
                }
            }
            if(othersOnlineOnTeam==0){
                leave(p);
                Hud qh=huds.remove(id);if(qh!=null)qh.notifications.clearAll();
            }else{
                if(qm!=null)rejoinService.recordDisconnect(id,a.id,qm.team,System.currentTimeMillis(),rWin);
                a.reconnectUntil.put(id,ticks+rWin);
            }
        }else{
            leave(p);
            Hud hud=huds.remove(id);if(hud!=null)hud.notifications.clearAll();
        }
    }
    private boolean safeReconnectPosition(Player p,Arena a){
        Location loc=p.getLocation();
        return a.insideClassicBorder(loc)&&loc.getBlock().isEmpty()&&loc.clone().add(0,1,0).getBlock().isEmpty()
                &&loc.clone().add(0,-1,0).getBlock().getType().isSolid();
    }
    @EventHandler public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();UUID id=p.getUniqueId();Arena a=arena(p);
        exitMapEditor(p,true);
        clearAdminViewState(id);
        playerRegistry.recordJoin(id,p.getName(),System.currentTimeMillis());
        savePlayerRegistryAsync();
        bedAdminGui.clearPlayer(id);economyStatsGui.clearPlayer(id);prelobbyRescueCooldownMs.remove(id);falloutIntroCamera.clearViewer(id);
        if(a!=null){
            radialRadiation.clearPlayer(id);
            if(a.mode==Match.Mode.BLITZ&&blitzMillionaire.isMillionaire(id)){
                Match.Member qbm=a.match.member(id);
                int qCarried=qbm==null?0:qbm.credits();
                BlitzMillionaire.Resolution qRes=blitzMillionaire.handleQuit(id,qCarried,a.match.seconds(),System.currentTimeMillis());
                if(qRes.resolved){
                    if(qRes.victimLoss>0&&qCarried>0)a.match.spend(id,Math.min(qRes.victimLoss,qCarried));
                    if(qRes.poolAdded>0)blitzBank.addToPool(qRes.poolAdded);
                }
            }
        }
        String wn=p.getWorld()!=null?p.getWorld().getName():"";
        if("auth_lobby".equalsIgnoreCase(wn))e.setJoinMessage(null);
        else if("hub_spawn".equalsIgnoreCase(wn))e.setJoinMessage("\u00a78[\u00a7a+\u00a78] \u00a77"+p.getName());
        if(isAuthOrHubWorld(wn)){
            exitBedWarsLobby(p);
            if(!canBypassLobbyProtection(p))p.setGameMode(GameMode.ADVENTURE);
            if("hub_spawn".equalsIgnoreCase(wn)){
                applyHubScoreboard(p);
            }else{
                disableFlightInProtectedArea(p);
                try{p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());}catch(Throwable ignored){}
            }
            return;
        }
        if(a==null&&"world".equalsIgnoreCase(wn)&&!canBypassLobbyProtection(p)){
            p.setGameMode(GameMode.ADVENTURE);
        }
        if(!ZentexIsolation.shouldHandleLobbyJoin(isStandaloneLobby(),a!=null))return;
        bossBarService.removePlayer(id);BossBarAdapter.remove(id);CarrierFeedback.clear(p);
        io.recodex.bedwars.platform.hud.PreferenceStore.Settings saved=preferences.load(id);
        playerVisual.put(id,saved.visual);playerSound.put(id,saved.sound);
        Hud existing=huds.get(id);if(existing==null)huds.put(id,new Hud(p));
        if(a!=null){
            Long until=a.reconnectUntil.remove(id);
            Match.Member rm=a.match.member(id);
            if(until!=null&&ticks<until&&sessions.pending(p)&&rm!=null&&a.match.state()==Match.State.LIVE){
                boolean bedAlive=a.match.team(rm.team).anchor();
                if(io.recodex.bedwars.platform.shop.ClassicMechanics.ClassicEndgame.rejoinAsSpectator(bedAlive)){
                    Hud hud=huds.get(id);if(hud==null){hud=new Hud(p);huds.put(id,hud);}
                    finishElimination(p,a);
                    msg(p,"\u00a7eTu cama cay\u00f3 mientras estabas fuera. Entraste en Espectador Social.");
                    return;
                }
                if(live(p,a)&&safeReconnectPosition(p,a)){
                    Hud hud=huds.get(id);if(hud==null){hud=new Hud(p);huds.put(id,hud);}CarrierFeedback.clear(p);CarrierFeedback.clear(a);
                    msg(p,"\u00a7a\u2713 Partida recuperada ("+CLASSIC_RECONNECT_SECONDS+"s)");return;
                }
            }
            leave(p);
        }else{
            recover(p);
            if(!worlds.containsKey(p.getWorld())){
                Location sp=lobbySpawnLocation();
                if(sp!=null){
                    ensureLobbyPlatform(sp.getWorld(),sp,false);
                    p.setFallDistance(0f);p.setVelocity(new org.bukkit.util.Vector(0,0,0));
                    try{p.resetPlayerTime();}catch(Throwable ignored){}
                    teleport(p,sp);
                }
                giveLobbyHotbar(p);
            }
        }
        if(!sessions.pending(p)&&worlds.containsKey(p.getWorld())&&!editor(p,worlds.get(p.getWorld())))teleport(p,Bukkit.getWorlds().get(0).getSpawnLocation());
        if(arena(p)==null&&!worlds.containsKey(p.getWorld()))updateLobbyHud(p);
        syncVisibilityFor(p);
    }
    @EventHandler public void death(PlayerDeathEvent e){
        Player p=e.getEntity();Arena a=arena(p);if(a==null)return;cancelRegen(p,a);e.getDrops().clear();e.setDroppedExp(0);e.setKeepInventory(true);
        if(live(p,a)||downed(p,a)){a.match.defeat(p.getUniqueId(),p.getKiller()==null?null:p.getKiller().getUniqueId());syncGeometry(a);}
    }
    @EventHandler public void respawn(PlayerRespawnEvent e){
        Player p=e.getPlayer();Arena a=arena(p);if(a==null)return;Match.Member m=a.match.member(p.getUniqueId());e.setRespawnLocation(m.alive()?spawnAt(a,m):a.relay);
        getServer().getScheduler().runTask(this,()->{if(arena(p)==a){if(live(p,a))kit(p,a,m);else {Sessions.clear(p);p.setGameMode(GameMode.SPECTATOR);}}});
    }
    @EventHandler(ignoreCancelled=true) public void commands(PlayerCommandPreprocessEvent e){
        Arena a=arena(e.getPlayer());
        if(a==null)return;
        String root=e.getMessage().split(" ",2)[0].toLowerCase(Locale.ROOT);
        if(!Arrays.asList("/rx","/rxbw","/recodexbw","/bed","/leave","/salir","/p","/ping","/cam").contains(root)){
            e.setCancelled(true);
            if(a.match.state()==Match.State.WAITING||a.match.state()==Match.State.COUNTDOWN){
                msg(e.getPlayer(),"Usa /leave para salir o /bed para men\u00fa");
            }else{
                msg(e.getPlayer(),"Solo comandos del juego durante la partida");
            }
        }
    }
    private Location spawnAt(Arena a,Match.Member m){
        return a.geometry!=null&&a.match.fracture()!=null?a.geometry.spawnAt(a,m.team,a.match.fracture().core(m.team).socket()):a.spawn[m.team];
    }
    private void syncGeometry(Arena a){
        if(a.geometry!=null&&a.match.fracture()!=null&&a.match.state()!=Match.State.WAITING&&a.match.state()!=Match.State.COUNTDOWN)a.geometry.apply(a);
    }
    private void attackCore(Player p,Arena a,int encoded){
        Match.Member m=a.match.member(p.getUniqueId());int team=encoded/2,socket=encoded%2;
        if(m==null||m.team==team||!nearSocket(p,a,team,socket,36))return;
        LivingCore.Hit result=a.match.hitCore(m.id,team,socket);
        if(result==LivingCore.Hit.PROTECTED){msg(p,"Proteccion inicial hasta el segundo 60");return;}
        if(result==LivingCore.Hit.DAMAGED||result==LivingCore.Hit.DESTROYED){
            syncGeometry(a);broadcast(a,"Nucleo "+(team+1)+": "+a.match.fracture().core(team).integrity()+"/"+a.match.fracture().core(team).maxIntegrity()+(result==LivingCore.Hit.DESTROYED?" · DESTRUIDO":""));
        }
    }
    private boolean nearSocket(Player p,Arena a,int team,int socket,double max){
        Arena.Cell c=a.geometry.at(a,team,socket);return p.getWorld().equals(a.world)&&p.getLocation().distanceSquared(new Location(a.world,c.x+.5,c.y+.5,c.z+.5))<=max;
    }
    private void interactCore(Player p,Arena a,int encoded){
        Match.Member m=a.match.member(p.getUniqueId());int team=encoded/2,socket=encoded%2;
        if(m==null||team!=m.team||!nearSocket(p,a,team,socket,16))return;
        Fracture f=a.match.fracture();LivingCore c=f.core(team);int now=a.match.seconds();
        if(m.id.equals(c.carrier())){
            if(socket==c.socket()){a.match.interruptCore(m.id);syncGeometry(a);broadcast(a,"Equipo "+(team+1)+" devolvio el nucleo");}
            else if(a.match.requestAnchor(m.id,socket)){broadcast(a,p.getName()+" esta anclando su nucleo (3s)");}
            else msg(p,"Anclaje no disponible");
        }else if(a.match.carryCore(m.id,socket)){
            syncGeometry(a);broadcast(a,"Equipo "+(team+1)+" transporta su nucleo: "+p.getName());msg(p,"Agachate y haz clic derecho en el socket alternativo. Tienes 35 s.");
        }else msg(p,"Nucleo bloqueado: fase, integridad o enfriamiento");
    }
    private void updateFracture(Arena a,Fracture.Phase old){
        Fracture f=a.match.fracture();int now=a.match.seconds();
        if(f.phase()!=old&&!a.usesBeds()){broadcast(a,"\u00a7d\u2726 FASE "+f.phase());}
        StringBuilder carriers=new StringBuilder();int remaining=35;
        for(int i=0;i<a.spawn.length;i++){
            LivingCore c=f.core(i);if(c.carrier()==null)continue;
            UUID id=c.carrier();Player p=Bukkit.getPlayer(id);Match.Member m=a.match.member(id);
            if(p==null||m==null||!m.alive()||!a.inside(p.getLocation())){if(m!=null)a.match.interruptCore(m.id);else a.match.interruptCore(id);continue;}
            if(c.state()==LivingCore.State.RELOCATING){
                boolean near=nearSocket(p,a,i,c.target(),9);
                if(!near){a.match.interruptCore(m.id);broadcast(a,"Anclaje cancelado por movimiento");continue;}
                if(a.match.completeAnchor(m.id,c.target(),true)){broadcast(a,"Nucleo "+(i+1)+" anclado en socket "+(c.socket()+1));continue;}
            }
            effect(p,"SLOWNESS","SLOW",45,0);effect(p,"GLOWING","GLOWING",45,0);
            if(carriers.length()>0)carriers.append(" | ");carriers.append("E").append(i+1).append(": ").append(p.getName());
            remaining=Math.min(remaining,Math.max(0,c.carryUntil()-now));
        }
        syncGeometry(a);
        if(carriers.length()>0)signal(a,"fracture-carry",60,"Nucleo en traslado · "+carriers+" · "+remaining+"s",remaining/35.0,2500);
        else experience.arbiterFor(a.id).clear("fracture-carry");
        tickFractureEvents(a,now);
        expireFractureBridgeCells(a);
        if(bedAdminGui.isRadiationEnabled(RadialRadiation.Mode.FRACTURE)&&a.relay!=null){
            double fxC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getX();
            double fzC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?0.5:a.relay.getZ();
            double fyC=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?FalloutMapBuilder.MID_Y:a.relay.getY();
            double fBase=VaultTecPrelobbyBuilder.isFalloutArena(a.id)?Math.max(bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS),FalloutMapBuilder.RADIAL_BASE_RADIUS):bedAdminGui.getParam(BedAdminGui.NumericParam.RAD_BASE_RADIUS);
            double fRad=radialRadiation.safeRadiusFor(fBase,now);
            double fCeil=radialRadiation.ceilingYFor(fyC);
            long fNowMs=System.currentTimeMillis();
            for(Match.Member fm:a.match.members()){
                if(!fm.alive())continue;
                Player fp=Bukkit.getPlayer(fm.id);
                if(fp==null||!fp.isOnline()||fp.getWorld()!=a.world)continue;
                RadialRadiation.TickResult fr=radialRadiation.tickPlayer(
                    fm.id,RadialRadiation.Mode.FRACTURE,true,
                    fp.getLocation().getX(),fp.getLocation().getY(),fp.getLocation().getZ(),
                    fxC,fzC,fRad,fCeil,0,false,fNowMs);
                if(fr.outsideSafeCylinder){
                    if(fr.damage>0.0){
                        double nh=Math.max(0.0,fp.getHealth()-fr.damage);
                        if(nh<=0.0)defeat(fp,a,fr.killAttribution);
                        else fp.setHealth(nh);
                    }
                    if(fr.actionBar!=null)actionBarRouter.pushAlert(fm.id,fr.actionBar,ActionBarRouter.P1_CRITICAL,fNowMs,1400L);
                }
            }
        }
        renderBossBar(a);
    }
    private void tickFractureEvents(Arena a,int now){
        if(a==null||a.world==null||a.mode!=Match.Mode.FRACTURE)return;
        FractureEvents.TickAction act=fractureEvents.advance(a.id,now);
        if(act.warnEvent!=null){
            String wMsg=FractureEvents.warnBossBarText(act.warnEvent,FractureEvents.WARN_BEFORE_SEC);
            bossBarService.pushArenaAlert(a.id,wMsg,1.0,BossBarService.Color.YELLOW,BossBarService.Style.SOLID,BossBarService.Priority.EVENT,System.currentTimeMillis(),9500L);
            broadcastRaw(a,wMsg);
            for(Match.Member mm:a.match.members()){
                Player pl=Bukkit.getPlayer(mm.id);
                if(pl!=null)MatchFeedback.title(pl,act.warnEvent.title,"\u00a7eInicia en "+FractureEvents.WARN_BEFORE_SEC+"s");
            }
        }
        if(act.warnEvent==null&&act.activeEvent==null&&act.warnSecondsRemaining>0&&act.warnSecondsRemaining<=FractureEvents.WARN_BEFORE_SEC){
            FractureEvents.EventType nxt=fractureEvents.nextEvent(a.id);
            double wProg=Math.max(0.0,Math.min(1.0,(double)act.warnSecondsRemaining/FractureEvents.WARN_BEFORE_SEC));
            BossBarService.Color wCol=FractureEvents.countdownColor(act.warnSecondsRemaining);
            bossBarService.pushArenaAlert(a.id,FractureEvents.warnBossBarText(nxt,act.warnSecondsRemaining),wProg,wCol,BossBarService.Style.SOLID,BossBarService.Priority.EVENT,System.currentTimeMillis(),1800L);
            if(act.warnSecondsRemaining<=5){
                for(Match.Member mm:a.match.members()){
                    Player pl=Bukkit.getPlayer(mm.id);
                    if(pl!=null){try{pl.playSound(pl.getLocation(),Sound.valueOf("BLOCK_NOTE_BLOCK_HAT"),0.6F,1.2F);}catch(Throwable t1){try{pl.playSound(pl.getLocation(),Sound.valueOf("NOTE_STICKS"),0.6F,1.2F);}catch(Throwable ignored){}}}
                }
            }
        }
        if(act.startEvent!=null){
            String sMsg=FractureEvents.bossBarText(act.startEvent,act.secondaryEvent,act.startEvent.durationSeconds,act.madnessGrade);
            bossBarService.pushArenaAlert(a.id,sMsg,1.0,FractureEvents.bossBarColor(act.startEvent),BossBarService.Style.SEGMENTED_10,BossBarService.Priority.EVENT,System.currentTimeMillis(),act.startEvent.durationSeconds*1000L);
            for(Match.Member mm:a.match.members()){
                Player pl=Bukkit.getPlayer(mm.id);
                if(pl!=null)MatchFeedback.title(pl,act.startEvent.title,act.doubleRift?"\u00a7c\u26a1 DOBLE GRIETA: +"+act.secondaryEvent.displayName:act.startEvent.subtitle);
            }
            if(act.startEvent==FractureEvents.EventType.RIFT_COLLAPSE||act.secondaryEvent==FractureEvents.EventType.RIFT_COLLAPSE){
                collectFractureCollapseCandidates(a);
            }
            if(act.startEvent==FractureEvents.EventType.SHARD_RAIN||act.secondaryEvent==FractureEvents.EventType.SHARD_RAIN){
                spawnFractureShards(a);
            }
            if(act.startEvent==FractureEvents.EventType.VOID_PULSE||act.secondaryEvent==FractureEvents.EventType.VOID_PULSE){
                applyVoidPulse(a);
            }
            if(act.startEvent==FractureEvents.EventType.RIFT_SWAP){
                List<Player> eligible=new ArrayList<>();
                for(Match.Member mm:a.match.members()){
                    if(!mm.alive())continue;
                    Player pl=Bukkit.getPlayer(mm.id);
                    if(pl==null||!a.inside(pl.getLocation()))continue;
                    if(mm.team>=0&&mm.team<a.spawn.length&&a.spawn[mm.team]!=null&&pl.getLocation().distanceSquared(a.spawn[mm.team])<25.0)continue;
                    eligible.add(pl);
                }
                if(eligible.size()<2){
                    broadcastRaw(a,"\u00a7d\u21c4 Intercambio omitido: \u00a77menos de 2 jugadores elegibles.");
                }else{
                    List<Location> locs=new ArrayList<>();
                    for(Player ep:eligible)locs.add(ep.getLocation().clone());
                    for(int i=0;i<eligible.size();i++){
                        Location dst=locs.get((i+1)%locs.size());
                        teleport(eligible.get(i),dst);
                        try{eligible.get(i).playSound(eligible.get(i).getLocation(),Sound.valueOf("ENTITY_ENDERMAN_TELEPORT"),0.8F,1.1F);}catch(Throwable t1){try{eligible.get(i).playSound(eligible.get(i).getLocation(),Sound.valueOf("ENDERMAN_TELEPORT"),0.8F,1.1F);}catch(Throwable ignored){}}
                    }
                    broadcastRaw(a,"\u00a7d\u21c4 \u00a1Intercambio de Grieta completado!");
                }
            }
        }
        if(act.activeEvent!=null&&act.startEvent==null){
            double prog=Math.max(0.0,Math.min(1.0,(double)act.remainingSeconds/Math.max(1,act.activeEvent.durationSeconds)));
            String barText=FractureEvents.bossBarText(act.activeEvent,act.secondaryEvent,act.remainingSeconds,act.madnessGrade);
            if(fractureEvents.isAbyssWindActive(a.id)){
                barText+=" \u00a78\u00b7 \u00a7b"+FractureEvents.windDirectionLabel(now);
            }
            bossBarService.pushArenaAlert(a.id,barText,prog,FractureEvents.bossBarColor(act.activeEvent),BossBarService.Style.SEGMENTED_10,BossBarService.Priority.EVENT,System.currentTimeMillis(),1800L);
        }
        if(fractureEvents.isAbyssWindActive(a.id)){
            double wx=((now/4)%2==0)?-0.18:0.18;
            for(Match.Member mm:a.match.members()){
                if(!mm.alive())continue;
                Player pl=Bukkit.getPlayer(mm.id);
                if(pl!=null&&a.inside(pl.getLocation())){
                    org.bukkit.util.Vector v=pl.getVelocity();
                    pl.setVelocity(new org.bukkit.util.Vector(v.getX()+wx,v.getY(),v.getZ()));
                }
            }
        }
        if(act.activeEvent==FractureEvents.EventType.RIFT_COLLAPSE&&act.collapseWaveIndex>=0){
            removeFractureCollapseWave(a,act.collapseWaveIndex);
        }else if(act.activeEvent==FractureEvents.EventType.SHARD_RAIN){
            CosmeticsManager.spawnParticle(new Location(a.world,0.5,86.5,0.5),"PORTAL","END_ROD",12,0.8);
            if(act.dropShards)spawnFractureShards(a);
        }else if(act.activeEvent==FractureEvents.EventType.VOID_PULSE){
            applyVoidPulse(a);
        }
        if(act.endEvent!=null){
            if(act.endEvent==FractureEvents.EventType.RIFT_COLLAPSE){
                restoreFractureCollapseBlocks(a);
            }else if(act.endEvent==FractureEvents.EventType.SHARD_RAIN){
                clearFractureShards(a);
            }else if(act.endEvent==FractureEvents.EventType.VOID_PULSE){
                clearVoidPulse(a);
            }
            bossBarService.clearArena(a.id);
        }
    }
    private void collectFractureCollapseCandidates(Arena a){
        if(a==null||a.world==null)return;
        List<double[]> protectedCenters=new ArrayList<>();
        if(a.anchor!=null)for(Location loc:a.anchor)if(loc!=null)protectedCenters.add(new double[]{loc.getX(),loc.getZ()});
        if(a.spawn!=null)for(Location loc:a.spawn)if(loc!=null)protectedCenters.add(new double[]{loc.getX(),loc.getZ()});
        if(a.generator!=null)for(Location loc:a.generator)if(loc!=null)protectedCenters.add(new double[]{loc.getX(),loc.getZ()});
        for(int x=-46;x<=46;x++){
            for(int z=-46;z<=46;z++){
                if(!FractureEvents.isCollapsibleCell(x,64,z,protectedCenters,11.0,true))continue;
                int cx=x>>4,cz=z>>4;
                if(!a.world.isChunkLoaded(cx,cz))continue;
                for(int y=58;y<=70;y++){
                    Block b=a.world.getBlockAt(x,y,z);
                    Material m=b.getType();
                    if(m==Material.AIR||!FractureEvents.isCollapsibleCell(x,y,z,protectedCenters,11.0,true))continue;
                    String bdStr=null;
                    try{
                        Object bd=b.getClass().getMethod("getBlockData").invoke(b);
                        if(bd!=null)bdStr=(String)bd.getClass().getMethod("getAsString").invoke(bd);
                    }catch(Throwable ignored){}
                    byte legacy=0;
                    try{legacy=b.getData();}catch(Throwable ignored){}
                    fractureEvents.saveBlock(a.id,new FractureEvents.BlockSnapshot(x,y,z,m.name(),bdStr,legacy,FractureEvents.waveForCoord(x,z)));
                }
            }
        }
    }
    private void removeFractureCollapseWave(Arena a,int waveIdx){
        if(a==null||a.world==null)return;
        Sound cr=resolveSound("BLOCK_BASALT_BREAK","DIG_STONE");
        for(FractureEvents.BlockSnapshot snap:fractureEvents.savedBlocks(a.id)){
            if(snap.wave!=waveIdx)continue;
            Block b=a.world.getBlockAt(snap.x,snap.y,snap.z);
            if(b.getType()!=Material.AIR){
                Location l=new Location(a.world,snap.x+0.5,snap.y+0.5,snap.z+0.5);
                CosmeticsManager.spawnParticle(l,"SMOKE_LARGE","PORTAL",3,0.25);
                b.setType(Material.AIR,false);
                if(cr!=null&&(snap.x+snap.z)%7==0)try{a.world.playSound(l,cr,0.35f,0.75f);}catch(Throwable ignored){}
            }
        }
    }
    @SuppressWarnings("deprecation")
    private void restoreFractureCollapseBlocks(Arena a){
        if(a==null||a.world==null)return;
        List<FractureEvents.BlockSnapshot> snaps=fractureEvents.popRestoreAll(a.id);
        for(FractureEvents.BlockSnapshot snap:snaps){
            Block b=a.world.getBlockAt(snap.x,snap.y,snap.z);
            boolean restored=false;
            if(snap.blockData!=null&&!snap.blockData.isEmpty()){
                try{
                    Class<?> bdCls=Class.forName("org.bukkit.block.data.BlockData");
                    Object bd=Bukkit.class.getMethod("createBlockData",String.class).invoke(null,snap.blockData);
                    b.getClass().getMethod("setBlockData",bdCls,boolean.class).invoke(b,bd,false);
                    restored=true;
                }catch(Throwable ignored){}
            }
            if(!restored){
                Material m=Material.matchMaterial(snap.materialName);
                if(m!=null){
                    b.setType(m,false);
                    try{b.getClass().getMethod("setData",byte.class,boolean.class).invoke(b,snap.legacyData,false);}catch(Throwable ignored){}
                }
            }
        }
    }
    private void spawnFractureShards(Arena a){
        if(a==null||a.world==null)return;
        List<Item> list=fractureShardItems.computeIfAbsent(a.id,k->new ArrayList<>());
        list.removeIf(it->it==null||!it.isValid());
        Material shardMat=Studio.material("AMETHYST_SHARD","PRISMARINE_CRYSTALS");
        for(int[] pt:FractureEvents.shardSpawnPoints()){
            Location loc=new Location(a.world,pt[0]+0.5,pt[1]+0.4,pt[2]+0.5);
            CosmeticsManager.spawnParticle(loc,"SPELL_WITCH","END_ROD",6,0.4);
            if(list.size()>=16)continue;
            Item it=a.world.dropItem(loc,item(shardMat,"\u00a7dFragmento de Grieta","Recoge para recompensa"));
            it.setVelocity(new org.bukkit.util.Vector(0,0.12,0));
            it.setMetadata("emy_fracture_shard",new org.bukkit.metadata.FixedMetadataValue(this,a.id));
            list.add(it);
        }
    }
    private void clearFractureShards(Arena a){
        if(a==null)return;
        List<Item> list=fractureShardItems.remove(a.id);
        if(list!=null)for(Item it:list)if(it!=null&&it.isValid())it.remove();
    }
    private void applyVoidPulse(Arena a){
        if(a==null||a.world==null||a.relay==null)return;
        for(Match.Member mm:a.match.members()){
            Player pl=Bukkit.getPlayer(mm.id);
            if(pl==null||!mm.alive())continue;
            double dx=pl.getLocation().getX()-a.relay.getX();
            double dz=pl.getLocation().getZ()-a.relay.getZ();
            boolean inside=FractureEvents.isInsideVoidPulse(dx,dz);
            fractureEvents.setVoidPulseProtected(mm.id,inside);
            if(inside){
                effect(pl,"JUMP_BOOST","JUMP",60,1);
                effect(pl,"SLOW_FALLING","SLOW_FALLING",60,0);
            }
        }
    }
    private void clearVoidPulse(Arena a){
        if(a==null)return;
        for(Match.Member mm:a.match.members()){
            fractureEvents.setVoidPulseProtected(mm.id,false);
            Player pl=Bukkit.getPlayer(mm.id);
            if(pl!=null){
                PotionEffectType sf=effectType("SLOW_FALLING","SLOW_FALLING");
                if(sf!=null)try{pl.removePotionEffect(sf);}catch(Throwable ignored){}
            }
        }
    }
    private void clearFractureEventState(Arena a){
        if(a==null)return;
        restoreFractureCollapseBlocks(a);
        clearFractureShards(a);
        clearVoidPulse(a);
        clearFractureBridgeCells(a);
        fractureEvents.clearArena(a.id);
        fractureCards.clearArena(a.id);
    }
    private void expireFractureBridgeCells(Arena a){
        if(a==null||a.world==null)return;
        long nowMs=System.currentTimeMillis();
        for(FractureCards.BridgeCell c:fractureCards.popExpiredBridgeCells(nowMs)){
            World w=arenas.containsKey(c.arenaId)?arenas.get(c.arenaId).world:null;
            if(w==null)continue;
            Block bl=w.getBlockAt(c.x,c.y,c.z);
            if(bl.getType().name().contains("GLASS"))bl.setType(Material.AIR,false);
        }
        if(a.match.seconds()%4==0){
            for(int t=0;t<a.spawn.length;t++){
                if(fractureCards.isOverloaded(tKey(a,t),nowMs)){
                    for(Match.Member mm:a.match.members()){
                        if(mm.team==t&&mm.alive())a.match.rewardIncursion(mm.id,4);
                    }
                }
            }
        }
    }
    private void clearFractureBridgeCells(Arena a){
        if(a==null||a.world==null)return;
        for(FractureCards.BridgeCell c:fractureCards.popArenaBridgeCells(a.id)){
            Block bl=a.world.getBlockAt(c.x,c.y,c.z);
            if(bl.getType().name().contains("GLASS"))bl.setType(Material.AIR,false);
        }
    }
    @SuppressWarnings("deprecation")
    private void useFractureCard(Player p,Arena a,FractureCards.Card card,ItemStack hand){
        long now=System.currentTimeMillis();
        int rem=fractureCards.remainingCooldownSec(p.getUniqueId(),card,now);
        if(rem>0){
            String msgTxt=ChatColor.RED+"\u2717 "+card.title+" en recarga ("+rem+"s)";
            actionBarRouter.pushAlert(p.getUniqueId(),msgTxt,ActionBarRouter.P2_ALERT,now,1600L);
            MatchFeedback.action(p,msgTxt);
            return;
        }
        if(!fractureCards.tryUse(p.getUniqueId(),card,now))return;
        consumeOneInHand(p,hand);
        if(card==FractureCards.Card.VOID_STEP){
            org.bukkit.util.Vector dir=p.getLocation().getDirection().normalize().multiply(1.05);
            dir.setY(Math.max(0.28,Math.min(0.45,dir.getY()+0.28)));
            p.setVelocity(dir);
            effect(p,"SPEED","SPEED",50,1);
            CosmeticsManager.spawnParticle(p.getLocation().add(0,0.6,0),"PORTAL","PORTAL",14,0.45);
            Sound snd=resolveSound("ENTITY_ENDERMAN_TELEPORT","ENDERMAN_TELEPORT");
            if(snd!=null)try{p.playSound(p.getLocation(),snd,0.75f,1.3f);}catch(Throwable ignored){}
        }else if(card==FractureCards.Card.BRIDGE_EMERGENCY){
            Location base=p.getLocation().clone().add(0,-1,0);
            org.bukkit.util.Vector fwd=p.getLocation().getDirection().setY(0);
            if(fwd.lengthSquared()<0.01)fwd=new org.bukkit.util.Vector(0,0,1);
            fwd.normalize();
            Material glassMat=Studio.material("PURPLE_STAINED_GLASS","STAINED_GLASS");
            int placed=0;
            for(int step=1;step<=FractureCards.BRIDGE_MAX_BLOCKS;step++){
                int bx=(int)Math.floor(base.getX()+fwd.getX()*step);
                int by=(int)Math.floor(base.getY());
                int bz=(int)Math.floor(base.getZ()+fwd.getZ()*step);
                if(by<a.floor+1||Math.hypot(bx,bz)>a.radius-1)continue;
                Block bl=a.world.getBlockAt(bx,by,bz);
                if(bl.getType()!=Material.AIR)continue;
                boolean nearProtected=false;
                for(Location loc:a.anchor)if(loc!=null&&loc.distanceSquared(new Location(a.world,bx+0.5,by+0.5,bz+0.5))<9.0){nearProtected=true;break;}
                if(!nearProtected)for(Location loc:a.generator)if(loc!=null&&loc.distanceSquared(new Location(a.world,bx+0.5,by+0.5,bz+0.5))<6.25){nearProtected=true;break;}
                if(nearProtected)continue;
                bl.setType(glassMat,false);
                if(glassMat.name().equals("STAINED_GLASS")){try{bl.getClass().getMethod("setData",byte.class,boolean.class).invoke(bl,(byte)10,false);}catch(Throwable ignored){}}
                fractureCards.trackBridgeCell(a.id,bx,by,bz,now);
                placed++;
            }
            Sound snd=resolveSound("BLOCK_GLASS_PLACE","STEP_GLASS");
            if(snd!=null)try{p.playSound(p.getLocation(),snd,0.75f,1.2f);}catch(Throwable ignored){}
            MatchFeedback.action(p,ChatColor.LIGHT_PURPLE+"\u2726 Puente de Emergencia: "+placed+" bloques (8s)");
        }else if(card==FractureCards.Card.GRAVITY_WAVE){
            Match.Member self=a.match.member(p.getUniqueId());
            double rSq=FractureCards.GRAVITY_WAVE_RADIUS*FractureCards.GRAVITY_WAVE_RADIUS;
            for(Match.Member mm:a.match.members()){
                if(self!=null&&mm.team==self.team)continue;
                Player en=Bukkit.getPlayer(mm.id);
                if(en==null||!mm.alive()||en.getWorld()!=a.world)continue;
                if(en.getLocation().distanceSquared(p.getLocation())<=rSq){
                    org.bukkit.util.Vector push=en.getLocation().toVector().subtract(p.getLocation().toVector());
                    if(push.lengthSquared()<0.01)push=new org.bukkit.util.Vector(0,0,1);
                    push.normalize().multiply(1.15).setY(0.45);
                    en.setVelocity(push);
                }
            }
            CosmeticsManager.spawnParticle(p.getLocation().add(0,0.8,0),"PORTAL","END_ROD",18,1.2);
            Sound snd=resolveSound("ENTITY_ENDER_DRAGON_FLAP","ENDERDRAGON_WINGS");
            if(snd!=null)try{p.playSound(p.getLocation(),snd,0.85f,1.35f);}catch(Throwable ignored){}
        }else if(card==FractureCards.Card.AMETHYST_SHIELD){
            effect(p,"ABSORPTION","ABSORPTION",160,1);
            effect(p,"RESISTANCE","DAMAGE_RESISTANCE",120,0);
            CosmeticsManager.spawnParticle(p.getLocation().add(0,1.0,0),"SPELL_WITCH","END_ROD",14,0.55);
            Sound snd=resolveSound("BLOCK_AMETHYST_BLOCK_CHIME","LEVEL_UP");
            if(snd!=null)try{p.playSound(p.getLocation(),snd,0.9f,1.25f);}catch(Throwable ignored){}
        }else if(card==FractureCards.Card.FORGE_OVERLOAD){
            Match.Member self=a.match.member(p.getUniqueId());
            if(self!=null){
                fractureCards.activateOverload(tKey(a,self.team),now);
                String tMsg="\u00a7d\u2726 \u00a1Sobrecarga de Forja! \u00a7fDrop \u00d72 por 20s ("+p.getName()+")";
                for(Match.Member mm:a.match.members()){
                    if(mm.team==self.team){
                        Player pl=Bukkit.getPlayer(mm.id);
                        if(pl!=null)pl.sendMessage(tMsg);
                    }
                }
            }
            Sound snd=resolveSound("BLOCK_BEACON_ACTIVATE","LEVEL_UP");
            if(snd!=null)try{p.playSound(p.getLocation(),snd,0.9f,1.4f);}catch(Throwable ignored){}
        }
        String okMsg="\u00a7d\u2726 Carta activada: \u00a7f"+card.title;
        actionBarRouter.pushAlert(p.getUniqueId(),okMsg,ActionBarRouter.P2_ALERT,now,1800L);
    }
    private ItemStack createFractureRod(){
        ItemStack rod=item(Material.FISHING_ROD,ChatColor.AQUA+"Ca\u00f1a de Pescar PvP","Empuje t\u00e1ctico para PvP en FRACTURE");
        try{
            ItemMeta rm=rod.getItemMeta();
            if(rm!=null){rm.getClass().getMethod("setUnbreakable",boolean.class).invoke(rm,true);rod.setItemMeta(rm);}
        }catch(Throwable ignored){}
        return rod;
    }
    private ItemStack createFractureCardItem(FractureCards.Card c){
        return item(Material.PAPER,"\u00a7d"+c.title,
            "\u00a77"+c.shortEffect,
            "\u00a7eRecarga: \u00a7f"+c.cooldownSeconds+"s",
            "\u00a7aClic derecho para activar");
    }
    private static PotionEffectType effectType(String modern,String legacy){
        PotionEffectType type=PotionEffectType.getByName(modern);
        return type==null?PotionEffectType.getByName(legacy):type;
    }
    private static void effect(Player p,String modern,String legacy,int time,int amp){
        PotionEffectType type=effectType(modern,legacy);
        if(type!=null)p.addPotionEffect(new PotionEffect(type,time,amp),true);
    }
    private void cardEffects(Player p,Arena a,Match.Member m){
        Match g=a.match;Fracture f=g.fracture();boolean atBase=p.getLocation().distanceSquared(a.generator[m.team])<=36;
        boolean center=p.getLocation().distanceSquared(a.relay)<=36;
        if(g.card(m.id,PowerDraft.Card.LIGHTSTEP)&&!atBase&&f.core(m.team).carrier()==null)effect(p,"SPEED","SPEED",45,0);
        if(center&&(f.phase()==Fracture.Phase.FRACTURE||g.card(m.id,PowerDraft.Card.SKYBOUND))){
            effect(p,"JUMP_BOOST","JUMP",45,g.card(m.id,PowerDraft.Card.SKYBOUND)?1:0);
            if(f.phase()==Fracture.Phase.FRACTURE)effect(p,"SLOW_FALLING","SLOW_FALLING",35,0);
        }
        if(atBase&&g.card(m.id,PowerDraft.Card.RESTORER)&&g.seconds()%5==0&&p.getHealth()<p.getMaxHealth())p.setHealth(Math.min(p.getMaxHealth(),p.getHealth()+1));
    }
    private int woolCost(Player p,Arena a){return Math.max(1,(a.match.flux()==Match.Flux.ASCENSION?3:6)-(a.match.card(p.getUniqueId(),PowerDraft.Card.BRIDGEKIT)?2:0));}
    private static ItemStack draftToken(){return item(Material.NETHER_STAR,"Cartas de Fractura","Clic derecho para elegir poder");}
    private static boolean isDraftToken(ItemStack i){return i!=null&&i.getType()==Material.NETHER_STAR&&i.hasItemMeta()&&i.getItemMeta().hasDisplayName()&&i.getItemMeta().getDisplayName().equals(ChatColor.AQUA+"Cartas de Fractura");}
    private static final class DraftMenu implements InventoryHolder{
        final UUID owner;final IntConsumer pick;Inventory inv;
        DraftMenu(UUID owner,IntConsumer pick){this.owner=owner;this.pick=pick;}public Inventory getInventory(){return inv;}
    }
    private void openDraft(Player p,Arena a,PowerDraft.Offer o){
        Match game=a.match;UUID id=p.getUniqueId();IntConsumer callback=index->{Player target=Bukkit.getPlayer(id);if(target!=null)selectDraft(target,a,game,o.round,index);};
        if(nativeDraft!=null&&nativeDraft.show(p,o,callback))return;
        DraftPresenter javaUi=(player,offer,select)->{
            DraftMenu h=new DraftMenu(player.getUniqueId(),select);h.inv=Bukkit.createInventory(h,27,ChatColor.DARK_PURPLE+"FRACTURE | Cartas");
            Material[] icons={Material.PAPER,Material.BOOK,Material.NETHER_STAR};int[] slots={11,13,15};
            for(int i=0;i<3;i++){PowerDraft.Card c=offer.choices.get(i);h.inv.setItem(slots[i],item(icons[i],c.title,c.description));}
            player.openInventory(h.inv);return true;
        };
        javaUi.show(p,o,callback);
        for(int i=0;i<o.choices.size();i++)msg(p,(i+1)+": "+o.choices.get(i).title+" · "+o.choices.get(i).description);
    }
    private void selectDraft(Player p,Arena a,Match game,int round,int index){
        if(!p.isOnline()||arena(p)!=a||a.match!=game||!live(p,a))return;
        PowerDraft.Card c=game.chooseCard(p.getUniqueId(),round,index);msg(p,c==null?"Seleccion expirada o invalida":"Poder activo: "+c.title);
    }
    private static ItemStack phaseItem(){return item(Material.BLAZE_ROD,"Puente Fase","16 creditos · 6 bloques temporales");}
    private static boolean isPhase(ItemStack i){return i!=null&&i.getType()==Material.BLAZE_ROD&&i.hasItemMeta()&&i.getItemMeta().hasDisplayName()&&i.getItemMeta().getDisplayName().equals(ChatColor.AQUA+"Puente Fase");}
    private void phaseBridge(Player p,Arena a){
        if(a.mode==Match.Mode.CLASSIC||a.temporary.size()>=128||a.phaseCooldown.getOrDefault(p.getUniqueId(),0L)>ticks)return;
        Location l=p.getLocation();org.bukkit.util.Vector v=l.getDirection();int dx=0,dz=0;
        if(Math.abs(v.getX())>=Math.abs(v.getZ()))dx=v.getX()>=0?1:-1;else dz=v.getZ()>=0?1:-1;
        int made=0;long until=ticks+(a.match.flux()==Match.Flux.ASCENSION?15:9)+(a.match.card(p.getUniqueId(),PowerDraft.Card.PHASE)?4:0);
        for(int i=1;i<=6;i++){
            Block b=a.world.getBlockAt(l.getBlockX()+dx*i,l.getBlockY()-1,l.getBlockZ()+dz*i);
            if(!a.inside(b.getLocation())||b.getType()!=Material.AIR||a.temporary.size()>=128||a.placed.size()>=maxPlaced)break;
            Arena.Cell cell=new Arena.Cell(b);if(a.geometry!=null&&a.geometry.reserved(cell))break;boolean fresh=a.placed.add(cell);
            try{if(fresh)Journal.record(a,cell);}catch(IOException e){if(fresh)a.placed.remove(cell);break;}
            b.setType(Material.GLASS,false);a.temporary.put(cell,until);made++;
        }
        if(made>0){a.phaseCooldown.put(p.getUniqueId(),ticks+1);ItemStack held=p.getItemInHand();if(held.getAmount()==1)p.setItemInHand(new ItemStack(Material.AIR));else{held.setAmount(held.getAmount()-1);p.setItemInHand(held);}msg(p,"Puente fase activo por "+(until-ticks)+"s");}
        else msg(p,"No hay espacio para el puente fase");
    }
    private static final class Wizard implements InventoryHolder{
        final Arena arena;Inventory inv;Wizard(Arena a){arena=a;}@Override public Inventory getInventory(){return inv;}
    }
    private void wizard(Player p,Arena a){
        Wizard w=new Wizard(a);w.inv=Bukkit.createInventory(w,54,ChatColor.DARK_AQUA+"NEXO | Studio");
        for(int i=0;i<a.spawn.length;i++){
            int slot=i*5;w.inv.setItem(slot,item(Material.PAPER,"Equipo "+(i+1),"Marcadores de la base"));
            w.inv.setItem(slot+1,item(Material.COMPASS,"Spawn "+(i+1),a.spawn[i]==null?"Sin marcar":"Guardado"));
            w.inv.setItem(slot+2,item(Material.BEACON,"Nexo "+(i+1),a.anchor[i]==null?"Mira un bloque":"Guardado; mira un bloque para cambiar"));
            w.inv.setItem(slot+3,item(Material.GOLD_INGOT,"Generador "+(i+1),a.generator[i]==null?"Sin marcar":"Guardado"));
        }
        w.inv.setItem(40,item(Material.COMPASS,"Seleccion: inicio","Marca tu posicion"));
        w.inv.setItem(41,item(Material.COMPASS,"Seleccion: fin","Marca tu posicion"));
        w.inv.setItem(42,item(Material.PAPER,"Previsualizar plantilla","Tres bloques por delante"));
        w.inv.setItem(43,item(Material.EMERALD,"Aplicar vista previa","Solo sobre espacios libres"));
        w.inv.setItem(44,item(Material.REDSTONE,"Deshacer plantilla","Revierte la ultima aplicacion"));
        w.inv.setItem(46,item(Material.BOOK,"Cargar plantilla","Elige una plantilla guardada"));
        w.inv.setItem(45,item(Material.NETHER_STAR,"Relevo central",a.relay==null?"Sin marcar":"Guardado"));
        w.inv.setItem(49,item(Material.BOOK,"Validar",a.validate()==null?"Mapa valido":"Revisar marcadores"));
        w.inv.setItem(53,item(Material.EMERALD,"Salir y publicar","Solo si el mapa pasa la validacion"));
        p.openInventory(w.inv);
    }
    private static final class TemplateMenu implements InventoryHolder{
        final Arena arena;final List<String> ids;Inventory inv;
        TemplateMenu(Arena arena,List<String> ids){this.arena=arena;this.ids=ids;}
        public Inventory getInventory(){return inv;}
    }
    private void templateMenu(Player p,Arena a)throws IOException{
        List<String> ids=studioTemplates.ids();
        if(ids.isEmpty()){msg(p,"Sin plantillas guardadas");return;}
        TemplateMenu menu=new TemplateMenu(a,new ArrayList<>(ids.subList(0,Math.min(54,ids.size()))));
        menu.inv=Bukkit.createInventory(menu,54,ChatColor.DARK_AQUA+"EMY-BED | Plantillas");
        for(int i=0;i<menu.ids.size();i++)menu.inv.setItem(i,item(Material.BOOK,menu.ids.get(i),"Cargar plantilla"));
        p.openInventory(menu.inv);
    }
    private static final class Shop implements InventoryHolder {
        final Arena arena;
        final Match match;
        final UUID owner;
        final ShopProfile profile;
        int activeTab=0;
        final Map<Integer,String> rendered=new HashMap<>();
        Inventory inv;
        Shop(Arena arena,UUID owner,ShopProfile profile){
            this.arena=arena;this.match=arena.match;this.owner=owner;this.profile=profile;
        }
        @Override public Inventory getInventory(){return inv;}
    }
    private static final int RESTOCK_SLOT=53;
    private static final long SHOP_COOLDOWN_NANOS=175_000_000L;
    private static final String[] SHOP_TAB_LABELS={"Compra rapida","Combate y armaduras","Utilidades","Favoritos","Bloques","Herramientas","Mejoras"};
    private static final class Offer {
        final Material icon;
        final String label;
        final int credits;
        final ClassicEconomy.Price price;
        final int amount;
        Offer(Material icon,String label,int amount,int credits,ClassicEconomy.Price price){
            this.icon=icon;this.label=label;this.amount=amount;this.credits=credits;this.price=price;
        }
        ItemStack stack(){return icon==Material.BLAZE_ROD?phaseItem():new ItemStack(icon,amount);}
    }
    private void showTop(CommandSender s){
        if(results==null){msg(s,"Rankings no disponibles");return;}
        List<Results.Entry> top=results.topEntries(5);
        msg(s,ChatColor.GOLD+"=== EMY-BED RANKINGS ===");
        if(top.isEmpty()){msg(s,"Sin partidas registradas todavia (las pruebas TEST no puntuan).");return;}
        int rank=1;
        for(Results.Entry entry:top){
            OfflinePlayer op=Bukkit.getOfflinePlayer(entry.id);
            String name=op!=null&&op.getName()!=null?op.getName():entry.id.toString().substring(0,8);
            String color=rank==1?ChatColor.GOLD+"":(rank==2?ChatColor.GRAY+"":(rank==3?ChatColor.YELLOW+"":ChatColor.WHITE+""));
            msg(s,color+"#"+rank+" "+name+ChatColor.DARK_GRAY+" | "+ChatColor.GREEN+entry.wins+"V "+ChatColor.RED+entry.kills+"B "+ChatColor.GRAY+entry.matches+"P");
            rank++;
        }
    }
    private static boolean isLobbyItem(ItemStack i){return i!=null&&i.hasItemMeta()&&i.getItemMeta().hasDisplayName()&&i.getItemMeta().getDisplayName().startsWith(ChatColor.AQUA+"EMY | ");}
    private void openVictoryAnimationsGui(Player p){
        Inventory inv=Bukkit.createInventory(null,27,VictoryAnimationRegistry.GUI_TITLE);
        ItemStack bg=glassPane(false);
        for(int i=0;i<27;i++)inv.setItem(i,bg);
        VictoryAnimationRegistry.VictoryAnimationType[] all=VictoryAnimationRegistry.VictoryAnimationType.values();
        int[] sl={10,11,13,15,16};
        Material[] mats={Studio.material("FIREWORK_ROCKET","FIREWORK"),Material.NETHER_STAR,Material.GOLD_INGOT,Material.ENDER_PEARL,Studio.material("ORANGE_WOOL","WOOL")};
        long bal=economyManager==null?0L:economyManager.balance(p.getUniqueId());
        for(int i=0;i<all.length&&i<sl.length;i++){
            VictoryAnimationRegistry.VictoryAnimationType vt=all[i];
            inv.setItem(sl[i],item(mats[i],"\u00a76\u2726 "+vt.displayName,"\u00a77"+vt.description,victoryAnims.statusLine(p.getUniqueId(),vt),"\u00a77Saldo: \u00a7e"+bal+" Monedas"));
        }
        inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar"));
        p.openInventory(inv);
    }
    private void openBlitzAbilityVoteGui(Player p,Arena a){
        if(a==null||(a.match.state()!=Match.State.WAITING&&a.match.state()!=Match.State.COUNTDOWN))return;
        BlitzAbilityVoteMenu menu=new BlitzAbilityVoteMenu(a,p.getUniqueId());
        menu.inv=Bukkit.createInventory(menu,27,BlitzAbilityVote.GUI_TITLE);
        ItemStack bg=glassPane(false);
        for(int i=0;i<27;i++)menu.inv.setItem(i,bg);
        BlitzAbilityVote.Ability myVote=blitzAbilityVote.voteOf(a.id,p.getUniqueId());
        BlitzAbilityVote.Ability forced=blitzAbilityVote.forcedOf(a.id);
        int total=blitzAbilityVote.totalVotes(a.id);
        menu.inv.setItem(4,item(Material.NETHER_STAR,"\u00a76\u00a7lVotar Habilidad BLITZ",
            "\u00a771 voto por jugador (cambiables hasta iniciar)",
            "\u00a77Votos totales: \u00a7e"+total+(forced!=null?" \u00a78| \u00a7cForzada: "+forced.displayName:" \u00a78| \u00a77Empate: orden / 0 votos: Modo Puro")));
        BlitzAbilityVote.Ability[] all=BlitzAbilityVote.Ability.values();
        int[] slots=BlitzAbilityVote.GUI_SLOTS;
        for(int i=0;i<all.length&&i<slots.length;i++){
            BlitzAbilityVote.Ability ab=all[i];
            int cnt=blitzAbilityVote.countFor(a.id,ab);
            int pct=blitzAbilityVote.percentFor(a.id,ab);
            boolean chosen=(myVote==ab);
            Material mat=Studio.material(ab.modernIcon,ab.legacyIcon);
            if(mat==null)mat=Material.GOLD_INGOT;
            ItemStack it=item(mat,(chosen?"\u00a7a\u2713 ":"\u00a76\u2726 ")+ab.displayName,
                "\u00a77"+ab.line1,
                "\u00a77"+ab.line2,
                "\u00a78\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500",
                "\u00a7eVotos: \u00a7f"+cnt+" \u00a77("+pct+"%)",
                chosen?"\u00a7a\u2713 Tu voto actual":"\u00a7e\u25b8 Clic para votar");
            if(chosen){
                try{
                    ItemMeta im=it.getItemMeta();
                    if(im!=null){
                        org.bukkit.enchantments.Enchantment glow=org.bukkit.enchantments.Enchantment.getByName("DURABILITY");
                        if(glow==null)glow=org.bukkit.enchantments.Enchantment.getByName("UNBREAKING");
                        if(glow!=null)im.addEnchant(glow,1,true);
                        it.setItemMeta(im);
                    }
                }catch(Throwable ignored){}
            }
            menu.inv.setItem(slots[i],it);
        }
        menu.inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar","Cerrar votaci\u00f3n"));
        p.openInventory(menu.inv);
    }
    private void openBlitzChestsGui(Player p){
        Inventory inv=Bukkit.createInventory(null,27,BLITZ_CHESTS_TITLE);
        ItemStack bg=glassPane(false);
        for(int i=0;i<27;i++)inv.setItem(i,bg);
        BlitzChests.BlitzChestType[] all=BlitzChests.BlitzChestType.values();
        int[] sl={11,13,15};
        Material[] mats={Material.CHEST,Material.GOLD_BLOCK,Studio.material("TNT","TNT")};
        long bal=economyManager==null?0L:economyManager.balance(p.getUniqueId());
        for(int i=0;i<all.length&&i<sl.length;i++){
            BlitzChests.BlitzChestType ct=all[i];
            boolean owned=blitzChests.isUnlocked(p.getUniqueId(),ct);
            String st=owned?"\u00a7aDesbloqueada \u2713 \u00b7 V\u00f3tala en BLITZ":"\u00a76Precio: \u00a7e"+ct.price+" Monedas";
            inv.setItem(sl[i],item(mats[i],(owned?"\u00a7a":"\u00a76")+ct.displayName,"\u00a77"+ct.description,st,"\u00a77Saldo: \u00a7e"+bal+" Monedas"));
        }
        inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar"));
        p.openInventory(inv);
    }
    private String blitzChestKey(Arena a,int x,int y,int z){return a.id+":"+x+":"+y+":"+z;}
    private boolean isBlitzConnectorChest(Arena a,Block b){
        if(a==null||b==null||a.relay==null)return false;
        String tn=b.getType().name();
        if(!tn.equals("CHEST")&&!tn.equals("TRAPPED_CHEST"))return false;
        double cx=b.getX()+0.5,cz=b.getZ()+0.5;
        double dMid=Math.hypot(cx-a.relay.getX(),cz-a.relay.getZ());
        if(dMid<=16.0)return false;
        for(Location sp:a.spawn){
            if(sp==null)continue;
            if(Math.hypot(cx-sp.getX(),cz-sp.getZ())<=12.0)return false;
        }
        return true;
    }
    private int closestTeamTo(Arena a,int x,int z){
        int best=0;double bd=Double.MAX_VALUE;
        for(int t=0;t<a.spawn.length;t++){
            Location sp=a.spawn[t];if(sp==null)continue;
            double d=Math.hypot(x+0.5-sp.getX(),z+0.5-sp.getZ());
            if(d<bd){bd=d;best=t;}
        }
        return best;
    }
    private void clearBlitzChestHolos(String arenaId){
        String pfx=arenaId+":";
        Iterator<Map.Entry<String,List<ArmorStand>>> it=blitzChestHolos.entrySet().iterator();
        while(it.hasNext()){
            Map.Entry<String,List<ArmorStand>> en=it.next();
            if(en.getKey().startsWith(pfx)){
                for(ArmorStand as:en.getValue())if(as!=null&&as.isValid())as.remove();
                it.remove();
            }
        }
        blitzChestOwners.entrySet().removeIf(en->en.getKey().startsWith(pfx));
    }
    private void spawnBlitzBridgeChests(Arena a){
        clearBlitzChestHolos(a.id);
        if(a==null||a.world==null||a.relay==null)return;
        int ry=a.relay.getBlockY();
        Set<String> seen=new HashSet<>();
        for(int t=0;t<a.spawn.length;t++){
            Location sp=a.spawn[t];if(sp==null)continue;
            int mx=(int)Math.round((sp.getX()+a.relay.getX())*0.5);
            int mz=(int)Math.round((sp.getZ()+a.relay.getZ())*0.5);
            for(int dx=-14;dx<=14;dx++)for(int dz=-14;dz<=14;dz++)for(int dy=-4;dy<=8;dy++){
                Block b=a.world.getBlockAt(mx+dx,ry+dy,mz+dz);
                if(!isBlitzConnectorChest(a,b))continue;
                String cell=b.getX()+":"+b.getY()+":"+b.getZ();
                if(!seen.add(cell))continue;
                int owner=closestTeamTo(a,b.getX(),b.getZ());
                String key=blitzChestKey(a,b.getX(),b.getY(),b.getZ());
                blitzChestOwners.put(key,owner);
                BlitzChests.BlitzChestType ct=blitzChests.activeTypeForTeam(a.id,owner);
                spawnBlitzChestHolo(a,key,b.getLocation().add(0.5,1.35,0.5),ct);
            }
        }
    }
    private void spawnBlitzChestHolo(Arena a,String key,Location loc,BlitzChests.BlitzChestType ct){
        List<ArmorStand> list=new ArrayList<>(2);
        String[] lines={"\u00a76\u2726 CAJA FUERTE","\u00a7e"+ct.displayName+" \u00a78\u00b7 \u00a77Clic derecho"};
        for(int i=0;i<lines.length;i++){
            Location l=loc.clone().add(0,(lines.length-1-i)*0.28,0);
            spawningPluginEntity=true;
            try{
                ArmorStand as=(ArmorStand)a.world.spawnEntity(l,EntityType.ARMOR_STAND);
                as.setVisible(false);as.setGravity(false);as.setBasePlate(false);as.setSmall(true);
                as.setCustomName(lines[i]);as.setCustomNameVisible(true);
                try{as.setMarker(true);}catch(Throwable ignored){}
                try{as.getClass().getMethod("setInvulnerable",boolean.class).invoke(as,true);}catch(Throwable ignored){}
                list.add(as);
            }catch(Throwable ignored){}finally{spawningPluginEntity=false;}
        }
        blitzChestHolos.put(key,list);
    }
    private boolean handleBlitzBridgeChestClick(Player p,Arena a,Block b){
        if(!isBlitzConnectorChest(a,b))return false;
        String cell=b.getX()+":"+b.getY()+":"+b.getZ();
        String key=blitzChestKey(a,b.getX(),b.getY(),b.getZ());
        if(!blitzChests.claim(a.id,cell)){
            actionBarRouter.pushAlert(p.getUniqueId(),"\u00a77Esta caja fuerte ya fue cobrada.",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
            return true;
        }
        List<ArmorStand> holos=blitzChestHolos.remove(key);
        if(holos!=null)for(ArmorStand as:holos)if(as!=null&&as.isValid())as.remove();
        int owner=blitzChestOwners.getOrDefault(key,closestTeamTo(a,b.getX(),b.getZ()));
        BlitzChests.BlitzChestType ct=blitzChests.activeTypeForTeam(a.id,owner);
        BlitzChests.Reward rw=BlitzChests.rollReward(ct,fractureRng.nextInt(100));
        Match.Member clickerMem=a.match.member(p.getUniqueId());
        int clickerTeam=clickerMem==null?owner:clickerMem.team;
        List<Match.Member> recipients=new ArrayList<>();
        for(Match.Member mm:a.match.members()){
            if(mm.team==clickerTeam&&mm.alive())recipients.add(mm);
        }
        if(recipients.isEmpty()&&clickerMem!=null)recipients.add(clickerMem);
        boolean isTeamMode=recipients.size()>1;
        long nowMs=System.currentTimeMillis();
        String rewardShort=rw.gold>0?("+"+rw.gold+" Oro"+(rw.goldenApple?" + Manzana Dorada":""))
                :(rw.goldenApple&&rw.fireCharge?"Manzana Dorada + Fireball"
                :(rw.fireCharge?"Fireball + "+rw.teamWool+" Bloques"
                :(rw.kind==BlitzChests.RewardKind.SPEED_BUFF?"Velocidad II (12s)":"Absorci\u00f3n I (15s)")));
        for(Match.Member rm:recipients){
            int addedGold=0;
            if(rw.gold>0){
                addedGold=a.match.grantBlitzGold(rm.id,blitzMillionaire.applyMultiplier(rm.id,BlitzMillionaire.GoldSource.GENERATOR,rw.gold));
                if(rm.credits()>=Blitz2Rules.DEBT_RESET_GOLD)blitz2Rules.resetDebtFalls(rm.id);
                blitz2Rules.checkBankruptcy(rm.id,rm.credits(),nowMs);
            }
            Player rp=Bukkit.getPlayer(rm.id);
            if(rp==null||!rp.isOnline())continue;
            if(rw.goldenApple){
                Map<Integer,ItemStack> left=rp.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE,1));
                for(ItemStack ov:left.values())if(a.world!=null)a.world.dropItemNaturally(rp.getLocation(),ov);
            }
            if(rw.fireCharge){
                Map<Integer,ItemStack> left=rp.getInventory().addItem(new ItemStack(Studio.material("FIRE_CHARGE","FIREBALL"),1));
                for(ItemStack ov:left.values())if(a.world!=null)a.world.dropItemNaturally(rp.getLocation(),ov);
            }
            if(rw.teamWool>0){
                Map<Integer,ItemStack> left=rp.getInventory().addItem(teamBlock(false,rm.team,rw.teamWool));
                for(ItemStack ov:left.values())if(a.world!=null)a.world.dropItemNaturally(rp.getLocation(),ov);
            }
            if(rw.kind==BlitzChests.RewardKind.SPEED_BUFF){
                PotionEffectType spd=effectType("SPEED","SPEED");
                if(spd!=null)rp.addPotionEffect(new PotionEffect(spd,240,1));
            }else if(rw.kind==BlitzChests.RewardKind.ABSORPTION_BUFF){
                PotionEffectType abs=effectType("ABSORPTION","ABSORPTION");
                if(abs!=null)rp.addPotionEffect(new PotionEffect(abs,300,0));
            }
            if(isTeamMode)rp.sendMessage(EndgameAndTieBreak.formatSafeChestTeamMsg(p.getName(),rewardShort));
            actionBarRouter.pushAlert(rm.id,rw.actionBar,ActionBarRouter.P2_ALERT,nowMs,2600L);
            Hud rh=huds.get(rm.id);
            if(rh!=null)try{rh.update(rp,a,rm,experience.directorFor(rm.id,40),scoreboardTitleAnim());}catch(Throwable ignored){}
        }
        Sound snd=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
        if(snd!=null)p.playSound(b.getLocation().add(0.5,0.5,0.5),snd,0.9f,1.25f);
        try{if(a.world!=null)a.world.playEffect(b.getLocation().add(0.5,0.9,0.5),Effect.MOBSPAWNER_FLAMES,0);}catch(Throwable ignored){}
        if(rw.kind==BlitzChests.RewardKind.JACKPOT)broadcastRaw(a,"\u00a76\u2726 \u00a1JACKPOT! \u00a7f"+p.getName()+" abri\u00f3 una Caja Fuerte y gan\u00f3 \u00a7e+40 Oro + 1 Manzana Dorada");
        return true;
    }
    private void openRiftDeckGui(Player p){
        Inventory inv=Bukkit.createInventory(null,27,RIFT_DECK_TITLE);
        ItemStack bg=glassPane(false);
        for(int i=0;i<27;i++)inv.setItem(i,bg);
        PassiveRiftCards.Card active=passiveRiftCards.activeCard(p.getUniqueId());
        PassiveRiftCards.Card[] all=PassiveRiftCards.Card.values();
        int[] sl={10,11,13,15,16};
        long bal=economyManager==null?0L:economyManager.balance(p.getUniqueId());
        for(int i=0;i<all.length&&i<sl.length;i++){
            PassiveRiftCards.Card c=all[i];
            boolean owned=passiveRiftCards.isUnlocked(p.getUniqueId(),c);
            boolean eq=c==active;
            String status=eq?"\u00a7aEquipada \u2713":(owned?"\u00a7bClic para equipar":"\u00a76Precio: \u00a7e"+c.price+" monedas");
            inv.setItem(sl[i],item(eq?Material.ENCHANTED_BOOK:Material.BOOK,(eq?"\u00a7a":"\u00a7d")+c.displayName,"\u00a77"+c.description,status,"\u00a77Saldo: \u00a7e"+bal));
        }
        inv.setItem(22,item(Material.BARRIER,ChatColor.RED+"Cerrar"));
        p.openInventory(inv);
    }
    private void giveLobbyHotbar(Player p){
        if(p==null)return;
        PlayerInventory inv=p.getInventory();
        inv.clear();
        if(getConfig().getBoolean("features.party-item-in-lobby",true))inv.setItem(2,PartyManager.createHotbarItem());
        inv.setItem(4,item(Material.EMERALD,"\u00a7aCosm\u00e9ticos \u00a78(\u00a77Clic der.\u00a78)","\u00a77Efectos, globos y monedas"));
        inv.setItem(6,item(Material.REDSTONE,"\u00a7eVolver al Hub","\u00a77Clic derecho para salir al Hub"));
    }
    private static void syncTeamWool(Player p,int teamIdx){
        if(p==null||teamIdx<0)return;
        Material wMat=Material.matchMaterial(BedMaterialAdapter.normalizeColor(BedMaterialAdapter.defaultColorForTeam(teamIdx))+"_WOOL");
        if(wMat==null)wMat=Studio.material("WHITE_WOOL","WOOL");
        ItemStack wool=new ItemStack(wMat,1);
        ItemMeta wm=wool.getItemMeta();
        if(wm!=null){wm.setDisplayName(ChatColor.AQUA+"EMY | Equipo ("+ExperienceService.teamName(teamIdx)+")");wm.setLore(Collections.singletonList(ChatColor.GRAY+"Clic derecho: elegir equipo"));wool.setItemMeta(wm);}
        p.getInventory().setItem(0,wool);
    }
    private static void giveWaitingHotbar(Player p){
        if(p==null)return;
        PlayerInventory inv=p.getInventory();
        inv.setItem(0,item(Studio.material("WHITE_WOOL","WOOL"),"EMY | Equipo","Clic derecho: elegir equipo"));
        inv.setItem(4,item(Material.PAPER,"EMY | Votaciones","Clic derecho: votar modo y combate"));
        Material leaveMat=Material.matchMaterial("RED_BED");
        if(leaveMat==null)leaveMat=Material.matchMaterial("BED");
        if(leaveMat==null)leaveMat=Material.REDSTONE;
        inv.setItem(8,item(leaveMat,"EMY | Salir","Clic derecho: volver al lobby"));
    }
    private static ItemStack item(Material m,String name,String... lore){
        ItemStack i=new ItemStack(m);
        ItemMeta meta=i.getItemMeta();
        String dn=name==null?"":name;
        meta.setDisplayName(dn.startsWith("\u00a7")?dn:(ChatColor.AQUA+dn));
        List<String> lines=new ArrayList<>();
        for(String entry:lore)if(entry!=null)for(String line:entry.split("\n"))lines.add(line.startsWith("\u00a7")?line:(ChatColor.GRAY+line));
        meta.setLore(lines);
        try{meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES,ItemFlag.HIDE_ENCHANTS);}catch(Throwable ignored){}
        try{meta.addItemFlags(ItemFlag.valueOf("HIDE_POTION_EFFECTS"));}catch(Throwable ignored){}
        try{meta.addItemFlags(ItemFlag.valueOf("HIDE_ADDITIONAL_TOOLTIP"));}catch(Throwable ignored){}
        i.setItemMeta(meta);
        return i;
    }
    private Offer defaultOffer(Player player,Arena a,ShopProfile.Product product){
        switch(product){
            case PHASE: return a.mode==Match.Mode.CLASSIC?null:new Offer(Material.BLAZE_ROD,"Puente Fase",1,16,null);
            case WOOL: return new Offer(bridge(),"Lana x32",32,woolCost(player,a),a.physical()?ClassicEconomy.Price.WOOL:null);
            case SWORD: return new Offer(Material.IRON_SWORD,"Espada de hierro",1,18,a.physical()?ClassicEconomy.Price.SWORD:null);
            case ARMOR: return new Offer(Material.IRON_CHESTPLATE,"Armadura de hierro",1,25,a.physical()?ClassicEconomy.Price.ARMOR:null);
            case APPLE: return new Offer(Material.GOLDEN_APPLE,"Manzana dorada",1,12,a.physical()?ClassicEconomy.Price.APPLE:null);
            case WOOD: return new Offer(Studio.material("OAK_PLANKS","WOOD"),"Madera x16",16,10,new ClassicEconomy.Price(Material.GOLD_INGOT,4,"oro"));
            case END_STONE: return new Offer(Studio.material("END_STONE","ENDER_STONE"),"Piedra del End x12",12,12,new ClassicEconomy.Price(Material.IRON_INGOT,24,"hierro"));
            case GLASS: return new Offer(Material.GLASS,"Vidrio defensivo x4",4,12,new ClassicEconomy.Price(Material.IRON_INGOT,12,"hierro"));
            case OBSIDIAN: return new Offer(Material.OBSIDIAN,"Obsidiana x4",4,40,new ClassicEconomy.Price(Material.EMERALD,4,"esmeraldas"));
            case LADDER: return new Offer(Material.LADDER,"Escaleras x8",8,4,new ClassicEconomy.Price(Material.IRON_INGOT,4,"hierro"));
            case PICKAXE: return new Offer(Material.IRON_PICKAXE,"Pico de hierro",1,12,new ClassicEconomy.Price(Material.IRON_INGOT,16,"hierro"));
            case AXE: return new Offer(Material.IRON_AXE,"Hacha de hierro",1,12,new ClassicEconomy.Price(Material.IRON_INGOT,16,"hierro"));
            case SHEARS: return new Offer(Material.SHEARS,"Tijeras",1,10,new ClassicEconomy.Price(Material.IRON_INGOT,20,"hierro"));
            case BOW: return !ClassicBed.supported()?null:new Offer(Material.BOW,"Arco",1,24,new ClassicEconomy.Price(Material.GOLD_INGOT,12,"oro"));
            case ARROWS: return new Offer(Material.ARROW,"Flechas x8",8,5,new ClassicEconomy.Price(Material.GOLD_INGOT,2,"oro"));
            default: throw new IllegalArgumentException("Producto desconocido");
        }
    }
    private static String currencyDisplay(Material m){
        if(m==Material.IRON_INGOT)return ChatColor.WHITE+"Hierro";
        if(m==Material.GOLD_INGOT)return ChatColor.GOLD+"Oro";
        if(m==Material.DIAMOND)return ChatColor.AQUA+"Diamante";
        if(m==Material.EMERALD)return ChatColor.GREEN+"Esmeralda";
        return m==null?"":m.name().toLowerCase(Locale.ROOT);
    }
    private Offer offer(Player p,Arena a,Offer base,String key){
        if(base==null||!getConfig().getBoolean(key+"enabled",true))return null;
        int amount=getConfig().getInt(key+"amount",base.amount);
        int credits=getConfig().getInt(key+"credits",base.credits);
        ClassicEconomy.Price price=base.price;
        if(price!=null){
            Material currency=Material.matchMaterial(getConfig().getString(key+"currency",price.material.name()));
            int cost=getConfig().getInt(key+"cost",price.amount);
            if(!Arrays.asList(Material.IRON_INGOT,Material.GOLD_INGOT,Material.DIAMOND,Material.EMERALD).contains(currency)||cost<1||cost>4096)return null;
            price=new ClassicEconomy.Price(currency,cost,currencyDisplay(currency));
        }
        if(amount<1||amount>base.icon.getMaxStackSize()||credits<1||credits>4096)return null;
        return new Offer(base.icon,base.label.replaceAll(" x[0-9]+$","")+" x"+amount,amount,credits,a.physical()?price:null);
    }
    private Offer offer(Player p,Arena a,ShopProfile.Product product){
        return offer(p,a,defaultOffer(p,a,product),"shop."+product.name().toLowerCase(Locale.ROOT)+".");
    }
    private boolean buildMaterial(Material type){
        return type==bridge()||isTeamWoolOrClay(type)||type==Studio.material("OAK_PLANKS","WOOD")
                ||type==Studio.material("END_STONE","ENDER_STONE")||type==Material.GLASS
                ||type==Material.OBSIDIAN||type==Material.LADDER||type==Material.SPONGE;
    }
    private void shop(Player p,Arena a){
        if(a.mode==Match.Mode.BLITZ){openBlitzShopMenu(p,a,0);return;}
        InventoryHolder top=p.getOpenInventory().getTopInventory().getHolder();
        if(top instanceof Shop&&validShop(p,(Shop)top)){
            renderShop(p,(Shop)top);
            return;
        }
        UUID id=p.getUniqueId();
        ShopProfile profile=new ShopProfile(new File(getDataFolder(),"shop-profiles/"+id+".yml").toPath());
        try{profile.load();}
        catch(IOException|org.bukkit.configuration.InvalidConfigurationException ex){
            getLogger().warning("No se pudo leer el perfil SmartShop de "+id+": "+ex.getMessage());
            msg(p,"No se pudieron cargar tus preferencias de tienda.");
            return;
        }
        Shop holder=new Shop(a,id,profile);
        holder.activeTab=0;
        holder.profile.category=ShopProfile.Category.ALL;
        String shopModeKey=a.mode==Match.Mode.BLITZ?"blitz":(a.mode==Match.Mode.FRACTURE?"fracture":"classic");
        String shopTitle=yamlText("shops/"+shopModeKey+".yml","title","\u00a78EMY \u00a77\u25b8 \u00a71\u00a7lTIENDA");
        holder.inv=Bukkit.createInventory(holder,54,shopTitle);
        renderShop(p,holder);
        p.openInventory(holder.inv);
    }
    private boolean validShop(Player p,Shop shop){
        return p.isOnline()&&shop.owner.equals(p.getUniqueId())&&arena(p)==shop.arena
                &&shop.match==shop.arena.match&&p.hasPermission("recodex.bedwars.play")&&canShop(p,shop.arena);
    }
    private ItemStack buildClassicOfferItem(io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef def,int team,io.recodex.bedwars.platform.shop.PlayerLoadout l,boolean sharp,int prot){
        switch(def.specialType){
            case TEAM_WOOL: return teamBlock(false,team,def.amount);
            case TEAM_CLAY: return teamBlock(true,team,def.amount);
            case KB_STICK: {
                ItemStack st=new ItemStack(Material.STICK,1);
                applyEnchant(st,"KNOCKBACK","KNOCKBACK",1);
                return st;
            }
            case BOW_POWER: {
                ItemStack st=new ItemStack(Material.BOW,1);
                applyEnchant(st,"POWER","ARROW_DAMAGE",1);
                return st;
            }
            case BOW_POWER_PUNCH: {
                ItemStack st=new ItemStack(Material.BOW,1);
                applyEnchant(st,"POWER","ARROW_DAMAGE",1);
                applyEnchant(st,"PUNCH","ARROW_KNOCKBACK",1);
                return st;
            }
            case POTION_SPEED: return makeClassicPotion("Velocidad II (45s)",effectType("SPEED","SPEED"),900,1);
            case POTION_JUMP: return makeClassicPotion("Salto V (45s)",effectType("JUMP_BOOST","JUMP"),900,4);
            case POTION_INVIS: return makeClassicPotion("Invisibilidad (30s)",effectType("INVISIBILITY","INVISIBILITY"),600,0);
            case MAGIC_MILK: {
                ItemStack st=new ItemStack(Material.MILK_BUCKET,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Leche M\u00e1gica");m.setLore(Collections.singletonList(ChatColor.GRAY+"Inmune a trampas (30s)"));st.setItemMeta(m);}
                return st;
            }
            case CLUTCH_PAD: {
                ItemStack st=new ItemStack(Material.GLASS,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Cristal de Emergencia");m.setLore(Collections.singletonList(ChatColor.GRAY+"Clic derecho: plataforma 3s"));st.setItemMeta(m);}
                return st;
            }
            case RECALL: {
                ItemStack st=new ItemStack(Material.FEATHER,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Regreso a Base");m.setLore(Arrays.asList(ChatColor.GRAY+"Mantente quieto (5 s)",ChatColor.DARK_GRAY+"Se cancela al moverte o daño."));st.setItemMeta(m);}
                return st;
            }
            case POPUP_TOWER: {
                ItemStack st=new ItemStack(Material.CHEST,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Torre Compacta");m.setLore(Collections.singletonList(ChatColor.GRAY+"Clic derecho: despliegue r\u00e1pido"));st.setItemMeta(m);}
                return st;
            }
            case BED_BUG: {
                ItemStack st=new ItemStack(resolveMat("SNOWBALL","SNOW_BALL"),1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Pez de Plata");m.setLore(Collections.singletonList(ChatColor.GRAY+"Clic derecho: aliado 15s"));st.setItemMeta(m);}
                return st;
            }
            case GOLEM: {
                ItemStack st=new ItemStack(resolveMat("IRON_GOLEM_SPAWN_EGG","MONSTER_EGG"),1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Golem Defensor");m.setLore(Arrays.asList("\u00a77M\u00e1x. 3 activos por equipo","\u00a77(l\u00edmite de soporte de base)"));st.setItemMeta(m);}
                return st;
            }
            case TRAP_WEB: {
                ItemStack st=new ItemStack(resolveMat("SNOWBALL","SNOW_BALL"),1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Red de Retenci\u00f3n");m.setLore(Arrays.asList(io.recodex.bedwars.platform.shop.ClassicMechanics.TRAP_WEB_LORE));st.setItemMeta(m);}
                return st;
            }
            case SLIME_PAD: {
                ItemStack st=new ItemStack(Material.SLIME_BLOCK,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Slime Pad");m.setLore(Collections.singletonList(ChatColor.GRAY+"Trampol\u00edn 1 uso (15s)"));st.setItemMeta(m);}
                return st;
            }
            case BRIDGE_ANCHOR: {
                ItemStack st=new ItemStack(Material.OBSIDIAN,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Ancla de Puente");m.setLore(Collections.singletonList(ChatColor.GRAY+"20s anti-TNT/Fireball"));st.setItemMeta(m);}
                return st;
            }
            case DECOY_BELL: {
                ItemStack st=new ItemStack(Material.NOTE_BLOCK,1);
                ItemMeta m=st.getItemMeta();if(m!=null){m.setDisplayName(ChatColor.AQUA+"Se\u00f1uelo de Sonido");m.setLore(Collections.singletonList(ChatColor.GRAY+"Pasos falsos 3s (cd 8s)"));st.setItemMeta(m);}
                return st;
            }
            default: break;
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SWORD)return makeSword(def.tierWeight,sharp);
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE)return makePickaxe(Math.max(1,l.pickaxeTier()+1));
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE)return makeAxe(Math.max(1,l.axeTier()+1));
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SHEARS)return makeShears();
        Material mat=resolveMat(def.materialModern,def.materialLegacy);
        return new ItemStack(mat,def.amount);
    }
    private static ItemStack makeClassicPotion(String name,PotionEffectType type,int durationTicks,int amp){
        ItemStack st=new ItemStack(Material.POTION,1);
        ItemMeta meta=st.getItemMeta();
        if(meta instanceof org.bukkit.inventory.meta.PotionMeta&&type!=null){
            org.bukkit.inventory.meta.PotionMeta pm=(org.bukkit.inventory.meta.PotionMeta)meta;
            try{pm.addCustomEffect(new PotionEffect(type,durationTicks,amp),true);}catch(Throwable ignored){}
            pm.setDisplayName(ChatColor.AQUA+name);
            st.setItemMeta(pm);
        }
        return st;
    }
    private boolean isTrapWeb(ItemStack it){return it!=null&&it.getType().name().contains("SNOW")&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Retenci");}
    private boolean isSlimePad(ItemStack it){return it!=null&&it.getType()==Material.SLIME_BLOCK&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Slime");}
    private boolean isBridgeAnchor(ItemStack it){return it!=null&&it.getType()==Material.OBSIDIAN&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Ancla");}
    private boolean isDecoyBell(ItemStack it){return it!=null&&it.getType()==Material.NOTE_BLOCK&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Se\u00f1uelo");}
    private boolean isPopupTower(ItemStack it){return it!=null&&it.getType()==Material.CHEST&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Torre");}
    private boolean isGolemEgg(ItemStack it){return it!=null&&it.getType().name().contains("EGG")&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Golem");}
    private boolean isBedBugBall(ItemStack it){return it!=null&&it.getType().name().contains("SNOW")&&it.hasItemMeta()&&it.getItemMeta().hasDisplayName()&&it.getItemMeta().getDisplayName().contains("Pez");}
    private void deployCompactTower(Player p,Arena a){
        int team=a.match.member(p.getUniqueId()).team;
        ItemStack wool=teamBlock(false,team,1);
        Location origin=p.getLocation().getBlock().getLocation();
        double yaw=Math.toRadians(p.getLocation().getYaw());
        final int fx=(int)Math.round(-Math.sin(yaw));
        final int fzRaw=(int)Math.round(Math.cos(yaw));
        final int fz=(fx==0&&fzRaw==0)?1:fzRaw;
        final int rx=-fz,rz=fx;
        List<int[]> offsets=new ArrayList<>(io.recodex.bedwars.platform.shop.AlmaEmy.compactTowerOffsets());
        final int[] idx={0};
        final org.bukkit.scheduler.BukkitTask[] ref=new org.bukkit.scheduler.BukkitTask[1];
        ref[0]=getServer().getScheduler().runTaskTimer(this,()->{
            if(!a.published||a.match.state()!=Match.State.LIVE||idx[0]>=offsets.size()){if(ref[0]!=null)ref[0].cancel();return;}
            for(int step=0;step<4&&idx[0]<offsets.size();step++){
                int[] o=offsets.get(idx[0]++);
                Location loc=origin.clone().add(fx*o[0]+rx*o[2],o[1],fz*o[0]+rz*o[2]);
                if(!a.inside(loc))continue;
                Block b=loc.getBlock();
                Arena.Cell cell=new Arena.Cell(b);
                if(b.getType()!=Material.AIR||a.bedSpace(cell)||a.placed.size()>=maxPlaced)continue;
                if(a.placed.add(cell)){try{Journal.record(a,cell);b.setType(wool.getType(),false);}catch(IOException ignored){a.placed.remove(cell);}}
            }
        },1L,1L);
    }
    private void spawnTeamAlly(Player p,Arena a,EntityType type,int maxPerTeam,int ttlSeconds,String tag){
        int team=a.match.member(p.getUniqueId()).team;
        String k=tKey(a,team);
        List<Entity> list=teamAllies.computeIfAbsent(k,x->new ArrayList<>());
        list.removeIf(en->en==null||!en.isValid());
        int count=0;for(Entity en:list)if(en.getType()==type)count++;
        if(!io.recodex.bedwars.platform.shop.AlmaEmy.canSpawnForTeam(count,maxPerTeam)){
            MatchFeedback.action(p,ChatColor.RED+"\u2717 L\u00edmite alcanzado ("+count+"/"+maxPerTeam+")");return;
        }
        spawningPluginEntity=true;
        try{
            Entity en=p.getWorld().spawnEntity(p.getLocation(),type);
            en.setCustomName(ExperienceService.teamName(team)+" \u2022 "+tag);
            en.setCustomNameVisible(true);
            try{en.getClass().getMethod("setPersistent",boolean.class).invoke(en,Boolean.FALSE);}catch(Throwable ignored){}
            list.add(en);
            allyTeam.put(en.getUniqueId(),team);
            arenaUtilities.computeIfAbsent(a,x->new HashSet<>()).add(en);
            getServer().getScheduler().runTaskLater(this,()->{allyTeam.remove(en.getUniqueId());if(en.isValid())en.remove();},ttlSeconds*20L);
        }finally{spawningPluginEntity=false;}
    }
    private void triggerBlitzMiniEvent(Arena a,BlitzMiniEvents.MiniEvent ev){
        if(a==null||ev==null||a.mode!=Match.Mode.BLITZ)return;
        long nowMs=System.currentTimeMillis();
        if(ev==BlitzMiniEvents.MiniEvent.NIGHT_GOLD)blitzNightGoldUsed.add(a.id);
        else blitzLastCommonEvent.put(a.id,ev);
        blitzActiveMiniEvent.put(a.id,ev);
        blitzMiniEventEndsMs.put(a.id,nowMs+(ev.durationSeconds+BlitzMiniEvents.PREWARN_SECONDS)*1000L);
        String pre=BlitzMessages.miniEventAlert(ev);
        signal(a,"blitz-event",85,pre,1.0,5000L);
        PotionEffectType spd=ev==BlitzMiniEvents.MiniEvent.TAILWIND?effectType("SPEED","SPEED"):null;
        for(Match.Member pm:a.match.members()){
            Player pl=Bukkit.getPlayer(pm.id);
            if(pl==null||!pl.isOnline())continue;
            actionBarRouter.pushAlert(pm.id,pre,ActionBarRouter.P2_ALERT,nowMs,2000L);
            MatchFeedback.action(pl,pre);
            playCue(pl,io.recodex.bedwars.platform.audio.SoundCue.PHASE_CHANGE);
            if(ev==BlitzMiniEvents.MiniEvent.NIGHT_GOLD){
                try{pl.setPlayerTime(18000L,false);}catch(Throwable ignored){}
                MatchFeedback.titleDuration(pl,ChatColor.GOLD+"\u2726 NIGHT GOLD",ChatColor.YELLOW+"Descuentos en tienda por 10s",5,50,10);
            }else if(spd!=null&&pm.alive()){
                pl.addPotionEffect(new PotionEffect(spd,ev.durationSeconds*20,0,true),true);
            }
        }
    }
    private boolean classicDeferred(io.recodex.bedwars.platform.shop.ShopCatalog.SpecialType st){
        return false;
    }
    private static int classicOfferCost(io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef def,io.recodex.bedwars.platform.shop.PlayerLoadout l,boolean large){
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE){
            int n=l.nextPickaxeTier();return n<0?-1:io.recodex.bedwars.platform.shop.ShopCatalog.pickaxeCost(n);
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE){
            int n=l.nextAxeTier();return n<0?-1:io.recodex.bedwars.platform.shop.ShopCatalog.axeCost(n);
        }
        return def.cost(large);
    }
    private static Material classicOfferCurrency(io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef def,io.recodex.bedwars.platform.shop.PlayerLoadout l){
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE){
            int n=Math.max(1,l.nextPickaxeTier());return Material.matchMaterial(io.recodex.bedwars.platform.shop.ShopCatalog.pickaxeCurrency(n).materialName);
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE){
            int n=Math.max(1,l.nextAxeTier());return Material.matchMaterial(io.recodex.bedwars.platform.shop.ShopCatalog.axeCurrency(n).materialName);
        }
        return Material.matchMaterial(def.currency.materialName);
    }
    private void renderClassicShop(Player p,Shop shop){
        Arena a=shop.arena;
        UUID id=p.getUniqueId();
        int team=a.match.member(id).team;
        String tk=tKey(a,team);
        boolean sharp=Boolean.TRUE.equals(teamSharpness.get(tk));
        int prot=teamProtLevel.getOrDefault(tk,0);
        boolean large=isLargeTeams(a);
        io.recodex.bedwars.platform.shop.PlayerLoadout l=loadouts.get(id);
        int activeTab=Math.max(0,Math.min(7,shop.activeTab));
        io.recodex.bedwars.platform.shop.ShopCatalog.Tab tab=io.recodex.bedwars.platform.shop.ShopCatalog.Tab.values()[activeTab];
        List<io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef> visible=io.recodex.bedwars.platform.shop.ShopCatalog.offersForTab(tab);
        int[] grid=io.recodex.bedwars.platform.shop.ShopCatalog.GRID_SLOTS;
        for(int gs:grid)shopSlot(shop,gs,null,"","");
        Set<String> favs=classicQuickFavs.getOrDefault(id,Collections.emptySet());
        for(int i=0;i<visible.size()&&i<grid.length;i++){
            io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef def=visible.get(i);
            boolean deferred=classicDeferred(def.specialType);
            int baseCost=classicOfferCost(def,l,large);
            int cost=baseCost>0?yamlShopPrice(a.mode.name().toLowerCase(Locale.ROOT),def.id,baseCost):baseCost;
            Material curMat=classicOfferCurrency(def,l);
            if(cost>0&&a.mode==Match.Mode.BLITZ){
                int nat=BlitzMiniEvents.blitzNativeGoldPrice(def.id,0);
                cost=nat>0?nat:BlitzMiniEvents.blitzVirtualGoldPrice(cost,curMat==null?"IRON_INGOT":curMat.name());
            }
            if(cost>0&&a.mode==Match.Mode.BLITZ&&blitzActiveMiniEvent.get(a.id)==BlitzMiniEvents.MiniEvent.NIGHT_GOLD&&System.currentTimeMillis()<blitzMiniEventEndsMs.getOrDefault(a.id,0L)){
                BlitzMiniEvents.DiscountTier dt=tacticalItemForTitle(def.title)!=null?BlitzMiniEvents.DiscountTier.EMY_TOOLS
                        :(def.category==io.recodex.bedwars.platform.shop.ShopCatalog.Tab.BLOCKS?BlitzMiniEvents.DiscountTier.BLOCKS_UTILITY:BlitzMiniEvents.DiscountTier.MID_GEAR);
                if(curMat==Material.DIAMOND||curMat==Material.EMERALD||def.title.contains("Obsidiana")||def.title.contains("Perla"))dt=BlitzMiniEvents.DiscountTier.NONE;
                cost=BlitzMiniEvents.nightGoldPrice(cost,dt);
            }
            int have=availableCurrency(p,a,curMat);
            boolean maxed=cost<0||(def.tierGroup!=io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.NONE&&!l.canBuy(def.tierGroup,def.tierWeight));
            boolean equipped=(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SWORD&&l.swordTier()==def.tierWeight)
                    ||(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.ARMOR&&l.armorTier()==def.tierWeight)
                    ||(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SHEARS&&l.hasShears());
            String title=def.specialType==io.recodex.bedwars.platform.shop.ShopCatalog.SpecialType.TEAM_WOOL
                    ?("Lana "+ExperienceService.teamName(team)+" x"+def.amount)
                    :(def.title+(def.amount>1?" x"+def.amount:""));
            if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE)title=l.nextPickaxeTier()<0?"Pico (M\u00e1ximo)":"Pico: "+io.recodex.bedwars.platform.shop.ShopCatalog.pickaxeName(l.nextPickaxeTier());
            if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE)title=l.nextAxeTier()<0?"Hacha (M\u00e1ximo)":"Hacha: "+io.recodex.bedwars.platform.shop.ShopCatalog.axeName(l.nextAxeTier());
            if(favs.contains(def.id))title+=" \u2605";
            ItemStack iconStack=buildClassicOfferItem(def,team,l,sharp,prot);
            String stateLine;
            if(deferred)stateLine=ChatColor.GRAY+"Pr\u00f3ximamente";
            else if(equipped)stateLine=ChatColor.GREEN+"\u2713 Equipado";
            else if(maxed)stateLine=ChatColor.GREEN+"\u2713 M\u00e1ximo / Superior";
            else if(have>=cost)stateLine=ChatColor.GREEN+"\u25b8 Clic para comprar";
            else stateLine=ChatColor.RED+"\u2717 Faltan "+(cost-have)+" "+currencyDisplay(curMat);
            StringBuilder lore=new StringBuilder();
            lore.append(ChatColor.DARK_GRAY).append(def.roleTag).append('\n');
            TacticalEmyRules.TacticalItem tacMeta=TacticalEmyRules.TacticalItem.byShopId(def.id);
            if(tacMeta!=null&&a.mode==Match.Mode.CLASSIC){
                long nowUi=System.currentTimeMillis();
                int used=tacticalEmyRules.purchasedCount(id,tacMeta);
                int maxP=tacticalEmyRules.maxPerMatch(tacMeta);
                long cdRem=tacticalEmyRules.remainingShopCooldownSec(id,tacMeta,nowUi);
                long cdBase=tacticalEmyRules.shopCooldownMs(tacMeta)/1000L;
                boolean bedAlive=a.match.team(team).anchor();
                lore.append(used>=maxP?(ChatColor.RED+"AGOTADO ("+used+"/"+maxP+")"):(ChatColor.GRAY+"L\u00edmite: "+ChatColor.WHITE+used+"/"+maxP)).append('\n');
                if(cdBase>0L){
                    lore.append(cdRem>0L?(ChatColor.RED+"Enfriamiento: "+cdRem+"s"):(ChatColor.GRAY+"Cooldown: "+ChatColor.WHITE+cdBase+"s")).append('\n');
                }
                if(tacMeta.requiresBedDestroyed&&bedAlive){
                    stateLine=ChatColor.YELLOW+"Disponible cuando pierdas tu cama";
                }else if(used>=maxP){
                    stateLine=ChatColor.RED+"\u2717 AGOTADO";
                }else if(cdRem>0L){
                    stateLine=ChatColor.RED+"\u23f1 Espera "+cdRem+"s";
                }
            }
            if(!deferred&&!maxed&&cost>0){
                lore.append(ChatColor.WHITE).append(cost).append(' ').append(currencyDisplay(curMat)).append('\n');
                lore.append(io.recodex.bedwars.platform.shop.ShopCatalog.progressBar(have,cost,5)).append(' ').append(ChatColor.GRAY).append(have).append('/').append(cost).append('\n');
            }
            lore.append(stateLine);
            if(def.stackable&&!deferred)lore.append('\n').append(ChatColor.GRAY).append("May\u00fas+Clic: x4");
            ItemMeta meta=iconStack.getItemMeta();
            if(meta!=null){
                meta.setDisplayName(ChatColor.AQUA+title);
                List<String> lines=new ArrayList<>();
                for(String ln:lore.toString().split("\n"))lines.add(ln);
                meta.setLore(lines);
                try{meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES,ItemFlag.HIDE_ENCHANTS);}catch(Throwable ignored){}
                try{meta.addItemFlags(ItemFlag.valueOf("HIDE_POTION_EFFECTS"));}catch(Throwable ignored){}
                try{meta.addItemFlags(ItemFlag.valueOf("HIDE_ADDITIONAL_TOOLTIP"));}catch(Throwable ignored){}
                iconStack.setItemMeta(meta);
            }
            shop.inv.setItem(grid[i],iconStack);
            shop.rendered.put(grid[i],"C:"+def.id+":"+cost+":"+have+":"+maxed);
        }
        String lastId=lastClassicOffer.get(id);
        io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef lastDef=io.recodex.bedwars.platform.shop.ShopCatalog.byId(lastId);
        shopSlot(shop,RESTOCK_SLOT,Material.CHEST,ChatColor.AQUA+"Auto-Reabastecer",
                lastDef==null?"Compra un \u00edtem primero.":(ChatColor.WHITE+lastDef.title+"\n\u00a77Clic para recomprar"));
    }
    private void renderShop(Player p,Shop shop){
        Arena a=shop.arena;
        ShopProfile profile=shop.profile;
        Material bedIcon=Material.matchMaterial("RED_BED");if(bedIcon==null)bedIcon=Material.matchMaterial("BED");if(bedIcon==null)bedIcon=Material.BRICK;
        Material terraIcon=Studio.material("TERRACOTTA","HARD_CLAY");
        Material goldSword=Material.matchMaterial("GOLDEN_SWORD");if(goldSword==null)goldSword=Material.matchMaterial("GOLD_SWORD");if(goldSword==null)goldSword=Material.IRON_SWORD;
        Material pickIcon=Studio.material("STONE_PICKAXE","STONE_PICKAXE");
        Material[] tabIcons={Material.NETHER_STAR,terraIcon,goldSword,Material.CHAINMAIL_BOOTS,pickIcon,Material.BOW,Material.POTION,Material.TNT,bedIcon};
        String[] tabNames={"Compra R\u00e1pida","Bloques","Armas","Armaduras","Herramientas","A distancia","Pociones","Utilidades","Mejoras y Defensa"};
        int activeTab=Math.max(0,Math.min(7,shop.activeTab));
        for(int i=0;i<tabIcons.length;i++){
            shopSlot(shop,i,tabIcons[i],(i==8?ChatColor.GREEN:i==activeTab?ChatColor.GREEN:ChatColor.AQUA)+tabNames[i],i==8?"Mejoras, trampas y Defensa Adaptativa":(i==activeTab?ChatColor.GREEN+"Categor\u00eda activa":ChatColor.GRAY+"Clic para abrir"));
        }
        ItemStack sepGray=glassPane(false),sepLime=glassPane(true);
        for(int i=0;i<9;i++){
            shop.inv.setItem(9+i,i==activeTab?sepLime:sepGray);
            shop.rendered.remove(9+i);
        }
        int[] frameSlots={18,26,27,35,36,44,46,47,48,50,51,52};
        for(int fs:frameSlots){shop.inv.setItem(fs,sepGray);shop.rendered.remove(fs);}
        int iron=ShopPurchase.available(p.getInventory(),Material.IRON_INGOT);
        int gold=ShopPurchase.available(p.getInventory(),Material.GOLD_INGOT);
        int dia=ShopPurchase.available(p.getInventory(),Material.DIAMOND);
        int eme=ShopPurchase.available(p.getInventory(),Material.EMERALD);
        shopSlot(shop,45,Material.GOLD_INGOT,ChatColor.YELLOW+"Tu Cartera",
                ChatColor.WHITE+"Hierro: "+iron+"\n"+ChatColor.GOLD+"Oro: "+gold+"\n"+ChatColor.AQUA+"Diamante: "+dia+"\n"+ChatColor.GREEN+"Esmeralda: "+eme);
        shopSlot(shop,49,Material.BARRIER,ChatColor.RED+"Cerrar","Clic para cerrar la tienda");
        if(a.mode==Match.Mode.CLASSIC||a.mode==Match.Mode.BLITZ||a.mode==Match.Mode.FRACTURE){
            renderClassicShop(p,shop);
            if(a.mode==Match.Mode.FRACTURE&&(activeTab==2||activeTab==7)){
                shopSlot(shop,25,Material.FISHING_ROD,ChatColor.AQUA+"Ca\u00f1a de Pescar PvP",
                    "\u00a76"+FractureCards.FISHING_ROD_GOLD_COST+" Oro\n\u00a77Irrompible \u2022 Empuje PvP\n\u00a7a\u25b8 Clic para comprar");
            }
            return;
        }
        int[] gridSlots={19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};
        for(int gs:gridSlots)shopSlot(shop,gs,null,"","");
        List<ShopProfile.Product> visible=new ArrayList<>();
        if(activeTab==0){
            for(ShopProfile.Product pr:ShopProfile.Product.values())visible.add(pr);
        }else if(activeTab==1){
            visible.addAll(Arrays.asList(ShopProfile.Product.WOOL,ShopProfile.Product.WOOD,ShopProfile.Product.END_STONE,ShopProfile.Product.GLASS,ShopProfile.Product.OBSIDIAN,ShopProfile.Product.LADDER));
        }else if(activeTab==2){
            visible.add(ShopProfile.Product.SWORD);
        }else if(activeTab==3){
            visible.add(ShopProfile.Product.ARMOR);
        }else if(activeTab==4){
            visible.addAll(Arrays.asList(ShopProfile.Product.PICKAXE,ShopProfile.Product.AXE,ShopProfile.Product.SHEARS));
        }else if(activeTab==5){
            visible.addAll(Arrays.asList(ShopProfile.Product.BOW,ShopProfile.Product.ARROWS));
        }else if(activeTab==6){
            visible.add(ShopProfile.Product.APPLE);
        }else if(activeTab==7){
            visible.addAll(Arrays.asList(ShopProfile.Product.PHASE,ShopProfile.Product.LADDER,ShopProfile.Product.GLASS,ShopProfile.Product.OBSIDIAN));
        }
        int pos=0;
        if(a.mode==Match.Mode.FRACTURE&&activeTab==7){
            shopSlot(shop,gridSlots[pos++],Material.FISHING_ROD,ChatColor.AQUA+"Ca\u00f1a de Pescar PvP",
                "\u00a76"+FractureCards.FISHING_ROD_GOLD_COST+" Oro"+(a.physical()?"":" \u00a78("+(FractureCards.FISHING_ROD_GOLD_COST*FractureCards.GOLD_TO_CREDITS)+" cr\u00e9d.)")+"\n\u00a77Irrompible \u2022 Empuje PvP\n\u00a7a\u25b8 Clic para comprar");
            for(FractureCards.Card fc:FractureCards.Card.values()){
                if(pos>=gridSlots.length)break;
                shopSlot(shop,gridSlots[pos++],Material.PAPER,"\u00a7d"+fc.title,
                    "\u00a76"+fc.costLabel()+(a.physical()?"":" \u00a78("+fc.creditCost()+" cr\u00e9d.)")+"\n\u00a77"+fc.shortEffect+"\n\u00a7eCD: "+fc.cooldownSeconds+"s \u2022 \u00a7aClic derecho al usar");
            }
            visible.clear();
        }else if(a.mode==Match.Mode.FRACTURE&&activeTab==0){
            shopSlot(shop,gridSlots[pos++],Material.FISHING_ROD,ChatColor.AQUA+"Ca\u00f1a de Pescar PvP",
                "\u00a76"+FractureCards.FISHING_ROD_GOLD_COST+" Oro"+(a.physical()?"":" \u00a78("+(FractureCards.FISHING_ROD_GOLD_COST*FractureCards.GOLD_TO_CREDITS)+" cr\u00e9d.)")+"\n\u00a77Irrompible \u2022 Empuje PvP\n\u00a7a\u25b8 Clic para comprar");
        }
        for(ShopProfile.Product product:visible){
            if(pos>=gridSlots.length)break;
            Offer offer=offer(p,a,product);
            if(offer==null)continue;
            boolean favorite=profile.favorites.contains(product);
            shopSlot(shop,gridSlots[pos++],offer.icon,offer.label+(favorite?" \u2605":""),
                    offerLore(p,a,offer)+"\n\u00a77May\u00fas+Clic: x4 \u00b7 Derecho: favorito");
        }
        ShopProfile.Product last=a.shopLastPurchase.get(p.getUniqueId());
        Offer restock=last==null?null:offer(p,a,last);
        shopSlot(shop,RESTOCK_SLOT,Material.CHEST,"Reabastecer",
                restock==null?"Compra un producto primero.":restock.label+"\n"+offerLore(p,a,restock)+"\n\u00a77Clic: x1 \u00b7 May\u00fas+Clic: x4");
        if(a.mode!=Match.Mode.CLASSIC&&(profile.category==ShopProfile.Category.ALL||profile.category==ShopProfile.Category.TEAM)){
            String[] names={"FORJA","AEGIS","IMPULSO"};
            Material[] icons={Material.GOLD_INGOT,Material.IRON_INGOT,Material.FEATHER};
            int team=a.match.member(p.getUniqueId()).team;
            boolean fracture=a.mode==Match.Mode.FRACTURE;
            int level=fracture?a.match.fracture().level(team):0;
            String lore=fracture?(level>=3?"Nivel m\u00e1ximo":(8+level*4)+" resonancias \u00b7 Nivel "+(level+1)):"8 resonancias";
            String[] effects=fracture?new String[]{"+1 producci\u00f3n/nivel","Defensa e integridad","+5% da\u00f1o/nivel"}
                    :new String[]{"+1 cr\u00e9dito por ciclo de base","-15% da\u00f1o recibido","Velocidad continua"};
            for(int i=0;i<names.length;i++)shopSlot(shop,21+i,icons[i],names[i],lore+" \u00b7 "+effects[i]);
        }else for(int slot=21;slot<=23;slot++)shopSlot(shop,slot,null,"","");
    }
    private String offerLore(Player p,Arena a,Offer offer){
        int unit=offer.price==null?offer.credits:offer.price.amount;
        int available=offer.price==null?a.match.member(p.getUniqueId()).credits()
                :ShopPurchase.available(p.getInventory(),offer.price.material);
        String cost=offer.price==null?(ChatColor.YELLOW+""+unit+" cr\u00e9ditos"):(ChatColor.WHITE+""+offer.price.amount+" "+currencyDisplay(offer.price.material));
        return cost+"\n"+(available>=unit?(ChatColor.GREEN+"\u25b8 Clic para comprar"):(ChatColor.RED+"\u2717 Te falta "+currencyDisplay(offer.price==null?null:offer.price.material)));
    }
    private static void shopSlot(Shop shop,int slot,Material icon,String title,String lore){
        if(icon==null){
            if(shop.rendered.remove(slot)!=null)shop.inv.clear(slot);
            return;
        }
        String key=icon.name()+"\n"+title+"\n"+lore;
        if(key.equals(shop.rendered.get(slot)))return;
        ItemStack stack=item(icon,title,lore.split("\n"));
        shop.inv.setItem(slot,stack);
        shop.rendered.put(slot,key);
    }
    private boolean saveShopProfile(Player player,ShopProfile profile){
        try{profile.save();return true;}
        catch(IOException ex){
            msg(player,"No se pudieron guardar tus preferencias.");
            getLogger().warning("No se pudo escribir el perfil SmartShop: "+ex.getMessage());
            return false;
        }
    }
    private void shopClick(Player p,Shop shop,InventoryClickEvent e){
        e.setCancelled(true);
        int slot=e.getRawSlot();
        ClickType click=e.getClick();
        if(!validShop(p,shop)||p.getOpenInventory().getTopInventory().getHolder()!=shop
                ||!shop.rendered.containsKey(slot)||e.getCurrentItem()==null
                ||(e.getCursor()!=null&&e.getCursor().getType()!=Material.AIR)
                ||(click!=ClickType.LEFT&&click!=ClickType.SHIFT_LEFT&&click!=ClickType.RIGHT))return;
        Arena a=shop.arena;
        UUID id=p.getUniqueId();
        long now=System.nanoTime();
        Long previous=a.shopActions.get(id);
        if(previous!=null&&now-previous<SHOP_COOLDOWN_NANOS)return;
        a.shopActions.put(id,now);
        if(slot==49&&click==ClickType.LEFT){p.closeInventory();return;}
        if(slot==45)return;
        if(slot==8&&click==ClickType.LEFT){p.closeInventory();upgradesMenu(p,a);return;}
        if(slot>=0&&slot<8){
            if(click!=ClickType.LEFT)return;
            ShopProfile.Category[] map={ShopProfile.Category.ALL,ShopProfile.Category.BLOCKS,ShopProfile.Category.GEAR,ShopProfile.Category.GEAR,ShopProfile.Category.TOOLS,ShopProfile.Category.GEAR,ShopProfile.Category.SUPPLIES,ShopProfile.Category.SUPPLIES};
            shop.activeTab=slot;
            ShopProfile.Category old=shop.profile.category;
            ShopProfile.Category selected=map[slot];
            shop.profile.category=selected;
            if(selected!=old&&!saveShopProfile(p,shop.profile))shop.profile.category=old;
            renderShop(p,shop);
            return;
        }
        if(a.mode!=Match.Mode.CLASSIC&&a.mode!=Match.Mode.BLITZ&&!(a.mode==Match.Mode.FRACTURE&&shop.activeTab==7)&&slot>=21&&slot<=23&&click==ClickType.LEFT){
            Match.Path path=slot==21?Match.Path.FORGE:slot==22?Match.Path.AEGIS:Match.Path.SURGE;
            if(a.match.evolve(id,path))broadcast(a,"Equipo "+(a.match.member(id).team+1)+" evoluciona hacia "+path);
            else msg(p,"Resonancia insuficiente o evolucion ya elegida");
            renderShop(p,shop);
            return;
        }
        if(a.mode==Match.Mode.CLASSIC||a.mode==Match.Mode.BLITZ||a.mode==Match.Mode.FRACTURE){
            if(a.mode==Match.Mode.FRACTURE&&(shop.activeTab==2||shop.activeTab==7)&&slot==25&&click==ClickType.LEFT){
                int gCost=FractureCards.FISHING_ROD_GOLD_COST;
                boolean okBuy=ShopPurchase.buy(p.getInventory(),a.match,id,createFractureRod(),1,0,new ClassicEconomy.Price(Material.GOLD_INGOT,gCost,"oro"))==ShopPurchase.Result.BOUGHT;
                if(okBuy){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Compraste Ca\u00f1a de Pescar PvP");}
                else{playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);MatchFeedback.action(p,ChatColor.RED+"\u2717 Faltan "+gCost+" Oro");}
                renderShop(p,shop);
                return;
            }
            handleClassicShopClick(p,shop,slot,click);
            return;
        }
        if(a.mode==Match.Mode.FRACTURE&&(shop.activeTab==7||(shop.activeTab==0&&slot==19))){
            if(click==ClickType.LEFT){
                if(slot==19){
                    int gCost=FractureCards.FISHING_ROD_GOLD_COST;
                    int cCost=gCost*FractureCards.GOLD_TO_CREDITS;
                    boolean okBuy=a.physical()
                        ?(ShopPurchase.buy(p.getInventory(),a.match,id,createFractureRod(),1,0,new ClassicEconomy.Price(Material.GOLD_INGOT,gCost,"oro"))==ShopPurchase.Result.BOUGHT)
                        :(a.match.spend(id,cCost)&&p.getInventory().addItem(createFractureRod()).isEmpty());
                    if(okBuy){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Compraste Ca\u00f1a de Pescar PvP");}
                    else{playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);MatchFeedback.action(p,ChatColor.RED+"\u2717 Faltan "+gCost+" Oro");}
                    renderShop(p,shop);
                    return;
                }
                int[] fcSlots={20,21,22,23,24};
                FractureCards.Card[] fcs=FractureCards.Card.values();
                for(int fi=0;fi<fcSlots.length&&fi<fcs.length;fi++){
                    if(slot==fcSlots[fi]){
                        FractureCards.Card fc=fcs[fi];
                        Material cm=fc.currency==FractureCards.Currency.EMERALD?Material.EMERALD:Material.GOLD_INGOT;
                        boolean okBuy=a.physical()
                            ?(ShopPurchase.buy(p.getInventory(),a.match,id,createFractureCardItem(fc),1,0,new ClassicEconomy.Price(cm,fc.cost,fc.currency.displayName.toLowerCase(Locale.ROOT)))==ShopPurchase.Result.BOUGHT)
                            :(a.match.spend(id,fc.creditCost())&&p.getInventory().addItem(createFractureCardItem(fc)).isEmpty());
                        if(okBuy){playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Compraste "+fc.title);}
                        else{playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);MatchFeedback.action(p,ChatColor.RED+"\u2717 Faltan "+fc.costLabel());}
                        renderShop(p,shop);
                        return;
                    }
                }
            }
            if(shop.activeTab==7)return;
        }
        ShopProfile.Product selected=slot==RESTOCK_SLOT?a.shopLastPurchase.get(id):null;
        if(slot!=RESTOCK_SLOT){
            int[] gridSlots={19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};
            int idx=-1;for(int i=0;i<gridSlots.length;i++)if(gridSlots[i]==slot){idx=i;break;}
            if(a.mode==Match.Mode.FRACTURE&&shop.activeTab==0&&idx>0)idx--;
            if(idx>=0){
                List<ShopProfile.Product> visible=new ArrayList<>();
                int at=Math.max(0,Math.min(7,shop.activeTab));
                if(at==0){for(ShopProfile.Product pr:ShopProfile.Product.values())if(offer(p,a,pr)!=null)visible.add(pr);}
                else if(at==1){for(ShopProfile.Product pr:Arrays.asList(ShopProfile.Product.WOOL,ShopProfile.Product.WOOD,ShopProfile.Product.END_STONE,ShopProfile.Product.GLASS,ShopProfile.Product.OBSIDIAN,ShopProfile.Product.LADDER))if(offer(p,a,pr)!=null)visible.add(pr);}
                else if(at==2){if(offer(p,a,ShopProfile.Product.SWORD)!=null)visible.add(ShopProfile.Product.SWORD);}
                else if(at==3){if(offer(p,a,ShopProfile.Product.ARMOR)!=null)visible.add(ShopProfile.Product.ARMOR);}
                else if(at==4){for(ShopProfile.Product pr:Arrays.asList(ShopProfile.Product.PICKAXE,ShopProfile.Product.AXE,ShopProfile.Product.SHEARS))if(offer(p,a,pr)!=null)visible.add(pr);}
                else if(at==5){for(ShopProfile.Product pr:Arrays.asList(ShopProfile.Product.BOW,ShopProfile.Product.ARROWS))if(offer(p,a,pr)!=null)visible.add(pr);}
                else if(at==6){if(offer(p,a,ShopProfile.Product.APPLE)!=null)visible.add(ShopProfile.Product.APPLE);}
                else if(at==7){for(ShopProfile.Product pr:Arrays.asList(ShopProfile.Product.PHASE,ShopProfile.Product.LADDER,ShopProfile.Product.GLASS,ShopProfile.Product.OBSIDIAN))if(offer(p,a,pr)!=null)visible.add(pr);}
                if(idx<visible.size())selected=visible.get(idx);
            }
        }
        if(selected==null)return;
        Offer offer=offer(p,a,selected);
        if(offer==null)return;
        if(click==ClickType.RIGHT){
            if(slot==RESTOCK_SLOT)return;
            boolean added=shop.profile.favorites.add(selected);
            if(!added)shop.profile.favorites.remove(selected);
            if(!saveShopProfile(p,shop.profile)){
                if(added)shop.profile.favorites.remove(selected);
                else shop.profile.favorites.add(selected);
            }
        }else{
            int count=click==ClickType.SHIFT_LEFT?ShopPurchase.BULK:1;
            ShopPurchase.Result result=ShopPurchase.buy(p.getInventory(),a.match,id,offer.stack(),count,offer.credits,offer.price);
            if(result==ShopPurchase.Result.BOUGHT){
                if(isSword(offer.icon))removeInferiorSwords(p,offer.icon);
                if(selected==ShopProfile.Product.ARMOR&&a.mode==Match.Mode.CLASSIC){
                    int cur=permanentArmor.getOrDefault(id,0);
                    if(cur<2){permanentArmor.put(id,2);equipPermanentArmor(p,2);}
                }
                a.shopLastPurchase.put(id,selected);
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
                MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Compraste "+offer.label+(count==1?"":" \u00d7"+count));
            }else{
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=result==ShopPurchase.Result.SPACE?"Inventario lleno":result==ShopPurchase.Result.FUNDS
                        ?("Faltan "+currencyDisplay(offer.price==null?null:offer.price.material)):"Compra no disponible";
                MatchFeedback.action(p,ChatColor.RED+"\u2717 "+deny);
            }
        }
        renderShop(p,shop);
    }
    private void handleClassicShopClick(Player p,Shop shop,int slot,ClickType click){
        Arena a=shop.arena;UUID id=p.getUniqueId();
        int team=a.match.member(id).team;String tk=tKey(a,team);
        boolean sharp=Boolean.TRUE.equals(teamSharpness.get(tk));
        int prot=teamProtLevel.getOrDefault(tk,0);
        boolean large=isLargeTeams(a);
        io.recodex.bedwars.platform.shop.PlayerLoadout l=loadouts.get(id);
        io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef def=null;
        if(slot==RESTOCK_SLOT)def=io.recodex.bedwars.platform.shop.ShopCatalog.byId(lastClassicOffer.get(id));
        else{
            int[] grid=io.recodex.bedwars.platform.shop.ShopCatalog.GRID_SLOTS;
            int idx=-1;for(int i=0;i<grid.length;i++)if(grid[i]==slot){idx=i;break;}
            if(idx>=0){
                int at=Math.max(0,Math.min(7,shop.activeTab));
                List<io.recodex.bedwars.platform.shop.ShopCatalog.OfferDef> list=io.recodex.bedwars.platform.shop.ShopCatalog.offersForTab(io.recodex.bedwars.platform.shop.ShopCatalog.Tab.values()[at]);
                if(idx<list.size())def=list.get(idx);
            }
        }
        if(def==null)return;
        if(click==ClickType.RIGHT){
            if(slot==RESTOCK_SLOT)return;
            Set<String> favs=classicQuickFavs.computeIfAbsent(id,x->new HashSet<>());
            if(!favs.add(def.id))favs.remove(def.id);
            MatchFeedback.action(p,ChatColor.YELLOW+(favs.contains(def.id)?"\u2605 Favorito: ":"Quitado: ")+def.title);
            renderShop(p,shop);return;
        }
        if(classicDeferred(def.specialType)){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.GRAY+"Pr\u00f3ximamente: "+def.title);
            return;
        }
        int baseCost=classicOfferCost(def,l,large);
        int cost=baseCost>0?yamlShopPrice(a.mode.name().toLowerCase(Locale.ROOT),def.id,baseCost):baseCost;
        Material curMat=classicOfferCurrency(def,l);
        if(cost<0||curMat==null||(def.tierGroup!=io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.NONE&&!l.canBuy(def.tierGroup,def.tierWeight))){
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            MatchFeedback.action(p,ChatColor.YELLOW+"\u2713 Ya tienes este nivel o uno superior");
            return;
        }
        TacticalEmyRules.TacticalItem tacItem=TacticalEmyRules.TacticalItem.byShopId(def.id);
        if(tacItem==null)tacItem=tacticalItemForTitle(def.title);
        if(tacItem!=null&&a.mode==Match.Mode.CLASSIC){
            long buyNow=System.currentTimeMillis();
            boolean ownBedAlive=a.match.team(team).anchor();
            int inInv=countTacticalInInv(p.getInventory(),tacItem);
            TacticalEmyRules.BuyStatus bst=tacticalEmyRules.checkBuy(id,tacItem,inInv,buyNow,ownBedAlive);
            if(bst!=TacticalEmyRules.BuyStatus.OK){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String lim;
                if(bst==TacticalEmyRules.BuyStatus.BED_ALIVE)lim=ChatColor.YELLOW+"\u26a0 Disponible cuando pierdas tu cama";
                else if(bst==TacticalEmyRules.BuyStatus.COOLDOWN)lim=ChatColor.RED+"\u23f1 Espera "+tacticalEmyRules.remainingShopCooldownSec(id,tacItem,buyNow)+"s";
                else if(bst==TacticalEmyRules.BuyStatus.INV_FULL)lim=ChatColor.YELLOW+"\u26a0 Ya llevas uno en el inventario";
                else lim=ChatColor.RED+"\u2717 AGOTADO ("+tacticalEmyRules.purchasedCount(id,tacItem)+"/"+tacticalEmyRules.maxPerMatch(tacItem)+")";
                actionBarRouter.pushAlert(id,lim,ActionBarRouter.P2_ALERT,buyNow,1800L);
                MatchFeedback.action(p,lim);
                return;
            }
            if(!chargeCurrency(p,a,curMat,cost)){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=ChatColor.RED+"\u2717 Faltan "+cost+" "+currencyLabel(a,curMat);
                actionBarRouter.pushAlert(id,deny,ActionBarRouter.P2_ALERT,buyNow,1800L);
                MatchFeedback.action(p,deny);
                return;
            }
            tacticalEmyRules.recordTacticalPurchase(id,tacItem,inInv,buyNow,ownBedAlive);
            ItemStack tacStack=buildClassicOfferItem(def,team,l,sharp,prot);
            giveOrDrop(p,tacStack);
            lastClassicOffer.put(id,def.id);
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            int uNow=tacticalEmyRules.purchasedCount(id,tacItem),uMax=tacticalEmyRules.maxPerMatch(tacItem);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 "+def.title+" ("+uNow+"/"+uMax+")");
            renderShop(p,shop);return;
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.ARMOR){
            if(!chargeCurrency(p,a,curMat,cost)){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=ChatColor.RED+"\u2717 Faltan "+cost+" "+currencyLabel(a,curMat);
                actionBarRouter.pushAlert(id,deny,System.currentTimeMillis());
                MatchFeedback.action(p,actionBarRouter.resolve(id,deny,System.currentTimeMillis()));
                return;
            }
            l.applyBuy(def.tierGroup,def.tierWeight);
            permanentArmor.put(id,def.tierWeight);
            equipFullArmor(p,def.tierWeight,team,prot);
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 "+def.title+" (4/4)");
            renderShop(p,shop);return;
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SWORD||def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.PICKAXE||def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.AXE){
            if(!chargeCurrency(p,a,curMat,cost)){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=ChatColor.RED+"\u2717 Faltan "+cost+" "+currencyLabel(a,curMat);
                actionBarRouter.pushAlert(id,deny,System.currentTimeMillis());
                MatchFeedback.action(p,actionBarRouter.resolve(id,deny,System.currentTimeMillis()));
                return;
            }
            ItemStack replacement=buildClassicOfferItem(def,team,l,sharp,prot);
            l.applyBuy(def.tierGroup,def.tierWeight);
            replaceMatchingInPlace(p,def.tierGroup,replacement);
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Compraste "+def.title);
            renderShop(p,shop);return;
        }
        if(def.tierGroup==io.recodex.bedwars.platform.shop.ShopCatalog.TierGroup.SHEARS){
            if(!chargeCurrency(p,a,curMat,cost)){
                playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
                String deny=ChatColor.RED+"\u2717 Faltan "+cost+" "+currencyLabel(a,curMat);
                actionBarRouter.pushAlert(id,deny,System.currentTimeMillis());
                MatchFeedback.action(p,actionBarRouter.resolve(id,deny,System.currentTimeMillis()));
                return;
            }
            l.applyBuy(def.tierGroup,def.tierWeight);
            p.getInventory().addItem(makeShears());
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Tijeras permanentes equipadas");
            renderShop(p,shop);return;
        }
        int qty=(click==ClickType.SHIFT_LEFT&&def.stackable)?ShopPurchase.BULK:1;
        ItemStack stack=buildClassicOfferItem(def,team,l,sharp,prot);
        ClassicEconomy.Price price=a.mode==Match.Mode.BLITZ?null:new ClassicEconomy.Price(curMat,cost,currencyDisplay(curMat));
        ShopPurchase.Result res=ShopPurchase.buy(p.getInventory(),a.match,id,stack,qty,a.mode==Match.Mode.BLITZ?cost:0,price);
        if(res==ShopPurchase.Result.BOUGHT){
            lastClassicOffer.put(id,def.id);
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_BUY);
            MatchFeedback.action(p,ChatColor.GREEN+"\u2713 "+def.title+(qty==1?"":" \u00d7"+qty));
        }else{
            playCue(p,io.recodex.bedwars.platform.audio.SoundCue.SHOP_DENY);
            String failMsg=res==ShopPurchase.Result.SPACE?"Inventario lleno":("Faltan "+cost+" "+currencyLabel(a,curMat));
            actionBarRouter.pushAlert(id,ChatColor.RED+"\u2717 "+failMsg,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
            MatchFeedback.action(p,ChatColor.RED+"\u2717 "+failMsg);
        }
        renderShop(p,shop);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player))return;Player p=(Player)e.getWhoClicked();Arena a=arena(p);
        if(downed(p,a)){e.setCancelled(true);return;}if(a==null&&(isLobbyItem(e.getCurrentItem())||isLobbyItem(e.getCursor()))){e.setCancelled(true);return;}
        Inventory top=e.getView().getTopInventory();
        if(a!=null&&top!=null){
            boolean isPluginMenu=isPluginMenuHolder(top.getHolder());
            boolean isExternalContainer=io.recodex.bedwars.platform.shop.ClassicMechanics.isContainerInventoryType(top.getType().name());
            boolean clickedTop=e.getRawSlot()>=0&&e.getRawSlot()<top.getSize();
            if(TacticalEmyRules.shouldBlockTacticalStorage(isPluginMenu,isExternalContainer,clickedTop,e.isShiftClick(),isTacticalItem(e.getCurrentItem()),isTacticalItem(e.getCursor()))){
                e.setCancelled(true);
                actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.YELLOW+"\u26a0 No puedes guardar herramientas t\u00e1cticas en cofres",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1500L);
                return;
            }
        }
        if(top.getHolder() instanceof TrackerMenu){
            e.setCancelled(true);
            TrackerMenu tm=(TrackerMenu)top.getHolder();
            int slot=e.getRawSlot();
            if(slot==22){p.closeInventory();return;}
            UUID tid=tm.targets.get(slot);
            if(tid!=null){
                Player target=Bukkit.getPlayer(tid);
                if(target!=null&&target.isOnline()&&target.getWorld().equals(tm.arena.world)){
                    trackerTargets.put(p.getUniqueId(),tid);
                    p.setCompassTarget(target.getLocation());
                    int dist=(int)Math.round(Math.sqrt(target.getLocation().distanceSquared(p.getLocation())));
                    Match.Member tmm=tm.arena.match.member(tid);
                    String tName=tmm!=null?(teamColorCode(tmm.team)+ExperienceService.teamName(tmm.team)):"";
                    actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.AQUA+"\u27a4 "+target.getName()+" \u00b7 "+tName+ChatColor.GRAY+" \u00b7 "+dist+"m",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),2500L);
                    p.closeInventory();
                }else{
                    actionBarRouter.pushAlert(p.getUniqueId(),ChatColor.RED+"\u2717 Objetivo no disponible",ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1600L);
                    openTrackerMenu(p,tm.arena);
                }
            }
            return;
        }
        String topTitle=e.getView().getTitle()==null?"":ChatColor.stripColor(e.getView().getTitle());
        if(top.getHolder() instanceof BlitzShopMenu){e.setCancelled(true);handleBlitzShopClick(p,(BlitzShopMenu)top.getHolder(),e.getRawSlot());return;}
        if(top.getHolder() instanceof BlitzUpgradesMenu){e.setCancelled(true);handleBlitzUpgradesClick(p,(BlitzUpgradesMenu)top.getHolder(),e.getRawSlot());return;}
        if(top.getHolder() instanceof BlitzBankMenu){e.setCancelled(true);handleBlitzBankClick(p,(BlitzBankMenu)top.getHolder(),e.getRawSlot());return;}
        if(a!=null&&a.mode==Match.Mode.BLITZ&&topTitle.contains("LA BANCA")){e.setCancelled(true);handleBlitzBankClick(p,new BlitzBankMenu(a),e.getRawSlot());return;}
        if(top.getHolder() instanceof SpectatorMenu){e.setCancelled(true);handleSpectatorMenuClick(p,(SpectatorMenu)top.getHolder(),e);return;}
        if(top.getHolder() instanceof StudioProMenu){e.setCancelled(true);handleStudioMenuClick(p,(StudioProMenu)top.getHolder(),e);return;}
        if(studioProRegistry.isEditing(p.getUniqueId())&&e.getClickedInventory()==p.getInventory()){e.setCancelled(true);return;}
        if(top.getHolder() instanceof TeamsMenu){
            e.setCancelled(true);TeamsMenu tm=(TeamsMenu)top.getHolder();int slot=e.getRawSlot();
            Arena ta=tm.arena;io.recodex.bedwars.platform.shop.PrelobbyState pre=prelobbyFor(ta);
            if(slot==22){pre.selectRandom(p.getUniqueId());MatchFeedback.action(p,ChatColor.GRAY+"Equipo aleatorio");openTeamsMenu(p,ta);return;}
            int start=Math.max(10,13-ta.spawn.length/2);
            int idx=slot-start;
            if(idx>=0&&idx<ta.spawn.length){
                io.recodex.bedwars.platform.shop.PrelobbyState.SelectResult res=pre.trySelectTeam(p.getUniqueId(),idx);
                if(res==io.recodex.bedwars.platform.shop.PrelobbyState.SelectResult.OK){
                    boolean moved=ta.match.moveTeam(p.getUniqueId(),idx);
                    if(!moved){
                        String fmsg=ChatColor.RED+"\u2717 Equipo lleno";
                        actionBarRouter.pushAlert(p.getUniqueId(),fmsg,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
                        MatchFeedback.action(p,fmsg);
                    }else{
                        String tmsg=ChatColor.GREEN+"\u2713 Equipo: "+ExperienceService.teamName(idx);
                        actionBarRouter.pushAlert(p.getUniqueId(),tmsg,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
                        MatchFeedback.action(p,tmsg);
                        syncTeamWool(p,idx);
                        try{updateArena(ta);}catch(Throwable ignored){}
                    }
                }else if(res==io.recodex.bedwars.platform.shop.PrelobbyState.SelectResult.UNBALANCED){
                    String umsg=ChatColor.YELLOW+"\u26a0 Equipo desbalanceado";
                    actionBarRouter.pushAlert(p.getUniqueId(),umsg,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
                    MatchFeedback.action(p,umsg);
                }else if(res==io.recodex.bedwars.platform.shop.PrelobbyState.SelectResult.TEAM_FULL){
                    String fmsg=ChatColor.RED+"\u2717 Equipo lleno";
                    actionBarRouter.pushAlert(p.getUniqueId(),fmsg,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),1800L);
                    MatchFeedback.action(p,fmsg);
                }
                openTeamsMenu(p,ta);
            }
            return;
        }
        if(top.getHolder() instanceof BlitzAbilityVoteMenu){
            e.setCancelled(true);
            if(!actionLimiter.allow(p.getUniqueId(),"vote",System.currentTimeMillis()))return;
            BlitzAbilityVoteMenu bm=(BlitzAbilityVoteMenu)top.getHolder();
            Arena ba=bm.arena;
            int slot=e.getRawSlot();
            if(slot==22){p.closeInventory();return;}
            BlitzAbilityVote.Ability[] all=BlitzAbilityVote.Ability.values();
            int[] slots=BlitzAbilityVote.GUI_SLOTS;
            for(int i=0;i<all.length&&i<slots.length;i++){
                if(slot==slots[i]){
                    BlitzAbilityVote.Ability picked=all[i];
                    if(ba.match.state()!=Match.State.WAITING&&ba.match.state()!=Match.State.COUNTDOWN){
                        MatchFeedback.action(p,"\u00a7cLa votaci\u00f3n ya cerr\u00f3.");
                        p.closeInventory();return;
                    }
                    if(blitzAbilityVote.vote(ba.id,p.getUniqueId(),picked)){
                        Sound clk=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                        if(clk!=null)try{p.playSound(p.getLocation(),clk,0.8f,1.35f);}catch(Throwable ignored){}
                        String vm="\u00a7a\u2713 Votaste: \u00a76"+picked.displayName;
                        actionBarRouter.pushAlert(p.getUniqueId(),vm,ActionBarRouter.P2_ALERT,System.currentTimeMillis(),2000L);
                        MatchFeedback.action(p,vm);
                    }else{
                        MatchFeedback.action(p,"\u00a7eVotaci\u00f3n desactivada por admin.");
                    }
                    openBlitzAbilityVoteGui(p,ba);
                    return;
                }
            }
            return;
        }
        if(top.getHolder() instanceof VotesMenu){
            e.setCancelled(true);
            if(!actionLimiter.allow(p.getUniqueId(),"vote",System.currentTimeMillis()))return;
            VotesMenu vm=(VotesMenu)top.getHolder();int slot=e.getRawSlot();
            Arena va=vm.arena;
            boolean isBlitz=va.mode==Match.Mode.BLITZ;
            if((isBlitz&&slot==31)||(!isBlitz&&slot==22)){p.closeInventory();return;}
            io.recodex.bedwars.platform.shop.PrelobbyState pre=prelobbyFor(va);
            int cd=va.match.state()==Match.State.COUNTDOWN?va.match.countdown():20;
            io.recodex.bedwars.platform.shop.PrelobbyState.VoteResult vr=null;
            if(slot==3)vr=pre.voteAtmosphere(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.DAY,cd);
            else if(slot==4)vr=pre.voteAtmosphere(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.SUNSET,cd);
            else if(slot==5)vr=pre.voteAtmosphere(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.VisualAtmosphere.NIGHT,cd);
            else if(slot==12)vr=pre.voteModifier(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.NORMAL,cd);
            else if(slot==13)vr=pre.voteModifier(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.DOUBLE_GEN,cd);
            else if(slot==14)vr=pre.voteModifier(p.getUniqueId(),io.recodex.bedwars.platform.shop.PrelobbyState.GameModifier.FAST_EVENTS,cd);
            else if(isBlitz&&slot==22){
                openBlitzAbilityVoteGui(p,va);
                return;
            }
            if(vr==io.recodex.bedwars.platform.shop.PrelobbyState.VoteResult.LOCKED){
                String lmsg=ChatColor.RED+"\u2717 Votaci\u00f3n cerrada (\u00faltimos 3s)";
                actionBarRouter.pushAlert(p.getUniqueId(),lmsg,System.currentTimeMillis(),1800L);
                MatchFeedback.action(p,lmsg);
            }else if(vr==io.recodex.bedwars.platform.shop.PrelobbyState.VoteResult.OK){
                String omsg=ChatColor.GREEN+"\u2713 Voto registrado";
                actionBarRouter.pushAlert(p.getUniqueId(),omsg,System.currentTimeMillis(),1800L);
                MatchFeedback.action(p,omsg);
            }
            openVotesMenu(p,va);
            return;
        }
        if(top.getHolder() instanceof Menu){e.setCancelled(true);if(e.getWhoClicked()==p)menuClick(p,(Menu)top.getHolder(),e.getRawSlot(),e.getClick());return;}
        if(top.getHolder() instanceof UpgradesMenu){
            e.setCancelled(true);UpgradesMenu um=(UpgradesMenu)top.getHolder();int slot=e.getRawSlot();
            if(slot==25){p.closeInventory();return;}
            if(slot==16){adaptiveDefend(p,um.arena);upgradesMenu(p,um.arena);return;}
            Arena ua=um.arena;if(!live(p,ua)||!um.owner.equals(p.getUniqueId()))return;
            int team=ua.match.member(p.getUniqueId()).team;String k=tKey(ua,team);
            if(slot==10&&!Boolean.TRUE.equals(teamSharpness.get(k))&&takeDiamonds(p,sharpCost(ua))){teamSharpness.put(k,true);applyTeamWeaponEnchant(ua,team,true);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Filo I desbloqueado");}
            else if(slot==11){int lv=teamProtLevel.getOrDefault(k,0);if(lv<4&&takeDiamonds(p,protCostScaled(ua,lv))){teamProtLevel.put(k,lv+1);applyTeamArmorEnchant(ua,team,lv+1);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Protecci\u00f3n "+(lv+1));}}
            else if(slot==12){int lv=teamHasteLevel.getOrDefault(k,0);if(lv<2&&takeDiamonds(p,hasteCost(ua,lv))){teamHasteLevel.put(k,lv+1);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Prisa Minera "+(lv+1));}}
            else if(slot==13){int lv=teamForgeLevel.getOrDefault(k,0);if(lv<4&&takeDiamonds(p,forgeCostScaled(ua,lv))){teamForgeLevel.put(k,lv+1);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Forja de Base "+(lv+1));}}
            else if(slot==14&&!Boolean.TRUE.equals(teamHealPool.get(k))&&takeDiamonds(p,healCost(ua))){teamHealPool.put(k,true);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Curaci\u00f3n activa");}
            else if(slot>=19&&slot<=22){
                List<String> q=teamTraps.computeIfAbsent(k,x->new ArrayList<>());
                String[] tn={"Trampa","Contraataque","Alarma","Fatiga"};
                int tc=io.recodex.bedwars.platform.shop.ShopCatalog.trapCost(q.size());
                if(q.size()<3&&takeDiamonds(p,tc)){q.add(tn[slot-19]);MatchFeedback.action(p,ChatColor.GREEN+"\u2713 Trampa: "+tn[slot-19]);}
            }
            upgradesMenu(p,ua);
            return;
        }
        if(top.getHolder() instanceof DefenseMenu){
            e.setCancelled(true);DefenseMenu menu=(DefenseMenu)top.getHolder();int slot=e.getRawSlot();
            if(slot==27){p.closeInventory();upgradesMenu(p,menu.arena);return;}
            if(slot==35){p.closeInventory();return;}
            if(slot==31&&live(p,menu.arena)&&menu.owner.equals(p.getUniqueId())&&canDefend(p,menu.arena)){autoDefend(p,menu.arena,bridge());defenseMenu(p,menu.arena);return;}
            int idx=-1;for(int i=0;i<DEFENSE_SLOTS.length;i++)if(DEFENSE_SLOTS[i]==slot){idx=i;break;}
            if(e.getClick()!=ClickType.LEFT||idx<0||idx>=menu.materials.size()||!menu.owner.equals(p.getUniqueId())
                    ||arena(p)!=menu.arena||menu.match!=menu.arena.match||!canDefend(p,menu.arena))return;
            autoDefend(p,menu.arena,menu.materials.get(idx));
            defenseMenu(p,menu.arena);
            return;
        }
        if(top.getHolder() instanceof DraftMenu){
            e.setCancelled(true);DraftMenu d=(DraftMenu)top.getHolder();int slot=e.getRawSlot();
            if(!d.owner.equals(p.getUniqueId())||slot<0||slot>=top.getSize())return;
            int index=slot==11?0:slot==13?1:slot==15?2:-1;
            if(index>=0)getServer().getScheduler().runTask(this,()->{if(p.isOnline()){p.closeInventory();d.pick.accept(index);}});return;
        }
        if(top.getHolder() instanceof TemplateMenu){
            e.setCancelled(true);
            TemplateMenu menu=(TemplateMenu)top.getHolder();
            int slot=e.getRawSlot();
            if(!editor(p,menu.arena)||!menu.arena.world.equals(p.getWorld())||slot<0||slot>=menu.ids.size())return;
            String id=menu.ids.get(slot);
            getServer().getScheduler().runTask(this,()->{
                if(!editor(p,menu.arena)||!menu.arena.world.equals(p.getWorld()))return;
                p.closeInventory();p.performCommand("bed studio2 load "+id);
            });
            return;
        }
        if(top.getHolder() instanceof Wizard){
            e.setCancelled(true);Arena ar=((Wizard)top.getHolder()).arena;
            if(!editor(p,ar)||!ar.world.equals(p.getWorld()))return;
            int slot=e.getRawSlot();if(slot<0||slot>=54)return;
            if(slot>=40&&slot<=46&&slot!=45){
                getServer().getScheduler().runTask(this,()->{
                    if(!editor(p,ar)||!p.getWorld().equals(ar.world)||studioTemplates==null)return;
                    p.closeInventory();
                    p.performCommand("bed studio2 session "+ar.id);
                    if(slot==46){
                        try{templateMenu(p,ar);}catch(IOException failure){msg(p,"Plantillas no disponibles: "+failure.getMessage());}
                    }else p.performCommand("bed studio2 "+Arrays.asList("pos1","pos2","preview","apply","undo").get(slot-40));
                });
                return;
            }
            p.closeInventory();
            if(slot==45)p.performCommand("rx studio mark "+ar.id+" relay");
            else if(slot==49)p.performCommand("rx studio validate "+ar.id);
            else if(slot==53){if(ar.validate()!=null){msg(p,ar.validate());return;}p.performCommand("rx studio exit "+ar.id);p.performCommand("rx studio publish "+ar.id);return;}
            else if(slot/5<ar.spawn.length){String type=slot%5==1?"spawn":slot%5==2?"anchor":slot%5==3?"generator":null;if(type!=null)p.performCommand("rx studio mark "+ar.id+" "+type+" "+(slot/5+1));}
            return;
        }
        if(top.getHolder() instanceof Shop){
            if(!actionLimiter.allow(p.getUniqueId(),"shop",System.currentTimeMillis())){e.setCancelled(true);return;}
            shopClick(p,(Shop)top.getHolder(),e);
        }else if(a!=null){
            InventoryType tt=e.getView().getTopInventory().getType();
            boolean isContainer=live(p,a)&&io.recodex.bedwars.platform.shop.ClassicMechanics.isContainerInventoryType(tt.name());
            if(isContainer){
                // Protect swords from being stashed/lost inside chests; allow all resources/blocks/consumables
                ItemStack cur=e.getCurrentItem();
                if(cur!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.isSwordMaterial(cur.getType().name())){e.setCancelled(true);return;}
                if(e.getCursor()!=null&&io.recodex.bedwars.platform.shop.ClassicMechanics.isSwordMaterial(e.getCursor().getType().name())&&e.getRawSlot()<top.getSize()){e.setCancelled(true);return;}
                return;
            }
            if(tt!=InventoryType.CRAFTING||e.getSlotType()==InventoryType.SlotType.CRAFTING||e.getSlotType()==InventoryType.SlotType.RESULT||!live(p,a))e.setCancelled(true);
        }
    }
    @EventHandler(ignoreCancelled=true) public void drag(InventoryDragEvent e){
        Inventory top=e.getView().getTopInventory();
        InventoryHolder h=top.getHolder();
        if(h instanceof BlitzShopMenu||h instanceof BlitzUpgradesMenu||h instanceof BlitzBankMenu||h instanceof SpectatorMenu||h instanceof StudioProMenu||h instanceof Shop||h instanceof Wizard||h instanceof TemplateMenu||h instanceof Menu){e.setCancelled(true);return;}
        if(e.getWhoClicked() instanceof Player){
            Player dp=(Player)e.getWhoClicked();
            Arena da=arena(dp);
            if(da!=null){
                boolean isContainer=live(dp,da)&&io.recodex.bedwars.platform.shop.ClassicMechanics.isContainerInventoryType(top.getType().name());
                if(!isContainer)e.setCancelled(true);
            }
        }
    }
    @EventHandler(ignoreCancelled=true) public void inventoryOpen(InventoryOpenEvent e){
        if(!(e.getPlayer() instanceof Player))return;
        Player pl=(Player)e.getPlayer();
        Arena ar=arena(pl);
        if(ar==null)return;
        InventoryHolder h=e.getInventory().getHolder();
        if(isPluginMenuHolder(h))return;
        org.bukkit.event.inventory.InventoryType it=e.getInventory().getType();
        if(live(pl,ar)&&(it==org.bukkit.event.inventory.InventoryType.CHEST||it==org.bukkit.event.inventory.InventoryType.ENDER_CHEST))return;
        e.setCancelled(true);
    }
    private static final String[] HUD_ENTRIES={
            "\u00a70\u00a7r","\u00a71\u00a7r","\u00a72\u00a7r","\u00a73\u00a7r","\u00a74\u00a7r",
            "\u00a75\u00a7r","\u00a76\u00a7r","\u00a77\u00a7r","\u00a78\u00a7r","\u00a79\u00a7r",
            "\u00a7a\u00a7r","\u00a7b\u00a7r","\u00a7c\u00a7r","\u00a7d\u00a7r","\u00a7e\u00a7r"
    };
    private boolean scoreboardTitleAnim(){return getConfig().getBoolean("scoreboard.title-animation",true);}
    private static final class Hud {
        final Scoreboard board;final Objective obj;final String[] old=new String[15];
        final Team[] teams=new Team[15];final boolean[] shown=new boolean[15];final int[] lastScore=new int[15];
        final boolean modernTeams=io.recodex.bedwars.platform.ClassicBed.supported();
        final io.recodex.bedwars.platform.hud.NotificationQueue notifications=new io.recodex.bedwars.platform.hud.NotificationQueue();
        String lastNotification;String lobbyBarLabel;double lobbyBarFraction=-1;
        Hud(Player p){
            board=Bukkit.getScoreboardManager().getNewScoreboard();
            obj=board.registerNewObjective("nexo","dummy");
            obj.setDisplayName(ExperienceService.lobbyTitle(0));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            for(int i=0;i<15;i++){
                Team t=board.registerNewTeam("rx_l"+i);
                t.addEntry(HUD_ENTRIES[i]);
                teams[i]=t;
            }
            boolean blankOk=false;
            String blankErr=null;
            try{
                ClassLoader cl=Objective.class.getClassLoader();
                Class<?> nfClass=Class.forName("io.papermc.paper.scoreboard.numbers.NumberFormat",false,cl);
                Object blank=nfClass.getMethod("blank").invoke(null);
                java.lang.reflect.Method m=Objective.class.getMethod("numberFormat",nfClass);
                m.setAccessible(true);
                m.invoke(obj,blank);
                blankOk=true;
            }catch(Throwable ex){
                blankErr=ex.getClass().getSimpleName()+": "+ex.getMessage();
            }
            p.setScoreboard(board);
            // BELOW_NAME health indicator (intentionally NO NumberFormat.blank()!)
            try{
                Objective hp=board.registerNewObjective("rx_hp","health");
                hp.setDisplayName(ChatColor.RED+"\u2764");
                hp.setDisplaySlot(DisplaySlot.BELOW_NAME);
            }catch(Throwable ignored){}
            Bukkit.getLogger().info("[EMY-BED] Scoreboard listo para "+p.getName()+" (zeroFlickerTeams=true numberFormatBlank="+blankOk+(blankErr!=null?" err="+blankErr:"")+")");
        }
        void notify(String channel,io.recodex.bedwars.platform.hud.NotificationQueue.Priority priority,String text,long ttlMillis){
            notifications.offer(channel,priority,text,ttlMillis);
        }
        private void applyTeamLine(int i,String line){
            Team t=teams[i];
            String[] parts=ExperienceService.splitLegacy188(line);
            if(!parts[0].equals(t.getPrefix()))t.setPrefix(parts[0]);
            if(!parts[1].equals(t.getSuffix()))t.setSuffix(parts[1]);
        }
        private void render(Player p,io.recodex.bedwars.platform.hud.HudDirector director,List<String> desired){
            if(introActivePlayers.contains(p.getUniqueId()))return;
            if(p.getScoreboard()!=board)p.setScoreboard(board);
            if(obj.getDisplaySlot()!=DisplaySlot.SIDEBAR)obj.setDisplaySlot(DisplaySlot.SIDEBAR);
            io.recodex.bedwars.platform.hud.SidebarRenderer.Diff diff=director.updateSidebar(desired);
            if(diff.changedCount==0)return;
            List<String> lines=diff.lines;
            for(int i=0;i<15;i++){
                String line=i<lines.size()?lines.get(i):null;
                if(line==null){
                    if(shown[i]){board.resetScores(HUD_ENTRIES[i]);shown[i]=false;old[i]=null;lastScore[i]=-1;}
                    continue;
                }
                int score=lines.size()-i;
                if(!shown[i]||lastScore[i]!=score){
                    obj.getScore(HUD_ENTRIES[i]).setScore(score);
                    shown[i]=true;
                    lastScore[i]=score;
                }
                if(!Objects.equals(line,old[i])){
                    applyTeamLine(i,line);
                    old[i]=line;
                }
            }
        }
        private void flushNotifications(Player p){
            io.recodex.bedwars.platform.hud.NotificationQueue.Message note=notifications.active(System.currentTimeMillis());
            if(note!=null&&!note.text.equals(lastNotification)){MatchFeedback.action(p,note.text);lastNotification=note.text;}
            else if(note==null)lastNotification=null;
        }
        private void updateTitle(boolean animate){
            String title=animate?ExperienceService.lobbyTitle(System.currentTimeMillis()/600L):ExperienceService.lobbyTitle(0);
            if(!title.equals(obj.getDisplayName()))obj.setDisplayName(title);
        }
        private void updateBlitzTitle(boolean animate,Blitz2Rules.Phase phase,boolean bankrupt,boolean nightGold){
            String title=ExperienceService.blitzAnimatedTitle(animate?System.currentTimeMillis()/550L:0L,phase,bankrupt,nightGold);
            if(!title.equals(obj.getDisplayName()))obj.setDisplayName(title);
        }
        void updateBlitz(Player p,Arena a,Match.Member m,io.recodex.bedwars.platform.hud.HudDirector director,boolean animEnabled,int bankPool,String drainTag,int[] charges,int streak,boolean nightGold){
            clearIpShineFromBoard(board);
            Match g=a.match;
            Blitz2Rules.Phase b2p=Blitz2Rules.phaseAt(g.seconds());
            List<String> desired=ExperienceService.blitz2Sidebar(g,m,a.spawn.length,bankPool,drainTag,charges,streak,!modernTeams,a.id);
            render(p,director,desired);
            String mTitle=ExperienceService.modeTitle(Match.Mode.BLITZ);
            if(!mTitle.equals(obj.getDisplayName()))obj.setDisplayName(mTitle);
            flushNotifications(p);
        }
        void update(Player p,Arena a,Match.Member m,io.recodex.bedwars.platform.hud.HudDirector director,boolean animEnabled){
            clearIpShineFromBoard(board);
            Match g=a.match;
            String generators=a.economy==null?null:a.economy.summary(m.team);
            int maxPlayers=a.capacity*a.spawn.length;
            String frEvent=a.mode==Match.Mode.FRACTURE&&g.state()==Match.State.LIVE?fractureEvents.hudEventLine(a.id,g.seconds()):null;
            List<String> desired=ExperienceService.sidebar(g,m,a.spawn.length,a.id,generators,a.incursion==null?null:a.incursion.phase(),maxPlayers,!modernTeams,frEvent);
            render(p,director,desired);
            String modeHdr=(g.state()==Match.State.LIVE||g.state()==Match.State.COUNTDOWN)?ExperienceService.modeTitle(a.mode):ExperienceService.lobbyTitle(animEnabled?System.currentTimeMillis()/600L:0L);
            if(!modeHdr.equals(obj.getDisplayName()))obj.setDisplayName(modeHdr);
            flushNotifications(p);
        }
        void updateLobby(Player p,io.recodex.bedwars.platform.hud.HudDirector director,List<String> desired,String barLabel,double barFraction,boolean animEnabled){
            render(p,director,desired);
            updateTitle(animEnabled);
            flushNotifications(p);
        }
    }

    // ==================== EMY STUDIO PRO (Fase C.1 + Anexo Cofres) ====================
    private static final class StudioSavedState {
        final ItemStack[] contents;
        final ItemStack[] armor;
        final GameMode gameMode;
        final Location location;
        final boolean allowFlight;
        final boolean flying;
        StudioSavedState(Player p){
            this.contents=p.getInventory().getContents().clone();
            this.armor=p.getInventory().getArmorContents().clone();
            this.gameMode=p.getGameMode();
            this.location=p.getLocation().clone();
            this.allowFlight=p.getAllowFlight();
            this.flying=p.isFlying();
        }
    }

    private static final class StudioProMenu implements InventoryHolder {
        enum Kind { MAIN, IMPORTS, ARENAS, CAMERAS, SETTINGS, TEAMS, GENERATORS, PRELOBBY, AUTODETECT, CHECKLIST, EXIT }
        final Kind kind;
        final Inventory inv;
        final List<String> refs=new ArrayList<>();
        final String arenaId;
        StudioProMenu(Kind kind,String title,int size,String arenaId){
            this.kind=kind;this.arenaId=arenaId;
            this.inv=Bukkit.createInventory(this,size,title);
        }
        @Override public Inventory getInventory(){return inv;}
    }

    private io.recodex.bedwars.platform.studio.StudioArenaState studioStateFor(Arena a){
        return studioProStates.computeIfAbsent(a.id,id->{
            io.recodex.bedwars.platform.studio.StudioArenaState st=new io.recodex.bedwars.platform.studio.StudioArenaState(id,a.mode.name());
            st.status=a.published?io.recodex.bedwars.platform.studio.StudioArenaState.Status.ENABLED:io.recodex.bedwars.platform.studio.StudioArenaState.Status.DRAFT;
            st.worldExists=a.world!=null;
            st.minY=Math.max(0,a.floor);
            st.maxBuildY=a.world!=null?Math.min(a.world.getMaxHeight()-4,Math.max(st.minY+40,120)):120;
            st.versionMaxBuildY=a.world!=null?a.world.getMaxHeight()-1:319;
            if(a.relay!=null)st.prelobbySpawn=toVec3i(a.relay);
            st.minPlayers=2;
            st.maxPlayers=Math.max(2,a.capacity*a.spawn.length);
            st.teamSize=Math.max(1,a.capacity);
            for(int i=0;i<a.spawn.length;i++){
                io.recodex.bedwars.platform.studio.StudioArenaState.TeamMarkers tm=st.ensureTeam(i);
                if(a.spawn[i]!=null)tm.spawn=toVec3i(a.spawn[i]);
                if(i<a.anchor.length&&a.anchor[i]!=null)tm.bedHead=toVec3i(a.anchor[i]);
                if(i<a.generator.length&&a.generator[i]!=null)tm.forge=toVec3i(a.generator[i]);
            }
            if(a.diamonds!=null)for(Location dl:a.diamonds)if(dl!=null)st.diamondGenerators.add(toVec3i(dl));
            return st;
        });
    }

    private static io.recodex.bedwars.platform.studio.Vec3i toVec3i(Location loc){
        return new io.recodex.bedwars.platform.studio.Vec3i(loc.getBlockX(),loc.getBlockY(),loc.getBlockZ());
    }

    private boolean isBoundChestBlock(Arena a,Block b){
        if(a==null||b==null)return false;
        if(a.isTeamChestAt(b))return true;
        io.recodex.bedwars.platform.studio.StudioArenaState st=studioProStates.get(a.id);
        if(st==null)return false;
        io.recodex.bedwars.platform.studio.Vec3i v=new io.recodex.bedwars.platform.studio.Vec3i(b.getX(),b.getY(),b.getZ());
        for(io.recodex.bedwars.platform.studio.StudioArenaState.TeamMarkers tm:st.teams.values()){
            if(v.equals(tm.teamChest)||v.equals(tm.enderChest))return true;
        }
        return false;
    }

    @SuppressWarnings("deprecation")
    private boolean setDirectionalChestBlock(World w,int x,int y,int z,boolean ender,String facingStr,boolean clearInv){
        if(w==null)return false;
        int cx=x>>4,cz=z>>4;
        if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
        Block b=w.getBlockAt(x,y,z);
        Material want=ender?Studio.material("ENDER_CHEST","ENDER_CHEST"):Material.CHEST;
        if(want==null)return false;
        boolean changed=(b.getType()!=want);
        if(changed)b.setType(want,false);
        TeamChestPlacer.Facing f;
        try{f=TeamChestPlacer.Facing.valueOf(facingStr==null?"NORTH":facingStr.toUpperCase(Locale.ROOT));}
        catch(Throwable ignored){f=TeamChestPlacer.Facing.NORTH;}
        boolean oriented=false;
        try{
            Class<?> bdCls=Class.forName("org.bukkit.block.data.BlockData");
            Object bd=Bukkit.class.getMethod("createBlockData",String.class).invoke(null,want.name().toLowerCase(Locale.ROOT)+"[facing="+f.name().toLowerCase(Locale.ROOT)+"]");
            b.getClass().getMethod("setBlockData",bdCls,boolean.class).invoke(b,bd,false);
            oriented=true;
        }catch(Throwable ignored){}
        if(!oriented){
            try{b.getClass().getMethod("setData",byte.class,boolean.class).invoke(b,f.legacyData,false);}catch(Throwable ignored){}
        }
        if(clearInv&&!ender){
            try{
                org.bukkit.block.BlockState st=b.getState();
                if(st instanceof org.bukkit.block.Chest)((org.bukkit.block.Chest)st).getBlockInventory().clear();
            }catch(Throwable ignored){}
        }
        return changed;
    }

    private int ensureTeamChestsInWorld(Arena a,boolean clearInventories){
        if(a==null||a.world==null)return 0;
        int placed=0;
        for(Arena.ChestPoint cp:a.teamChests){
            if(setDirectionalChestBlock(a.world,cp.x,cp.y,cp.z,false,cp.facing,clearInventories))placed++;
        }
        for(Arena.ChestPoint cp:a.teamEnderChests){
            if(setDirectionalChestBlock(a.world,cp.x,cp.y,cp.z,true,cp.facing,false))placed++;
        }
        return placed;
    }

    private void clearMatchChests(Arena a){
        if(a==null)return;
        io.recodex.bedwars.platform.studio.StudioArenaState st=studioProStates.get(a.id);
        if(st!=null)st.clearMatchChests();
        for(int i=0;i<8;i++){
            Inventory inv=studioMatchTeamChests.remove(a.id+":"+i);
            if(inv!=null)inv.clear();
        }
        for(Match.Member m:a.match.members()){
            Inventory ec=studioMatchEnderChests.remove(m.id);
            if(ec!=null)ec.clear();
        }
    }

    private void fillStudioBorder(Inventory inv){
        Material m=Studio.material("BLACK_STAINED_GLASS_PANE","STAINED_GLASS_PANE");
        if(m==null)return;
        ItemStack pane=new ItemStack(m);
        if(m.name().equals("STAINED_GLASS_PANE"))pane=new ItemStack(m,1,(short)15);
        ItemMeta meta=pane.getItemMeta();
        if(meta!=null){meta.setDisplayName(" ");setHideTooltip(meta);pane.setItemMeta(meta);}
        for(int i=0;i<inv.getSize();i++)if(inv.getItem(i)==null)inv.setItem(i,pane);
    }

    private CommandSurface.ReloadResult reloadAllConfigsAtomic(){
        File cfgFile=new File(getDataFolder(),"config.yml");
        org.bukkit.configuration.file.YamlConfiguration newCfg=new org.bukkit.configuration.file.YamlConfiguration();
        if(cfgFile.exists()){
            try{newCfg.load(cfgFile);}catch(Exception ex){return new CommandSurface.ReloadResult(false,"config.yml",ex.getMessage());}
        }
        Map<String,org.bukkit.configuration.file.YamlConfiguration> nextStore=new HashMap<>();
        int count=cfgFile.exists()?1:0;
        for(String rel:YAML_RESOURCES){
            File f=new File(getDataFolder(),rel);
            if(!f.exists())continue;
            org.bukkit.configuration.file.YamlConfiguration yc=new org.bukkit.configuration.file.YamlConfiguration();
            try{yc.load(f);}catch(Exception ex){return new CommandSurface.ReloadResult(false,rel,ex.getMessage());}
            nextStore.put(rel,yc);
            count++;
        }
        Map<String,org.bukkit.configuration.file.YamlConfiguration> nextArenaYamls=new HashMap<>();
        if(arenaDir!=null&&arenaDir.isDirectory()){
            File[] afiles=arenaDir.listFiles((d,n)->n.endsWith(".yml"));
            if(afiles!=null){
                for(File af:afiles){
                    org.bukkit.configuration.file.YamlConfiguration ay=new org.bukkit.configuration.file.YamlConfiguration();
                    try{ay.load(af);}catch(Exception ex){return new CommandSurface.ReloadResult(false,"arenas/"+af.getName(),ex.getMessage());}
                    String aid=af.getName().substring(0,af.getName().length()-4).toLowerCase(Locale.ROOT);
                    nextArenaYamls.put(aid,ay);
                    count++;
                }
            }
        }
        reloadConfig();
        yamlStore.clear();
        yamlStore.putAll(nextStore);
        pvpConfig=yamlStore.get("pvp.yml");
        applyPvpProfileToLivePlayers();
        int arenasUpdated=0;
        for(Map.Entry<String,org.bukkit.configuration.file.YamlConfiguration> en:nextArenaYamls.entrySet()){
            String aid=en.getKey();
            Arena a=arenas.get(aid);
            if(a==null)continue;
            org.bukkit.configuration.file.YamlConfiguration ay=en.getValue();
            String dn=ay.getString("display-name",null);
            a.displayName=(dn!=null&&!dn.trim().isEmpty())?ChatColor.translateAlternateColorCodes('&',dn.trim()):null;
            a.published=ay.getBoolean("published",a.published);
            if(!a.published)drainingArenas.remove(aid);
            if(a.match.members().isEmpty()){
                boolean matchChanged=false;
                Match.Mode nm=AdminArenaManager.parseMode(ay.getString("mode",a.mode.name()));
                if(nm!=null&&nm!=a.mode){a.mode=nm;matchChanged=true;}
                int cap=ay.getInt("capacity",a.capacity);
                if(cap>=1&&cap<=4&&cap!=a.capacity){a.capacity=cap;matchChanged=true;}
                if(matchChanged)a.resetMatch();
            }
            arenasUpdated++;
        }
        for(Arena ar:arenas.values()){
            for(Match.Member m:ar.match.members()){
                Player pl=Bukkit.getPlayer(m.id);
                if(pl!=null&&pl.isOnline()){Hud h=huds.get(m.id);if(h!=null)h.update(pl,ar,m,experience.directorFor(m.id,40),scoreboardTitleAnim());}
            }
        }
        for(Player pl:Bukkit.getOnlinePlayers()){
            if(adminGuiSlots.containsKey(pl.getUniqueId())){
                openAdminGui(pl,adminGuiPage.getOrDefault(pl.getUniqueId(),0),adminGuiFilter.getOrDefault(pl.getUniqueId(),"ALL"));
            }
        }
        return new CommandSurface.ReloadResult(true,"",count+" YAMLs validados, "+arenasUpdated+" arenas sincronizadas");
    }
    private void openStudioMain(Player p){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.MAIN,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_MAIN,27,null);
        fillStudioBorder(menu.inv);
        int importsCount=0;
        try{importsCount=io.recodex.bedwars.platform.studio.MapImporter.listCandidates(studioImportsDir.toPath()).size();}catch(IOException ignored){}
        menu.inv.setItem(10,item(Studio.material("MAP","EMPTY_MAP"),"\u00a7a\u00a7lImportar / Crear Mapa","\u00a77Detectados en imports/: \u00a7f"+importsCount,"\u00a78ZIP o carpeta con level.dat","\u00a7eClic para abrir"));
        menu.inv.setItem(12,item(Studio.material("BOOK","BOOK"),"\u00a7e\u00a7lArenas y Borradores","\u00a77Total registradas: \u00a7f"+arenas.size(),"\u00a78Editar, clonar o publicar","\u00a7eClic para abrir"));
        menu.inv.setItem(14,item(Studio.material("SPYGLASS","COMPASS"),"\u00a7b\u00a7lC\u00e1maras y Miradores","\u00a77Rutas: INTRO / ESPECTADOR","\u00a78LOBBY_ORBIT / KILLCAM","\u00a7eClic para abrir"));
        menu.inv.setItem(16,item(Studio.material("COMPARATOR","REDSTONE_COMPARATOR"),"\u00a76\u00a7lAjustes Globales","\u00a77Perfil: \u00a7f"+(getConfig().getString("classic.profile","PLUS").equalsIgnoreCase("PLUS")?"PLUS":"PURO"),"\u00a78Cambiar opciones sin YAML","\u00a7eClic para abrir"));
        int enabled=0;for(Arena a:arenas.values())if(a.published)enabled++;
        int tplCount=0;File[] tpls=studioTemplatesDir==null?null:studioTemplatesDir.listFiles(File::isDirectory);if(tpls!=null)tplCount=tpls.length;
        boolean via=Bukkit.getPluginManager().getPlugin("ViaVersion")!=null;
        menu.inv.setItem(20,item(Material.BEACON,"\u00a7d\u00a7lFijar Lobby aqu\u00ed","\u00a77Actualiza el spawn principal","\u00a7e1 clic para guardar"));
        menu.inv.setItem(22,item(Studio.material("NETHER_STAR","NETHER_STAR"),"\u00a73\u00a7lDiagn\u00f3stico r\u00e1pido","\u00a77API: \u00a7f"+(io.recodex.bedwars.platform.ClassicBed.supported()?"1.21.4 (modern)":"1.8.8 (legacy)"),"\u00a77Arenas listas: \u00a7a"+enabled+"\u00a77/\u00a7f"+arenas.size(),"\u00a77Plantillas: \u00a7f"+tplCount+" \u00a78| \u00a77Imports: \u00a7f"+importsCount,"\u00a77ViaVersion: "+(via?"\u00a7aActivo":"\u00a77No detectado")));
        menu.inv.setItem(24,item(Material.EMERALD,"\u00a7a\u00a7lRecargar Configs","\u00a77Valida config.yml y pvp.yml","\u00a7eRecarga at\u00f3mica"));
        p.openInventory(menu.inv);
    }

    private void openStudioImports(Player p){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.IMPORTS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_IMPORTS,27,null);
        fillStudioBorder(menu.inv);
        try{
            List<io.recodex.bedwars.platform.studio.MapImporter.Candidate> cands=io.recodex.bedwars.platform.studio.MapImporter.listCandidates(studioImportsDir.toPath());
            int slot=10;
            for(io.recodex.bedwars.platform.studio.MapImporter.Candidate c:cands){
                if(slot>16)break;
                String kb=(Math.max(1,c.sizeBytes/1024))+" KB";
                menu.inv.setItem(slot,item(Studio.material(c.zip?"PAPER":"CHEST",c.zip?"PAPER":"CHEST"),"\u00a7a"+c.name,"\u00a77Tipo: \u00a7f"+(c.zip?"ZIP":"Carpeta")+" \u00a78| \u00a7f"+kb,"\u00a77level.dat: "+(c.hasLevelDat?"\u00a7aS\u00cd":"\u00a7cNO"),c.hasLevelDat?"\u00a7eClic para importar":"§cInv\u00e1lido"));
                menu.refs.add(c.name);
                slot++;
            }
            if(cands.isEmpty()){
                menu.inv.setItem(13,item(Studio.material("PAPER","PAPER"),"\u00a7eCarpeta imports/ vac\u00eda","\u00a77Coloca un .zip o carpeta","\u00a77con level.dat en:","\u00a7fplugins/EMY-BED/imports/"));
            }
        }catch(IOException ex){
            menu.inv.setItem(13,item(Material.BARRIER,"\u00a7cError leyendo imports/","\u00a77"+ex.getMessage()));
        }
        menu.inv.setItem(20,item(Studio.material("GLASS","GLASS"),"\u00a7b\u00a7lMundo Vac\u00edo (Void)","\u00a77Crea una arena vac\u00eda con","\u00a77plataforma segura inicial.","\u00a7eClic para crear"));
        menu.inv.setItem(22,item(Studio.material("ARROW","ARROW"),"\u00a77Volver","\u00a7eClic para regresar"));
        p.openInventory(menu.inv);
    }

    private void openStudioArenas(Player p){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.ARENAS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_ARENAS,27,null);
        fillStudioBorder(menu.inv);
        int slot=10;
        for(Arena a:arenas.values()){
            if(slot>16)break;
            io.recodex.bedwars.platform.studio.StudioArenaState st=studioStateFor(a);
            if(a.match.state()==Match.State.LIVE||a.match.state()==Match.State.COUNTDOWN)st.status=io.recodex.bedwars.platform.studio.StudioArenaState.Status.IN_USE;
            else if(a.published)st.status=io.recodex.bedwars.platform.studio.StudioArenaState.Status.ENABLED;
            else if(st.validate().blockerCount>0)st.status=io.recodex.bedwars.platform.studio.StudioArenaState.Status.INCOMPLETE;
            else st.status=io.recodex.bedwars.platform.studio.StudioArenaState.Status.DRAFT;
            menu.inv.setItem(slot,item(Studio.material("GRASS_BLOCK","GRASS"),"\u00a7f\u00a7l"+a.id,st.status.badge,"\u00a77Modo: \u00a7b"+a.mode.name(),"\u00a77Equipos: \u00a7f"+a.spawn.length,"\u00a7eClic izq.: Editar en Studio","\u00a7eClic der.: Publicar/Deshab."));
            menu.refs.add(a.id);
            slot++;
        }
        menu.inv.setItem(22,item(Studio.material("ARROW","ARROW"),"\u00a77Volver"));
        p.openInventory(menu.inv);
    }

    private void openStudioSettings(Player p){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.SETTINGS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_SETTINGS,27,null);
        fillStudioBorder(menu.inv);
        boolean plus=getConfig().getString("classic.profile","PLUS").equalsIgnoreCase("PLUS");
        menu.inv.setItem(11,item(Studio.material("COMPASS","COMPASS"),"\u00a76Perfil CLASSIC: \u00a7f"+(plus?"PLUS":"PURO"),"\u00a77Alterna entre PURO y PLUS","\u00a7eClic para cambiar"));
        menu.inv.setItem(15,item(Studio.material("DIAMOND_SWORD","DIAMOND_SWORD"),"\u00a7bAnimaci\u00f3n Scoreboard: \u00a7f"+(scoreboardTitleAnim()?"ON":"OFF"),"\u00a77Toggle en vivo sin YAML","\u00a7eClic para cambiar"));
        menu.inv.setItem(22,item(Studio.material("ARROW","ARROW"),"\u00a77Volver"));
        p.openInventory(menu.inv);
    }

    private void enterStudioPro(Player p,Arena a){
        if(a.match.state()==Match.State.LIVE||a.match.state()==Match.State.COUNTDOWN){
            msg(p,ChatColor.RED+"Arena en partida activa. Usa una copia o finaliza la partida primero.");
            return;
        }
        io.recodex.bedwars.platform.studio.StudioArenaState st=studioStateFor(a);
        StudioSavedState saved=new StudioSavedState(p);
        io.recodex.bedwars.platform.studio.StudioSession ss;
        try{
            ss=studioProRegistry.open(p.getUniqueId(),a.id,st,saved);
        }catch(IllegalStateException ex){
            msg(p,ChatColor.RED+ex.getMessage());
            return;
        }
        p.closeInventory();
        p.setGameMode(GameMode.CREATIVE);
        p.setAllowFlight(true);
        giveStudioHotbar(p,ss);
        if(a.relay!=null&&!p.getWorld().equals(a.world))teleport(p,a.relay);
        ensureStudioPreviewTask();
        MatchFeedback.action(p,"\u00a7bStudio \u00a78\u25b8 \u00a7f"+a.id+" \u00a78| \u00a7aModo edici\u00f3n activo");
    }

    private void exitStudioPro(Player p,boolean saveChanges,boolean publishAfter){
        io.recodex.bedwars.platform.studio.StudioSession ss=studioProRegistry.get(p.getUniqueId());
        if(ss==null)return;
        if(publishAfter){
            io.recodex.bedwars.platform.studio.StudioArenaState.ChecklistReport rep=ss.state().validate();
            if(!rep.canPublish()){
                msg(p,ChatColor.RED+"No se puede publicar: "+rep.blockerCount+" bloqueante(s) pendientes.");
                openStudioChecklist(p,ss);
                return;
            }
        }
        if(saveChanges){
            Arena a=arenas.get(ss.arenaId());
            studioProStates.put(ss.arenaId(),ss.state().copy());
            if(a!=null&&publishAfter){
                a.published=true;
                ss.state().status=io.recodex.bedwars.platform.studio.StudioArenaState.Status.ENABLED;
                msg(p,ChatColor.GREEN+"\u2713 Arena "+a.id+" guardada y publicada.");
            }else{
                msg(p,ChatColor.YELLOW+"\u2713 Borrador guardado: "+ss.arenaId());
            }
        }else{
            msg(p,ChatColor.GRAY+"Cambios descartados en "+ss.arenaId()+".");
        }
        studioProRegistry.close(p.getUniqueId());
        restoreStudioPlayerState(p,ss);
        if(studioProRegistry.isEmpty()&&studioPreviewTask!=null){
            studioPreviewTask.cancel();
            studioPreviewTask=null;
        }
    }

    private void restoreStudioPlayerState(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        Object raw=ss.savedPlayerState();
        if(!(raw instanceof StudioSavedState))return;
        StudioSavedState saved=(StudioSavedState)raw;
        p.getInventory().setContents(saved.contents);
        p.getInventory().setArmorContents(saved.armor);
        p.setGameMode(saved.gameMode);
        p.setAllowFlight(saved.allowFlight);
        try{p.setFlying(saved.flying&&saved.allowFlight);}catch(Throwable ignored){}
        if(saved.location!=null&&saved.location.getWorld()!=null)teleport(p,saved.location);
        p.updateInventory();
        ss.clearSavedPlayerState();
    }

    private void giveStudioHotbar(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        p.getInventory().clear();
        p.getInventory().setItem(0,item(Studio.material("RED_WOOL","WOOL"),"\u00a7a\u00a7lEquipos","\u00a77Activo: \u00a7f"+ExperienceService.teamName(ss.activeTeam()),"\u00a7eClic: seleccionar/marcar"));
        p.getInventory().setItem(1,item(Material.DIAMOND,"\u00a7b\u00a7lGeneradores","\u00a77Otorgar funci\u00f3n a bloque","\u00a7eClic der.: tipo | izq.: fijar"));
        p.getInventory().setItem(2,item(Material.NETHER_STAR,"\u00a7d\u00a7lPrelobby y L\u00edmites","\u00a77Spawn, minY, maxBuildY, pos1/2"));
        p.getInventory().setItem(3,item(Material.COMPASS,"\u00a7e\u00a7lAuto-Detectar Mapa","\u00a77Escanea camas, diam., esm., cofres"));
        p.getInventory().setItem(4,item(Studio.material("CLOCK","WATCH"),"\u00a73\u00a7lC\u00e1maras","\u00a77Clic der.: +keyframe","\u00a7eShift+Clic der.: men\u00fa"));
        p.getInventory().setItem(6,item(Material.FEATHER,"\u00a76\u00a7lDeshacer / Rehacer","\u00a77Undo: \u00a7f"+ss.undoCount()+" \u00a78| \u00a77Redo: \u00a7f"+ss.redoCount()));
        p.getInventory().setItem(7,item(Material.EMERALD,"\u00a7a\u00a7lChecklist / Publicar","\u00a77Validador pre-publicaci\u00f3n"));
        p.getInventory().setItem(8,item(Studio.material("OAK_DOOR","WOOD_DOOR"),"\u00a7c\u00a7lGuardar y Salir","\u00a77Guardar, publicar o descartar"));
        p.updateInventory();
    }

    private void ensureStudioPreviewTask(){
        if(studioPreviewTask!=null)return;
        studioPreviewTask=getServer().getScheduler().runTaskTimer(this,()->{
            if(studioProRegistry.isEmpty()){
                if(studioPreviewTask!=null){studioPreviewTask.cancel();studioPreviewTask=null;}
                return;
            }
            for(io.recodex.bedwars.platform.studio.StudioSession ss:studioProRegistry.all()){
                Player p=Bukkit.getPlayer(ss.owner());
                if(p==null||!p.isOnline())continue;
                Arena a=arenas.get(ss.arenaId());
                if(a==null||!p.getWorld().equals(a.world))continue;
                io.recodex.bedwars.platform.studio.StudioArenaState st=ss.state();
                if(st.prelobbySpawn!=null)spawnStudioDot(p,a.world,st.prelobbySpawn,0.9,studioEffect("PORTAL",Effect.ENDER_SIGNAL));
                for(io.recodex.bedwars.platform.studio.StudioArenaState.TeamMarkers tm:st.teams.values()){
                    if(tm.spawn!=null)spawnStudioDot(p,a.world,tm.spawn,0.6,studioEffect("HAPPY_VILLAGER",Effect.MOBSPAWNER_FLAMES));
                    if(tm.bedHead!=null)spawnStudioDot(p,a.world,tm.bedHead,1.0,studioEffect("HEART",Effect.SMOKE));
                    if(tm.forge!=null)spawnStudioDot(p,a.world,tm.forge,0.7,studioEffect("FLAME",Effect.MOBSPAWNER_FLAMES));
                    if(tm.teamChest!=null)spawnStudioDot(p,a.world,tm.teamChest,1.2,studioEffect("CRIT",Effect.SMOKE));
                    if(tm.enderChest!=null)spawnStudioDot(p,a.world,tm.enderChest,1.2,studioEffect("PORTAL",Effect.ENDER_SIGNAL));
                }
                for(io.recodex.bedwars.platform.studio.Vec3i d:st.diamondGenerators)spawnStudioDot(p,a.world,d,1.2,studioEffect("WATERDRIP",Effect.SMOKE));
                for(io.recodex.bedwars.platform.studio.Vec3i em:st.emeraldGenerators)spawnStudioDot(p,a.world,em,1.2,studioEffect("HAPPY_VILLAGER",Effect.MOBSPAWNER_FLAMES));
                for(io.recodex.bedwars.platform.lens.CameraPoint cp:st.cameras.track(ss.activeTrack()).points()){
                    Location loc=new Location(a.world,cp.x,cp.y,cp.z);
                    p.playEffect(loc,Effect.SMOKE,0);
                }
                MatchFeedback.action(p,"\u00a7bStudio \u00a78\u25b8 \u00a7f"+ss.arenaId()+" \u00a78| \u00a7e"+ss.subTool().label+" \u00a78| \u00a7c"+ExperienceService.teamName(ss.activeTeam()));
            }
        },16L,16L);
    }

    private static Effect studioEffect(String name,Effect fallback){
        try{return Effect.valueOf(name);}catch(Throwable ignored){return fallback;}
    }
    private void spawnStudioDot(Player viewer,World w,io.recodex.bedwars.platform.studio.Vec3i v,double yOff,Effect effect){
        if(viewer==null||w==null||v==null)return;
        Location loc=new Location(w,v.x+0.5,v.y+yOff,v.z+0.5);
        if(viewer.getLocation().distanceSquared(loc)>6400)return;
        try{viewer.playEffect(loc,effect,0);}catch(Throwable ignored){}
    }

    private void openStudioTeams(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.TEAMS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_TEAMS,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        for(int i=0;i<8;i++){
            String name=ExperienceService.teamName(i);
            boolean active=(ss.activeTeam()==i);
            menu.inv.setItem(i,item(Studio.material(active?"LIME_WOOL":"WHITE_WOOL","WOOL"),(active?"\u00a7a\u00a7l":"\u00a7f")+name,"\u00a77Clic para seleccionar"));
        }
        menu.inv.setItem(18,item(Studio.material("RED_BED","BED"),"\u00a7aSub: Spawn","\u00a77Guarda tu posici\u00f3n actual"));
        menu.inv.setItem(19,item(Studio.material("RED_BED","BED"),"\u00a7cSub: Cama","\u00a77Vincula bloque cama"));
        menu.inv.setItem(20,item(Studio.material("EMERALD","EMERALD"),"\u00a7eSub: NPC TIENDA"));
        menu.inv.setItem(21,item(Studio.material("DIAMOND","DIAMOND"),"\u00a7bSub: NPC MEJORAS"));
        menu.inv.setItem(22,item(Studio.material("ANVIL","ANVIL"),"\u00a76Sub: Forja de Isla"));
        menu.inv.setItem(23,item(Material.CHEST,"\u00a7eSub: Cofre de Equipo","\u00a77Vincula sin destruir bloque"));
        menu.inv.setItem(24,item(Material.ENDER_CHEST,"\u00a7dSub: Ender Chest","\u00a77Vincula sin destruir bloque"));
        p.openInventory(menu.inv);
    }

    private void openStudioGenerators(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.GENERATORS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_GENERATORS,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        menu.inv.setItem(11,item(Material.IRON_INGOT,"\u00a76Forja de Isla","\u00a77Equipo: \u00a7f"+ExperienceService.teamName(ss.activeTeam()),"\u00a7eSpawn a y + 0.5"));
        menu.inv.setItem(13,item(Material.DIAMOND,"\u00a7bGenerador Diamante","\u00a7eSpawn a y + 1.0"));
        menu.inv.setItem(15,item(Material.EMERALD,"\u00a7aGenerador Esmeralda","\u00a7eSpawn a y + 1.0"));
        p.openInventory(menu.inv);
    }

    private void openStudioPrelobby(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        io.recodex.bedwars.platform.studio.StudioArenaState st=ss.state();
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.PRELOBBY,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_PRELOBBY,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        menu.inv.setItem(10,item(Material.NETHER_STAR,"\u00a7dFijar Prelobby aqu\u00ed","\u00a77Actual: \u00a7f"+(st.prelobbySpawn==null?"Sin definir":st.prelobbySpawn)));
        menu.inv.setItem(12,item(Material.BEDROCK,"\u00a7cFijar minY aqu\u00ed","\u00a77Actual: \u00a7f"+st.minY));
        menu.inv.setItem(14,item(Studio.material("FEATHER","FEATHER"),"\u00a7bFijar maxBuildY aqu\u00ed","\u00a77Actual: \u00a7f"+st.maxBuildY));
        menu.inv.setItem(15,item(Studio.material("STICK","STICK"),"\u00a7eFijar pos1 aqu\u00ed","\u00a77Actual: \u00a7f"+(st.pos1==null?"Auto":st.pos1)));
        menu.inv.setItem(16,item(Studio.material("STICK","STICK"),"\u00a7eFijar pos2 aqu\u00ed","\u00a77Actual: \u00a7f"+(st.pos2==null?"Auto":st.pos2)));
        p.openInventory(menu.inv);
    }

    private void runStudioAutoDetect(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        Arena a=arenas.get(ss.arenaId());
        if(a==null||a.world==null){msg(p,ChatColor.RED+"Mundo no disponible.");return;}
        Location c=p.getLocation();
        int rad=Math.min(48,io.recodex.bedwars.platform.studio.StudioAutoDetector.MAX_SCAN_RADIUS);
        List<io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock> found=new ArrayList<>();
        int cx0=c.getBlockX()-rad,cx1=c.getBlockX()+rad;
        int cz0=c.getBlockZ()-rad,cz1=c.getBlockZ()+rad;
        int cy0=Math.max(0,c.getBlockY()-24),cy1=Math.min(a.world.getMaxHeight()-1,c.getBlockY()+24);
        for(int x=cx0;x<=cx1;x++){
            for(int z=cz0;z<=cz1;z++){
                if(!a.world.isChunkLoaded(x>>4,z>>4))continue;
                for(int y=cy0;y<=cy1;y++){
                    Material t=a.world.getBlockAt(x,y,z).getType();
                    String tn=t.name();
                    io.recodex.bedwars.platform.studio.Vec3i pos=new io.recodex.bedwars.platform.studio.Vec3i(x,y,z);
                    if(tn.endsWith("_BED")||tn.equals("BED_BLOCK")){
                        found.add(new io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock(pos,io.recodex.bedwars.platform.studio.StudioAutoDetector.BlockKind.BED,-1));
                    }else if(t==Material.DIAMOND_BLOCK){
                        found.add(new io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock(pos,io.recodex.bedwars.platform.studio.StudioAutoDetector.BlockKind.DIAMOND_BLOCK,-1));
                    }else if(t==Material.EMERALD_BLOCK){
                        found.add(new io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock(pos,io.recodex.bedwars.platform.studio.StudioAutoDetector.BlockKind.EMERALD_BLOCK,-1));
                    }else if(t==Material.CHEST){
                        found.add(new io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock(pos,io.recodex.bedwars.platform.studio.StudioAutoDetector.BlockKind.CHEST,-1));
                    }else if(t==Material.ENDER_CHEST){
                        found.add(new io.recodex.bedwars.platform.studio.StudioAutoDetector.ScannedBlock(pos,io.recodex.bedwars.platform.studio.StudioAutoDetector.BlockKind.ENDER_CHEST,-1));
                    }
                }
            }
        }
        Map<Integer,io.recodex.bedwars.platform.studio.Vec3i> existingBeds=new LinkedHashMap<>();
        for(Map.Entry<Integer,io.recodex.bedwars.platform.studio.StudioArenaState.TeamMarkers> e:ss.state().teams.entrySet()){
            if(e.getValue().bedHead!=null)existingBeds.put(e.getKey(),e.getValue().bedHead);
        }
        io.recodex.bedwars.platform.studio.StudioAutoDetector.DetectionProposal prop=io.recodex.bedwars.platform.studio.StudioAutoDetector.analyze(found,Math.max(2,a.spawn.length),existingBeds);
        ss.setPendingProposal(prop);
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.AUTODETECT,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_AUTODETECT,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        menu.inv.setItem(13,item(Material.COMPASS,"\u00a7e\u00a7lPropuesta de detecci\u00f3n","\u00a7f"+prop.summary(),"\u00a77Radio: \u00a7f"+rad+" blq (chunks cargados)","\u00a78Nada se sobrescribe sin confirmar"));
        menu.inv.setItem(11,item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a\u00a7lAPLICAR PROPUESTA","\u00a77Clic para guardar en borrador"));
        menu.inv.setItem(15,item(Studio.material("RED_WOOL","WOOL"),"\u00a7c\u00a7lOMITIR","\u00a77No modificar la arena"));
        p.openInventory(menu.inv);
    }

    private void openStudioCameras(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        io.recodex.bedwars.platform.studio.StudioCameraEditor.Track tr=ss.activeTrack();
        io.recodex.bedwars.platform.studio.StudioCameraEditor.TrackData td=ss.state().cameras.track(tr);
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.CAMERAS,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_CAMERAS,27,ss==null?null:ss.arenaId());
        fillStudioBorder(menu.inv);
        menu.inv.setItem(10,item(Material.COMPASS,"\u00a73Pista: \u00a7f"+tr.label,"\u00a77Puntos: \u00a7f"+td.points().size(),"\u00a7eClic para rotar pista"));
        menu.inv.setItem(11,item(Studio.material("CLOCK","WATCH"),"\u00a7bDuraci\u00f3n: \u00a7f"+td.durationSeconds()+"s","\u00a7eClic: +1s (3-15s)"));
        menu.inv.setItem(12,item(Material.FEATHER,"\u00a7aTransici\u00f3n: \u00a7f"+td.easing().name(),"\u00a7eClic: LINEAL / SUAVE"));
        menu.inv.setItem(14,item(Material.EMERALD,"\u00a7a\u00a7lPrevisualizar ruta","\u00a77Solo visible para ti"));
        menu.inv.setItem(15,item(Material.ARROW,"\u00a7eInvertir ruta"));
        menu.inv.setItem(16,item(Material.BARRIER,"\u00a7cBorrar \u00faltimo punto"));
        menu.inv.setItem(22,item(Studio.material("OAK_DOOR","WOOD_DOOR"),"\u00a77Volver"));
        p.openInventory(menu.inv);
    }

    private void openStudioChecklist(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        io.recodex.bedwars.platform.studio.StudioArenaState.ChecklistReport rep=ss.state().validate();
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.CHECKLIST,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_CHECKLIST,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        int slot=0;
        for(io.recodex.bedwars.platform.studio.StudioArenaState.CheckItem ci:rep.items){
            if(slot>=18)break;
            String color=ci.level==io.recodex.bedwars.platform.studio.StudioArenaState.Level.OK?"\u00a7a\u2713 ":ci.level==io.recodex.bedwars.platform.studio.StudioArenaState.Level.WARN?"\u00a7e\u26a0 ":"\u00a7c\u2717 ";
            menu.inv.setItem(slot++,item(ci.level==io.recodex.bedwars.platform.studio.StudioArenaState.Level.OK?Material.EMERALD:ci.level==io.recodex.bedwars.platform.studio.StudioArenaState.Level.WARN?Material.GOLD_INGOT:Material.BARRIER,color+ci.code,"\u00a77"+ci.message));
        }
        menu.inv.setItem(22,rep.canPublish()
                ?item(Studio.material("LIME_WOOL","WOOL"),"\u00a7a\u00a7lPUBLICAR ARENA","\u00a770 bloqueantes | "+rep.warnCount+" aviso(s)")
                :item(Material.BARRIER,"\u00a7c\u00a7lBLOQUEADA","\u00a77"+rep.blockerCount+" bloqueante(s) pendientes"));
        p.openInventory(menu.inv);
    }

    private void openStudioExit(Player p,io.recodex.bedwars.platform.studio.StudioSession ss){
        StudioProMenu menu=new StudioProMenu(StudioProMenu.Kind.EXIT,io.recodex.bedwars.platform.studio.StudioArenaState.TITLE_EXIT,27,ss.arenaId());
        fillStudioBorder(menu.inv);
        menu.inv.setItem(11,item(Material.GOLD_INGOT,"\u00a7e\u00a7lGuardar borrador y salir","\u00a77Restaura tu inventario previo"));
        menu.inv.setItem(13,item(Material.EMERALD,"\u00a7a\u00a7lGuardar y publicar","\u00a77Solo si 0 bloqueantes"));
        menu.inv.setItem(15,item(Material.BARRIER,"\u00a7c\u00a7lDescartar cambios","\u00a77Sale sin guardar"));
        p.openInventory(menu.inv);
    }

    private boolean handleStudioInteract(PlayerInteractEvent e){
        Player p=e.getPlayer();
        io.recodex.bedwars.platform.studio.StudioSession ss=studioProRegistry.get(p.getUniqueId());
        if(ss==null)return false;
        int slot=p.getInventory().getHeldItemSlot();
        Action act=e.getAction();
        boolean right=(act==Action.RIGHT_CLICK_AIR||act==Action.RIGHT_CLICK_BLOCK);
        boolean left=(act==Action.LEFT_CLICK_AIR||act==Action.LEFT_CLICK_BLOCK);
        if(!right&&!left)return false;
        e.setCancelled(true);
        Block clicked=e.getClickedBlock();
        if(slot==0){
            if(clicked!=null&&right){
                io.recodex.bedwars.platform.studio.Vec3i pos=new io.recodex.bedwars.platform.studio.Vec3i(clicked.getX(),clicked.getY(),clicked.getZ());
                ss.checkpoint();
                io.recodex.bedwars.platform.studio.StudioArenaState.TeamMarkers tm=ss.state().ensureTeam(ss.activeTeam());
                switch(ss.subTool()){
                    case SPAWN: tm.spawn=toVec3i(p.getLocation());msg(p,"\u00a7a\u2713 Spawn fijado para "+ExperienceService.teamName(ss.activeTeam()));break;
                    case BED: tm.bedHead=pos;msg(p,"\u00a7a\u2713 Cama vinculada para "+ExperienceService.teamName(ss.activeTeam()));break;
                    case SHOP: tm.shopNpc=pos;msg(p,"\u00a7a\u2713 NPC TIENDA marcado para "+ExperienceService.teamName(ss.activeTeam()));break;
                    case UPGRADES: tm.upgradesNpc=pos;msg(p,"\u00a7a\u2713 NPC MEJORAS marcado para "+ExperienceService.teamName(ss.activeTeam()));break;
                    case FORGE: tm.forge=pos;msg(p,"\u00a7a\u2713 Forja vinculada para "+ExperienceService.teamName(ss.activeTeam()));break;
                    case TEAM_CHEST:
                        if(ss.state().assignTeamChest(ss.activeTeam(),pos))msg(p,"\u00a7a\u2713 Cofre de Equipo vinculado (bloque intacto)");
                        else msg(p,"\u00a7c\u2717 Ese cofre ya pertenece a otro equipo.");
                        break;
                    case ENDER_CHEST:
                        if(ss.state().assignEnderChest(ss.activeTeam(),pos))msg(p,"\u00a7a\u2713 Ender Chest vinculado (bloque intacto)");
                        else msg(p,"\u00a7c\u2717 Ese Ender Chest ya pertenece a otro equipo.");
                        break;
                    default: openStudioTeams(p,ss);break;
                }
            }else openStudioTeams(p,ss);
            return true;
        }
        if(slot==1){
            if(right){openStudioGenerators(p,ss);return true;}
            if(clicked!=null){
                io.recodex.bedwars.platform.studio.Vec3i pos=new io.recodex.bedwars.platform.studio.Vec3i(clicked.getX(),clicked.getY(),clicked.getZ());
                ss.checkpoint();
                if(ss.subTool()==io.recodex.bedwars.platform.studio.StudioSession.SubTool.EMERALD){
                    if(!ss.state().emeraldGenerators.contains(pos))ss.state().emeraldGenerators.add(pos);
                    msg(p,"\u00a7a\u2713 Generador Esmeralda otorgado (bloque intacto, y+1.0)");
                }else if(ss.subTool()==io.recodex.bedwars.platform.studio.StudioSession.SubTool.FORGE){
                    ss.state().ensureTeam(ss.activeTeam()).forge=pos;
                    msg(p,"\u00a7a\u2713 Forja de Isla otorgada (y+0.5)");
                }else{
                    if(!ss.state().diamondGenerators.contains(pos))ss.state().diamondGenerators.add(pos);
                    msg(p,"\u00a7b\u2713 Generador Diamante otorgado (bloque intacto, y+1.0)");
                }
            }
            return true;
        }
        if(slot==2){openStudioPrelobby(p,ss);return true;}
        if(slot==3){runStudioAutoDetect(p,ss);return true;}
        if(slot==4){
            if(p.isSneaking())openStudioCameras(p,ss);
            else{
                Location l=p.getLocation();
                ss.checkpoint();
                boolean added=ss.state().cameras.addPoint(ss.activeTrack(),new io.recodex.bedwars.platform.lens.CameraPoint(l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch(),40));
                msg(p,added?"\u00a73\u2713 Keyframe a\u00f1adido a "+ss.activeTrack().label:"\u00a7cL\u00edmite de keyframes alcanzado.");
            }
            return true;
        }
        if(slot==6){
            if(left){boolean ok=ss.undo();msg(p,ok?"\u00a76\u21b6 Deshecho":"\u00a77Nada que deshacer");giveStudioHotbar(p,ss);}
            else{boolean ok=ss.redo();msg(p,ok?"\u00a76\u21b7 Rehecho":"\u00a77Nada que rehacer");giveStudioHotbar(p,ss);}
            return true;
        }
        if(slot==7){openStudioChecklist(p,ss);return true;}
        if(slot==8){openStudioExit(p,ss);return true;}
        return true;
    }

    private void handleStudioMenuClick(Player p,StudioProMenu menu,InventoryClickEvent e){
        int slot=e.getRawSlot();
        io.recodex.bedwars.platform.studio.StudioSession ss=studioProRegistry.get(p.getUniqueId());
        if(menu.kind==StudioProMenu.Kind.MAIN){
            if(slot==10)openStudioImports(p);
            else if(slot==12)openStudioArenas(p);
            else if(slot==14){if(ss!=null)openStudioCameras(p,ss);else msg(p,"\u00a7eEntra a editar una arena en 'Arenas y Borradores' para editar c\u00e1maras.");}
            else if(slot==16)openStudioSettings(p);
            else if(slot==20){
                Location l=p.getLocation();
                World w=l.getWorld();
                if(w!=null&&!worlds.containsKey(w)){w.setSpawnLocation(l.getBlockX(),l.getBlockY(),l.getBlockZ());ensureMainLobbyPlatform();msg(p,"\u00a7a\u2713 Lobby principal fijado en "+w.getName()+" ("+l.getBlockX()+","+l.getBlockY()+","+l.getBlockZ()+")");}
                else msg(p,"\u00a7c\u2717 No puedes fijar el Lobby dentro de una arena.");
            }else if(slot==24){
                msg(p,reloadAllConfigsAtomic().format());
            }
            return;
        }
        if(menu.kind==StudioProMenu.Kind.IMPORTS){
            if(slot==22){openStudioMain(p);return;}
            if(slot==20){
                p.closeInventory();
                msg(p,"\u00a7bPara crear una arena Void usa: \u00a7f/bed studio classic <id> 2");
                return;
            }
            int idx=slot-10;
            if(idx>=0&&idx<menu.refs.size()){
                String name=menu.refs.get(idx);
                String safeId=io.recodex.bedwars.platform.studio.MapImporter.safeArenaId(name);
                if(arenas.containsKey(safeId)){msg(p,"\u00a7c\u2717 No se puede sobrescribir la arena existente: \u00a7f"+safeId);p.closeInventory();return;}
                File src=new File(studioImportsDir,name);
                File dst=new File(studioTemplatesDir,safeId);
                try{
                    io.recodex.bedwars.platform.studio.MapImporter.ImportResult res=name.toLowerCase(Locale.ROOT).endsWith(".zip")
                            ?io.recodex.bedwars.platform.studio.MapImporter.importZip(src.toPath(),dst.toPath(),io.recodex.bedwars.platform.studio.MapImporter.DEFAULT_MAX_BYTES,io.recodex.bedwars.platform.studio.MapImporter.DEFAULT_MAX_ENTRIES)
                            :io.recodex.bedwars.platform.studio.MapImporter.importDirectory(src.toPath(),dst.toPath(),io.recodex.bedwars.platform.studio.MapImporter.DEFAULT_MAX_BYTES,io.recodex.bedwars.platform.studio.MapImporter.DEFAULT_MAX_ENTRIES);
                    msg(p,(res.ok?"\u00a7a\u2713 ":"\u00a7c\u2717 ")+res.message+(res.ok?" \u00a78-> \u00a7ftemplates/"+safeId:""));
                }catch(IOException ex){msg(p,"\u00a7c\u2717 Error importando: "+ex.getMessage());}
                p.closeInventory();
            }
            return;
        }
        if(menu.kind==StudioProMenu.Kind.ARENAS){
            if(slot==22){openStudioMain(p);return;}
            int idx=slot-10;
            if(idx>=0&&idx<menu.refs.size()){
                Arena a=arenas.get(menu.refs.get(idx));
                if(a==null)return;
                if(e.isRightClick()){
                    a.published=!a.published;
                    msg(p,(a.published?"\u00a7a\u2713 Habilitada: ":"\u00a7e\u25cf Deshabilitada: ")+a.id);
                    openStudioArenas(p);
                }else enterStudioPro(p,a);
            }
            return;
        }
        if(menu.kind==StudioProMenu.Kind.SETTINGS){
            if(slot==22){openStudioMain(p);return;}
            if(slot==11){
                String next=getConfig().getString("classic.profile","PLUS").equalsIgnoreCase("PLUS")?"PURO":"PLUS";
                getConfig().set("classic.profile",next);saveConfig();
                msg(p,"\u00a7a\u2713 Perfil CLASSIC: \u00a7f"+next);openStudioSettings(p);
            }else if(slot==15){
                boolean next=!scoreboardTitleAnim();
                getConfig().set("scoreboard.title-animation",next);saveConfig();
                msg(p,"\u00a7a\u2713 Animaci\u00f3n Scoreboard: \u00a7f"+(next?"ON":"OFF"));openStudioSettings(p);
            }
            return;
        }
        if(ss==null)return;
        if(menu.kind==StudioProMenu.Kind.TEAMS){
            if(slot>=0&&slot<8){ss.setActiveTeam(slot);openStudioTeams(p,ss);return;}
            if(slot==18)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.SPAWN);
            else if(slot==19)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.BED);
            else if(slot==20)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.SHOP);
            else if(slot==21)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.UPGRADES);
            else if(slot==22)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.FORGE);
            else if(slot==23)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.TEAM_CHEST);
            else if(slot==24)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.ENDER_CHEST);
            msg(p,"\u00a7aHerramienta: \u00a7f"+ss.subTool().label+" \u00a78| \u00a7f"+ExperienceService.teamName(ss.activeTeam()));
            p.closeInventory();return;
        }
        if(menu.kind==StudioProMenu.Kind.GENERATORS){
            if(slot==11)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.FORGE);
            else if(slot==13)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.DIAMOND);
            else if(slot==15)ss.setSubTool(io.recodex.bedwars.platform.studio.StudioSession.SubTool.EMERALD);
            msg(p,"\u00a7bGenerador activo: \u00a7f"+ss.subTool().label);p.closeInventory();return;
        }
        if(menu.kind==StudioProMenu.Kind.PRELOBBY){
            ss.checkpoint();
            Location l=p.getLocation();
            if(slot==10)ss.state().prelobbySpawn=toVec3i(l);
            else if(slot==12)ss.state().minY=l.getBlockY();
            else if(slot==14)ss.state().maxBuildY=l.getBlockY();
            else if(slot==15)ss.state().pos1=toVec3i(l);
            else if(slot==16)ss.state().pos2=toVec3i(l);
            openStudioPrelobby(p,ss);return;
        }
        if(menu.kind==StudioProMenu.Kind.AUTODETECT){
            if(slot==11){
                io.recodex.bedwars.platform.studio.StudioAutoDetector.DetectionProposal prop=ss.pendingProposal();
                if(prop!=null){ss.checkpoint();prop.apply(ss.state());msg(p,"\u00a7a\u2713 Propuesta aplicada: "+prop.summary());}
                ss.setPendingProposal(null);p.closeInventory();
            }else if(slot==15){
                ss.setPendingProposal(null);msg(p,"\u00a77Propuesta omitida.");p.closeInventory();
            }
            return;
        }
        if(menu.kind==StudioProMenu.Kind.CAMERAS){
            io.recodex.bedwars.platform.studio.StudioCameraEditor.Track tr=ss.activeTrack();
            io.recodex.bedwars.platform.studio.StudioCameraEditor.TrackData td=ss.state().cameras.track(tr);
            if(slot==10){
                io.recodex.bedwars.platform.studio.StudioCameraEditor.Track[] vals=io.recodex.bedwars.platform.studio.StudioCameraEditor.Track.values();
                ss.setActiveTrack(vals[(tr.ordinal()+1)%vals.length]);openStudioCameras(p,ss);
            }else if(slot==11){
                int next=td.durationSeconds()>=15?3:td.durationSeconds()+1;td.setDurationSeconds(next);openStudioCameras(p,ss);
            }else if(slot==12){
                td.setEasing(td.easing()==io.recodex.bedwars.platform.studio.StudioCameraEditor.Easing.SUAVE?io.recodex.bedwars.platform.studio.StudioCameraEditor.Easing.LINEAL:io.recodex.bedwars.platform.studio.StudioCameraEditor.Easing.SUAVE);
                openStudioCameras(p,ss);
            }else if(slot==14){
                try{
                    io.recodex.bedwars.platform.lens.CameraPath path=ss.state().cameras.buildPath(ss.arenaId(),tr);
                    p.closeInventory();
                    Arena a=arenas.get(ss.arenaId());
                    if(a!=null&&a.world!=null){
                        io.recodex.bedwars.platform.lens.CameraPoint first=path.sampleAt(0);
                        teleport(p,new Location(a.world,first.x,first.y,first.z,first.yaw,first.pitch));
                        msg(p,"\u00a73\u2713 Vista previa iniciada ("+path.points().size()+" puntos, "+td.durationSeconds()+"s).");
                    }
                }catch(IllegalStateException ex){msg(p,"\u00a7c"+ex.getMessage());}
            }else if(slot==15){ss.checkpoint();ss.state().cameras.reverse(tr);openStudioCameras(p,ss);}
            else if(slot==16){ss.checkpoint();ss.state().cameras.removeLast(tr);openStudioCameras(p,ss);}
            else if(slot==22)p.closeInventory();
            return;
        }
        if(menu.kind==StudioProMenu.Kind.CHECKLIST){
            if(slot==22)exitStudioPro(p,true,true);
            return;
        }
        if(menu.kind==StudioProMenu.Kind.EXIT){
            if(slot==11)exitStudioPro(p,true,false);
            else if(slot==13)exitStudioPro(p,true,true);
            else if(slot==15)exitStudioPro(p,false,false);
        }
    }

    // ==================== ESPECTADOR SOCIAL (Anti-Ghosting + Aliento) ====================
    private static final class SpectatorMenu implements InventoryHolder {
        enum Kind { ALLIES, CHEERS, STYLE }
        final Kind kind;
        final Inventory inv;
        final Arena arena;
        final List<UUID> refs=new ArrayList<>();
        SpectatorMenu(Kind kind,String title,int size,Arena arena){
            this.kind=kind;this.arena=arena;
            this.inv=Bukkit.createInventory(this,size,title);
        }
        @Override public Inventory getInventory(){return inv;}
    }

    private List<Player> aliveAllies(Arena a,int team){
        List<Player> out=new ArrayList<>();
        for(Match.Member m:a.match.members()){
            if(m.team!=team||!m.alive())continue;
            Player pl=Bukkit.getPlayer(m.id);
            if(pl!=null&&pl.isOnline()&&arena(pl)==a)out.add(pl);
        }
        return out;
    }

    private void giveSpectatorHotbar(Player p,Arena a){
        p.getInventory().clear();
        p.getInventory().setItem(0,item(Material.COMPASS,"\u00a7b\u00a7lBr\u00fajula de Aliados","\u00a77Cambia entre compa\u00f1eros vivos"));
        p.getInventory().setItem(1,item(Material.GOLD_INGOT,"\u00a7a\u00a7lAliento / Felicitar","\u00a77Env\u00eda un mensaje r\u00e1pido (cd 20s)"));
        p.getInventory().setItem(7,item(Material.BOOK,"\u00a7e\u00a7lTu Tarjeta de Estilo","\u00a77Resumen de tus m\u00e9tricas"));
        p.getInventory().setItem(8,item(Studio.material("OAK_DOOR","WOOD_DOOR"),"\u00a7c\u00a7lJugar de nuevo / Salir","\u00a77Volver al lobby o nueva partida"));
        p.updateInventory();
    }

    private void enforceSpectatorTeamCam(Player p,Arena a,Match.Member m){
        List<Player> allies=aliveAllies(a,m.team);
        if(io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.mustLockTeamCam(allies.size())){
            UUID tid=spectatorTargets.get(p.getUniqueId());
            Player target=tid==null?null:Bukkit.getPlayer(tid);
            if(target==null||!target.isOnline()||arena(target)!=a||!allies.contains(target)){
                target=allies.get(0);
                spectatorTargets.put(p.getUniqueId(),target.getUniqueId());
            }
            if(p.getWorld().equals(target.getWorld())&&p.getLocation().distanceSquared(target.getLocation())>144){
                teleport(p,target.getLocation());
            }
        }else{
            if(spectatorTargets.remove(p.getUniqueId())!=null){
                try{p.setSpectatorTarget(null);}catch(Throwable ignored){}
                MatchFeedback.action(p,"\u00a7a\u2713 Equipo eliminado: vuelo libre activado");
            }
        }
    }

    private void openSpectatorAllies(Player p,Arena a){
        Match.Member m=a.match.member(p.getUniqueId());
        if(m==null)return;
        SpectatorMenu menu=new SpectatorMenu(SpectatorMenu.Kind.ALLIES,io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.TITLE_ALLIES,27,a);
        fillStudioBorder(menu.inv);
        List<Player> allies=aliveAllies(a,m.team);
        int slot=10;
        for(Player ally:allies){
            if(slot>16)break;
            int hp=(int)Math.ceil(Math.max(0.0,ally.getHealth()));
            menu.inv.setItem(slot,item(Material.EMERALD,"\u00a7a"+ally.getName(),"\u00a77Vida: \u00a7c"+hp+" \u2764","\u00a7eClic para observar"));
            menu.refs.add(ally.getUniqueId());
            slot++;
        }
        if(allies.isEmpty()){
            menu.inv.setItem(13,item(Material.FEATHER,"\u00a77Sin aliados vivos","\u00a7aVuelo libre habilitado"));
        }
        p.openInventory(menu.inv);
    }

    private void openSpectatorCheers(Player p,Arena a){
        long rem=spectatorSocial.remainingCooldownSec(p.getUniqueId(),System.currentTimeMillis());
        SpectatorMenu menu=new SpectatorMenu(SpectatorMenu.Kind.CHEERS,io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.TITLE_CHEERS,27,a);
        fillStudioBorder(menu.inv);
        String[] msgs=io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.CHEER_MESSAGES;
        int[] slots={11,13,15};
        for(int i=0;i<msgs.length&&i<slots.length;i++){
            menu.inv.setItem(slots[i],item(rem>0?Material.IRON_INGOT:Material.GOLD_INGOT,"\u00a7e"+msgs[i],rem>0?"\u00a7cEspera "+rem+"s":"\u00a7aClic para enviar al equipo"));
        }
        p.openInventory(menu.inv);
    }

    private void openSpectatorStyle(Player p,Arena a){
        Match.Member m=a.match.member(p.getUniqueId());
        SpectatorMenu menu=new SpectatorMenu(SpectatorMenu.Kind.STYLE,io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.TITLE_STYLE,27,a);
        fillStudioBorder(menu.inv);
        int kills=m==null?0:m.kills();
        int beds=m==null?0:m.bedsBroken();
        int sent=awardsTracker.cheersSent(p.getUniqueId());
        int recv=awardsTracker.cheersReceived(p.getUniqueId());
        String archetype=beds>=2?"Demoliciones":kills>=4?"Cazador":sent>=2?"Compa\u00f1ero":"Estratega";
        menu.inv.setItem(13,item(Material.BOOK,"\u00a7e\u00a7l"+archetype,
                "\u00a77Bajas: \u00a7f"+kills+" \u00a78| \u00a77Camas: \u00a7f"+beds,
                "\u00a77Alientos enviados: \u00a7b"+sent,
                "\u00a77Alientos recibidos: \u00a7a"+recv));
        p.openInventory(menu.inv);
    }

    private boolean handleSpectatorInteract(PlayerInteractEvent e){
        Player p=e.getPlayer();
        Arena a=arena(p);
        if(a==null||p.getGameMode()!=GameMode.SPECTATOR)return false;
        Match.Member m=a.match.member(p.getUniqueId());
        if(m==null||m.alive())return false;
        int slot=p.getInventory().getHeldItemSlot();
        e.setCancelled(true);
        if(slot==0)openSpectatorAllies(p,a);
        else if(slot==1)openSpectatorCheers(p,a);
        else if(slot==7)openSpectatorStyle(p,a);
        else if(slot==8){
            if(a.match.state()==Match.State.FINISHED)p.performCommand("bed replay");
            else leave(p);
        }
        return true;
    }

    private void handleSpectatorMenuClick(Player p,SpectatorMenu menu,InventoryClickEvent e){
        int slot=e.getRawSlot();
        Arena a=menu.arena;
        Match.Member m=a==null?null:a.match.member(p.getUniqueId());
        if(m==null)return;
        if(menu.kind==SpectatorMenu.Kind.ALLIES){
            int idx=slot-10;
            if(idx>=0&&idx<menu.refs.size()){
                Player target=Bukkit.getPlayer(menu.refs.get(idx));
                if(target!=null&&target.isOnline()&&arena(target)==a){
                    spectatorTargets.put(p.getUniqueId(),target.getUniqueId());
                    teleport(p,target.getLocation());
                    try{p.setSpectatorTarget(target);}catch(Throwable ignored){}
                    MatchFeedback.action(p,"\u00a7bObservando a \u00a7f"+target.getName());
                }
                p.closeInventory();
            }
            return;
        }
        if(menu.kind==SpectatorMenu.Kind.CHEERS){
            int msgIdx=slot==11?0:slot==13?1:slot==15?2:-1;
            if(msgIdx<0)return;
            long now=System.currentTimeMillis();
            if(!spectatorSocial.allowCheer(p.getUniqueId(),now)){
                long rem=spectatorSocial.remainingCooldownSec(p.getUniqueId(),now);
                msg(p,"\u00a7cEspera "+rem+"s para enviar otro aliento.");
                p.closeInventory();
                return;
            }
            String text=io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.CHEER_MESSAGES[msgIdx];
            String bar=io.recodex.bedwars.platform.shop.AlmaEmy.SpectatorSocial.formatCheerActionBar(p.getName(),text);
            Sound chime=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
            List<Player> allies=aliveAllies(a,m.team);
            for(Player ally:allies){
                awardsTracker.recordCheer(p.getUniqueId(),ally.getUniqueId());
                if(!spectatorSocial.isMuted(ally.getUniqueId())){
                    MatchFeedback.action(ally,bar);
                    if(chime!=null)ally.playSound(ally.getLocation(),chime,0.6f,1.3f);
                }
            }
            MatchFeedback.action(p,"\u00a7a\u2713 Aliento enviado: \u00a7f"+text);
            p.closeInventory();
        }
    }
    // =========================================================================
    // Simple 9-slot In-Game Map Editor (/bed editor <arena|exit|undo|save>)
    // OP Total (isSuperOp) locked + audited in admin-audit.log
    // =========================================================================
    private void auditEditorAction(Player p,String action){
        // Record structured audit line
        try{
            String[] toks=action==null?new String[0]:action.trim().split("\\s+",3);
            String act=toks.length>=1?toks[0]:"EDITOR";
            String tgt=toks.length>=2?toks[1]:"-";
            String chg=toks.length>=3?toks[2]:"";
            String line=AdminAuditLog.formatStructured(p.getName(),AdminAuditLog.CAT_MAPS,tgt,act,"-",chg);
            AdminAuditLog.append(new File(getDataFolder(),"admin-audit.log").toPath(),line);
        }catch(Throwable ignored){}
    }
    private void handleMapEditorCommand(Player p,String[] args){
        if(args.length<2){
            msg(p,"\u00a76=== Editor In-Game (/bed editor) ===");
            msg(p,"\u00a7e/bed editor <arena> \u00a77- Abre el editor (hotbar de 9 \u00fatiles)");
            msg(p,"\u00a7e/bed editor undo [1-10] \u00a77- Deshace \u00faltimo(s) paso(s)");
            msg(p,"\u00a7e/bed editor redo [1-10] \u00a77- Rehace paso(s) deshecho(s)");
            msg(p,"\u00a7e/bed editor history \u00a77- Ver \u00faltimas 8 acciones");
            msg(p,"\u00a7e/bed editor revert \u00a77- Revierte todo al \u00faltimo guardado");
            msg(p,"\u00a7e/bed editor autochests \u00a77- Auto-coloca Cofre y Ender Chest faltantes");
            msg(p,"\u00a7e/bed editor save [keep] \u00a77- Guarda, abre WAITING y sale al Spawn");
            msg(p,"\u00a7e/bed editor exit \u00a77- Sale y restaura inventario/ubicaci\u00f3n");
            return;
        }
        String arg=args[1].toLowerCase(Locale.ROOT);
        if(arg.equals("autochests")||arg.equals("cofres")){
            runEditorAutoChests(p);
            return;
        }
        if(arg.equals("exit")||arg.equals("salir")){
            MapEditorSession.Session cur=mapEditor.get(p.getUniqueId());
            if(cur!=null&&mapEditor.needsExitConfirm(p.getUniqueId(),System.currentTimeMillis(),false)){
                msg(p,"\u00a7e\u26a0 Tienes cambios sin guardar. Usa \u00a7a/bed editor save\u00a7e o repite \u00a7c/bed editor exit\u00a7e en 5s para descartarlos.");
                return;
            }
            exitMapEditor(p,true);
            msg(p,"\u00a7a\u2713 Saliste del editor. Cambios sin guardar revertidos y estado restaurado.");
            return;
        }
        if(arg.equals("undo")||arg.equals("deshacer")){
            int n=1;
            if(args.length>=3){try{n=Integer.parseInt(args[2]);}catch(NumberFormatException ignored){n=1;}}
            performEditorUndo(p,n);
            return;
        }
        if(arg.equals("redo")||arg.equals("rehacer")){
            int n=1;
            if(args.length>=3){try{n=Integer.parseInt(args[2]);}catch(NumberFormatException ignored){n=1;}}
            performEditorRedo(p,n);
            return;
        }
        if(arg.equals("history")||arg.equals("historial")){
            for(String ln:mapEditor.historyLines(p.getUniqueId(),8))msg(p,ln);
            return;
        }
        if(arg.equals("revert")||arg.equals("revertir")){
            MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
            if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
            if(mapEditor.needsRevertConfirm(p.getUniqueId(),System.currentTimeMillis())){
                msg(p,"\u00a7e\u26a0 Esto revertir\u00e1 \u00a7f"+ms.undoStack.size()+"\u00a7e cambios (incluyendo \u00a7f"+ms.pendingBlockChanges+"\u00a7e bloques) al \u00faltimo guardado. Repite \u00a7c/bed editor revert\u00a7e en 5s para confirmar.");
                return;
            }
            Arena a=arenas.get(ms.arenaId);
            List<MapEditorSession.BlockDelta> bRevs=mapEditor.revert(p.getUniqueId());
            if(a!=null&&a.world!=null){
                for(MapEditorSession.BlockDelta bd:bRevs)applyEditorBlockDelta(a.world,bd.x,bd.y,bd.z,bd.newMat,bd.newBlockData,bd.newLegacy);
                if(ms.markersVisible)respawnEditorPreview(a,ms);
            }
            refreshEditorSlot5(p,ms);
            auditEditorAction(p,"REVERT "+ms.arenaId+" blocks="+bRevs.size());
            msg(p,"\u00a7a\u2713 "+ms.lastAction);
            return;
        }
        if(arg.equals("save")||arg.equals("guardar")){
            MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
            if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
            boolean keep=args.length>=3&&(args[2].equalsIgnoreCase("keep")||args[2].equalsIgnoreCase("aqui"));
            saveAndActivateEditorSession(p,ms,!keep);
            return;
        }
        Arena target=arenas.get(args[1]);
        if(target==null||target.world==null){msg(p,"\u00a7cArena no encontrada: "+args[1]);return;}
        if(target.match.state()==Match.State.LIVE&&!target.match.test()){
            msg(p,"\u00a7cHay una partida real en curso en "+target.id+". Usa \u00a7e/bed editor "+target.id+" \u00a7ccuando termine.");
            return;
        }
        if(arena(p)!=null)leave(p);
        List<MapEditorSession.NpcPoint> npcs=new ArrayList<>();
        if(!target.customNpcs.isEmpty()){
            for(MapEditorSession.NpcPoint np:target.customNpcs)npcs.add(np.copy());
        }else{
            for(int t=0;t<target.spawn.length;t++){
                Location base=target.spawn[t];if(base==null)continue;
                double yr=Math.toRadians(base.getYaw()),fx=-Math.sin(yr),fz=Math.cos(yr),rx=-fz,rz=fx;
                Location sl=findSolidSpot(base.clone().add(rx*3.5,0,rz*3.5),base.clone().add(rx*2.5,0,rz*2.5));
                Location ul=findSolidSpot(base.clone().add(-rx*3.5,0,-rz*3.5),base.clone().add(-rx*2.5,0,-rz*2.5));
                npcs.add(new MapEditorSession.NpcPoint(MapEditorSession.NpcType.SHOP,t,sl.getX(),sl.getY(),sl.getZ(),base.getYaw()));
                npcs.add(new MapEditorSession.NpcPoint(MapEditorSession.NpcType.UPGRADES,t,ul.getX(),ul.getY(),ul.getZ(),base.getYaw()));
            }
            if(target.mode==Match.Mode.BLITZ&&target.relay!=null){
                npcs.add(new MapEditorSession.NpcPoint(MapEditorSession.NpcType.BANK,-99,target.relay.getX(),target.relay.getY(),target.relay.getZ(),0f));
            }
        }
        List<MapEditorSession.GenPoint> dias=new ArrayList<>();
        Set<String> sd=new HashSet<>();
        for(Location d:target.diamonds){
            if(d==null)continue;
            String k=HologramLayout.cellKey(d.getBlockX(),d.getBlockY(),d.getBlockZ());
            if(sd.add(k))dias.add(new MapEditorSession.GenPoint(d.getBlockX(),d.getBlockY(),d.getBlockZ()));
        }
        List<MapEditorSession.GenPoint> ems=new ArrayList<>();
        Set<String> se=new HashSet<>();
        for(Location em:target.getEmeralds()){
            if(em==null)continue;
            String k=HologramLayout.cellKey(em.getBlockX(),em.getBlockY(),em.getBlockZ());
            if(se.add(k))ems.add(new MapEditorSession.GenPoint(em.getBlockX(),em.getBlockY(),em.getBlockZ()));
        }
        MapEditorSession.Session ms=mapEditor.enter(p.getUniqueId(),target.id,npcs,dias,ems);
        if(ms==null){msg(p,"\u00a7cOtro administrador ya est\u00e1 editando "+target.id+".");return;}
        for(Arena.ChestPoint cp:target.teamChests)ms.chests.add(new MapEditorSession.ChestPoint(cp.team,cp.x,cp.y,cp.z,false,cp.facing));
        for(Arena.ChestPoint cp:target.teamEnderChests)ms.chests.add(new MapEditorSession.ChestPoint(cp.team,cp.x,cp.y,cp.z,true,cp.facing));
        if(!editorBackups.containsKey(p.getUniqueId()))editorBackups.put(p.getUniqueId(),new EditorBackup(p));
        target.clearEconomy();
        p.getInventory().clear();p.getInventory().setArmorContents(new ItemStack[4]);
        p.setGameMode(GameMode.CREATIVE);p.setAllowFlight(true);p.setFlying(true);
        giveMapEditorHotbar(p,ms);
        Location tpLoc=target.relay!=null?target.relay.clone().add(0,3,0):target.world.getSpawnLocation();
        teleport(p,tpLoc);
        respawnEditorPreview(target,ms);
        startEditorReminderTask();
        auditEditorAction(p,"ENTER "+target.id);
        msg(p,"\u00a7a\u2713 Editor abierto para \u00a7e"+target.id+"\u00a7a ("+npcs.size()+" NPCs, "+target.teamChests.size()+" Cofres, "+target.teamEnderChests.size()+" Ender, "+dias.size()+" Diamantes, "+ems.size()+" Esmeraldas).");
    }
    private void runEditorAutoChests(Player p){
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
        Arena a=arenas.get(ms.arenaId);
        if(a==null||a.world==null){msg(p,"\u00a7cArena no cargada.");return;}
        World w=a.world;
        Set<String> existingChests=new HashSet<>();
        for(MapEditorSession.ChestPoint c:ms.chests)if(!c.ender)existingChests.add(c.key());
        List<TeamChestPlacer.BlockPos> npcPos=new ArrayList<>();
        for(MapEditorSession.NpcPoint np:ms.npcs)npcPos.add(new TeamChestPlacer.BlockPos((int)Math.floor(np.x),(int)Math.floor(np.y),(int)Math.floor(np.z)));
        TeamChestPlacer.SolidProbe probe=new TeamChestPlacer.SolidProbe(){
            public boolean isSolid(int x,int y,int z){
                int cx=x>>4,cz=z>>4;if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
                Material t=w.getBlockAt(x,y,z).getType();
                return t!=Material.AIR&&t.isSolid();
            }
            public boolean isAir(int x,int y,int z){
                int cx=x>>4,cz=z>>4;if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
                return w.getBlockAt(x,y,z).getType()==Material.AIR;
            }
        };
        List<MapEditorSession.ChestPoint> additions=new ArrayList<>();
        for(int t=0;t<a.spawn.length;t++){
            Location sp=a.spawn[t];if(sp==null)continue;
            int sx=sp.getBlockX(),sy=sp.getBlockY(),sz=sp.getBlockZ();
            Block bedBlk=(t<a.beds.length&&a.beds[t]!=null)?a.beds[t].foot:null;
            int bedX=bedBlk!=null?bedBlk.getX():sx+100;
            int bedZ=bedBlk!=null?bedBlk.getZ():sz+100;
            Location genLoc=(t<a.generator.length&&a.generator[t]!=null)?a.generator[t]:null;
            int genX=genLoc!=null?genLoc.getBlockX():sx+100;
            int genZ=genLoc!=null?genLoc.getBlockZ():sz+100;
            TeamChestPlacer.BlockPos keepC=null,keepE=null;
            for(MapEditorSession.ChestPoint c:ms.chests){
                if(c.team==t){
                    if(!c.ender&&keepC==null)keepC=new TeamChestPlacer.BlockPos(c.x,c.y,c.z);
                    if(c.ender&&keepE==null)keepE=new TeamChestPlacer.BlockPos(c.x,c.y,c.z);
                }
            }
            TeamChestPlacer.PairResult pr=TeamChestPlacer.findPair(sx,sy,sz,bedX,bedZ,genX,genZ,npcPos,existingChests,keepC,keepE,probe);
            if(keepC==null&&pr.chest!=null){
                additions.add(new MapEditorSession.ChestPoint(t,pr.chest.pos.x,pr.chest.pos.y,pr.chest.pos.z,false,pr.chest.facing.name()));
                existingChests.add(pr.chest.pos.key());
                setDirectionalChestBlock(w,pr.chest.pos.x,pr.chest.pos.y,pr.chest.pos.z,false,pr.chest.facing.name(),false);
            }
            if(keepE==null&&pr.enderChest!=null){
                additions.add(new MapEditorSession.ChestPoint(t,pr.enderChest.pos.x,pr.enderChest.pos.y,pr.enderChest.pos.z,true,pr.enderChest.facing.name()));
                setDirectionalChestBlock(w,pr.enderChest.pos.x,pr.enderChest.pos.y,pr.enderChest.pos.z,true,pr.enderChest.facing.name(),false);
            }
        }
        if(additions.isEmpty()){
            msg(p,"\u00a7a\u2713 Todos los equipos ya tienen Cofre Normal y Ender Chest asignados.");
            return;
        }
        int added=mapEditor.applyAutoChestsBatch(p.getUniqueId(),additions);
        ms.dirtyBlocks=true;
        refreshEditorSlot5(p,ms);
        auditEditorAction(p,"AUTO_CHESTS "+a.id+" added="+added);
        msg(p,"\u00a7a\u2713 Auto-colocados \u00a7f"+added+"\u00a7a cofres en \u00a7e"+a.id+"\u00a7a. Pulsa \u00a76Slot 5 (Undo)\u00a7a si quieres revertir.");
    }
    private void startEditorReminderTask(){
        if(editorReminderTask!=null)return;
        editorReminderTask=getServer().getScheduler().runTaskTimer(this,()->{
            List<UUID> ids=mapEditor.activeAdminIds();
            if(ids.isEmpty()){
                if(editorReminderTask!=null){editorReminderTask.cancel();editorReminderTask=null;}
                return;
            }
            for(UUID uid:ids){
                Player ep=Bukkit.getPlayer(uid);
                if(ep==null||!ep.isOnline())continue;
                Location el=ep.getLocation();
                String rem=mapEditor.formatSelectionReminder(uid,el.getX(),el.getY(),el.getZ());
                if(rem!=null)MatchFeedback.action(ep,rem);
            }
        },10L,10L);
    }
    @EventHandler public void onEditorSlotChange(org.bukkit.event.player.PlayerItemHeldEvent e){
        Player p=e.getPlayer();
        if(!mapEditor.isEditing(p.getUniqueId()))return;
        if(mapEditor.onSlotChange(p.getUniqueId(),e.getNewSlot())){
            MatchFeedback.action(p,"\u00a77Selecci\u00f3n soltada (cambiaste de herramienta)");
        }
    }
    private void giveMapEditorHotbar(Player p,MapEditorSession.Session ms){
        Material[] mats={
            Studio.material("BLAZE_ROD","BLAZE_ROD"),
            Studio.material("VILLAGER_SPAWN_EGG","MONSTER_EGG"),
            ms!=null&&ms.addChestTypeEnder?Material.ENDER_CHEST:Material.CHEST,
            Material.DIAMOND,
            Material.EMERALD,
            Studio.material("SPECTRAL_ARROW","ARROW"),
            Studio.material("BEACON","COMPASS"),
            Material.EMERALD_BLOCK,
            Studio.material("BARRIER","REDSTONE_BLOCK")
        };
        for(int i=0;i<9;i++){
            String[] ll=MapEditorSession.hotbarLabelAndLore(i,ms);
            String[] loreLines=ll[1].split(" \\| ");
            p.getInventory().setItem(i,item(mats[i],ll[0],loreLines));
        }
    }
    private void refreshEditorSlot2(Player p,MapEditorSession.Session ms){
        if(p==null||ms==null)return;
        String[] ll=MapEditorSession.hotbarLabelAndLore(2,ms);
        p.getInventory().setItem(2,item(ms.addChestTypeEnder?Material.ENDER_CHEST:Material.CHEST,ll[0],ll[1].split(" \\| ")));
    }
    private void refreshEditorSlot5(Player p,MapEditorSession.Session ms){
        if(p==null||ms==null)return;
        String[] ll=MapEditorSession.hotbarLabelAndLore(5,ms);
        p.getInventory().setItem(5,item(Studio.material("SPECTRAL_ARROW","ARROW"),ll[0],ll[1].split(" \\| ")));
    }
    @SuppressWarnings("deprecation")
    private void applyEditorBlockDelta(World w,int x,int y,int z,String matName,String blockData,byte legacy){
        if(w==null)return;
        int cx=x>>4,cz=z>>4;
        if(!w.isChunkLoaded(cx,cz))w.loadChunk(cx,cz);
        Block b=w.getBlockAt(x,y,z);
        boolean restored=false;
        if(blockData!=null&&!blockData.isEmpty()){
            try{
                Class<?> bdCls=Class.forName("org.bukkit.block.data.BlockData");
                Object bd=Bukkit.class.getMethod("createBlockData",String.class).invoke(null,blockData);
                b.getClass().getMethod("setBlockData",bdCls,boolean.class).invoke(b,bd,false);
                restored=true;
            }catch(Throwable ignored){}
        }
        if(!restored){
            Material m=Material.matchMaterial(matName==null?"AIR":matName);
            if(m==null)m=Material.AIR;
            b.setType(m,false);
            try{b.getClass().getMethod("setData",byte.class,boolean.class).invoke(b,legacy,false);}catch(Throwable ignored){}
        }
    }
    private void performEditorUndo(Player p,int count){
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
        List<MapEditorSession.HistoryEntry> done=mapEditor.undoMany(p.getUniqueId(),count);
        if(done.isEmpty()){MatchFeedback.action(p,"\u00a77No hay acciones para deshacer.");return;}
        Arena a=arenas.get(ms.arenaId);
        if(a!=null&&a.world!=null){
            for(MapEditorSession.HistoryEntry he:done){
                if(he.type==MapEditorSession.ActionType.BLOCK_CHANGE&&he.blockDelta!=null){
                    MapEditorSession.BlockDelta bd=he.blockDelta;
                    applyEditorBlockDelta(a.world,bd.x,bd.y,bd.z,bd.oldMat,bd.oldBlockData,bd.oldLegacy);
                }
            }
            if(ms.markersVisible)respawnEditorPreview(a,ms);
        }
        refreshEditorSlot5(p,ms);
        Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
        if(clk!=null)try{p.playSound(p.getLocation(),clk,0.7f,0.9f);}catch(Throwable ignored){}
        String lastDesc=done.get(done.size()-1).description;
        if(done.size()==1){
            MatchFeedback.action(p,"\u00a7e\u21a9 Deshecho: \u00a7f"+lastDesc+" \u00a78| \u00a77Undo: \u00a7e"+ms.undoStack.size()+" \u00a77\u00b7 Redo: \u00a7b"+ms.redoStack.size());
        }else{
            msg(p,"\u00a7e\u21a9 Deshechos \u00a7f"+done.size()+"\u00a7e pasos (\u00faltimo: \u00a7f"+lastDesc+"\u00a7e) \u00a78| \u00a77Undo: \u00a7e"+ms.undoStack.size()+" \u00a77\u00b7 Redo: \u00a7b"+ms.redoStack.size());
        }
        auditEditorAction(p,"UNDO "+ms.arenaId+" count="+done.size()+" last="+lastDesc);
    }
    private void performEditorRedo(Player p,int count){
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
        List<MapEditorSession.HistoryEntry> done=mapEditor.redoMany(p.getUniqueId(),count);
        if(done.isEmpty()){MatchFeedback.action(p,"\u00a77No hay acciones para rehacer.");return;}
        Arena a=arenas.get(ms.arenaId);
        if(a!=null&&a.world!=null){
            for(MapEditorSession.HistoryEntry he:done){
                if(he.type==MapEditorSession.ActionType.BLOCK_CHANGE&&he.blockDelta!=null){
                    MapEditorSession.BlockDelta bd=he.blockDelta;
                    applyEditorBlockDelta(a.world,bd.x,bd.y,bd.z,bd.newMat,bd.newBlockData,bd.newLegacy);
                }
            }
            if(ms.markersVisible)respawnEditorPreview(a,ms);
        }
        refreshEditorSlot5(p,ms);
        Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
        if(clk!=null)try{p.playSound(p.getLocation(),clk,0.7f,1.4f);}catch(Throwable ignored){}
        String lastDesc=done.get(done.size()-1).description;
        if(done.size()==1){
            MatchFeedback.action(p,"\u00a7b\u21aa Rehecho: \u00a7f"+lastDesc+" \u00a78| \u00a77Undo: \u00a7e"+ms.undoStack.size()+" \u00a77\u00b7 Redo: \u00a7b"+ms.redoStack.size());
        }else{
            msg(p,"\u00a7b\u21aa Rehechos \u00a7f"+done.size()+"\u00a7b pasos (\u00faltimo: \u00a7f"+lastDesc+"\u00a7b) \u00a78| \u00a77Undo: \u00a7e"+ms.undoStack.size()+" \u00a77\u00b7 Redo: \u00a7b"+ms.redoStack.size());
        }
        auditEditorAction(p,"REDO "+ms.arenaId+" count="+done.size()+" last="+lastDesc);
    }
    private void respawnEditorPreview(Arena a,MapEditorSession.Session ms){
        if(a==null||a.world==null||ms==null)return;
        clearIslandNpcs(a);
        spawningPluginEntity=true;
        try{
            for(MapEditorSession.NpcPoint np:ms.npcs){
                Location loc=new Location(a.world,np.x,np.y,np.z,np.yaw,0f);
                Location face=loc.clone().add(-Math.sin(Math.toRadians(np.yaw))*3.0,0,Math.cos(Math.toRadians(np.yaw))*3.0);
                boolean isUpg=np.type==MapEditorSession.NpcType.UPGRADES;
                int tm=np.type==MapEditorSession.NpcType.BANK?-99:np.team;
                String nm=np.type==MapEditorSession.NpcType.BANK?(ChatColor.GOLD+""+ChatColor.BOLD+"\u2726 LA BANCA"):(isUpg?UPGRADES_NPC_NAME:SHOP_NPC_NAME);
                spawnTeamNpc(a,tm,loc,face,nm,isUpg,io.recodex.bedwars.platform.shop.AlmaEmy.NpcTheme.VILLAGER);
            }
            for(MapEditorSession.GenPoint g:ms.diamonds){
                spawnNpcHolo(new Location(a.world,g.x+0.5,HologramLayout.genTopY(g.y),g.z+0.5),"\u00a7b\u00a7l\u25c6 DIAMANTE \u00a78\u2022 \u00a7eEDITOR",null);
                spawnNpcHolo(new Location(a.world,g.x+0.5,HologramLayout.genBottomY(g.y),g.z+0.5),"\u00a77("+g.x+", "+g.y+", "+g.z+")",null);
            }
            for(MapEditorSession.GenPoint g:ms.emeralds){
                spawnNpcHolo(new Location(a.world,g.x+0.5,HologramLayout.genTopY(g.y),g.z+0.5),"\u00a7a\u00a7l\u25c6 ESMERALDA \u00a78\u2022 \u00a7eEDITOR",null);
                spawnNpcHolo(new Location(a.world,g.x+0.5,HologramLayout.genBottomY(g.y),g.z+0.5),"\u00a77("+g.x+", "+g.y+", "+g.z+")",null);
            }
        }finally{spawningPluginEntity=false;}
    }
    private boolean handleMapEditorEntityClick(Player p,Entity ent){
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms==null||ent==null)return false;
        int slot=p.getInventory().getHeldItemSlot();
        int nearest=-1;double bestD=9.0;
        Location el=ent.getLocation();
        for(int i=0;i<ms.npcs.size();i++){
            MapEditorSession.NpcPoint np=ms.npcs.get(i);
            double dx=np.x-el.getX(),dy=np.y-el.getY(),dz=np.z-el.getZ();
            double d=dx*dx+dy*dy+dz*dz;
            if(d<bestD){bestD=d;nearest=i;}
        }
        if(nearest<0)return true;
        if(slot==0&&p.isSneaking()){
            mapEditor.removeNpc(p.getUniqueId(),nearest);
            respawnEditorPreview(arenas.get(ms.arenaId),ms);
            refreshEditorSlot5(p,ms);
            MatchFeedback.action(p,"\u00a7c"+ms.lastAction);
            auditEditorAction(p,"REMOVE_NPC "+ms.arenaId+" "+ms.lastAction);
            return true;
        }
        if(slot==0){
            if(ms.selectedNpc==nearest){
                MatchFeedback.action(p,"\u00a7e\u25cf "+ms.lastAction+" \u00a78(Clic piso: mover \u00b7 Izq: soltar)");
                return true;
            }
            mapEditor.selectNpc(p.getUniqueId(),nearest);
            Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
            if(clk!=null)try{p.playSound(p.getLocation(),clk,0.7f,1.25f);}catch(Throwable ignored){}
            MatchFeedback.action(p,"\u00a7e\u25cf "+ms.lastAction+" \u00a78(Clic piso: mover \u00b7 Izq: soltar)");
            return true;
        }
        return true;
    }
    private boolean handleMapEditorInteract(PlayerInteractEvent e){
        Player p=e.getPlayer();
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms==null)return false;
        int slot=p.getInventory().getHeldItemSlot();
        Action act=e.getAction();
        boolean right=(act==Action.RIGHT_CLICK_AIR||act==Action.RIGHT_CLICK_BLOCK);
        boolean left=(act==Action.LEFT_CLICK_AIR||act==Action.LEFT_CLICK_BLOCK);
        if(!right&&!left)return true;
        e.setCancelled(true);
        Arena a=arenas.get(ms.arenaId);
        if(slot==0){
            if(left){mapEditor.deselectAll(p.getUniqueId());MatchFeedback.action(p,"\u00a77Selecci\u00f3n soltada");return true;}
            if(act==Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null&&ms.selectedNpc>=0){
                Block cb=e.getClickedBlock();
                double tx=cb.getX()+0.5,ty=cb.getY()+1,tz=cb.getZ()+0.5;
                if(mapEditor.needsCrossIslandConfirm(p.getUniqueId(),tx,ty,tz,System.currentTimeMillis(),p.isSneaking())){
                    int dist=(int)Math.round(mapEditor.distanceToSelection(p.getUniqueId(),tx,ty,tz));
                    String warn="\u00a7e\u26a0 Destino lejano ("+dist+"m). Repite clic der. en 5s o Shift+clic der. para mover all\u00ed.";
                    MatchFeedback.action(p,warn);
                    msg(p,warn);
                    return true;
                }
                float yaw=p.isSneaking()?FalloutIntroCamera.lookAt(tx,ty,tz,0.5,ty,0.5,1).yaw:p.getLocation().getYaw()+180f;
                mapEditor.moveSelectedNpc(p.getUniqueId(),cb.getX(),cb.getY()+1,cb.getZ(),yaw);
                respawnEditorPreview(a,ms);
                refreshEditorSlot5(p,ms);
                if(a!=null&&a.world!=null)CosmeticsManager.spawnParticle(new Location(a.world,tx,ty+0.6,tz),"VILLAGER_HAPPY","HAPPY_VILLAGER",10,0.35);
                Sound moved=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                if(moved!=null)try{p.playSound(p.getLocation(),moved,0.85f,1.3f);}catch(Throwable ignored){}
                MatchFeedback.action(p,"\u00a7a\u2714 "+ms.lastAction);
                auditEditorAction(p,"MOVE_NPC "+ms.arenaId+" "+ms.lastAction);
            }
            return true;
        }
        if(slot==1){
            if(left||(right&&p.isSneaking())){
                ms.addNpcType=ms.addNpcType.next();
                MatchFeedback.action(p,"\u00a7aTipo de NPC: \u00a7e"+ms.addNpcType.label);
                return true;
            }
            if(act==Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null){
                Block cb=e.getClickedBlock();
                int tm=ms.addNpcType==MapEditorSession.NpcType.BANK?-99:nearestTeamIndex(a,cb.getLocation());
                mapEditor.addNpc(p.getUniqueId(),ms.addNpcType,tm,cb.getX(),cb.getY()+1,cb.getZ(),p.getLocation().getYaw()+180f);
                respawnEditorPreview(a,ms);
                refreshEditorSlot5(p,ms);
                MatchFeedback.action(p,"\u00a7a"+ms.lastAction);
                auditEditorAction(p,"ADD_NPC "+ms.arenaId+" "+ms.lastAction);
            }
            return true;
        }
        if(slot==2){
            if(left){
                ms.addChestTypeEnder=!ms.addChestTypeEnder;
                refreshEditorSlot2(p,ms);
                MatchFeedback.action(p,ms.addChestTypeEnder?"\u00a7dModo cofre: \u00a7fEnder Chest":"\u00a76Modo cofre: \u00a7fCofre Normal");
                return true;
            }
            if(act==Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null&&a!=null&&a.world!=null){
                Block cb=e.getClickedBlock();
                int hitExisting=mapEditor.findChestIndexAt(p.getUniqueId(),cb.getX(),cb.getY(),cb.getZ());
                int tx=hitExisting>=0?cb.getX():cb.getX();
                int ty=hitExisting>=0?cb.getY():cb.getY()+1;
                int tz=hitExisting>=0?cb.getZ():cb.getZ();
                if(p.isSneaking()&&hitExisting>=0){
                    MapEditorSession.ChestPoint rem=ms.chests.get(hitExisting);
                    a.world.getBlockAt(rem.x,rem.y,rem.z).setType(Material.AIR,false);
                    mapEditor.removeChestAt(p.getUniqueId(),hitExisting);
                    ms.dirtyBlocks=true;
                    refreshEditorSlot5(p,ms);
                    MatchFeedback.action(p,"\u00a7c"+ms.lastAction);
                    auditEditorAction(p,"REMOVE_CHEST "+ms.arenaId+" "+ms.lastAction);
                    return true;
                }
                boolean movingExisting=(ms.selectedChest>=0&&hitExisting<0);
                if(movingExisting&&mapEditor.needsCrossIslandConfirm(p.getUniqueId(),tx+0.5,ty,tz+0.5,System.currentTimeMillis(),p.isSneaking())){
                    int dist=(int)Math.round(mapEditor.distanceToSelection(p.getUniqueId(),tx+0.5,ty,tz+0.5));
                    String warn="\u00a7e\u26a0 Destino lejano ("+dist+"m). Repite clic der. en 5s o Shift+clic der. para mover all\u00ed.";
                    MatchFeedback.action(p,warn);msg(p,warn);return true;
                }
                int tm=nearestTeamIndex(a,new Location(a.world,tx+0.5,ty,tz+0.5));
                Location spRef=(tm>=0&&tm<a.spawn.length&&a.spawn[tm]!=null)?a.spawn[tm]:p.getLocation();
                String facing=TeamChestPlacer.facingToward(tx+0.5,tz+0.5,spRef.getX(),spRef.getZ()).name();
                MapEditorSession.ChestPoint prevSel=movingExisting&&ms.selectedChest<ms.chests.size()?ms.chests.get(ms.selectedChest).copy():null;
                boolean placeEnder=prevSel!=null?prevSel.ender:ms.addChestTypeEnder;
                String res=mapEditor.placeOrSelectChest(p.getUniqueId(),tm,tx,ty,tz,placeEnder,facing);
                if(hitExisting<0){
                    if(prevSel!=null)a.world.getBlockAt(prevSel.x,prevSel.y,prevSel.z).setType(Material.AIR,false);
                    setDirectionalChestBlock(a.world,tx,ty,tz,placeEnder,facing,false);
                    ms.dirtyBlocks=true;
                    Sound moved=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                    if(moved!=null)try{p.playSound(p.getLocation(),moved,0.85f,1.25f);}catch(Throwable ignored){}
                    MatchFeedback.action(p,"\u00a7a\u2714 "+res);
                }else{
                    Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
                    if(clk!=null)try{p.playSound(p.getLocation(),clk,0.7f,1.25f);}catch(Throwable ignored){}
                    MatchFeedback.action(p,"\u00a7e\u25cf "+res);
                }
                refreshEditorSlot5(p,ms);
                auditEditorAction(p,"EDIT_CHEST "+ms.arenaId+" "+res);
            }
            return true;
        }
        if(slot==3||slot==4){
            boolean em=(slot==4);
            if(left){mapEditor.deselectAll(p.getUniqueId());MatchFeedback.action(p,"\u00a77Selecci\u00f3n soltada");return true;}
            if(act==Action.RIGHT_CLICK_BLOCK&&e.getClickedBlock()!=null){
                Block cb=e.getClickedBlock();
                int bx=cb.getX(),by=cb.getY()+1,bz=cb.getZ();
                if(p.isSneaking()&&!mapEditor.hasSelection(p.getUniqueId())){
                    if(mapEditor.removeGenNear(p.getUniqueId(),em,bx,by,bz,9.0)){
                        respawnEditorPreview(a,ms);
                        refreshEditorSlot5(p,ms);
                        MatchFeedback.action(p,"\u00a7c"+ms.lastAction);
                        auditEditorAction(p,"REMOVE_GEN "+ms.arenaId+" "+ms.lastAction);
                    }else MatchFeedback.action(p,"\u00a77No hay generador cerca.");
                    return true;
                }
                int curSel=em?ms.selectedEmerald:ms.selectedDiamond;
                int hit=mapEditor.findGenIndexNear(p.getUniqueId(),em,bx,by,bz);
                boolean isMovingExisting=(curSel>=0&&hit<0);
                if(isMovingExisting&&mapEditor.needsCrossIslandConfirm(p.getUniqueId(),bx+0.5,by,bz+0.5,System.currentTimeMillis(),p.isSneaking())){
                    int dist=(int)Math.round(mapEditor.distanceToSelection(p.getUniqueId(),bx+0.5,by,bz+0.5));
                    String warn="\u00a7e\u26a0 Destino lejano ("+dist+"m). Repite clic der. en 5s o Shift+clic der. para mover all\u00ed.";
                    MatchFeedback.action(p,warn);
                    msg(p,warn);
                    return true;
                }
                String res=mapEditor.placeOrSelectGen(p.getUniqueId(),em,bx,by,bz);
                respawnEditorPreview(a,ms);
                refreshEditorSlot5(p,ms);
                if(isMovingExisting){
                    if(a!=null&&a.world!=null)CosmeticsManager.spawnParticle(new Location(a.world,bx+0.5,by+0.6,bz+0.5),"VILLAGER_HAPPY","HAPPY_VILLAGER",10,0.35);
                    Sound moved=resolveSound("ENTITY_EXPERIENCE_ORB_PICKUP","ORB_PICKUP");
                    if(moved!=null)try{p.playSound(p.getLocation(),moved,0.85f,1.3f);}catch(Throwable ignored){}
                    MatchFeedback.action(p,"\u00a7a\u2714 "+res);
                }else if(res.contains("seleccionado")){
                    Sound clk=resolveSound("UI_BUTTON_CLICK","CLICK");
                    if(clk!=null)try{p.playSound(p.getLocation(),clk,0.7f,1.25f);}catch(Throwable ignored){}
                    MatchFeedback.action(p,"\u00a7e\u25cf "+res);
                }else{
                    MatchFeedback.action(p,"\u00a7a"+res);
                }
                auditEditorAction(p,"EDIT_GEN "+ms.arenaId+" "+res);
            }
            return true;
        }
        if(slot==5){
            if(right&&p.isSneaking())performEditorRedo(p,1);
            else performEditorUndo(p,1);
            return true;
        }
        if(slot==6&&right){
            if(p.isSneaking()){
                int adj=mapEditor.realignAndNormalize(p.getUniqueId());
                if(ms.markersVisible)respawnEditorPreview(a,ms);
                refreshEditorSlot5(p,ms);
                msg(p,"\u00a76[Editor] \u00a7f"+ms.arenaId+" \u00a78| \u00a7e"+ms.lastAction+" \u00a78| \u00a77NPCs: \u00a7e"+ms.npcs.size()+" \u00a77Diam: \u00a7b"+ms.diamonds.size()+" \u00a77Esm: \u00a7a"+ms.emeralds.size());
                if(adj>0)auditEditorAction(p,"REALIGN_HOLOS "+ms.arenaId+" adj="+adj);
            }else{
                ms.markersVisible=!ms.markersVisible;
                if(ms.markersVisible)respawnEditorPreview(a,ms);else clearIslandNpcs(a);
                MatchFeedback.action(p,"\u00a7dMarcadores: "+(ms.markersVisible?"\u00a7aON \u00a77(bloques protegidos)":"\u00a7cOFF \u00a77(edici\u00f3n libre de bloques)"));
            }
            return true;
        }
        if(slot==7&&right){
            saveAndActivateEditorSession(p,ms,!p.isSneaking());
            return true;
        }
        if(slot==8&&right){
            if(mapEditor.needsExitConfirm(p.getUniqueId(),System.currentTimeMillis(),p.isSneaking())){
                msg(p,"\u00a7e\u26a0 Tienes cambios sin guardar. Pulsa \u00a7aSlot 7\u00a7e para guardar o \u00a7cShift+Clic der.\u00a7e (o clic de nuevo en 5s) para salir sin guardar.");
                return true;
            }
            exitMapEditor(p,true);
            msg(p,"\u00a7a\u2713 Saliste del editor. Cambios sin guardar revertidos.");
            return true;
        }
        return true;
    }
    private int nearestTeamIndex(Arena a,Location loc){
        if(a==null||a.spawn==null||loc==null)return 0;
        int best=0;double bestD=Double.MAX_VALUE;
        for(int i=0;i<a.spawn.length;i++){
            if(a.spawn[i]==null)continue;
            double d=a.spawn[i].distanceSquared(loc);
            if(d<bestD){bestD=d;best=i;}
        }
        return best;
    }
    private void saveAndActivateEditorSession(Player p,MapEditorSession.Session ms,boolean exitToSpawn){
        if(ms==null){msg(p,"\u00a7cNo est\u00e1s editando ninguna arena.");return;}
        Arena a=arenas.get(ms.arenaId);
        if(a==null||a.world==null){
            for(String ln:MapEditorSession.formatSaveMessages(new MapEditorSession.SaveValidationReport(ms.arenaId,false,false,"Arena no cargada",exitToSpawn,0,"",false,false,"UNKNOWN",false,true,0,0,0,0,0,0,0,0,0,0,0,Collections.emptyList())))msg(p,ln);
            return;
        }
        boolean wasDirtyBlocks=ms.dirtyBlocks;
        boolean templateSynced=false;
        try{
            int[] remD=new int[1],remE=new int[1];
            List<MapEditorSession.GenPoint> uniqD=MapEditorSession.deduplicateGens(ms.diamonds,remD);
            List<MapEditorSession.GenPoint> uniqE=MapEditorSession.deduplicateGens(ms.emeralds,remE);
            a.customNpcs.clear();
            for(MapEditorSession.NpcPoint np:ms.npcs)a.customNpcs.add(np.copy());
            // Assign unique diamonds cleanly; for 8-team/4-island arenas keep every team slot valid using nearest unique cell
            for(int i=0;i<a.diamonds.length;i++)a.diamonds[i]=null;
            if(!uniqD.isEmpty()){
                if(uniqD.size()>=a.diamonds.length){
                    for(int i=0;i<a.diamonds.length;i++){
                        MapEditorSession.GenPoint g=uniqD.get(i);
                        a.diamonds[i]=new Location(a.world,g.x+0.5,g.y,g.z+0.5);
                    }
                }else{
                    for(int i=0;i<a.diamonds.length;i++){
                        Location ref=a.spawn[i]!=null?a.spawn[i]:a.relay;
                        MapEditorSession.GenPoint bestG=uniqD.get(i%uniqD.size());
                        if(ref!=null){
                            double bestD=Double.MAX_VALUE;
                            for(MapEditorSession.GenPoint g:uniqD){
                                double dx=(g.x+0.5)-ref.getX(),dz=(g.z+0.5)-ref.getZ();
                                double dd=dx*dx+dz*dz;
                                if(dd<bestD){bestD=dd;bestG=g;}
                            }
                        }
                        a.diamonds[i]=new Location(a.world,bestG.x+0.5,bestG.y,bestG.z+0.5);
                    }
                }
            }
            a.emeralds.clear();
            for(MapEditorSession.GenPoint g:uniqE)a.emeralds.add(new Location(a.world,g.x+0.5,g.y,g.z+0.5));
            a.teamChests.clear();a.teamEnderChests.clear();
            Set<String> seenCh=new HashSet<>();
            for(MapEditorSession.ChestPoint cp:ms.chests){
                if(!seenCh.add(cp.key()))continue;
                if(cp.ender)a.teamEnderChests.add(new Arena.ChestPoint(cp.team,cp.x,cp.y,cp.z,cp.facing));
                else a.teamChests.add(new Arena.ChestPoint(cp.team,cp.x,cp.y,cp.z,cp.facing));
            }
            if(ensureTeamChestsInWorld(a,false)>0)wasDirtyBlocks=true;
            boolean priorPub=a.published;
            boolean isTestArena="bp_test".equalsIgnoreCase(a.id)||"test_arena_v2".equalsIgnoreCase(a.id);
            a.published=isTestArena?priorPub:true;
            a.save();
            if(wasDirtyBlocks){
                a.world.save();
                File tpl=new File(getDataFolder(),"world_templates/"+a.id);
                try{templateSynced=ArenaWorldResetter.updateTemplate(a.world.getWorldFolder().toPath(),tpl.toPath());}catch(Throwable ex){templateSynced=false;}
            }
            // Real disk re-read validation
            Arena reloaded=Arena.load(a.id,a.world,a.file);
            long yamlBytes=a.file.length();
            String yamlMtime=new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date(a.file.lastModified()));
            // Sync reloaded state back into live Arena + transition cleanly to WAITING
            a.customNpcs.clear();a.customNpcs.addAll(reloaded.customNpcs);
            a.teamChests.clear();a.teamChests.addAll(reloaded.teamChests);
            a.teamEnderChests.clear();a.teamEnderChests.addAll(reloaded.teamEnderChests);
            for(int i=0;i<a.diamonds.length;i++)a.diamonds[i]=i<reloaded.diamonds.length?reloaded.diamonds[i]:null;
            a.emeralds.clear();a.emeralds.addAll(reloaded.emeralds);
            a.published=reloaded.published;
            a.clearEconomy();clearIslandNpcs(a);clearBedHolos(a);
            a.resetMatch();a.resetting=false;
            ensureTeamChestsInWorld(a,false);
            // Preload spawn & relay chunks
            if(a.relay!=null){int rx=a.relay.getBlockX()>>4,rz=a.relay.getBlockZ()>>4;if(!a.world.isChunkLoaded(rx,rz))a.world.loadChunk(rx,rz);}
            for(Location sp:a.spawn)if(sp!=null){int sx=sp.getBlockX()>>4,sz=sp.getBlockZ()>>4;if(!a.world.isChunkLoaded(sx,sz))a.world.loadChunk(sx,sz);}
            // Respawn definitive NPCs + generator holograms
            ensureTeamChestsInWorld(a,true);
        spawnIslandNpcs(a);
            int liveDias=uniqD.size(),liveEms=uniqE.size(),holosActual=0,holosExpected=a.customNpcs.size()*2;
            int holosDup=0;
            Set<String> seenHoloPos=new HashSet<>();
            for(UUID hid:arenaNpcHolos){
                org.bukkit.entity.Entity he=resolveEntity(a,hid);
                if(he!=null&&he.isValid()&&a.world.equals(he.getWorld())){
                    holosActual++;
                    Location hl=he.getLocation();
                    String hk=Math.round(hl.getX()*10)+","+Math.round(hl.getY()*100)+","+Math.round(hl.getZ()*10)+":"+String.valueOf(he.getCustomName());
                    if(!seenHoloPos.add(hk))holosDup++;
                }
            }
            if(a.physical()){
                a.economy=new ClassicEconomy(a);
                liveDias=a.economy.diamondCount();
                liveEms=a.economy.emeraldCount();
                holosActual+=a.economy.hologramCount();
                holosExpected+=(uniqD.size()+uniqE.size())*3;
            }
            int liveNpcs=0;
            for(UUID uid:arenaNpcs.keySet()){
                org.bukkit.entity.Entity en=resolveEntity(a,uid);
                if(en!=null&&en.isValid()&&a.world.equals(en.getWorld()))liveNpcs++;
            }
            List<String> warnings=new ArrayList<>();
            String vErr=a.validate();
            if(vErr!=null)warnings.add(vErr);
            for(MapEditorSession.NpcPoint np:a.customNpcs){
                Location nl=new Location(a.world,np.x,np.y,np.z);
                if(!a.inside(nl))warnings.add("NPC "+np.type.label+" fuera de radio ("+(int)np.x+","+(int)np.y+","+(int)np.z+")");
                else if(!a.world.getBlockAt(nl.getBlockX(),nl.getBlockY()-1,nl.getBlockZ()).getType().isSolid())warnings.add("NPC "+np.type.label+" sin piso sólido ("+(int)np.x+","+(int)np.y+","+(int)np.z+")");
            }
            for(MapEditorSession.GenPoint gp:uniqD){
                Location gl=new Location(a.world,gp.x+0.5,gp.y,gp.z+0.5);
                if(!a.inside(gl))warnings.add("Diamante fuera de radio ("+gp.x+","+gp.y+","+gp.z+")");
                else if(!a.world.getBlockAt(gp.x,gp.y-1,gp.z).getType().isSolid())warnings.add("Diamante sin piso sólido ("+gp.x+","+gp.y+","+gp.z+")");
            }
            for(MapEditorSession.GenPoint gp:uniqE){
                Location gl=new Location(a.world,gp.x+0.5,gp.y,gp.z+0.5);
                if(!a.inside(gl))warnings.add("Esmeralda fuera de radio ("+gp.x+","+gp.y+","+gp.z+")");
                else if(!a.world.getBlockAt(gp.x,gp.y-1,gp.z).getType().isSolid())warnings.add("Esmeralda sin piso sólido ("+gp.x+","+gp.y+","+gp.z+")");
            }
            int liveChests=0,liveEnders=0;
            for(Arena.ChestPoint cp:a.teamChests)if(a.world.getBlockAt(cp.x,cp.y,cp.z).getType()==Material.CHEST)liveChests++;
            Material ecMat=Studio.material("ENDER_CHEST","ENDER_CHEST");
            for(Arena.ChestPoint cp:a.teamEnderChests)if(a.world.getBlockAt(cp.x,cp.y,cp.z).getType()==ecMat)liveEnders++;
            mapEditor.markSaved(p.getUniqueId());
            if(exitToSpawn){
                mapEditor.exit(p.getUniqueId());
                EditorBackup eb=editorBackups.remove(p.getUniqueId());
                if(eb!=null)eb.restoreNoTeleport(p);
                teleportToBedWarsLobby(p);
            }else{
                refreshEditorSlot5(p,ms);
            }
            MapEditorSession.SaveValidationReport rep=new MapEditorSession.SaveValidationReport(
                a.id,true,true,null,exitToSpawn,yamlBytes,yamlMtime,
                wasDirtyBlocks,templateSynced,a.match.state().name(),a.published,mapEditor.isArenaLocked(a.id),
                liveNpcs,a.customNpcs.size(),liveDias,uniqD.size(),liveEms,uniqE.size(),
                holosActual,holosExpected,holosDup,remD[0],remE[0],warnings
            );
            rep.chestsActual=liveChests;rep.chestsExpected=a.teamChests.size();
            rep.endersActual=liveEnders;rep.endersExpected=a.teamEnderChests.size();
            for(String ln:MapEditorSession.formatSaveMessages(rep))msg(p,ln);
            Sound ok=resolveSound("ENTITY_PLAYER_LEVELUP","LEVEL_UP");
            if(ok!=null)try{p.playSound(p.getLocation(),ok,0.9f,1.2f);}catch(Throwable ignored){}
            MatchFeedback.title(p,"\u00a7a\u00a7l\u2714 \u00a1"+a.id+" LISTO!",exitToSpawn?"\u00a77Guardado \u00b7 En espera \u00b7 Spawn":"\u00a77Guardado y validado");
            auditEditorAction(p,"SAVE "+a.id+" exit="+exitToSpawn+" state="+a.match.state().name()+" npcs="+liveNpcs+"/"+a.customNpcs.size()+" ch="+liveChests+"/"+a.teamChests.size()+" ec="+liveEnders+"/"+a.teamEnderChests.size()+" dia="+liveDias+"/"+uniqD.size()+" eme="+liveEms+"/"+uniqE.size()+" blocks="+wasDirtyBlocks+" tpl="+templateSynced+" warns="+warnings.size());
        }catch(Exception ex){
            auditEditorAction(p,"SAVE_FAIL "+a.id+" err="+ex.getMessage());
            for(String ln:MapEditorSession.formatSaveMessages(new MapEditorSession.SaveValidationReport(a.id,false,false,ex.getMessage(),exitToSpawn,0,"",wasDirtyBlocks,templateSynced,a.match.state().name(),a.published,true,0,0,0,0,0,0,0,0,0,0,0,Collections.emptyList())))msg(p,ln);
        }
    }
    private void exitMapEditor(Player p,boolean restorePlayer){
        if(p==null)return;
        MapEditorSession.Session ms=mapEditor.get(p.getUniqueId());
        if(ms!=null){
            Arena a=arenas.get(ms.arenaId);
            if(ms.pendingBlockChanges>0&&a!=null&&a.world!=null){
                List<MapEditorSession.BlockDelta> bRevs=mapEditor.revert(p.getUniqueId());
                for(MapEditorSession.BlockDelta bd:bRevs)applyEditorBlockDelta(a.world,bd.x,bd.y,bd.z,bd.newMat,bd.newBlockData,bd.newLegacy);
            }
            mapEditor.exit(p.getUniqueId());
            if(a!=null){a.clearEconomy();clearIslandNpcs(a);}
            auditEditorAction(p,"EXIT "+ms.arenaId);
        }
        EditorBackup eb=editorBackups.remove(p.getUniqueId());
        if(restorePlayer&&eb!=null){
            eb.restoreNoTeleport(p);
            if(!teleportToBedWarsLobby(p)&&eb.loc!=null&&eb.loc.getWorld()!=null)teleport(p,eb.loc);
        }
    }
}
