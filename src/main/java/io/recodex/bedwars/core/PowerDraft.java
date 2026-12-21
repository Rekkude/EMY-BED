package io.recodex.bedwars.core;
import java.util.*;

/** One active card per member; each round is deterministic, time-limited and replay-safe. */
public final class PowerDraft {
    public enum Card {
        FOUNDRY("Horno resonante","+1 credito por ciclo de generador"),
        RELAY("Eco del relevo","+1 credito por ciclo al controlar el centro"),
        BOUNTY("Cazador de ecos","+2 creditos por baja"),
        RESERVE("Reserva sellada","Conserva 65% de creditos al caer"),
        BULWARK("Barrera tenue","Recibe 10% menos de dano"),
        EDGE("Hoja vibrante","Inflige 8% mas dano en PvP"),
        LIGHTSTEP("Paso ligero","Velocidad I fuera de la base"),
        SKYBOUND("Salto estelar","Salto II en el relevo"),
        RESTORER("Santuario","Recupera 1 de vida cada 5 s en la base"),
        BRIDGEKIT("Tejedor","Compra de lana cuesta 2 creditos menos"),
        PHASE("Eco de fase","Puente fase dura 4 segundos mas"),
        TINKER("Suministro de emergencia","Kit de reaparicion lleva 16 lanas mas");
        public final String title,description;
        Card(String title,String description){this.title=title;this.description=description;}
    }
    public static final class Offer {
        public final int round,expires;
        public final List<Card> choices;
        private Offer(int r,int e,List<Card> c){round=r;expires=e;choices=Collections.unmodifiableList(c);}
    }
    private final long seed;
    private final Map<UUID,Offer> offers=new HashMap<>();
    private final Map<UUID,Card> active=new HashMap<>();
    public PowerDraft(long seed){this.seed=seed;}
    public Card active(UUID id){return active.get(id);}
    public Offer offer(UUID id,int time){Offer o=offers.get(id);return o!=null&&time<o.expires?o:null;}
    public void issue(UUID id,int round,int time){
        if(id==null||round<1||round>3)return;
        Offer prev=offers.get(id);if(prev!=null&&prev.round>=round)return;
        List<Card> pool=new ArrayList<>(Arrays.asList(Card.values()));
        pool.remove(active.get(id));
        Collections.shuffle(pool,new Random(seed^id.getMostSignificantBits()^id.getLeastSignificantBits()^((long)round*0x9e3779b97f4a7c15L)));
        offers.put(id,new Offer(round,time+35,new ArrayList<>(pool.subList(0,3))));
    }
    public Card choose(UUID id,int round,int slot,int time){
        Offer o=offer(id,time);if(o==null||round!=o.round||slot<0||slot>=o.choices.size())return null;
        Card c=o.choices.get(slot);active.put(id,c);
        // Keep consumed generation as a tombstone; replay cannot recreate it.
        offers.put(id,new Offer(round,time,Collections.emptyList()));return c;
    }
    public void remove(UUID id){offers.remove(id);active.remove(id);}
}
