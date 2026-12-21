package io.recodex.bedwars.platform;
import java.io.*;
import java.nio.file.*;
import org.bukkit.Material;
final class Journal {
    static File file(Arena a){return new File(a.file.getParentFile(),a.id+".journal");}
    static void record(Arena a,Arena.Cell c)throws IOException{
        if(a.journaled.contains(c))return;
        if(a.journaled.size()>=40000)throw new IOException("Journal alcanzo el limite de celdas distintas");
        // The only changed blocks were air; append before accepting the placement.
        if(a.journalWriter==null)a.journalWriter=new BufferedWriter(new FileWriter(file(a),true));
        a.journalWriter.write(c.x+","+c.y+","+c.z);a.journalWriter.newLine();a.journalWriter.flush();a.journaled.add(c);
    }
    static void recover(Arena a)throws IOException{
        if(a.journalWriter!=null){a.journalWriter.close();a.journalWriter=null;}
        File f=file(a);if(!f.exists()){a.journaled.clear();a.placed.clear();a.temporary.clear();return;}
        java.util.List<org.bukkit.Location> cells=new java.util.ArrayList<>();
        try(BufferedReader r=new BufferedReader(new FileReader(f))){
            String l;int n=0;while((l=r.readLine())!=null){
                if(++n>100000)throw new IOException("Journal supera limite de recuperacion");
                String[] v=l.split(",");if(v.length!=3)throw new IOException("Journal invalido");
                int x=Integer.parseInt(v[0]),y=Integer.parseInt(v[1]),z=Integer.parseInt(v[2]);
                org.bukkit.Location loc=new org.bukkit.Location(a.world,x,y,z);
                if(!a.inside(loc))throw new IOException("Journal fuera del mapa");
                cells.add(loc);
            }
        }
        for(org.bukkit.Location loc:cells)loc.getBlock().setType(Material.AIR,false);
        finish(a);
    }
    static void finish(Arena a)throws IOException{
        if(a.journalWriter!=null){a.journalWriter.close();a.journalWriter=null;}
        a.world.save();Files.deleteIfExists(file(a).toPath());a.journaled.clear();a.placed.clear();a.temporary.clear();
    }
}
