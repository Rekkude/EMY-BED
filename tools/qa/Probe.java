package qa;
import io.recodex.bedwars.core.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.lang.reflect.*;
public final class Probe extends JavaPlugin implements Listener {
    private final java.util.Map<String,org.bukkit.permissions.PermissionAttachment> attachments=new java.util.HashMap<>();
    public void onEnable(){getServer().getPluginManager().registerEvents(this,this);}
    @EventHandler(priority=EventPriority.MONITOR) public void interact(PlayerInteractEvent e){if(e.getPlayer().getName().startsWith("FQA"))getLogger().info("INTERACT "+e.getAction()+" block="+e.useInteractedBlock()+" item="+e.useItemInHand()+" cancelled="+e.isCancelled());}
    @EventHandler(priority=EventPriority.MONITOR) public void place(BlockPlaceEvent e){if(e.getPlayer().getName().startsWith("FQA"))getLogger().info("PLACE "+e.getBlock().getLocation()+" cancelled="+e.isCancelled());}
    Object plugin(){return Bukkit.getPluginManager().getPlugin("RECODEX_BedWars");}
    Object arena(Player p)throws Exception{Object x=plugin();Method m=x.getClass().getDeclaredMethod("arena",Player.class);m.setAccessible(true);return m.invoke(x,p);}
    Match match(Player p)throws Exception{Object a=arena(p);Field f=a.getClass().getDeclaredField("match");f.setAccessible(true);return (Match)f.get(a);}
    void tp(Player p,Location l)throws Exception{Object x=plugin();Method m=x.getClass().getDeclaredMethod("teleport",Player.class,Location.class);m.setAccessible(true);m.invoke(x,p,l);}
    void reply(Player p,String s){p.sendMessage("QA_"+s);getLogger().info("QA_"+s);}
    public boolean onCommand(CommandSender sender,Command c,String label,String[] args){
        if(!(sender instanceof ConsoleCommandSender))return true;
        try{
            if(args[0].equals("perm")){
                if(args.length!=4)throw new IllegalArgumentException("perm <player> <permission> <true|false>");
                Player target=Bukkit.getPlayerExact(args[1]);
                if(target==null)throw new IllegalArgumentException("missing player");
                String key=target.getUniqueId()+":"+args[2];
                org.bukkit.permissions.PermissionAttachment old=attachments.remove(key);
                if(old!=null)target.removeAttachment(old);
                attachments.put(key,target.addAttachment(this,args[2],Boolean.parseBoolean(args[3])));
                getLogger().info("QA_PERM "+args[1]+" "+args[2]+"="+args[3]);
                return true;
            }
            if(args[0].equals("inccontrol")){
                Field arenas=plugin().getClass().getDeclaredField("arenas");
                arenas.setAccessible(true);
                Object a=((java.util.Map<?,?>)arenas.get(plugin())).get("breathqa");
                Field wave=a.getClass().getDeclaredField("incursion");
                wave.setAccessible(true);
                wave.set(a,null);
                getLogger().info("QA_INC_CONTROL");
                return true;
            }
            if(args[0].equals("incsample")){
                World world=Bukkit.getWorld("rx_breathqa"), other=Bukkit.getWorld("rx_endgame2");
                long creatures=world.getEntitiesByClass(org.bukkit.entity.Creature.class).size();
                long alien=other.getEntitiesByClass(org.bukkit.entity.Creature.class).size();
                Object server=Bukkit.getServer();
                double mspt=((Number)server.getClass().getMethod("getAverageTickTime").invoke(server)).doubleValue();
                double tps=((double[])server.getClass().getMethod("getTPS").invoke(server))[0];
                String sample=String.format(java.util.Locale.ROOT,"QA_INC_SAMPLE mobs=%d other=%d mspt=%.3f tps=%.3f",
                        creatures,alien,mspt,tps);
                getLogger().info(sample);
                Player target=Bukkit.getPlayerExact(args[1]);
                if(target!=null)target.sendMessage(sample);
                return true;
            }
            if(args[0].equals("loadsample")){
                Object server=Bukkit.getServer();
                double[] tps=(double[])server.getClass().getMethod("getTPS").invoke(server);
                double mspt=((Number)server.getClass().getMethod("getAverageTickTime").invoke(server)).doubleValue();
                java.lang.management.OperatingSystemMXBean os=java.lang.management.ManagementFactory.getOperatingSystemMXBean();
                long cpu=os instanceof com.sun.management.OperatingSystemMXBean?((com.sun.management.OperatingSystemMXBean)os).getProcessCpuTime():-1;
                long gcCount=0,gcMs=0;
                for(java.lang.management.GarbageCollectorMXBean gc:java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()){
                    gcCount+=Math.max(0,gc.getCollectionCount());gcMs+=Math.max(0,gc.getCollectionTime());
                }
                int entities=0,players=0,chunks=0;
                for(World w:Bukkit.getWorlds()){
                    chunks+=w.getLoadedChunks().length;
                    if(w.getName().matches("rx_load[1-8]")){entities+=w.getEntities().size();players+=w.getPlayers().size();}
                }
                long[] times=(long[])server.getClass().getMethod("getTickTimes").invoke(server);
                java.util.Arrays.sort(times);
                int length=times.length;
                double p50=times[(int)Math.ceil(length*.50)-1]/1e6,p95=times[(int)Math.ceil(length*.95)-1]/1e6,p99=times[(int)Math.ceil(length*.99)-1]/1e6;
                Runtime jvm=Runtime.getRuntime();
                int tasks=Bukkit.getScheduler().getPendingTasks().size();
                getLogger().info(String.format(java.util.Locale.ROOT,"QA_LOAD players=%d entities=%d chunks=%d tasks=%d tps1m=%.3f mspt=%.3f tickP50=%.3f tickP95=%.3f tickP99=%.3f heapMiB=%.1f cpuNs=%d gcCount=%d gcMs=%d",
                        players,entities,chunks,tasks,tps[0],mspt,p50,p95,p99,(jvm.totalMemory()-jvm.freeMemory())/1048576.0,cpu,gcCount,gcMs));
                return true;
            }
            if(args[0].equals("recoverycheck")){
                World world=Bukkit.getWorld("rx_recovery");
                if(world==null||args.length<4||args.length>5)throw new IllegalArgumentException("Recovery lab only");
                Block block=world.getBlockAt(Integer.parseInt(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]));
                if(args.length==5){
                    org.bukkit.block.data.BlockData data=block.getBlockData();
                    if(!(data instanceof org.bukkit.block.data.type.Bed)
                            || !((org.bukkit.block.data.type.Bed)data).getPart().name().equals(args[4]))
                        throw new AssertionError("Bed half not restored: "+block.getType());
                }else if(block.getType()!=Material.AIR)throw new AssertionError("Journal block not restored: "+block.getType());
                getLogger().info("QA_CLASSIC_CLEAN");
                return true;
            }
            if(args[0].equals("resetcheck")){
                World w=Bukkit.getWorld("rx_fracture");int glass=0;
                for(int sign:new int[]{-1,1})for(int x=10;x<=19;x++)for(int z=0;z<=1;z++)if(w.getBlockAt(sign*x,120,z).getType()==Material.GLASS)glass++;
                if(glass!=0||w.getBlockAt(46,121,0).getType()!=Material.BEACON||w.getBlockAt(-46,121,0).getType()!=Material.BEACON||w.getBlockAt(23,120,1).getType()!=Material.SEA_LANTERN||w.getBlockAt(-23,120,1).getType()!=Material.SEA_LANTERN)throw new AssertionError("reset marker mismatch");
                getLogger().info("QA_PASS_RESET GEOMETRY");return true;
            }
            Player p=Bukkit.getPlayerExact(args[1]);Match m=match(p);Match.Member member=m.member(p.getUniqueId());int team=member.team,sign=team==0?1:-1;
            switch(args[0]){
                case "preview": PreviewChecks.run(this,p,args);break;
                case "tp":{
                    if(args.length!=5)throw new IllegalArgumentException("tp <player> <x> <y> <z>");
                    tp(p,new Location(p.getWorld(),Double.parseDouble(args[2]),Double.parseDouble(args[3]),Double.parseDouble(args[4])));
                    reply(p,"TP");break;}
                case "strike":{
                    if(args.length!=4)throw new IllegalArgumentException("strike <attacker> <victim> <amount>");
                    Player victim=Bukkit.getPlayerExact(args[2]);
                    if(victim==null||victim.equals(p)||arena(victim)!=arena(p))
                        throw new IllegalArgumentException("Victim missing or in another arena");
                    victim.setNoDamageTicks(0);
                    victim.damage(Double.parseDouble(args[3]),p);
                    reply(p,"STRIKE");break;}
                case "incursion":{
                    if(!p.getWorld().getName().equals("rx_breathqa")||m.mode()!=Match.Mode.BLITZ)
                        throw new IllegalArgumentException("Incursion fixture only");
                    String action=args[2];
                    if("center".equals(action)){
                        tp(p,new Location(p.getWorld(),.5,121,.5));
                        reply(p,"INC_CENTER");
                        break;
                    }
                    if("credits".equals(action)){
                        reply(p,"INC_CREDITS_"+member.credits());
                        break;
                    }
                    java.util.List<org.bukkit.entity.Creature> mobs=new java.util.ArrayList<>(
                            p.getWorld().getEntitiesByClass(org.bukkit.entity.Creature.class));
                    org.bukkit.entity.Creature riftling=null,revenant=null;
                    for(org.bukkit.entity.Creature creature:mobs){
                        if("Riftling".equals(creature.getCustomName()))riftling=creature;
                        if("Revenant".equals(creature.getCustomName()))revenant=creature;
                    }
                    if(riftling==null||revenant==null)throw new AssertionError("Expected Riftling and Revenant");
                    switch(action){
                        case "hit":
                            p.setNoDamageTicks(0);
                            revenant.attack(p);
                            if(p.hasPotionEffect(org.bukkit.potion.PotionEffectType.WITHER))
                                throw new AssertionError("Native wither applied");
                            break;
                        case "guard":{
                            Player foreign=Bukkit.getPlayerExact(args[3]);
                            Player base=Bukkit.getPlayerExact(args[4]);
                            for(Player victim:new Player[]{p,foreign,base}){
                                EntityDamageByEntityEvent hit=new EntityDamageByEntityEvent(riftling,victim,
                                        EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                                        org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK)
                                                .withCausingEntity(riftling).withDirectEntity(riftling).build(),2);
                                Bukkit.getPluginManager().callEvent(hit);
                                if(!hit.isCancelled())throw new AssertionError("Protected victim was hit");
                            }
                            Block block=p.getLocation().getBlock();
                            EntityChangeBlockEvent edit=new EntityChangeBlockEvent(riftling,block,
                                    Bukkit.createBlockData(Material.INFESTED_STONE));
                            Bukkit.getPluginManager().callEvent(edit);
                            if(!edit.isCancelled())throw new AssertionError("Riftling can edit blocks");
                            reply(p,"INC_GUARDED");
                            break;}
                        case "kill":
                            for(org.bukkit.entity.Creature mob:mobs){
                                mob.setNoDamageTicks(0);
                                mob.damage(100,p);
                            }
                            reply(p,"INC_KILLED");
                            break;
                        default: throw new IllegalArgumentException("Unknown Incursion action");
                    }
                    break;}
                case "shop":{
                    if(!java.util.Arrays.asList("rx_endgame2","rx_breathqa").contains(p.getWorld().getName())
                            ||m.state()!=Match.State.LIVE)throw new IllegalArgumentException("SmartShop fixture only");
                    PlayerInventory inv=p.getInventory();
                    String action=args[2];
                    if("spam".equals(action)||"double".equals(action)){
                        InventoryView view=p.getOpenInventory();
                        if(view.getTopInventory().getHolder()==null||view.getTopInventory().getSize()!=54)
                            throw new IllegalStateException("Open the SmartShop first");
                        for(int i=0;i<("spam".equals(action)?5:1);i++){
                            ClickType click="spam".equals(action)?ClickType.LEFT:ClickType.DOUBLE_CLICK;
                            InventoryClickEvent event=new InventoryClickEvent(view,InventoryType.SlotType.CONTAINER,10,
                                    click,click==ClickType.LEFT?InventoryAction.PICKUP_ALL:InventoryAction.COLLECT_TO_CURSOR);
                            Bukkit.getPluginManager().callEvent(event);
                            if(!event.isCancelled())throw new AssertionError("Uncancelled shop click");
                        }
                    }else if("indicators".equals(action)){
                        java.util.List<String> lore=p.getOpenInventory().getTopInventory().getItem(10).getItemMeta().getLore();
                        if(!lore.get(0).contains("Suficiente")
                                ||!lore.get(1).contains("bulk".equals(args[3])?"Suficiente":"Insuficiente"))
                            throw new AssertionError("SmartShop resource indicator mismatch: "+lore);
                    }else if("credits".equals(action)){
                        reply(p,"SHOP_CREDITS_"+member.credits());
                        break;
                    }else{
                        inv.clear();
                        Object a=arena(p);
                        Field spawn=a.getClass().getDeclaredField("spawn");
                        spawn.setAccessible(true);
                        Location loc=((Location[])spawn.get(a))[team];
                        Location site=loc.clone().add(loc.getX()>0?-7:7,0,0);
                        if(p.getLocation().distanceSquared(site)>.01)tp(p,site);
                        if("full".equals(action)||"merge".equals(action)||"exact".equals(action)){
                            for(int slot=0;slot<36;slot++)inv.setItem(slot,new ItemStack(Material.COBBLESTONE,64));
                            inv.setItem(0,new ItemStack(Material.IRON_INGOT,"exact".equals(action)?4:5));
                            if("merge".equals(action))inv.setItem(1,new ItemStack(Material.WHITE_WOOL,32));
                        }else if("funded".equals(action)){
                            inv.setItem(0,new ItemStack(Material.IRON_INGOT,24));
                        }
                    }
                    reply(p,"SHOP_"+action.toUpperCase(java.util.Locale.ROOT));
                    break;}
                case "breath":{
                    if(!p.getWorld().getName().equals("rx_breathqa")||m.mode()!=Match.Mode.BLITZ)
                        throw new IllegalArgumentException("Last Breath fixture only");
                    Player other=Bukkit.getPlayerExact(args[3]);
                    switch(args[2]){
                        case "bed":{
                            Object a=arena(p);
                            Field anchors=a.getClass().getDeclaredField("anchor");
                            anchors.setAccessible(true);
                            Location bed=((Location[])anchors.get(a))[m.member(other.getUniqueId()).team];
                            Bukkit.getPluginManager().callEvent(new BlockBreakEvent(bed.getBlock(),p));
                            if(!bed.getBlock().isEmpty())throw new AssertionError("Bed not removed");
                            reply(p,"BREATH_BED");
                            break;}
                        case "legacyshift":{
                            Object plugin=plugin();
                            Field modern=plugin.getClass().getDeclaredField("modernRegenInput");
                            modern.setAccessible(true);
                            modern.setBoolean(plugin,false);
                            boolean sneak=Boolean.parseBoolean(args[4]);
                            Bukkit.getPluginManager().callEvent(new PlayerToggleSneakEvent(p,sneak));
                            p.setSneaking(sneak);
                            reply(p,"LEGACY_SHIFT_"+sneak);
                            break;}
                        case "prime":{
                            p.setFoodLevel(20);
                            p.setHealth(4.0);
                            EntityRegainHealthEvent vanilla=new EntityRegainHealthEvent(p,2,EntityRegainHealthEvent.RegainReason.SATIATED);
                            Bukkit.getPluginManager().callEvent(vanilla);
                            if(!vanilla.isCancelled())throw new AssertionError("Vanilla regeneration still enabled");
                            reply(p,"REGEN_PRIMED");
                            break;}
                        case "guard":{
                            EntityDamageByEntityEvent attack=new EntityDamageByEntityEvent(p,other,EntityDamageEvent.DamageCause.ENTITY_ATTACK,
                                    org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.PLAYER_ATTACK).withCausingEntity(p).withDirectEntity(p).build(),2);
                            Block target=p.getLocation().getBlock().getRelative(BlockFace.EAST);
                            BlockState previous=target.getState();
                            if(previous.getType()!=Material.AIR)throw new AssertionError("Fixture needs an empty bridge position");
                            target.setType(Material.WHITE_WOOL,false);
                            BlockPlaceEvent place=new BlockPlaceEvent(target,previous,target.getRelative(BlockFace.DOWN),
                                    new ItemStack(Material.WHITE_WOOL),p,true,EquipmentSlot.HAND);
                            PlayerDropItemEvent drop=new PlayerDropItemEvent(p,p.getWorld().dropItemNaturally(p.getLocation(),new ItemStack(Material.STICK)));
                            try{
                                Bukkit.getPluginManager().callEvent(attack);
                                Bukkit.getPluginManager().callEvent(place);
                                Bukkit.getPluginManager().callEvent(drop);
                                if(!attack.isCancelled()||!place.isCancelled()||!drop.isCancelled())throw new AssertionError("Downed action escaped");
                            }finally{previous.update(true,false);drop.getItemDrop().remove();}
                            reply(p,"BREATH_GUARDED");
                            break;}
                        case "lethal": p.damage(100.0,other);break;
                        case "hit": p.damage(1.0,other);break;
                        case "near":{
                            Location loc=other.getLocation();
                            tp(p,loc.clone().add(1,0,0));
                            reply(p,"BREATH_NEAR");
                            break;}
                        default: throw new IllegalArgumentException("Unknown Last Breath action");
                    }
                    break;}
                case "endgamecenter":{
                    if(!java.util.Arrays.asList("rx_recovery","rx_endgame2").contains(p.getWorld().getName())
                            ||m.state()!=Match.State.LIVE)throw new IllegalArgumentException("Endgame fixture only");
                    Object a=arena(p);
                    Field relay=a.getClass().getDeclaredField("relay");
                    relay.setAccessible(true);
                    tp(p,(Location)relay.get(a));
                    reply(p,"CENTER");
                    break;}
                case "endgameclock":{
                    if(!p.getWorld().getName().equals("rx_recovery")||m.mode()!=Match.Mode.CLASSIC
                            ||m.state()!=Match.State.LIVE)throw new IllegalArgumentException("Classic recovery fixture only");
                    int second=Integer.parseInt(args[2]);
                    if(second<m.seconds()||second>=m.duration())throw new IllegalArgumentException("Invalid clock advance");
                    Field clock=Match.class.getDeclaredField("seconds");
                    clock.setAccessible(true);
                    clock.setInt(m,second);
                    break;}
                case "currency":{
                    if(!p.getWorld().getName().equals("rx_currency"))throw new IllegalArgumentException("Currency lab only");
                    java.util.Set<Material> drops=new java.util.HashSet<>();
                    for(org.bukkit.entity.Item item:p.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class))drops.add(item.getItemStack().getType());
                    reply(p,"DROPS_"+drops);
                    break;}
                case "recoveryfoot":{
                    if(!p.getWorld().getName().equals("rx_recovery"))throw new IllegalArgumentException("Recovery lab only");
                    Block foot=p.getWorld().getBlockAt(-20,121,42);
                    if(!(foot.getBlockData() instanceof org.bukkit.block.data.type.Bed)
                            || ((org.bukkit.block.data.type.Bed)foot.getBlockData()).getPart()!=org.bukkit.block.data.type.Bed.Part.FOOT)
                        throw new AssertionError("Recovery fixture requires a bed foot");
                    Bukkit.getPluginManager().callEvent(new BlockBreakEvent(foot,p));
                    reply(p,"FOOT_EVENT_SENT");
                    break;}
                case "bedspot":{
                    if(!java.util.Arrays.asList("rx_realbeds","rx_recovery").contains(p.getWorld().getName()))throw new IllegalArgumentException("Classic lab only");
                    tp(p,new Location(p.getWorld(),Double.parseDouble(args[2]),121,Double.parseDouble(args[3])));
                    reply(p,"BEDSPOT");break;}
                case "spot":{
                    int socket=Integer.parseInt(args[2]);Location loc=socket==0?new Location(p.getWorld(),sign*43+.5,121,.5):new Location(p.getWorld(),sign*23+.5,120,-.5);tp(p,loc);reply(p,"SPOT_"+socket);break;}
                case "touch":{
                    int socket=Integer.parseInt(args[2]);p.getInventory().setHeldItemSlot(0);p.setSneaking(true);
                    Block b=socket==0?p.getWorld().getBlockAt(sign*46,121,0):p.getWorld().getBlockAt(sign*23,120,1);
                    Bukkit.getPluginManager().callEvent(new PlayerInteractEvent(p,Action.RIGHT_CLICK_BLOCK,p.getInventory().getItemInMainHand(),b,BlockFace.UP,EquipmentSlot.HAND));
                    p.setSneaking(false);LivingCore core=m.fracture().core(team);reply(p,"TOUCH_"+core.state().name());break;}
                case "phase":reply(p,"PHASE_"+m.fracture().phase());break;
                case "state":{
                    if(m.fracture()!=null){LivingCore core=m.fracture().core(team);reply(p,"STATE_"+core.state()+"_"+core.socket());}
                    else reply(p,"STATE_"+m.state()+"_"+m.seconds());
                    break;}
                case "place":{
                    Location l=new Location(p.getWorld(),sign*42,121,2);Block b=l.getBlock(),against=l.clone().add(0,-1,0).getBlock();BlockState old=b.getState();
                    b.setType(Material.WHITE_WOOL,false);BlockPlaceEvent e=new BlockPlaceEvent(b,old,against,new ItemStack(Material.WHITE_WOOL),p,true,EquipmentSlot.HAND);
                    Bukkit.getPluginManager().callEvent(e);if(e.isCancelled())old.update(true,false);reply(p,"PLACE_"+(!e.isCancelled()&&b.getType()==Material.WHITE_WOOL?"PASS":"FAIL"));break;}
                case "geometry":{
                    int glass=0;for(int side:new int[]{-1,1})for(int x=10;x<=19;x++)for(int z=0;z<=1;z++)if(p.getWorld().getBlockAt(side*x,120,z).getType()==Material.GLASS)glass++;
                    reply(p,"GLASS_"+glass);break;}
            }
        }catch(Throwable e){getLogger().severe("QA_FAIL "+e);e.printStackTrace();}
        return true;
    }
}
