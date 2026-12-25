package io.recodex.bedwars;

import io.recodex.bedwars.core.Match;
import io.recodex.bedwars.core.InnerRegen;
import io.recodex.bedwars.core.Incursion;
import java.util.*;

public final class CoreTest {
    static int tests;
    static void check(boolean value,String label){tests++;if(!value)throw new AssertionError(label);}
    static UUID id(int i){return new UUID(3,i);}
    static Match two(Match.Mode mode,long seed){Match g=new Match(2,1,mode,seed);g.join(id(1));g.join(id(2));return g;}
    static Match rescueFixture(Match.Mode mode,boolean enabled){
        Match match=new Match(2,2,mode,42,enabled);
        for(int i=1;i<=4;i++)match.join(id(i));
        match.start();
        match.destroy(id(2),0);
        return match;
    }
    static void lastBreath(){
        Match m=rescueFixture(Match.Mode.BLITZ,true);
        check(m.defeat(id(2),id(1),1,true,false)==Match.Defeat.RESPAWN,"bed intact");
        check(m.defeat(id(1),id(2),10,true,false)==Match.Defeat.DOWNED,"first knockdown");
        check(m.member(id(2)).kills()==0,"knockdown grants no duplicate kill reward");
        check(m.member(id(1)).alive()&&!m.member(id(1)).active(),"downed state");
        check(!m.spend(id(1),1)&&!m.destroy(id(1),1),"downed cannot spend or destroy");
        check(!m.beginRescue(id(2),id(1),11),"enemy cannot rescue");
        check(m.beginRescue(id(3),id(1),11)&&!m.beginRescue(id(3),id(1),12),"one channel");
        check(!m.completeRescue(id(1),70),"no early rescue");
        m.interruptRescue(id(3));
        check(!m.completeRescue(id(1),71),"interrupted rescue");
        check(m.beginRescue(id(3),id(1),72)&&m.completeRescue(id(1),132),"rescue after 60 ticks");
        check(!m.completeRescue(id(1),133)&&m.member(id(1)).active(),"rescue consumed once");
        check(m.defeat(id(1),id(2),140,true,false)==Match.Defeat.ELIMINATED,"second death final");
        Match simultaneous=rescueFixture(Match.Mode.BLITZ,true);
        simultaneous.defeat(id(1),id(2),10,true,false);
        check(simultaneous.defeat(id(3),id(2),10,true,false)==Match.Defeat.ELIMINATED
                &&!simultaneous.member(id(1)).alive()&&simultaneous.winner()==1,"same tick loss resolves entire team");
        Match disconnected=rescueFixture(Match.Mode.BLITZ,true);
        disconnected.defeat(id(1),id(2),10,true,false);
        disconnected.beginRescue(id(3),id(1),11);
        disconnected.leave(id(3));
        check(!disconnected.member(id(1)).alive()&&disconnected.winner()==1,"last helper disconnect");
        Match boundary=rescueFixture(Match.Mode.BLITZ,true);
        boundary.defeat(id(1),id(2),10,true,false);
        check(!boundary.beginRescue(id(3),id(1),251),"under three seconds rejected");
        check(boundary.beginRescue(id(3),id(1),250)&&!boundary.completeRescue(id(1),309)
                &&boundary.completeRescue(id(1),310),"exact remaining rescue duration");
        Match afterDeadline=rescueFixture(Match.Mode.BLITZ,true);
        afterDeadline.defeat(id(1),id(2),10,true,false);
        afterDeadline.beginRescue(id(3),id(1),250);
        check(!afterDeadline.completeRescue(id(1),311),"late completion rejected");
        Match multiple=new Match(2,3,Match.Mode.BLITZ,42,true);
        for(int i=1;i<=6;i++)multiple.join(id(i));
        multiple.start();
        multiple.destroy(id(2),0);
        multiple.defeat(id(1),id(2),10,true,false);
        check(multiple.beginRescue(id(3),id(1),11)&&!multiple.beginRescue(id(5),id(1),11),"second helper held out");
        multiple.leave(id(3));
        check(multiple.beginRescue(id(5),id(1),12),"replacement helper after disconnect");
        multiple.leave(id(1));
        check(!multiple.rescuing(id(5))&&!multiple.completeRescue(id(1),72),"downed disconnect invalidates channel");
        Match finished=rescueFixture(Match.Mode.BLITZ,true);
        finished.defeat(id(1),id(2),10,true,false);
        finished.beginRescue(id(3),id(1),11);
        while(finished.state()==Match.State.LIVE)finished.tick(Collections.emptySet(),-1);
        check(!finished.member(id(1)).downed()&&!finished.rescuing(id(3))
                &&!finished.completeRescue(id(1),71),"match finish clears rescue");
        Match expired=rescueFixture(Match.Mode.BLITZ,true);
        expired.defeat(id(1),id(2),10,true,false);
        expired.expireDowned(309);
        check(expired.member(id(1)).downed()&&!expired.beginRescue(id(3),id(1),309),"rescue cannot outlive deadline");
        expired.expireDowned(310);
        check(!expired.member(id(1)).alive(),"downed expires at 300 ticks");
        Match finisher=rescueFixture(Match.Mode.BLITZ,true);
        finisher.defeat(id(1),id(2),10,true,false);
        check(finisher.defeat(id(1),id(2),10,true,false)==Match.Defeat.ELIMINATED,"downed can take a second hit");
        Match fall=rescueFixture(Match.Mode.BLITZ,true);
        check(fall.defeat(id(1),null,10,true,true)==Match.Defeat.ELIMINATED,"void is final");
        check(fall.defeat(id(2),null,10,true,true)==Match.Defeat.ELIMINATED,"void bypasses intact bed");
        check(rescueFixture(Match.Mode.CLASSIC,true).defeat(id(1),id(2),10,true,false)
                ==Match.Defeat.ELIMINATED,"classic always off");
        check(rescueFixture(Match.Mode.BLITZ,false).defeat(id(1),id(2),10,true,false)
                ==Match.Defeat.ELIMINATED,"opt in required");
        check(rescueFixture(Match.Mode.BLITZ,true).defeat(id(1),id(2),10,false,false)
                ==Match.Defeat.ELIMINATED,"physical bed required");
    }
    static void innerRegen(){
        InnerRegen regen=new InnerRegen();
        check(!regen.start(0,1,2,20)&&!regen.start(0,20,20,20),"regen requires hunger and missing health");
        check(regen.start(0,20,2,20)&&!regen.pulse(59,20,2,20),"regen warmup");
        int food=20;
        double health=2;
        for(int i=0;i<5;i++){
            long tick=60+i*40;
            check(regen.pulse(tick,food,health,20),"paid two-second pulse");
            food-=InnerRegen.FOOD_COST;
            health+=InnerRegen.HEALTH_PER_PULSE;
            check(!regen.pulse(tick,food,health,20),"no repeated pulse in same tick");
        }
        check(food==10&&health==12&&!regen.active(),"session capped at five hearts");
        check(!regen.start(379,food,health,20)&&regen.start(380,food,health,20),"eight-second cooldown");
        regen.cancel(390);
        check(!regen.pulse(450,food,health,20)&&!regen.start(549,food,health,20),"interruption has no free heal");
        check(regen.start(550,2,18,20)&&regen.pulse(610,2,18,20)&&!regen.active(),"last paid pulse");
        check(regen.start(770,4,10,20)&&!regen.pulse(830,1,10,20)&&!regen.active(),"insufficient hunger stops session");
    }
    static void incursion(){
        Incursion wave=new Incursion(5,10,7);
        wave.tick(4,240,true);
        check(wave.phase()==Incursion.Phase.WAITING&&wave.reward(5)==0,"incursion before warning");
        wave.tick(5,240,true);
        check(wave.phase()==Incursion.Phase.WARNING,"incursion warning");
        wave.tick(10,240,true);
        check(wave.phase()==Incursion.Phase.ACTIVE,"incursion active");
        check(wave.reward(5)==5&&wave.reward(5)==2&&wave.reward(1)==0,"incursion reward budget");
        wave.tick(20,240,true);
        check(wave.phase()==Incursion.Phase.RETREAT&&wave.reward(1)==0,"incursion retreat");
        wave.tick(23,240,true);
        check(wave.phase()==Incursion.Phase.FINISHED,"incursion finishes");
        Incursion tooLate=new Incursion(222,10,7);
        tooLate.tick(222,240,true);
        check(tooLate.phase()==Incursion.Phase.FINISHED,"no wave that reaches collapse");
        Incursion stopped=new Incursion(1,5,5);
        stopped.tick(1,240,true);
        stopped.tick(6,240,false);
        check(stopped.phase()==Incursion.Phase.FINISHED,"incursion stops if match ends");
        Match blitz=two(Match.Mode.BLITZ,1);
        blitz.start();
        check(blitz.rewardIncursion(id(1),2)==2,"BLITZ uses match economy");
        while(!blitz.anchorsExpired())blitz.tick(Collections.emptySet(),-1);
        check(blitz.rewardIncursion(id(1),2)==0,"no reward after collapse");
    }
    public static void main(String[] args) {
        lastBreath();
        innerRegen();
        incursion();
        Match g=new Match(2,2,Match.Mode.EVOLUTION,42);
        check(g.state()==Match.State.WAITING,"waiting");
        check(g.join(id(1)),"join");check(!g.join(id(1)),"duplicate");check(g.join(id(2)),"join2");
        check(g.state()==Match.State.COUNTDOWN,"countdown");check(g.member(id(1)).team!=g.member(id(2)).team,"balance");
        check(g.join(id(3))&&g.join(id(4)),"fill");check(!g.join(id(5)),"full");
        g.leave(id(4));check(g.join(id(5)),"rejoin slot");check(g.start(),"start");check(!g.start(),"double start");
        check(!g.join(id(6)),"live reject");check(g.member(id(1)).credits()==12,"start economy");
        check(!g.spend(id(1),-5),"negative spend");check(!g.spend(id(1),1000),"no overdraft");check(g.spend(id(1),6),"purchase");check(g.member(id(1)).credits()==6,"purchase debit");
        Set<UUID> base=new HashSet<>(Arrays.asList(id(1),id(2),id(5)));
        for(int i=0;i<36;i++)g.tick(base,0);
        check(g.team(0).resonance()>=8,"relay");check(g.evolve(id(1),Match.Path.FORGE),"evolve");check(!g.evolve(id(1),Match.Path.AEGIS),"exclusive");
        check(g.team(0).path()==Match.Path.FORGE,"team path");check(!g.destroy(id(1),0),"own anchor");check(!g.destroy(id(1),99),"invalid anchor");
        check(g.defeat(id(2),id(1)),"respawn");check(g.member(id(2)).alive(),"respawn alive");
        check(g.destroy(id(1),1),"enemy anchor");check(!g.destroy(id(1),1),"anchor idempotent");
        check(!g.defeat(id(2),id(1)),"eliminate");check(!g.member(id(2)).alive(),"eliminated state");check(!g.spend(id(2),1),"eliminated cannot buy");
        g.leave(id(5));check(g.state()==Match.State.FINISHED,"finish");check(g.winner()==0,"winner");check(g.roster().size()==4,"roster retained");
        Match c=two(Match.Mode.CLASSIC,1);for(int i=0;i<12;i++)c.tick(Collections.emptySet(),-1);check(c.state()==Match.State.LIVE,"auto start");
        for(int i=0;i<80;i++)c.tick(Collections.emptySet(),0);check(c.flux()==Match.Flux.CALM,"classic no flux");check(c.team(0).resonance()==0,"classic no evolution");check(!c.evolve(id(1),Match.Path.FORGE),"classic reject");
        while(c.seconds()<1199)c.tick(Collections.emptySet(),-1);
        check(c.classicPhase()==Match.ClassicPhase.NORMAL&&c.team(0).anchor(),"classic before collapse");
        c.tick(Collections.emptySet(),-1);
        check(c.classicPhase()==Match.ClassicPhase.NO_RESPAWN&&!c.team(0).anchor()&&!c.team(1).anchor(),"classic collapse");
        Match parallel=two(Match.Mode.CLASSIC,2);parallel.start();
        while(c.seconds()<1365)c.tick(Collections.emptySet(),-1);
        check(c.classicPhase()==Match.ClassicPhase.SHRINKING&&c.classicBorderScale()==0.625,"classic linear border");
        check(parallel.classicBorderScale()==1.0&&parallel.team(0).anchor(),"classic arena isolation");
        while(c.seconds()<1470)c.tick(Collections.emptySet(),-1);
        check(c.classicPhase()==Match.ClassicPhase.FINAL&&c.classicBorderScale()==0.25,"classic minimum border");
        while(c.seconds()<1500)c.tick(Collections.emptySet(),-1);
        check(c.state()==Match.State.FINISHED&&c.winner()==-1,"classic absolute draw");
        parallel.leaveTogether(Arrays.asList(id(1),id(2)));
        check(parallel.state()==Match.State.FINISHED&&parallel.winner()==-1,"simultaneous reconnect expiry draws");
        Match finalKill=two(Match.Mode.CLASSIC,3);finalKill.start();
        while(finalKill.seconds()<1200)finalKill.tick(Collections.emptySet(),-1);
        check(!finalKill.defeat(id(2),id(1))&&finalKill.winner()==0,"classic post-collapse final kill");
        Match w=two(Match.Mode.BLITZ,1);w.leave(id(2));check(w.state()==Match.State.WAITING,"countdown cancel");
        w.join(id(2));w.start();for(int i=0;i<240;i++)w.tick(Collections.emptySet(),-1);
        check(w.anchorsExpired()&&!w.team(0).anchor()&&!w.team(1).anchor(),"collapse");for(int i=240;i<360;i++)w.tick(Collections.emptySet(),-1);
        check(w.state()==Match.State.FINISHED&&w.winner()==-1,"hard time limit draw");
        Match a=two(Match.Mode.EVOLUTION,777),b=two(Match.Mode.EVOLUTION,777);a.start();b.start();
        Match.Flux last=a.flux();
        for(int i=1;i<=780;i++){a.tick(Collections.emptySet(),-1);b.tick(Collections.emptySet(),-1);if(i%60==0){check(a.flux()==b.flux(),"determinism");check(a.flux()!=last,"no adjacent repeated flux");last=a.flux();}}
        Match cap=two(Match.Mode.EVOLUTION,2);cap.start();Set<UUID> both=new HashSet<>(Arrays.asList(id(1),id(2)));for(int i=0;i<850;i++)cap.tick(both,0);
        check(cap.member(id(1)).credits()<=500&&cap.team(0).resonance()<=20,"caps");check(!cap.evolve(id(2),Match.Path.FORGE),"enemy resonance unavailable");
        for(int cycle=0;cycle<1000;cycle++){Match m=two(Match.Mode.EVOLUTION,cycle);m.start();m.destroy(id(1),1);m.defeat(id(2),id(1));if(m.winner()!=0||m.state()!=Match.State.FINISHED)throw new AssertionError("lifecycle "+cycle);}
        check(true,"1000 lifecycles");
        Match solo=new Match(2,2,Match.Mode.CLASSIC,9);solo.join(id(1));
        check(!solo.start()&&solo.state()==Match.State.WAITING,"normal start still needs two players");
        check(!solo.test(),"normal match is not TEST");
        check(solo.startTest()&&solo.state()==Match.State.LIVE&&solo.test(),"TEST start allows one player");
        check(solo.team(0).anchor()&&solo.team(1).anchor(),"TEST keeps every nexus interactive");
        check(!solo.startTest(),"TEST cannot restart a live match");
        check(!new Match(2,2,Match.Mode.CLASSIC,9).startTest(),"TEST start needs a member");
        Match mt=new Match(6,1,Match.Mode.CLASSIC,77);
        check(mt.join(id(1))&&mt.member(id(1)).team==0,"initial team 0");
        check(mt.moveTeam(id(1),3)&&mt.member(id(1)).team==3,"moveTeam updates member to team 3");
        check(mt.join(id(2))&&mt.member(id(2)).team==0,"freed slot 0 reused by next join");
        check(!mt.moveTeam(id(2),3),"moveTeam blocks full team");
        check(mt.startTest()&&mt.member(id(1)).team==3,"chosen team survives startTest");
        check(!mt.moveTeam(id(1),1),"moveTeam blocked after match starts");
        // BLITZ casino steal: +5 base + 35% of victim credits (victim loses 50%, cap 500)
        Match bz=new Match(2,1,Match.Mode.BLITZ,99);
        bz.join(id(1));bz.join(id(2));bz.start();
        bz.rewardIncursion(id(2),88); // 12 + 88 = 100 credits
        int beforeKiller=bz.member(id(1)).credits(); // 12
        bz.defeat(id(2),id(1),10,true,false);
        check(bz.member(id(1)).credits()==beforeKiller+5+35,"BLITZ steal adds +5 + 35%");
        check(bz.member(id(2)).credits()==50,"BLITZ victim loses 50%");
        // Last player of rival team leaves with bed intact -> instant automatic victory
        Match lv=new Match(2,1,Match.Mode.CLASSIC,101);
        lv.join(id(1));lv.join(id(2));lv.start();
        check(lv.team(1).anchor(),"rival bed intact before leave");
        lv.leave(id(2));
        check(!lv.team(1).anchor(),"rival bed deactivated when last player leaves");
        check(lv.state()==Match.State.FINISHED&&lv.winner()==0,"team 0 wins immediately on rival leave");
        System.out.println("PASS "+tests+" assertions; 1000 match lifecycles");
        // Isolated core: 8 arenas x 32 members; 20,000 simulated seconds.
        Match[] matches=new Match[8];List<Set<UUID>> occupants=new ArrayList<>();
        for(int i=0;i<matches.length;i++){matches[i]=new Match(8,4,Match.Mode.EVOLUTION,i);Set<UUID> ids=new HashSet<>();for(int j=0;j<32;j++){UUID u=new UUID(i,j);ids.add(u);matches[i].join(u);}matches[i].start();occupants.add(ids);}
        long[] sample=new long[20000];for(int s=0;s<sample.length;s++){
            long start=System.nanoTime();
            for(int i=0;i<matches.length;i++){if(matches[i].state()==Match.State.FINISHED){matches[i]=new Match(8,4,Match.Mode.EVOLUTION,i+s);for(UUID u:occupants.get(i))matches[i].join(u);matches[i].start();}matches[i].tick(occupants.get(i),(s+i)%8);}
            sample[s]=System.nanoTime()-start;
        }
        Arrays.sort(sample);System.out.printf(Locale.ROOT,"Core only 256 simulated members / 8 arenas | p50 %.3f ms, p95 %.3f ms, p99 %.3f ms (includes occasional match reconstruction)%n",sample[10000]/1e6,sample[19000]/1e6,sample[19800]/1e6);
    }
}
