package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.io.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;

final class Arena {
    final String id;
    World world;
    final File file;
    final Location[] spawn, anchor, generator;
    final ClassicBed[] beds;
    final Location[] diamonds;
    final List<Location> emeralds=new ArrayList<>();
    final List<MapEditorSession.NpcPoint> customNpcs=new ArrayList<>();
    final List<ChestPoint> teamChests=new ArrayList<>();
    final List<ChestPoint> teamEnderChests=new ArrayList<>();
    static final class ChestPoint {
        final int team,x,y,z; final String facing;
        ChestPoint(int team,int x,int y,int z,String facing){this.team=team;this.x=x;this.y=y;this.z=z;this.facing=facing==null?"NORTH":facing.toUpperCase(Locale.ROOT);}
        ChestPoint copy(){return new ChestPoint(team,x,y,z,facing);}
    }
    boolean isTeamChestAt(Block b){
        if(b==null)return false;
        int bx=b.getX(),by=b.getY(),bz=b.getZ();
        for(ChestPoint cp:teamChests)if(cp.x==bx&&cp.y==by&&cp.z==bz)return true;
        for(ChestPoint cp:teamEnderChests)if(cp.x==bx&&cp.y==by&&cp.z==bz)return true;
        return false;
    }
    List<Location> getEmeralds(){
        if(!emeralds.isEmpty())return Collections.unmodifiableList(emeralds);
        if(relay!=null)return Collections.singletonList(relay);
        return Collections.emptyList();
    }
    boolean physicalEconomy;
    boolean lastBreathTest;
    boolean innerRegenTest;
    final Map<UUID,RegenSession> regenSessions=new HashMap<>();
    boolean innerRegen(){return innerRegenTest&&mode==Match.Mode.BLITZ;}
    final Set<UUID> downedPlayers=new HashSet<>();
    final Map<UUID,Location> rescueOrigins=new HashMap<>();
    boolean lastBreath(){return (lastBreathTest&&mode==Match.Mode.BLITZ)||(mode==Match.Mode.FRACTURE&&fractureBeds());}
    /** FRACTURE bed-anchored variant: no portable-core geometry, physical team beds are the anchors. */
    boolean fractureBeds(){return mode==Match.Mode.FRACTURE&&geometry==null;}
    boolean usesBeds(){return mode==Match.Mode.CLASSIC||mode==Match.Mode.BLITZ||lastBreath()||fractureBeds();}
    ClassicEconomy economy;
    final ClassicBorderView classicBorderView=new ClassicBorderView();
    Location relay;
    int capacity=2, radius=80, floor=95;
    Match.Mode mode=Match.Mode.CLASSIC;
    Match.Mode defaultMode=Match.Mode.CLASSIC;
    final EnumSet<Match.Mode> lobbyModes=EnumSet.noneOf(Match.Mode.class);
    String displayName;
    boolean supportsMode(Match.Mode target){
        if(target==null)return false;
        if(!lobbyModes.isEmpty())return lobbyModes.contains(target);
        return mode==target;
    }
    boolean canJoinInMode(Match.Mode target){
        if(target==null||!supportsMode(target)||resetting||!published)return false;
        if(match.state()!=Match.State.WAITING&&match.state()!=Match.State.COUNTDOWN)return false;
        if(match.members().size()>=capacity*spawn.length)return false;
        return match.members().isEmpty()||mode==target;
    }
    boolean switchModeForQueue(Match.Mode target){
        if(target==null||!supportsMode(target)||resetting)return false;
        if(mode==target)return true;
        if(!match.members().isEmpty()||match.state()!=Match.State.WAITING)return false;
        mode=target;
        resetMatch();
        return true;
    }
    boolean published,resetting;
    Match match;
    IncursionRules incursionRules;
    io.recodex.bedwars.core.Incursion incursion;
    FractureMap geometry;
    Object carrierBar;
    String carrierBarLabel;
    double carrierBarFraction = -1;
    final Map<org.bukkit.entity.Projectile,Long> projectiles=new HashMap<>();
    final Set<Cell> journaled=new HashSet<>();
    final Set<Cell> placed=new HashSet<>();
    final Map<UUID,Long> reconnectUntil=new HashMap<>();
    final Map<UUID,Long> shopActions=new HashMap<>();
    final Map<UUID,ShopProfile.Product> shopLastPurchase=new HashMap<>();
    final Map<UUID,Long> combatUntil=new HashMap<>();
    final Set<UUID> reconnectUsed=new HashSet<>();
    final Map<UUID,Long> shield=new HashMap<>();
    final Map<Integer,Long> lastDefenseAttack=new HashMap<>();
    final Map<Cell,Long> temporary=new HashMap<>();
    final Map<UUID,Long> phaseCooldown=new HashMap<>();
    BufferedWriter journalWriter;
    long finishAt=-1;
    Arena(String id,World world,File file,int teams){
        this.id=id;this.world=world;this.file=file;
        spawn=new Location[teams];anchor=new Location[teams];generator=new Location[teams];beds=new ClassicBed[teams];diamonds=new Location[teams];
    }
    boolean physical(){return (mode==Match.Mode.CLASSIC||(mode==Match.Mode.FRACTURE&&fractureBeds()))&&physicalEconomy;}
    void clearEconomy(){if(economy!=null)economy.clear();economy=null;}
    void resetMatch(){clearEconomy();classicBorderView.reset();downedPlayers.clear();rescueOrigins.clear();regenSessions.clear();match=new Match(spawn.length,capacity,mode,new Random().nextLong(),lastBreath());if(fractureBeds())match.useBedAnchors();incursion=mode==Match.Mode.BLITZ&&incursionRules!=null?incursionRules.create():null;finishAt=-1;resetting=false;shield.clear();reconnectUntil.clear();reconnectUsed.clear();combatUntil.clear();shopActions.clear();shopLastPurchase.clear();lastDefenseAttack.clear();temporary.clear();phaseCooldown.clear();}
    String validate(){
        if(relay==null)return "Falta relevo central";
        if(!valid(relay))return "Relevo fuera de limites o sin suelo";
        Set<Cell> cores=new HashSet<>();
        for(int i=0;i<spawn.length;i++){
            if(spawn[i]==null||anchor[i]==null||generator[i]==null)return "Faltan marcadores del equipo "+(i+1);
            if(physical()&&(beds[i]==null||!valid(diamonds[i])))return "Economia CLASSIC: falta cama o marcador de diamantes seguro para equipo "+(i+1);
            if(!valid(spawn[i])||!valid(generator[i]))return "Punto inseguro del equipo "+(i+1);
            if(lastBreath()&&beds[i]==null)return "Last Breath requiere cama física: "+(i+1);
            if(fractureBeds()&&beds[i]==null)return "FRACTURE con camas requiere cama física en el equipo "+(i+1);
            ClassicBed bed=usesBeds()?beds[i]:null;
            if(bed!=null){
                if(!bed.validSite(this)||!bed.matches()||!cores.add(new Cell(bed.foot))||!cores.add(new Cell(bed.head)))return "Cama invalida o duplicada: "+(i+1);
            }else if(!inside(anchor[i])||!anchor[i].getBlock().getType().isSolid()||!cores.add(new Cell(anchor[i])))return "Nexo invalido o duplicado: "+(i+1);
            if(spawn[i].distanceSquared(anchor[i])>196||spawn[i].distanceSquared(relay)<64)return "Distancias invalidas: "+(i+1);
            for(int j=0;j<i;j++)if(spawn[i].distanceSquared(spawn[j])<100)return "Bases demasiado juntas";
        }
        return mode==Match.Mode.FRACTURE&&geometry!=null?geometry.validate(this,false):null;
    }
    boolean inside(Location l){return l!=null&&world.equals(l.getWorld())&&Math.abs(l.getX()-relayX())<=radius&&Math.abs(l.getZ()-relayZ())<=radius&&l.getY()>floor&&l.getY()<world.getMaxHeight()-2;}
    boolean insideClassicBorder(Location location){
        double limit=radius*match.classicBorderScale();
        return inside(location)&&Math.abs(location.getX()-relayX())<=limit
                &&Math.abs(location.getZ()-relayZ())<=limit;
    }
    private double relayX(){return relay==null?0:relay.getX();}
    private double relayZ(){return relay==null?0:relay.getZ();}
    private boolean valid(Location l){return inside(l)&&l.getBlock().getType()==Material.AIR&&l.clone().add(0,1,0).getBlock().getType()==Material.AIR&&l.clone().add(0,-1,0).getBlock().getType().isSolid();}
    boolean restoreBeds(){
        if(!usesBeds())return false;
        boolean repaired=false;
        for(ClassicBed bed:beds){
            if(bed==null)continue;
            if(!bed.validSite(this))throw new IllegalStateException("Cama fuera de limites o sin suelo");
            repaired|=bed.restore();
        }
        return repaired;
    }
    boolean bedSpace(Cell cell){
        if(!usesBeds())return false;
        for(ClassicBed bed:beds)if(bed!=null&&(cell.equals(new Cell(bed.foot))||cell.equals(new Cell(bed.head))))return true;
        return false;
    }
    int anchorAt(Block b){for(int i=0;i<anchor.length;i++)if(anchor[i]!=null&&(new Cell(anchor[i]).equals(new Cell(b))||usesBeds()&&beds[i]!=null&&beds[i].head.equals(b)))return i;return -1;}
    void save() throws IOException{
        YamlConfiguration y=new YamlConfiguration();y.set("schema",1);y.set("teams",spawn.length);y.set("capacity",capacity);y.set("radius",radius);y.set("floor",floor);y.set("mode",(defaultMode!=null?defaultMode:mode).name());y.set("published",published);
        if(!lobbyModes.isEmpty()){List<String> lm=new ArrayList<>();for(Match.Mode mm:lobbyModes)lm.add(mm.name());y.set("lobby-modes",lm);}
        put(y,"relay",relay);for(int i=0;i<spawn.length;i++){put(y,"team."+i+".spawn",spawn[i]);put(y,"team."+i+".anchor",anchor[i]);put(y,"team."+i+".generator",generator[i]);}
        for(int i=0;i<beds.length;i++)if(beds[i]!=null)y.set("team."+i+".bed",beds[i].descriptor());
        y.set("physical-economy",physicalEconomy);
        if(displayName!=null&&!displayName.trim().isEmpty())y.set("display-name",displayName.trim());
        if(innerRegenTest)y.set("inner-regen-test",true);
        if(lastBreathTest)y.set("last-breath-test",true);
        for(int i=0;i<diamonds.length;i++)put(y,"team."+i+".diamonds",diamonds[i]);
        if(!emeralds.isEmpty()){
            List<List<Double>> el=new ArrayList<>();
            for(Location l:emeralds)if(l!=null)el.add(Arrays.asList(l.getX(),l.getY(),l.getZ()));
            y.set("emeralds",el);
        }
        if(geometry!=null)geometry.save(y);
        if(!customNpcs.isEmpty()){
            List<Map<String,Object>> nlList=new ArrayList<>();
            for(MapEditorSession.NpcPoint np:customNpcs){
                Map<String,Object> m=new LinkedHashMap<>();
                m.put("type",np.type.name());m.put("team",np.team);
                m.put("x",np.x);m.put("y",np.y);m.put("z",np.z);m.put("yaw",(double)np.yaw);
                nlList.add(m);
            }
            y.set("npcs",nlList);
        }
        if(!teamChests.isEmpty()){
            List<Map<String,Object>> cl=new ArrayList<>();
            for(ChestPoint cp:teamChests){Map<String,Object> m=new LinkedHashMap<>();m.put("team",cp.team);m.put("x",cp.x);m.put("y",cp.y);m.put("z",cp.z);m.put("facing",cp.facing);cl.add(m);}
            y.set("team-chests",cl);
        }
        if(!teamEnderChests.isEmpty()){
            List<Map<String,Object>> el2=new ArrayList<>();
            for(ChestPoint cp:teamEnderChests){Map<String,Object> m=new LinkedHashMap<>();m.put("team",cp.team);m.put("x",cp.x);m.put("y",cp.y);m.put("z",cp.z);m.put("facing",cp.facing);el2.add(m);}
            y.set("team-ender-chests",el2);
        }
        if(incursionRules!=null)incursionRules.save(y);
        File tmp=new File(file.getParentFile(),file.getName()+".tmp");
        y.save(tmp);
        java.nio.file.Files.move(tmp.toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }
    static Arena load(String id,World w,File file)throws Exception{
        YamlConfiguration y=YamlConfiguration.loadConfiguration(file);
        if(y.getInt("schema")!=1)throw new IOException("schema incompatible");
        int n=y.getInt("teams");if(n<2||n>8)throw new IOException("teams invalido");
        Arena a=new Arena(id,w,file,n);a.capacity=y.getInt("capacity",2);a.radius=y.getInt("radius",80);a.floor=y.getInt("floor",95);
        if(a.capacity<1||a.capacity>4||a.radius<16||a.radius>256)throw new IOException("limites invalidos");
        a.mode=Match.Mode.valueOf(y.getString("mode","CLASSIC"));a.defaultMode=a.mode;a.published=y.getBoolean("published");a.relay=get(y,"relay",w);
        if(y.contains("lobby-modes")){
            for(String ms:y.getStringList("lobby-modes")){
                if(ms==null)continue;
                try{a.lobbyModes.add(Match.Mode.valueOf(ms.trim().toUpperCase(Locale.ROOT)));}catch(IllegalArgumentException ignored){}
            }
        }
        if(a.lobbyModes.isEmpty()&&VaultTecPrelobbyBuilder.isFalloutArena(id)){
            a.lobbyModes.addAll(ArenaRouting.defaultLobbyModes(id,a.defaultMode));
        }
        for(int i=0;i<n;i++){a.spawn[i]=get(y,"team."+i+".spawn",w);a.anchor[i]=get(y,"team."+i+".anchor",w);a.generator[i]=get(y,"team."+i+".generator",w);}
        for(int i=0;i<n;i++)if(y.contains("team."+i+".bed"))a.beds[i]=ClassicBed.parse(a.anchor[i],y.getString("team."+i+".bed"));
        if(a.mode==Match.Mode.BLITZ)for(int i=0;i<n;i++)if(a.beds[i]==null&&a.anchor[i]!=null&&a.spawn[i]!=null){double dx=a.spawn[i].getX()-a.anchor[i].getX(),dz=a.spawn[i].getZ()-a.anchor[i].getZ();io.recodex.bedwars.platform.defense.SmartDefense.Facing f=Math.abs(dx)>Math.abs(dz)?(dx>0?io.recodex.bedwars.platform.defense.SmartDefense.Facing.EAST:io.recodex.bedwars.platform.defense.SmartDefense.Facing.WEST):(dz>0?io.recodex.bedwars.platform.defense.SmartDefense.Facing.SOUTH:io.recodex.bedwars.platform.defense.SmartDefense.Facing.NORTH);String[] bc={"RED_BED","BLUE_BED","GREEN_BED","YELLOW_BED","CYAN_BED","WHITE_BED","PINK_BED","GRAY_BED"};org.bukkit.Material bm=Studio.material(bc[Math.floorMod(i,8)],"BED_BLOCK");a.beds[i]=new ClassicBed(a.anchor[i].getBlock(),f,bm);}
        a.physicalEconomy=y.getBoolean("physical-economy");
        String dn=y.getString("display-name",null);if(dn!=null&&!dn.trim().isEmpty())a.displayName=dn.trim();
        for(int i=0;i<n;i++)a.diamonds[i]=get(y,"team."+i+".diamonds",w);
        if(y.contains("emeralds")){
            List<?> rawEm=y.getList("emeralds");
            if(rawEm!=null)for(Object o:rawEm){
                if(o instanceof List){
                    List<?> coords=(List<?>)o;
                    if(coords.size()>=3&&coords.get(0) instanceof Number&&coords.get(1) instanceof Number&&coords.get(2) instanceof Number){
                        double ex=((Number)coords.get(0)).doubleValue(),ey=((Number)coords.get(1)).doubleValue(),ez=((Number)coords.get(2)).doubleValue();
                        if(Double.isFinite(ex)&&Double.isFinite(ey)&&Double.isFinite(ez))a.emeralds.add(new Location(w,ex,ey,ez));
                    }
                }
            }
        }
        if(y.contains("npcs")){
            for(Map<?,?> m:y.getMapList("npcs")){
                try{
                    String ts=String.valueOf(m.get("type")).toUpperCase(Locale.ROOT);
                    MapEditorSession.NpcType nt=MapEditorSession.NpcType.valueOf(ts);
                    int tm=m.get("team") instanceof Number?((Number)m.get("team")).intValue():-1;
                    double nx=((Number)m.get("x")).doubleValue(),ny=((Number)m.get("y")).doubleValue(),nz=((Number)m.get("z")).doubleValue();
                    float nyaw=m.get("yaw") instanceof Number?((Number)m.get("yaw")).floatValue():0f;
                    if(Double.isFinite(nx)&&Double.isFinite(ny)&&Double.isFinite(nz))a.customNpcs.add(new MapEditorSession.NpcPoint(nt,tm,nx,ny,nz,nyaw));
                }catch(Throwable ignored){}
            }
        }
        if(y.contains("team-chests"))for(Map<?,?> m:y.getMapList("team-chests")){try{a.teamChests.add(new ChestPoint(((Number)m.get("team")).intValue(),((Number)m.get("x")).intValue(),((Number)m.get("y")).intValue(),((Number)m.get("z")).intValue(),String.valueOf(m.get("facing"))));}catch(Throwable ignored){}}
        if(y.contains("team-ender-chests"))for(Map<?,?> m:y.getMapList("team-ender-chests")){try{a.teamEnderChests.add(new ChestPoint(((Number)m.get("team")).intValue(),((Number)m.get("x")).intValue(),((Number)m.get("y")).intValue(),((Number)m.get("z")).intValue(),String.valueOf(m.get("facing"))));}catch(Throwable ignored){}}
        if(y.contains("fracture"))a.geometry=FractureMap.load(a,y);
        a.innerRegenTest=y.getBoolean("inner-regen-test",false);
        a.lastBreathTest=y.getBoolean("last-breath-test",false);
        if(a.mode==Match.Mode.BLITZ)a.incursionRules=IncursionRules.load(a,y);
        a.resetMatch();return a;
    }
    private static void put(YamlConfiguration y,String path,Location l){if(l==null)return;y.set(path,Arrays.asList(l.getX(),l.getY(),l.getZ(),(double)l.getYaw(),(double)l.getPitch()));}
    private static Location get(YamlConfiguration y,String path,World w){List<Double> l=y.getDoubleList(path);if(l.size()!=5)return null;for(double d:l)if(!Double.isFinite(d))return null;return new Location(w,l.get(0),l.get(1),l.get(2),l.get(3).floatValue(),l.get(4).floatValue());}
    static final class Cell{
        final int x,y,z;
        Cell(Location l){x=l.getBlockX();y=l.getBlockY();z=l.getBlockZ();}
        Cell(Block b){x=b.getX();y=b.getY();z=b.getZ();}
        Block block(World w){return w.getBlockAt(x,y,z);}
        @Override public int hashCode(){return ((x*31)+y)*31+z;}
        @Override public boolean equals(Object o){if(!(o instanceof Cell))return false;Cell c=(Cell)o;return x==c.x&&y==c.y&&z==c.z;}
    }
}
