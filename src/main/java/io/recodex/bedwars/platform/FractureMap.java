package io.recodex.bedwars.platform;
import io.recodex.bedwars.core.*;
import java.io.IOException;
import java.util.*;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;

/** Only predeclared socket blocks and two bounded AIR patches can ever change. */
final class FractureMap {
    final Arena.Cell[] alternate;
    final Set<Arena.Cell> bridgeCells=new LinkedHashSet<>();
    final Map<Arena.Cell,Integer> sockets=new HashMap<>();
    final Set<Arena.Cell> safeSpawn=new HashSet<>();
    Fracture.Phase visualPhase;
    final int[] visualSocket;
    final LivingCore.State[] visualState;
    FractureMap(int teams){alternate=new Arena.Cell[teams];visualSocket=new int[teams];Arrays.fill(visualSocket,-1);visualState=new LivingCore.State[teams];}
    void index(Arena a){
        sockets.clear();safeSpawn.clear();for(int i=0;i<alternate.length;i++){
            if(a.anchor[i]!=null)sockets.put(new Arena.Cell(a.anchor[i]),i*2);
            if(alternate[i]!=null){sockets.put(alternate[i],i*2+1);Location respawn=spawnAt(a,i,1);safeSpawn.add(new Arena.Cell(respawn));safeSpawn.add(new Arena.Cell(respawn.clone().add(0,1,0)));}
            if(a.spawn[i]!=null){safeSpawn.add(new Arena.Cell(a.spawn[i]));safeSpawn.add(new Arena.Cell(a.spawn[i].clone().add(0,1,0)));}
        }
    }
    int socket(Arena.Cell cell){return sockets.getOrDefault(cell,-1);}
    boolean reserved(Arena.Cell c){return sockets.containsKey(c)||bridgeCells.contains(c)||safeSpawn.contains(c);}
    Arena.Cell at(Arena a,int team,int socket){return socket==0?new Arena.Cell(a.anchor[team]):alternate[team];}
    Location spawnAt(Arena a,int team,int socket){if(socket==0)return a.spawn[team];Arena.Cell c=alternate[team];return new Location(a.world,c.x+.5,c.y,c.z-1.5);}
    String validate(Arena a,boolean recovering){
        if(a.spawn.length!=2||bridgeCells.size()<2||bridgeCells.size()>64)return "FRACTURE requiere 2 equipos y 2-64 celdas de puente";
        index(a);if(sockets.size()!=4)return "Cuatro sockets distintos requeridos";
        for(Map.Entry<Arena.Cell,Integer> e:sockets.entrySet()){
            Arena.Cell c=e.getKey();org.bukkit.Location l=new org.bukkit.Location(a.world,c.x,c.y,c.z);
            if(!a.inside(l)||bridgeCells.contains(c)||!l.clone().add(0,-1,0).getBlock().getType().isSolid())return "Socket fuera de limites o sin suelo";
            Material m=c.block(a.world).getType();
            if(m!=Material.BEACON&&m!=Material.SEA_LANTERN)return "Socket debe contener beacon o linterna marina";
            if(!recovering&&m!=(e.getValue()%2==0?Material.BEACON:Material.SEA_LANTERN))return "Socket no restaurado";
        }
        for(int t=0;t<alternate.length;t++){Location l=spawnAt(a,t,1);if(!a.inside(l)||l.getBlock().getType()!=Material.AIR||l.clone().add(0,1,0).getBlock().getType()!=Material.AIR||!l.clone().add(0,-1,0).getBlock().getType().isSolid())return "Spawn alternativo inseguro";}
        for(Arena.Cell c:bridgeCells){
            if(!a.inside(new org.bukkit.Location(a.world,c.x,c.y,c.z))||sockets.containsKey(c)||safeSpawn.contains(c))return "Puente fuera de limites";
            Material m=c.block(a.world).getType();if(m!=Material.AIR&&(!recovering||m!=Material.GLASS))return "Puente debe partir de aire";
        }
        return null;
    }
    /** Recover only recognized marker materials and AIR/GLASS patch cells. No arbitrary block deletion. */
    void restore(Arena a)throws IOException{
        String err=validate(a,true);if(err!=null)throw new IOException(err);
        for(Map.Entry<Arena.Cell,Integer> e:sockets.entrySet())set(e.getKey(),a,e.getValue()%2==0?Material.BEACON:Material.SEA_LANTERN);
        for(Arena.Cell c:bridgeCells)set(c,a,Material.AIR);visualPhase=null;Arrays.fill(visualSocket,-1);Arrays.fill(visualState,null);
    }
    void apply(Arena a){
        Fracture f=a.match.fracture();if(f==null)return;
        for(int t=0;t<a.spawn.length;t++){
            LivingCore core=f.core(t);
            if(visualSocket[t]==core.socket()&&visualState[t]==core.state())continue;
            Bukkit.getLogger().info("[RECODEX] "+a.id+" equipo "+(t+1)+" "+visualState[t]+" -> "+core.state()+" socket "+(core.socket()+1));
            visualSocket[t]=core.socket();visualState[t]=core.state();
            for(int s=0;s<2;s++)set(at(a,t,s),a,core.anchored()&&core.socket()==s?Material.BEACON:Material.SEA_LANTERN);
        }
        if(visualPhase!=f.phase()){Material bridge=f.phase()==Fracture.Phase.FRACTURE?Material.GLASS:Material.AIR;for(Arena.Cell c:bridgeCells)set(c,a,bridge);visualPhase=f.phase();}
    }
    private void set(Arena.Cell cell,Arena a,Material material){org.bukkit.block.Block b=cell.block(a.world);if(b.getType()!=material)b.setType(material,false);}
    void save(YamlConfiguration y){
        for(int i=0;i<alternate.length;i++)if(alternate[i]!=null)y.set("fracture.alternate."+i,encode(alternate[i]));
        List<String> cells=new ArrayList<>();for(Arena.Cell c:bridgeCells)cells.add(encode(c));y.set("fracture.bridges",cells);
    }
    static FractureMap load(Arena a,YamlConfiguration y)throws IOException{
        FractureMap map=new FractureMap(a.spawn.length);
        try{
            for(int i=0;i<a.spawn.length;i++)map.alternate[i]=decode(y.getString("fracture.alternate."+i),a.world);
            List<String> cells=y.getStringList("fracture.bridges");if(cells.size()>64)throw new IOException("Demasiadas celdas");
            for(String s:cells)if(!map.bridgeCells.add(decode(s,a.world)))throw new IOException("Celda repetida");
            map.index(a);return map;
        }catch(RuntimeException e){throw new IOException("Geometria FRACTURE invalida",e);}
    }
    private static String encode(Arena.Cell c){return c.x+","+c.y+","+c.z;}
    private static Arena.Cell decode(String s,World w){String[] p=s.split(",");if(p.length!=3)throw new IllegalArgumentException();return new Arena.Cell(new Location(w,Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2])));}
}
