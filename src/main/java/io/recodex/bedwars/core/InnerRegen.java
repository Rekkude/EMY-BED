package io.recodex.bedwars.core;

/** One player's concentration, driven by arena ticks. The caller applies each paid pulse once. */
public final class InnerRegen {
    private static final int WARMUP = 60;
    private static final int INTERVAL = 40;
    private static final int COOLDOWN = 160;
    private static final int LIMIT = 5;
    public static final int FOOD_COST = 2;
    public static final double HEALTH_PER_PULSE = 2.0;

    private long nextPulse;
    private long readyAt;
    private int pulses;
    private boolean active;

    public boolean start(long tick, int food, double health, double maximum){
        if(active||tick<readyAt||!canHeal(food,health,maximum))return false;
        active=true;
        pulses=0;
        nextPulse=tick+WARMUP;
        return true;
    }
    public boolean active(){return active;}

    public void cancel(long tick){
        if(!active)return;
        active=false;
        readyAt=tick+COOLDOWN;
    }
    public boolean pulse(long tick,int food,double health,double maximum){
        if(!active)return false;
        if(!canHeal(food,health,maximum)){
            cancel(tick);
            return false;
        }
        if(tick<nextPulse)return false;
        nextPulse=tick+INTERVAL;
        if(++pulses==LIMIT||food-FOOD_COST<FOOD_COST||health+HEALTH_PER_PULSE>=maximum)cancel(tick);
        return true;
    }
    private static boolean canHeal(int food,double health,double maximum){
        return food>=FOOD_COST&&health>0&&health<maximum;
    }
}
