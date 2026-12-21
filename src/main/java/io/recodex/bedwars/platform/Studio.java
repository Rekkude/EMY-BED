package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import io.recodex.bedwars.platform.defense.SmartDefense.Facing;

final class Studio {
    static boolean idValid(String id){return id!=null&&id.matches("[a-z0-9][a-z0-9_-]{0,23}");}
    static World open(String id,boolean create)throws IOException{
        if(!idValid(id))throw new IOException("ID invalido (a-z, 0-9, _ y -)");
        String name="rx_"+id;
        Path root=Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize();
        Path dir=root.resolve(name);
        if(Files.isSymbolicLink(dir))throw new IOException("No se permiten enlaces simbolicos");
        if(Bukkit.getWorld(name)!=null)throw new IOException("Mundo ya cargado; no se adopta un mundo activo");
        if(create&&Files.exists(dir))throw new IOException("Ya existe "+name+"; usa import");
        if(!create&&(!Files.isRegularFile(dir.resolve("level.dat"),LinkOption.NOFOLLOW_LINKS)||!Files.isDirectory(dir)))throw new IOException("Copia primero un mundo compatible en "+name);
        if(!create){
            try(java.util.stream.Stream<Path> files=Files.walk(dir)){if(files.anyMatch(Files::isSymbolicLink))throw new IOException("El mundo contiene enlaces simbolicos");}
        }
        WorldCreator wc=new WorldCreator(name);
        if(create){
            wc.type(WorldType.FLAT).generateStructures(false);
            String ver=Bukkit.getBukkitVersion();
            if(ver.startsWith("1.20.")||ver.startsWith("1.21.")||ver.startsWith("26.")){
                try{WorldCreator.class.getMethod("generatorSettings",String.class).invoke(wc,"{\"layers\":[{\"block\":\"minecraft:bedrock\",\"height\":1}],\"biome\":\"minecraft:the_void\",\"features\":false,\"lakes\":false}");}
                catch(ReflectiveOperationException ignored){}
            }
        }
        World w=wc.createWorld();if(w==null)throw new IOException("No se pudo cargar mundo");
        if(Bukkit.getWorlds().get(0).equals(w))throw new IOException("No se puede utilizar el mundo principal");
        try{World.class.getMethod("setKeepSpawnInMemory",boolean.class).invoke(w,false);}catch(ReflectiveOperationException ignored){}
        w.setAutoSave(false);w.setPVP(true);w.setStorm(false);w.setThundering(false);
        disableRule(w,"doMobSpawning","DO_MOB_SPAWNING","SPAWN_MOBS");disableRule(w,"doDaylightCycle","DO_DAYLIGHT_CYCLE","ADVANCE_TIME");
        return w;
    }
    private static void disableRule(World w,String old,String...modernFields){
        // Legacy String API was removed; reflection occurs only on opening a map.
        try{World.class.getMethod("setGameRuleValue",String.class,String.class).invoke(w,old,"false");return;}catch(ReflectiveOperationException ignored){}
        try{
            Class<?> type=Class.forName("org.bukkit.GameRule");
            for(String field:modernFields)try{
                Object rule=type.getField(field).get(null);World.class.getMethod("setGameRule",type,Object.class).invoke(w,rule,Boolean.FALSE);return;
            }catch(ReflectiveOperationException ignored){}
        }catch(ClassNotFoundException ignored){}
        Bukkit.getLogger().warning("[RECODEX] GameRule no disponible: "+old+"; proteccion por eventos sigue activa.");
    }
    static void generate(Arena a,long seed){
        if(a.world.getMaxHeight()<140)throw new IllegalStateException("Mundo demasiado bajo");
        Random r=new Random(seed);World w=a.world;int y=120;int n=a.spawn.length;
        double rotation=a.mode==io.recodex.bedwars.core.Match.Mode.FRACTURE?0:r.nextInt(360)*Math.PI/180;
        // Original constellation of asymmetric terraces, mirrored base layout for fairness.
        Material baseTheme,trimTheme;
        switch(r.nextInt(3)){
            case 0:baseTheme=Material.PRISMARINE;trimTheme=Material.SEA_LANTERN;break;
            case 1:baseTheme=Material.SANDSTONE;trimTheme=Material.QUARTZ_BLOCK;break;
            default:baseTheme=Studio.material("STONE_BRICKS","SMOOTH_BRICK");trimTheme=Material.GLOWSTONE;break;
        }
        island(w,0,y,0,9,baseTheme,trimTheme);
        for(int k=0;k<4;k++){int px=(k==0?6:k==1?-6:0),pz=(k==2?6:k==3?-6:0);w.getBlockAt(px,y+1,pz).setType(baseTheme);w.getBlockAt(px,y+2,pz).setType(Material.QUARTZ_BLOCK);w.getBlockAt(px,y+3,pz).setType(trimTheme);}
        a.relay=new Location(w,.5,y+1,.5);
        for(int i=0;i<n;i++){
            double angle=rotation+2*Math.PI*i/n;int x=(int)Math.round(Math.cos(angle)*43),z=(int)Math.round(Math.sin(angle)*43);
            island(w,x,y,z,7,baseTheme,trimTheme);
            int ax=x+(int)Math.round(Math.cos(angle)*3),az=z+(int)Math.round(Math.sin(angle)*3);
            Block anchor=w.getBlockAt(ax,y+1,az);
            a.anchor[i]=anchor.getLocation();
            if(a.mode==io.recodex.bedwars.core.Match.Mode.CLASSIC){
                Facing facing=Math.abs(x)>Math.abs(z)?(x>0?Facing.WEST:Facing.EAST):(z>0?Facing.NORTH:Facing.SOUTH);
                a.beds[i]=new ClassicBed(anchor,facing,Material.matchMaterial("RED_BED"));
                a.beds[i].restore();
            }else anchor.setType(Material.BEACON);
            a.spawn[i]=new Location(w,x+.5,y+1,z+.5,(float)(Math.toDegrees(angle)+90),0);
            a.generator[i]=new Location(w,x+.5,y+1,z+.5);
            int mx=(int)Math.round(Math.cos(angle)*23),mz=(int)Math.round(Math.sin(angle)*23);
            island(w,mx,y-1,mz,3,baseTheme,trimTheme);
            w.getBlockAt(mx,y,mz).setType(Material.GLOWSTONE);
            if(a.physicalEconomy)a.diamonds[i]=new Location(w,mx+.5,y+1,mz+.5);
        }
        a.floor=98;a.radius=64;w.setSpawnLocation(0,y+1,0);
        if(a.mode==io.recodex.bedwars.core.Match.Mode.FRACTURE){
            a.geometry=new FractureMap(2);
            for(int i=0;i<2;i++){
                int sign=i==0?1:-1;
                // Alternate socket on a satellite island; generator stays at original base.
                int x=sign*23,z=1;
                w.getBlockAt(x,y,z).setType(Material.SEA_LANTERN,false);
                a.geometry.alternate[i]=new Arena.Cell(new Location(w,x,y,z));
                // Two explicit patches across the central gaps; width two.
                for(int d=10;d<=19;d++)for(int dz=0;dz<=1;dz++)a.geometry.bridgeCells.add(new Arena.Cell(new Location(w,sign*d,y,dz)));
            }
            a.geometry.index(a);
        }
        w.save();
    }
    static Material material(String modern,String old){
        Material m=Material.matchMaterial(modern);if(m==null)m=Material.matchMaterial(old);
        if(m==null)throw new IllegalStateException("Material incompatible: "+modern+"/"+old);return m;
    }
    private static void island(World w,int x,int y,int z,int radius,Material base,Material rim){
        // Bound work: at most ~1,000 blocks per island; no selections outside generated map.
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            int d=dx*dx+dz*dz;if(d>radius*radius)continue;
            w.getBlockAt(x+dx,y,z+dz).setType(d>(radius-2)*(radius-2)?rim:base);
            if(d<=(radius-2)*(radius-2))w.getBlockAt(x+dx,y-1,z+dz).setType(Material.STONE);
            if(d<=(radius-4)*(radius-4))w.getBlockAt(x+dx,y-2,z+dz).setType(Material.STONE);
            for(int depth=3;depth<Math.min(7,radius);depth++){int rad=radius-depth;if(d<=rad*rad)w.getBlockAt(x+dx,y-depth,z+dz).setType(depth%2==0?base:Material.STONE);}
        }
    }
}
