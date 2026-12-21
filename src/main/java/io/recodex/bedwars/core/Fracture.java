package io.recodex.bedwars.core;
import java.util.*;
public final class Fracture {
    public enum Phase { INITIAL, FRACTURE, COLLAPSE }
    public static final int DURATION=540, OPEN_AT=120, COLLAPSE_AT=420, PROTECTED_UNTIL=60;
    private final LivingCore[] cores;
    private Phase phase=Phase.INITIAL;
    final PowerDraft draft;
    public PowerDraft.Offer offer(UUID id,int time){return draft.offer(id,time);}
    private final int[] levels;
    Fracture(int teams,long seed){
        cores=new LivingCore[teams];levels=new int[teams];for(int i=0;i<teams;i++)cores[i]=new LivingCore();draft=new PowerDraft(seed);
    }
    public Phase phase(){return phase;}
    public LivingCore core(int team){return cores[team];}
    public int level(int team){return levels[team];}
    void activate(int team){cores[team].activate();}
    boolean carry(Match.Member m,int at,int t){return m!=null&&m.alive()&&core(m.team).carry(m.id,at,t,phase==Phase.FRACTURE);}
    boolean requestAnchor(Match.Member m,int at,int t){return m!=null&&m.alive()&&core(m.team).requestAnchor(m.id,at,t);}
    boolean complete(Match.Member m,int at,int t,boolean near){return m!=null&&m.alive()&&core(m.team).complete(m.id,at,t,near);}
    boolean interrupt(Match.Member m,int t){return m!=null&&core(m.team).interrupt(m.id,t);}
    boolean interruptCarrier(UUID id,int time){for(LivingCore c:cores)if(c.interrupt(id,time))return true;return false;}
    LivingCore.Hit hit(Match.Member m,int team,int socket,int time){
        if(m==null||!m.alive()||m.team==team||team<0||team>=cores.length)return LivingCore.Hit.INVALID;
        return cores[team].hit(socket,time,time<PROTECTED_UNTIL);
    }
    void upgrade(int team,boolean aegis){levels[team]++;if(aegis)cores[team].reinforce();}
    void tick(int time,Collection<Match.Member> members){
        if(time>=COLLAPSE_AT&&phase!=Phase.COLLAPSE){phase=Phase.COLLAPSE;for(LivingCore c:cores)c.destroy();}
        else if(time>=OPEN_AT&&phase==Phase.INITIAL)phase=Phase.FRACTURE;
        for(LivingCore c:cores)c.tick(time);
        int round=time==5?1:time==180?2:time==360?3:0;
        if(round>0)for(Match.Member m:members)if(m.alive())draft.issue(m.id,round,time);
    }
    boolean has(Match.Member m,PowerDraft.Card c){return m!=null&&draft.active(m.id)==c;}
}
