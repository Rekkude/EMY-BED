package io.recodex.bedwars.core;

import java.util.UUID;

/** State of one team core. All writes occur on the match owner's thread. */
public final class LivingCore {
    public enum State { STABLE, CARRIED, RELOCATING, CRITICAL, DESTROYED }
    public enum Hit { PROTECTED, LOCKED, DAMAGED, DESTROYED, INVALID }
    private State state=State.DESTROYED;
    private int socket, target=-1, integrity, maxIntegrity=3, carryUntil, settleAt, cooldownUntil, lastHit=-100;
    private UUID carrier;
    public State state(){return state;}
    public int socket(){return socket;}
    public int target(){return target;}
    public int integrity(){return integrity;}
    public int maxIntegrity(){return maxIntegrity;}
    public UUID carrier(){return carrier;}
    public int settleAt(){return settleAt;}
    public int carryUntil(){return carryUntil;}
    public boolean alive(){return state!=State.DESTROYED;}
    public boolean anchored(){return state==State.STABLE||state==State.CRITICAL;}
    void activate(){state=State.STABLE;socket=0;target=-1;integrity=maxIntegrity=3;carrier=null;lastHit=-100;cooldownUntil=0;}
    boolean canUpgrade(int time){return state==State.STABLE&&time-lastHit>=8;}
    void reinforce(){if(alive()&&maxIntegrity<5){maxIntegrity++;integrity++;if(state==State.CRITICAL&&integrity>1)state=State.STABLE;}}
    boolean carry(UUID who,int at,int time,boolean phaseAllows){
        if(who==null||!phaseAllows||state!=State.STABLE||at!=socket||time<cooldownUntil||time-lastHit<8)return false;
        carrier=who;state=State.CARRIED;target=-1;carryUntil=time+35;return true;
    }
    boolean requestAnchor(UUID who,int at,int time){
        if(who==null||!who.equals(carrier)||state!=State.CARRIED||at<0||at>1||at==socket||time+3>=carryUntil)return false;
        target=at;settleAt=time+3;state=State.RELOCATING;return true;
    }
    boolean complete(UUID who,int at,int time,boolean inRange){
        if(state!=State.RELOCATING||who==null||!who.equals(carrier)||target!=at||time<settleAt||time>carryUntil||!inRange)return false;
        socket=target;returnFallback(time);return true;
    }
    /** Death, logout, void, damage while anchoring or timeout: prior authorized socket. */
    boolean interrupt(UUID who,int time){
        if(carrier==null||!carrier.equals(who))return false;
        returnFallback(time);return true;
    }
    boolean tick(int time){
        if(carrier!=null&&time>=carryUntil){returnFallback(time);return true;}
        return false;
    }
    private void returnFallback(int time){
        carrier=null;target=-1;carryUntil=settleAt=0;cooldownUntil=time+45;state=integrity==1?State.CRITICAL:State.STABLE;
    }
    Hit hit(int at,int time,boolean protection){
        if(!anchored()||at!=socket)return Hit.INVALID;
        if(protection)return Hit.PROTECTED;
        if(time-lastHit<2)return Hit.LOCKED;
        lastHit=time;
        if(--integrity<=0){destroy();return Hit.DESTROYED;}
        state=integrity==1?State.CRITICAL:State.STABLE;return Hit.DAMAGED;
    }
    void destroy(){state=State.DESTROYED;carrier=null;target=-1;integrity=0;}
}
