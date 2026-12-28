package io.recodex.bedwars.core;
import java.util.*;
public final class FractureTest {
    static int total;
    static void ok(boolean v,String name){total++;if(!v)throw new AssertionError(name);}
    static UUID id(int n){return new UUID(1,n);}
    static Match game(){Match m=new Match(2,2,Match.Mode.FRACTURE,997);for(int i=1;i<=4;i++)ok(m.join(id(i)),"join");ok(m.start(),"start");return m;}
    static void to(Match m,int t){while(m.seconds()<t&&m.state()==Match.State.LIVE)m.tick(Collections.emptySet(),0);}
    public static void main(String[] args){
        Match g=game();Fracture f=g.fracture();LivingCore c=f.core(0);
        ok(f.phase()==Fracture.Phase.INITIAL&&c.state()==LivingCore.State.STABLE,"initial");
        ok(!g.destroy(id(2),0),"legacy destruction bypass denied");
        ok(g.hitCore(id(2),0,0)==LivingCore.Hit.PROTECTED,"early protect");
        ok(!g.carryCore(id(1),0),"initial carry denied");
        to(g,5);PowerDraft.Offer o=f.offer(id(1),5);
        ok(o!=null&&new HashSet<>(o.choices).size()==3,"three distinct cards");
        ok(g.chooseCard(id(1),o.round+1,0)==null,"wrong round");ok(g.chooseCard(id(1),o.round,3)==null,"wrong index");
        PowerDraft.Card selected=g.chooseCard(id(1),o.round,0);
        ok(selected==o.choices.get(0),"select valid");ok(g.chooseCard(id(1),o.round,1)==null,"replay rejected");ok(g.card(id(1),selected),"active");
        to(g,41);ok(f.offer(id(2),41)==null,"expiry");
        to(g,60);ok(g.hitCore(id(2),0,0)==LivingCore.Hit.DAMAGED,"protected period ends");
        ok(g.hitCore(id(4),0,0)==LivingCore.Hit.LOCKED,"same tick attack lock");
        to(g,62);ok(g.hitCore(id(4),0,0)==LivingCore.Hit.DAMAGED&&c.state()==LivingCore.State.CRITICAL,"critical");
        ok(g.hitCore(id(2),0,1)==LivingCore.Hit.INVALID,"inactive socket immune");
        to(g,120);ok(f.phase()==Fracture.Phase.FRACTURE,"phase switches");
        ok(!g.carryCore(id(1),0),"critical can't move");
        ok(g.carryCore(id(2),0),"carry team 1");
        ok(!g.carryCore(id(4),0),"atomic single owner");
        ok(f.core(1).state()==LivingCore.State.CARRIED,"carried");
        ok(!g.requestAnchor(id(4),1),"other player cannot anchor");
        ok(!g.requestAnchor(id(2),0),"same socket not relocation");
        ok(g.requestAnchor(id(2),1),"request authorized socket");
        ok(!g.completeAnchor(id(2),1,true),"channel minimum");
        to(g,123);ok(!g.completeAnchor(id(2),1,false),"requires proximity");
        ok(g.completeAnchor(id(2),1,true),"channel completes");ok(f.core(1).socket()==1&&f.core(1).state()==LivingCore.State.STABLE,"relocated");
        ok(!g.carryCore(id(2),1),"cooldown");
        to(g,168);ok(g.carryCore(id(2),1),"carry after cooldown");
        ok(g.defeat(id(2),null),"carrier death respawns");ok(f.core(1).socket()==1&&f.core(1).carrier()==null,"death returns prior socket");
        to(g,180);PowerDraft.Offer next=f.offer(id(1),180);ok(next!=null&&!next.choices.contains(selected),"active excluded next offer");
        PowerDraft.Card nextCard=g.chooseCard(id(1),next.round,1);ok(nextCard!=selected&&g.card(id(1),nextCard)&&!g.card(id(1),selected),"replacement not stacking");
        to(g,213);ok(g.carryCore(id(2),1),"carry again");g.leave(id(2));ok(f.core(1).carrier()==null&&f.core(1).socket()==1,"disconnect fallback");
        to(g,258);ok(g.carryCore(id(4),1),"teammate can carry later");to(g,293);ok(f.core(1).state()==LivingCore.State.STABLE&&f.core(1).socket()==1,"timeout fallback");
        to(g,338);ok(g.carryCore(id(4),1),"carry before collapse");ok(g.requestAnchor(id(4),0),"request second anchor");ok(g.interruptCore(id(4)),"damage interrupt");ok(f.core(1).socket()==1,"interrupt retains prior socket");
        to(g,360);ok(f.offer(id(4),360)!=null,"third draft");
        to(g,420);ok(f.phase()==Fracture.Phase.COLLAPSE&&f.core(0).state()==LivingCore.State.DESTROYED&&f.core(1).state()==LivingCore.State.DESTROYED,"collapse destroys cores");
        ok(!g.team(0).anchor()&&!g.team(1).anchor(),"collapse disables respawn");ok(!g.carryCore(id(4),1),"collapse blocks carry");
        to(g,540);ok(g.state()==Match.State.FINISHED,"hard duration");
        Match upgrade=game();to(upgrade,32);ok(upgrade.evolve(id(1),Match.Path.AEGIS),"upgrade 1");ok(!upgrade.evolve(id(1),Match.Path.FORGE),"exclusive branch");to(upgrade,84);ok(upgrade.evolve(id(1),Match.Path.AEGIS),"upgrade 2");to(upgrade,148);ok(upgrade.evolve(id(1),Match.Path.AEGIS),"upgrade 3");ok(upgrade.fracture().level(0)==3&&upgrade.fracture().core(0).maxIntegrity()==5,"level cap + integrity cap");ok(!upgrade.evolve(id(1),Match.Path.AEGIS),"no fourth");
        // Determinism, no duplicates/replay, every card reachable across many independent seeded drafts.
        EnumSet<PowerDraft.Card> all=EnumSet.noneOf(PowerDraft.Card.class);
        for(int i=0;i<200;i++){PowerDraft a=new PowerDraft(i),b=new PowerDraft(i);a.issue(id(1),1,5);b.issue(id(1),1,5);PowerDraft.Offer x=a.offer(id(1),5);ok(x.choices.equals(b.offer(id(1),5).choices),"deterministic");all.addAll(x.choices);a.choose(id(1),1,0,5);a.issue(id(1),1,6);ok(a.offer(id(1),6)==null,"repeat round blocked");}
        ok(all.size()==12,"all cards reachable");
        // Bed-anchored 4-team FRACTURE variant: physical beds replace portable cores as respawn anchors.
        Match beds=new Match(4,2,Match.Mode.FRACTURE,321);beds.useBedAnchors();for(int i=1;i<=8;i++)ok(beds.join(id(100+i)),"bed join");
        ok(beds.bedAnchors()&&beds.start(),"bed start");
        for(int t=0;t<4;t++)ok(beds.fracture().core(t).state()==LivingCore.State.STABLE&&beds.team(t).anchor(),"bed core activated");
        ok(beds.defeat(id(101),id(102))&&beds.member(id(101)).alive(),"bed respawn while alive");
        ok(!beds.destroy(id(104),3),"own bed protected");
        ok(beds.destroy(id(102),0),"enemy bed destroyed");
        ok(!beds.team(0).anchor()&&beds.fracture().core(0).state()==LivingCore.State.DESTROYED&&beds.hitCore(id(102),0,0)==LivingCore.Hit.INVALID,"bed maps to core anchor");
        ok(!beds.defeat(id(101),id(102))&&!beds.member(id(101)).alive(),"no respawn after bed break");
        to(beds,420);ok(!beds.team(1).anchor()&&beds.fracture().core(1).state()==LivingCore.State.DESTROYED,"collapse disables bed respawn");
        System.out.println("PASS FRACTURE "+total+" assertions; 12 card pool; deterministic drafts; three phases; core atomic owner and fallback cases; 4-team bed anchors");
    }
}
