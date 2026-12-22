package io.recodex.bedwars.core;

/** One bounded wave per match, using the same seconds and collapse boundary as the match. */
public final class Incursion {
    public enum Phase { WAITING, WARNING, ACTIVE, RETREAT, FINISHED }
    private static final int WARNING_SECONDS=5;
    private static final int RETREAT_SECONDS=3;
    private final int startsAt, activeSeconds;
    private Phase phase=Phase.WAITING;
    private int deadline;
    private int remainingRewards;

    public Incursion(int startsAt,int activeSeconds,int rewardBudget){
        if(startsAt<1||startsAt>240||activeSeconds<5||activeSeconds>60||rewardBudget<0||rewardBudget>64)
            throw new IllegalArgumentException("Invalid incursion limits");
        this.startsAt=startsAt;
        this.activeSeconds=activeSeconds;
        this.remainingRewards=rewardBudget;
    }
    public Phase phase(){return phase;}
    public void tick(int second,int collapse,boolean live){
        if(phase==Phase.FINISHED)return;
        if(!live||second>=collapse){finish();return;}
        if(phase==Phase.WAITING&&second>=startsAt){
            if(collapse-second<=WARNING_SECONDS+activeSeconds+RETREAT_SECONDS){finish();return;}
            phase=Phase.WARNING;
            deadline=second+WARNING_SECONDS;
        }else if(phase==Phase.WARNING&&second>=deadline){
            if(collapse-second<=activeSeconds+RETREAT_SECONDS){finish();return;}
            phase=Phase.ACTIVE;
            deadline=second+activeSeconds;
        }else if(phase==Phase.ACTIVE&&second>=deadline){
            phase=Phase.RETREAT;
            deadline=second+RETREAT_SECONDS;
        }else if(phase==Phase.RETREAT&&second>=deadline){
            finish();
        }
    }
    public int reward(int requested){
        if(phase!=Phase.ACTIVE||requested<=0)return 0;
        int granted=Math.min(remainingRewards,requested);
        remainingRewards-=granted;
        return granted;
    }
    public void finish(){phase=Phase.FINISHED;}
}
