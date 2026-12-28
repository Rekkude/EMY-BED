package io.recodex.bedwars.core;

import java.util.*;

/** Server-independent, single-owner match state. Never touches Bukkit or I/O. */
public final class Match {
    public enum State { WAITING, COUNTDOWN, LIVE, FINISHED }
    public enum Path { NONE, FORGE, AEGIS, SURGE }
    public enum Flux { CALM, FOUNDRY, RELAY, ASCENSION }
    public enum Defeat { RESPAWN, DOWNED, ELIMINATED, IGNORED }
    public enum ClassicPhase { NORMAL, NO_RESPAWN, SHRINKING, FINAL }
    public enum Mode { EVOLUTION, BLITZ, CLASSIC, FRACTURE }
    public static final class Member {
        public final UUID id;
        public final int team;
        private int credits, kills, finals, bedsBroken;
        private boolean forfeited;
        public boolean forfeited(){return forfeited;}
        private boolean alive = true;
        private boolean rescueUsed;
        private long downUntil, rescueAt;
        private UUID rescuer;
        public boolean downed(){return downUntil!=0;}
        public boolean active(){return alive&&!downed();}
        public int credits() { return credits; }
        public int kills() { return kills; }
        public int finals() { return finals; }
        public int bedsBroken() { return bedsBroken; }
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
    private final int capacity;
    private int duration;
    private final int baseDuration;
    private double classicPaceFactor = 1.0;
    private final Mode mode;
    private final Random rng;
    private final Fracture fracture;
    private final long seed;
    private final boolean lastBreath;
    private boolean bedAnchors;
    private State state = State.WAITING;
    private Flux flux = Flux.CALM;
    private int seconds, countdown, winner = -1;
    private boolean anchorsExpired;
    private boolean test;
    private static final int RESCUE_TICKS=60;
    private static final int DOWNED_TICKS=300;
    public static final int FRACTURE_DOWNED_TICKS=500;       // 25 s bleed-out in FRACTURE
    public static final int FRACTURE_RESCUE_TICKS=200;       // 10 s normal revive in FRACTURE
    public static final int FRACTURE_MEDIC_RESCUE_TICKS=120; // 6 s revive with Médico de Grieta
    public static final double LAST_BREATH_REVIVE_HEALTH=2.0; // 1 corazón (2.0 HP)
    public static final int LAST_BREATH_REVIVE_FOOD=2;        // 1 muslito (foodLevel = 2)
    public static final int LAST_BREATH_SLOW_SECONDS=60;      // Lentitud I por 60 s
    public static final String LAST_BREATH_REVIVED_MSG="\u00a7d\u2726 \u00a1Has vuelto en El \u00daltimo Aliento! Recup\u00e9rate.";
    public Match(int teams, int capacity, Mode mode, long seed) {
        this(teams,capacity,mode,seed,false);
    }
    public Match(int teams, int capacity, Mode mode, long seed, boolean lastBreath) {
        this.lastBreath=lastBreath&&(mode==Mode.BLITZ||mode==Mode.FRACTURE);
        if(teams<2 || teams>8 || capacity<1 || capacity>4) throw new IllegalArgumentException("2-8 equipos, 1-4 jugadores");
        this.teams=new Team[teams];
        for(int i=0;i<teams;i++) this.teams[i]=new Team();
        this.capacity=capacity; this.mode=Objects.requireNonNull(mode); this.seed=seed; this.rng=new Random(seed);
        this.baseDuration=mode==Mode.FRACTURE?Fracture.DURATION:mode==Mode.BLITZ?360:1500;
        this.duration=this.baseDuration;
        this.fracture=mode==Mode.FRACTURE?new Fracture(teams,seed):null;
    }
    /** Applies MatchPace phaseTimeFactor (1.0 Normal, 0.70 Rápido, 0.55 Frenético) for CLASSIC global phases. */
    public void setClassicPaceFactor(double factor){
        if(mode!=Mode.CLASSIC)return;
        double clamped=Math.max(0.25,Math.min(2.0,factor));
        this.classicPaceFactor=clamped;
        this.duration=Math.max(360,(int)Math.round(this.baseDuration*clamped));
    }
    public double classicPaceFactor(){return classicPaceFactor;}
    public ClassicPhase classicPhase(){
        if(mode!=Mode.CLASSIC || seconds<duration-300)return ClassicPhase.NORMAL;
        if(seconds<duration-240)return ClassicPhase.NO_RESPAWN;
        if(seconds<duration-30)return ClassicPhase.SHRINKING;
        return ClassicPhase.FINAL;
    }
    public double classicBorderScale(){
        switch(classicPhase()){
            case SHRINKING: return 1.0-0.75*(seconds-(duration-240))/210.0;
            case FINAL: return 0.25;
            default: return 1.0;
        }
    }
    public Fracture fracture(){return fracture;}
    /** FRACTURE variant whose anchors are physical team beds instead of portable cores. */
    public void useBedAnchors(){if(fracture!=null)bedAnchors=true;}
    public boolean bedAnchors(){return bedAnchors;}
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
    /** Moves an existing prelobby member to targetTeam if capacity allows (frees previous slot). */
    public boolean moveTeam(UUID id,int targetTeam){
        if(id==null || (state!=State.WAITING && state!=State.COUNTDOWN)) return false;
        if(targetTeam<0 || targetTeam>=teams.length) return false;
        Member cur=members.get(id);
        if(cur==null) return false;
        if(cur.team==targetTeam) return true;
        int count=0;
        for(Member p:members.values()) if(p.team==targetTeam) count++;
        if(count>=capacity) return false;
        members.put(id,new Member(id,targetTeam));
        return true;
    }
    public boolean start(){
        if((state!=State.COUNTDOWN && state!=State.WAITING) || members.size()<2) return false;
        for(Member p:members.values()){if(!teams[p.team].anchor&&fracture!=null)fracture.activate(p.team);teams[p.team].anchor=true;p.credits=12;roster.put(p.id,p);}
        state=State.LIVE; seconds=0; return true;
    }
    /** QA/dev start: bypasses the two-player minimum but never creates fake members. */
    public boolean startTest(){
        if(state==State.LIVE || state==State.FINISHED || members.isEmpty()) return false;
        test = true;
        for(Member p:members.values()){if(!teams[p.team].anchor&&fracture!=null)fracture.activate(p.team);p.credits=12;roster.put(p.id,p);}
        // Empty teams keep an interactive nexus/bed so admins can exercise every marker.
        if(bedAnchors&&fracture!=null)for(int i=0;i<teams.length;i++)fracture.activate(i);
        for(Team t:teams) t.anchor=true;
        state=State.LIVE; seconds=0; return true;
    }
    public boolean test(){return test;}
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
        if(state==State.LIVE) { p.forfeited=true;eliminate(p);interruptRescue(id);if(!hasAlive(p.team)){teams[p.team].anchor=false;if(fracture!=null)fracture.core(p.team).destroy();} }
    }
    public boolean destroy(UUID attacker,int target){
        if(fracture!=null&&!bedAnchors)return false;
        Member p=members.get(attacker);
        if(state!=State.LIVE || p==null || !p.active() || target<0 || target>=teams.length || p.team==target || !teams[target].anchor)return false;
        teams[target].anchor=false; p.bedsBroken++; addCredits(p,8);
        if(fracture!=null)fracture.core(target).destroy();
        return true;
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
        Member p=members.get(id);return fracture==null||state!=State.LIVE||p==null||!p.active()?null:fracture.draft.choose(id,round,slot,seconds);
    }
    public boolean card(UUID id,PowerDraft.Card c){return fracture!=null&&fracture.has(members.get(id),c);}
    /** Legacy defeat path for vanilla deaths and arena exits, where rescue is unavailable. */
    public boolean defeat(UUID victim,UUID killer){
        return defeat(victim,killer,0,false,true)==Defeat.RESPAWN;
    }
    public Defeat defeat(UUID victim,UUID killer,long tick,boolean bedEligible,boolean terminal){
        Member p=members.get(victim);
        if(state!=State.LIVE||p==null||!p.alive)return Defeat.IGNORED;
        interruptRescue(victim);
        if(p.downed()){
            awardDefeat(p,killer);
            eliminate(p);
            evaluate();
            return Defeat.ELIMINATED;
        }
        if(fracture!=null)fracture.interrupt(p,seconds);
        if(!teams[p.team].anchor&&lastBreath&&bedEligible&&!terminal&&!p.rescueUsed&&hasActive(p.team,p.id)){
            p.rescueUsed=true;
            p.downUntil=tick+(mode==Mode.FRACTURE?FRACTURE_DOWNED_TICKS:DOWNED_TICKS);
            return Defeat.DOWNED;
        }
        awardDefeat(p,killer);
        p.credits=card(p.id,PowerDraft.Card.RESERVE)?p.credits*65/100:p.credits/2;
        if(teams[p.team].anchor&&!(lastBreath&&bedEligible&&terminal))return Defeat.RESPAWN;
        Member att=members.get(killer);
        if(att!=null&&att.active()&&att.team!=p.team)att.finals++;
        eliminate(p);
        evaluate();
        return Defeat.ELIMINATED;
    }
    private void awardDefeat(Member victim,UUID killer){
        Member attacker=members.get(killer);
        if(attacker!=null&&attacker.active()&&attacker.team!=victim.team){
            attacker.kills++;
            int steal=mode==Mode.BLITZ?(victim.credits*35)/100:0;
            addCredits(attacker,5+steal+(card(attacker.id,PowerDraft.Card.BOUNTY)?2:0));
        }
    }
    public boolean beginRescue(UUID helper,UUID target,long tick){
        return beginRescue(helper,target,tick,mode==Mode.FRACTURE?FRACTURE_RESCUE_TICKS:RESCUE_TICKS);
    }
    public boolean beginRescue(UUID helper,UUID target,long tick,int rescueDurationTicks){
        Member h=members.get(helper),p=members.get(target);
        int dur=Math.max(20,rescueDurationTicks);
        if(state!=State.LIVE||h==null||p==null||!h.active()||h.team!=p.team
                ||!p.downed()||p.rescuer!=null)return false;
        // For BLITZ keep strict non-pausing deadline check; FRACTURE pauses bleed-out during revive.
        if(mode!=Mode.FRACTURE&&tick+dur>p.downUntil)return false;
        if(rescuing(helper))return false;
        p.rescuer=helper;
        p.rescueAt=tick+dur;
        return true;
    }
    /** Pauses the bleed-out timer by 1 tick while a teammate is actively reviving. */
    public void pauseDownedTick(UUID target){
        Member p=members.get(target);
        if(p!=null&&p.downed()&&p.rescuer!=null)p.downUntil++;
    }
    public void interruptRescue(UUID id){
        for(Member p:members.values())if(id.equals(p.rescuer)||id.equals(p.id))p.rescuer=null;
    }
    public boolean rescuing(UUID helper){
        for(Member member:members.values())if(helper.equals(member.rescuer))return true;
        return false;
    }
    public UUID rescuer(UUID target){
        Member p=members.get(target);
        return p==null?null:p.rescuer;
    }
    public long downUntil(UUID target){
        Member p=members.get(target);
        return p==null?0L:p.downUntil;
    }
    public long rescueAt(UUID target){
        Member p=members.get(target);
        return p==null?0L:p.rescueAt;
    }
    public boolean lastBreathEnabled(){return lastBreath;}
    public int downedDurationTicks(){return mode==Mode.FRACTURE?FRACTURE_DOWNED_TICKS:DOWNED_TICKS;}
    public boolean completeRescue(UUID target,long tick){
        Member p=members.get(target);
        if(state!=State.LIVE||p==null||!p.downed()||(mode!=Mode.FRACTURE&&tick>p.downUntil)||tick<p.rescueAt)return false;
        Member h=members.get(p.rescuer);
        if(h==null||!h.active())return false;
        p.downUntil=0;
        p.rescuer=null;
        return true;
    }
    public void expireDowned(long tick){
        if(state!=State.LIVE)return;
        boolean changed=false;
        for(Member p:members.values()){
            if(!p.downed())continue;
            if(mode==Mode.FRACTURE&&p.rescuer!=null)continue; // paused during active revive
            if(tick>=p.downUntil){
                eliminate(p);
                changed=true;
            }
        }
        if(changed)evaluate();
    }
    private void eliminate(Member p){
        p.alive=false;
        p.downUntil=0;
        p.rescuer=null;
    }
    private boolean hasActive(int team,UUID except){
        for(Member p:members.values())if(p.team==team&&p.active()&&!p.id.equals(except))return true;
        return false;
    }
    public boolean spend(UUID id,int amount){
        Member p=members.get(id);
        if(state!=State.LIVE || p==null || !p.active() || amount<=0 || p.credits<amount)return false;
        p.credits-=amount;return true;
    }
    public boolean evolve(UUID id,Path path){
        Member p=members.get(id); if(mode==Mode.CLASSIC || state!=State.LIVE || p==null || !p.active() || path==null || path==Path.NONE)return false;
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
        if(bedAnchors&&!test)for(int i=0;i<teams.length;i++)if(!fracture.core(i).alive())teams[i].anchor=false;
        if(mode!=Mode.CLASSIC && mode!=Mode.FRACTURE && seconds%60==0){
            Flux[] all={Flux.FOUNDRY,Flux.RELAY,Flux.ASCENSION};
            Flux next=all[rng.nextInt(all.length)];
            while(next==flux)next=all[rng.nextInt(all.length)];
            flux=next;
        }
        int expire=mode==Mode.CLASSIC?duration-300:duration-120;
        if(seconds>=expire && !anchorsExpired){anchorsExpired=true;for(Team t:teams)t.anchor=false;}
        if(seconds>=duration){finish(-1);return;}
        if(seconds%3==0){
            for(UUID id:atBase){Member p=members.get(id);if(p!=null&&p.active())addCredits(p,2+(teams[p.team].path==Path.FORGE?(fracture==null?1:fracture.level(p.team)):0)+(flux==Flux.FOUNDRY?1:0)+(card(p.id,PowerDraft.Card.FOUNDRY)?1:0));}
        }
        if(relayTeam>=0 && relayTeam<teams.length && hasAlive(relayTeam)){
            if(seconds%4==0){Team t=teams[relayTeam];if(mode!=Mode.CLASSIC)t.resonance=Math.min(20,t.resonance+(flux==Flux.RELAY?2:1));for(Member p:members.values())if(p.active()&&p.team==relayTeam)addCredits(p,2+(card(p.id,PowerDraft.Card.RELAY)?1:0));}
        }
    }
    public int rewardIncursion(UUID id,int amount){
        Member member=members.get(id);
        if(mode!=Mode.BLITZ||state!=State.LIVE||anchorsExpired||member==null||!member.active()||amount<=0)return 0;
        int actual=Math.min(amount,500-member.credits);
        addCredits(member,actual);
        return actual;
    }
    /**
     * Grants BLITZ Oro directly to the real scoreboard/drain source of truth (member.credits),
     * never blocked by anchorsExpired or bankruptcy/grace state. Capped at 500 Oro.
     */
    public int grantBlitzGold(UUID id,int amount){
        Member member=members.get(id);
        if(mode!=Mode.BLITZ||state!=State.LIVE||member==null||!member.alive()||amount<=0)return 0;
        int actual=Math.min(amount,Math.max(0,500-member.credits));
        addCredits(member,actual);
        return actual;
    }
    /** Forces a deterministic winner when time expires (used by EndgameAndTieBreak, zero draws). */
    public void forceFinish(int winningTeam){
        if(state!=State.LIVE)return;
        finish(winningTeam);
    }
    private void addCredits(Member p,int x){p.credits=Math.min(500,p.credits+x);}
    private boolean hasAlive(int team){for(Member p:members.values())if(p.alive&&p.team==team)return true;return false;}
    private void evaluate(){
        if(lastBreath)for(Member p:members.values())
            if(p.downed()&&!hasActive(p.team,p.id))eliminate(p);
        int n=0,last=-1;
        for(int i=0;i<teams.length;i++)if(hasAlive(i)){n++;last=i;}
        if(test&&n>=1)return;
        if(n<=1)finish(last);
    }
    private void finish(int winningTeam){
        state=State.FINISHED;
        winner=winningTeam;
        if(lastBreath)for(Member member:members.values())if(member.downed())eliminate(member);
    }
}
