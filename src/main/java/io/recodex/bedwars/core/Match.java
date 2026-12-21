package io.recodex.bedwars.core;

import java.util.*;

/** Server-independent, single-owner match state. Never touches Bukkit or I/O. */
public final class Match {
    public enum State { WAITING, COUNTDOWN, LIVE, FINISHED }
    public enum Path { NONE, FORGE, AEGIS, SURGE }
    public enum Flux { CALM, FOUNDRY, RELAY, ASCENSION }
    public enum ClassicPhase { NORMAL, NO_RESPAWN, SHRINKING, FINAL }
    public enum Mode { EVOLUTION, BLITZ, CLASSIC, FRACTURE }
    public static final class Member {
        public final UUID id;
        public final int team;
        private int credits, kills;
        private boolean forfeited;
        public boolean forfeited(){return forfeited;}
        private boolean alive = true;
        public int credits() { return credits; }
        public int kills() { return kills; }
        public boolean alive() { return alive; }
        Member(UUID id, int team) { this.id=id; this.team=team; }
    }
    public static final class Team {
        private boolean anchor;
        private Path path = Path.NONE;
        private int resonance;
        public boolean anchor() { return anchor; }
        public Path path() { return path; }
        public int resonance() { return resonance; }
    }
    private final Map<UUID, Member> members = new LinkedHashMap<>();
    private final Map<UUID,Member> roster=new LinkedHashMap<>();
    private final Team[] teams;
    private final int capacity, duration;
    private final Mode mode;
    private final Random rng;
    private final Fracture fracture;
    private final long seed;
    private State state = State.WAITING;
    private Flux flux = Flux.CALM;
    private int seconds, countdown, winner = -1;
    private boolean anchorsExpired;
    public Match(int teams, int capacity, Mode mode, long seed) {
        if(teams<2 || teams>8 || capacity<1 || capacity>4 || mode==Mode.FRACTURE&&teams!=2) throw new IllegalArgumentException("2-8 equipos, 1-4 jugadores");
        this.teams=new Team[teams];
        for(int i=0;i<teams;i++) this.teams[i]=new Team();
        this.capacity=capacity; this.mode=Objects.requireNonNull(mode); this.seed=seed; this.rng=new Random(seed);
        this.duration=mode==Mode.FRACTURE?Fracture.DURATION:mode==Mode.BLITZ?360:900;
        this.fracture=mode==Mode.FRACTURE?new Fracture(teams,seed):null;
    }
    public ClassicPhase classicPhase(){
        if(mode!=Mode.CLASSIC || seconds<duration-120)return ClassicPhase.NORMAL;
        if(seconds<duration-90)return ClassicPhase.NO_RESPAWN;
        if(seconds<duration-30)return ClassicPhase.SHRINKING;
        return ClassicPhase.FINAL;
    }
    public double classicBorderScale(){
        switch(classicPhase()){
            case SHRINKING: return 1.0-0.75*(seconds-(duration-90))/60.0;
            case FINAL: return 0.25;
            default: return 1.0;
        }
    }
    public Fracture fracture(){return fracture;}
    public State state(){return state;}
    public long seed(){return seed;}
    public Mode mode(){return mode;}
    public Flux flux(){return flux;}
    public int seconds(){return seconds;}
    public int countdown(){return countdown;}
    public int duration(){return duration;}
    public int winner(){return winner;}
    public boolean anchorsExpired(){return anchorsExpired;}
    public Member member(UUID id){return members.get(id);}
    public Collection<Member> roster(){return Collections.unmodifiableCollection(roster.values());}
    public Collection<Member> members(){return Collections.unmodifiableCollection(members.values());}
    public Team team(int i){return teams[i];}
    public int teamCount(){return teams.length;}
    public boolean join(UUID id){
        if(id==null || members.containsKey(id) || (state!=State.WAITING && state!=State.COUNTDOWN)) return false;
        int[] sizes=new int[teams.length]; for(Member p:members.values()) sizes[p.team]++;
        int t=0; for(int i=1;i<sizes.length;i++) if(sizes[i]<sizes[t]) t=i;
        if(sizes[t]>=capacity) return false;
        members.put(id,new Member(id,t)); if(members.size()>=2 && state==State.WAITING){state=State.COUNTDOWN;countdown=12;}
        return true;
    }
    public boolean start(){
        if((state!=State.COUNTDOWN && state!=State.WAITING) || members.size()<2) return false;
        for(Member p:members.values()){if(!teams[p.team].anchor&&fracture!=null)fracture.activate(p.team);teams[p.team].anchor=true;p.credits=12;roster.put(p.id,p);}
        state=State.LIVE; seconds=0; return true;
    }
    public void leave(UUID id){
        removeMember(id);
        if(state==State.LIVE)evaluate();
    }
    public void leaveTogether(Collection<UUID> ids){
        for(UUID id:ids)removeMember(id);
        if(state==State.LIVE)evaluate();
    }
    private void removeMember(UUID id){
        Member p=members.remove(id); if(p==null)return;
        if(fracture!=null){fracture.interrupt(p,seconds);fracture.draft.remove(id);}
        if(state==State.COUNTDOWN && members.size()<2){state=State.WAITING;countdown=0;}
        if(state==State.LIVE) { p.forfeited=true;p.alive=false;if(!hasAlive(p.team)){teams[p.team].anchor=false;if(fracture!=null)fracture.core(p.team).destroy();} }
    }
    public boolean destroy(UUID attacker,int target){
        if(fracture!=null)return false;
        Member p=members.get(attacker);
        if(state!=State.LIVE || p==null || !p.alive || target<0 || target>=teams.length || p.team==target || !teams[target].anchor)return false;
        teams[target].anchor=false; addCredits(p,8); return true;
    }
    public boolean carryCore(UUID id,int at){return fracture!=null&&state==State.LIVE&&fracture.carry(members.get(id),at,seconds);}
    public boolean requestAnchor(UUID id,int at){return fracture!=null&&state==State.LIVE&&fracture.requestAnchor(members.get(id),at,seconds);}
    public boolean completeAnchor(UUID id,int at,boolean near){return fracture!=null&&state==State.LIVE&&fracture.complete(members.get(id),at,seconds,near);}
    public boolean interruptCore(UUID id){return fracture!=null&&state==State.LIVE&&fracture.interruptCarrier(id,seconds);}
    public LivingCore.Hit hitCore(UUID attacker,int target,int socket){
        if(fracture==null||state!=State.LIVE)return LivingCore.Hit.INVALID;
        Member p=members.get(attacker);LivingCore.Hit hit=fracture.hit(p,target,socket,seconds);
        if(hit==LivingCore.Hit.DESTROYED){teams[target].anchor=false;addCredits(p,8);}return hit;
    }
    public PowerDraft.Card chooseCard(UUID id,int round,int slot){
        Member p=members.get(id);return fracture==null||state!=State.LIVE||p==null||!p.alive?null:fracture.draft.choose(id,round,slot,seconds);
    }
    public boolean card(UUID id,PowerDraft.Card c){return fracture!=null&&fracture.has(members.get(id),c);}
    /** true = respawn, false = eliminated or ignored. */
    public boolean defeat(UUID victim,UUID killer){
        Member p=members.get(victim); if(state!=State.LIVE || p==null || !p.alive)return false;
        if(fracture!=null)fracture.interrupt(p,seconds);
        Member k=members.get(killer); if(k!=null && k.alive && k.team!=p.team){k.kills++;addCredits(k,5+(card(k.id,PowerDraft.Card.BOUNTY)?2:0));}
        p.credits=card(p.id,PowerDraft.Card.RESERVE)?p.credits*65/100:p.credits/2;
        if(teams[p.team].anchor)return true;
        p.alive=false;evaluate();return false;
    }
    public boolean spend(UUID id,int amount){
        Member p=members.get(id);
        if(state!=State.LIVE || p==null || !p.alive || amount<=0 || p.credits<amount)return false;
        p.credits-=amount;return true;
    }
    public boolean evolve(UUID id,Path path){
        Member p=members.get(id); if(mode==Mode.CLASSIC || state!=State.LIVE || p==null || !p.alive || path==null || path==Path.NONE)return false;
        Team t=teams[p.team];
        if(fracture!=null){
            int level=fracture.level(p.team);int cost=8+level*4;
            if(level>=3||t.resonance<cost||t.path!=Path.NONE&&t.path!=path||!t.anchor||!fracture.core(p.team).canUpgrade(seconds))return false;
            t.resonance-=cost;t.path=path;fracture.upgrade(p.team,path==Path.AEGIS);return true;
        }
        if(t.path!=Path.NONE||t.resonance<8)return false;t.resonance-=8;t.path=path;return true;
    }
    /** Per-second simulation, with platform-provided occupancy. No per-block scan. */
    public void tick(Set<UUID> atBase,int relayTeam){
        if(state==State.COUNTDOWN){if(--countdown<=0)start();return;}
        if(state!=State.LIVE)return;
        seconds++;
        if(fracture!=null)fracture.tick(seconds,members.values());
        if(mode!=Mode.CLASSIC && mode!=Mode.FRACTURE && seconds%60==0){
            Flux[] all={Flux.FOUNDRY,Flux.RELAY,Flux.ASCENSION};
            Flux next=all[rng.nextInt(all.length)];
            while(next==flux)next=all[rng.nextInt(all.length)];
            flux=next;
        }
        int expire=duration-120;
        if(seconds>=expire && !anchorsExpired){anchorsExpired=true;for(Team t:teams)t.anchor=false;}
        if(seconds>=duration){state=State.FINISHED;winner=-1;return;}
        if(seconds%3==0){
            for(UUID id:atBase){Member p=members.get(id);if(p!=null&&p.alive)addCredits(p,2+(teams[p.team].path==Path.FORGE?(fracture==null?1:fracture.level(p.team)):0)+(flux==Flux.FOUNDRY?1:0)+(card(p.id,PowerDraft.Card.FOUNDRY)?1:0));}
        }
        if(relayTeam>=0 && relayTeam<teams.length && hasAlive(relayTeam)){
            if(seconds%4==0){Team t=teams[relayTeam];if(mode!=Mode.CLASSIC)t.resonance=Math.min(20,t.resonance+(flux==Flux.RELAY?2:1));for(Member p:members.values())if(p.alive&&p.team==relayTeam)addCredits(p,2+(card(p.id,PowerDraft.Card.RELAY)?1:0));}
        }
    }
    private void addCredits(Member p,int x){p.credits=Math.min(500,p.credits+x);}
    private boolean hasAlive(int team){for(Member p:members.values())if(p.alive&&p.team==team)return true;return false;}
    private void evaluate(){
        int n=0,last=-1;
        for(int i=0;i<teams.length;i++)if(hasAlive(i)){n++;last=i;}
        if(n<=1){state=State.FINISHED;winner=last;}
    }
}
