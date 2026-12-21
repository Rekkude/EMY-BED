package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Incursion;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** Arena-scoped phase signal for HUD and audio consumers. */
public final class IncursionPhaseEvent extends Event {
    private static final HandlerList HANDLERS=new HandlerList();
    private final String arenaId;
    private final Incursion.Phase phase;
    private final int entities;

    IncursionPhaseEvent(String arenaId,Incursion.Phase phase,int entities){
        this.arenaId=arenaId;this.phase=phase;this.entities=entities;
    }
    public String arenaId(){return arenaId;}
    public Incursion.Phase phase(){return phase;}
    public int entities(){return entities;}
    @Override public HandlerList getHandlers(){return HANDLERS;}
    public static HandlerList getHandlerList(){return HANDLERS;}
}
