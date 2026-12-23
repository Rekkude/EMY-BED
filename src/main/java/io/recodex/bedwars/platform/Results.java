package io.recodex.bedwars.platform;
import io.recodex.bedwars.core.Match;
import java.io.*;
import java.util.*;

/** Append-only local results; one bounded record per completed match, no queries per tick. */
final class Results {
    private final File file;
    private final Map<UUID,Stat> stats=new HashMap<>();
    private static final class Stat {long matches,wins,kills;}
    static final class Entry {
        final UUID id;final long matches,wins,kills;
        Entry(UUID id,long matches,long wins,long kills){this.id=id;this.matches=matches;this.wins=wins;this.kills=kills;}
    }
    Results(File file)throws IOException{
        this.file=file;if(!file.exists())return;
        try(BufferedReader r=new BufferedReader(new FileReader(file))){String line;while((line=r.readLine())!=null){if(!line.isEmpty())apply(line);}}
    }
    private void apply(String line)throws IOException{
        String[] rows=line.split(";");if(rows.length>32)throw new IOException("Resultado excede limite");
        List<UUID> ids=new ArrayList<>();List<long[]> counts=new ArrayList<>();
        try{for(String row:rows){String[] v=row.split(",");if(v.length!=3)throw new IllegalArgumentException();UUID id=UUID.fromString(v[0]);int w=Integer.parseInt(v[1]),k=Integer.parseInt(v[2]);if(w<0||w>1||k<0||ids.contains(id))throw new IllegalArgumentException();ids.add(id);counts.add(new long[]{w,k});}}
        catch(RuntimeException e){throw new IOException("Resultado invalido",e);}
        for(int i=0;i<ids.size();i++){Stat s=stats.computeIfAbsent(ids.get(i),x->new Stat());s.matches++;s.wins+=counts.get(i)[0];s.kills+=counts.get(i)[1];}
    }
    void record(Match g)throws IOException{
        StringJoiner line=new StringJoiner(";");
        for(Match.Member m:g.roster())line.add(m.id+","+(!m.forfeited()&&g.winner()==m.team?1:0)+","+m.kills());
        String data=line.toString();if(data.isEmpty())return;
        try(BufferedWriter w=new BufferedWriter(new FileWriter(file,true))){w.write(data);w.newLine();}
        apply(data);
    }
    List<Entry> topEntries(int limit){
        int cap=Math.max(1,Math.min(20,limit));
        List<Entry> list=new ArrayList<>(stats.size());
        for(Map.Entry<UUID,Stat> e:stats.entrySet()){Stat s=e.getValue();list.add(new Entry(e.getKey(),s.matches,s.wins,s.kills));}
        list.sort((a,b)->{
            int c=Long.compare(b.wins,a.wins);if(c!=0)return c;
            c=Long.compare(b.kills,a.kills);if(c!=0)return c;
            return Long.compare(b.matches,a.matches);
        });
        return list.size()>cap?list.subList(0,cap):list;
    }
    Entry entryOf(UUID id){Stat s=stats.get(id);return s==null?new Entry(id,0,0,0):new Entry(id,s.matches,s.wins,s.kills);}
    String describe(UUID id){Stat s=stats.get(id);return s==null?"Partidas: 0 · Victorias: 0 · Bajas: 0":"Partidas: "+s.matches+" · Victorias: "+s.wins+" · Bajas: "+s.kills;}
}
