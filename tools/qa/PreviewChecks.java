package qa;

import java.lang.reflect.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.*;
import io.recodex.bedwars.core.Match;
import io.recodex.bedwars.platform.defense.SmartDefense;
import io.recodex.bedwars.platform.studio.Vec3i;

/** Isolated server assertions. Console fixtures are explicitly synthetic, not human PvP. */
final class PreviewChecks {
    static Object field(Object object,String name)throws Exception{
        Field field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);
    }
    static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);}
    static int count(Player p,Material material){int n=0;for(int i=0;i<36;i++){ItemStack s=p.getInventory().getItem(i);if(s!=null&&s.getType()==material)n+=s.getAmount();}return n;}
    static void run(Probe probe,Player p,String[] args)throws Exception{
        Object arena=probe.arena(p);Match match=probe.match(p);
        check(p.getWorld().getName().equals("rx_endgame2")&&match.state()==Match.State.LIVE,"Preview fixture only");
        int team=match.member(p.getUniqueId()).team;
        Location[] anchors=(Location[])field(arena,"anchor");
        if(args[2].equals("fund")){
            p.getInventory().clear();
            p.getInventory().setItem(0,new ItemStack(Material.IRON_INGOT,64));
            p.getInventory().setItem(1,new ItemStack(Material.GOLD_INGOT,64));
            p.getInventory().setItem(2,new ItemStack(Material.EMERALD,64));
            p.getInventory().setItem(3,new ItemStack(Material.DIAMOND,64));
            Location spawn=((Location[])field(arena,"spawn"))[team];
            Location site=spawn.clone().add(spawn.getX()>0?-6:6,0,0);
            if(p.getLocation().distanceSquared(site)>.01)probe.tp(p,site);
        }else if(args[2].equals("invalid")){
            org.bukkit.plugin.java.JavaPlugin plugin=(org.bukkit.plugin.java.JavaPlugin)probe.plugin();
            plugin.getConfig().set("shop.wood.cost",0);plugin.getConfig().set("shop.bow.amount",0);
        }else if(args[2].equals("valid")){
            org.bukkit.plugin.java.JavaPlugin plugin=(org.bukkit.plugin.java.JavaPlugin)probe.plugin();
            plugin.getConfig().set("shop.wood.cost",4);plugin.getConfig().set("shop.bow.amount",1);
        }else if(args[2].equals("rollback")){
            final ItemStack[] cells=new ItemStack[36];cells[0]=new ItemStack(Material.IRON_INGOT,4);
            final boolean[] failed={false};
            PlayerInventory inventory=(PlayerInventory)Proxy.newProxyInstance(PlayerInventory.class.getClassLoader(),new Class<?>[]{PlayerInventory.class},(proxy,method,values)->{
                if(method.getName().equals("getItem"))return cells[(Integer)values[0]];
                if(method.getName().equals("getMaxStackSize"))return 64;
                if(method.getName().equals("setItem")){
                    cells[(Integer)values[0]]=(ItemStack)values[1];
                    if(!failed[0]){failed[0]=true;throw new IllegalStateException("Injected inventory write failure");}
                    return null;
                }
                throw new UnsupportedOperationException(method.getName());
            });
            ClassLoader loader=probe.plugin().getClass().getClassLoader();
            Class<?> purchase=loader.loadClass("io.recodex.bedwars.platform.ShopPurchase");
            Class<?> price=loader.loadClass("io.recodex.bedwars.platform.ClassicEconomy$Price");
            Field wool=price.getDeclaredField("WOOL");wool.setAccessible(true);
            Method buy=purchase.getDeclaredMethod("buy",PlayerInventory.class,Match.class,java.util.UUID.class,ItemStack.class,int.class,int.class,price);buy.setAccessible(true);
            boolean propagated=false;
            try{buy.invoke(null,inventory,match,p.getUniqueId(),new ItemStack(Material.WHITE_WOOL,32),1,6,wool.get(null));}
            catch(InvocationTargetException expected){propagated=expected.getCause() instanceof IllegalStateException;}
            check(propagated&&failed[0],"Injected failure reached transaction");
            check(cells[0]!=null&&cells[0].getType()==Material.IRON_INGOT&&cells[0].getAmount()==4,"Inventory rollback preserves currency");
            for(int i=1;i<36;i++)check(cells[i]==null,"No phantom product");
        }else if(args[2].equals("context")){
            p.closeInventory();p.getInventory().clear();
            probe.tp(p,anchors[team].clone().add(.5,0,3.5));p.setSneaking(true);
            PlayerInteractEvent click=new PlayerInteractEvent(p,Action.RIGHT_CLICK_BLOCK,null,anchors[team].getBlock(),BlockFace.UP,EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(click);p.setSneaking(false);
            check(p.getOpenInventory().getTopInventory().getSize()==9,"Contextual defense opens");
        }else if(args[2].equals("defense")){
            p.closeInventory();p.getInventory().clear();
            Material material=Material.valueOf(args[3]);SmartDefense.Facing facing=SmartDefense.Facing.valueOf(args[4]);
            Location originalAnchor=anchors[team];Object beds=field(arena,"beds");Object originalBed=Array.get(beds,team);
            Block foot=originalAnchor.clone().add(0,0,4).getBlock();
            List<BlockState> original=new ArrayList<>();
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<=1;y++){
                Block block=foot.getRelative(x,y,z);original.add(block.getState());check(block.isEmpty(),"Temporary fixture must be empty");
            }
            Set<?> placed=(Set<?>)field(arena,"placed");Set<Object> prior=new HashSet<>(placed);
            try{
                foot.setBlockData(Bukkit.createBlockData("minecraft:red_bed[facing="+args[4].toLowerCase(Locale.ROOT)+",part=foot]"),false);
                foot.getRelative(facing.dx,0,facing.dz).setBlockData(Bukkit.createBlockData("minecraft:red_bed[facing="+args[4].toLowerCase(Locale.ROOT)+",part=head]"),false);
                Method detect=originalBed.getClass().getDeclaredMethod("detect",Block.class);detect.setAccessible(true);
                Object temporary=detect.invoke(null,foot);check(temporary!=null,"Real bed orientation detected");
                Array.set(beds,team,temporary);anchors[team]=foot.getLocation();
                probe.tp(p,foot.getLocation().add(.5,0,3.5));
                List<Vec3i> shell=SmartDefense.classicShell(new Vec3i(foot.getX(),foot.getY(),foot.getZ()),facing);
                Block manual=p.getWorld().getBlockAt(shell.get(0).x,shell.get(0).y,shell.get(0).z);
                BlockState empty=manual.getState();manual.setType(material,false);
                BlockPlaceEvent place=new BlockPlaceEvent(manual,empty,manual.getRelative(0,-1,0),new ItemStack(material),p,true,EquipmentSlot.HAND);
                Bukkit.getPluginManager().callEvent(place);check(!place.isCancelled(),"Manual defense material accepted");
                p.getInventory().setItem(0,new ItemStack(material,12));
                Method build=probe.plugin().getClass().getDeclaredMethod("autoDefend",Player.class,arena.getClass(),Material.class);build.setAccessible(true);
                build.invoke(probe.plugin(),p,arena,material);
                check(count(p,material)==5,"Exactly seven missing blocks charged");
                for(Vec3i v:shell)check(p.getWorld().getBlockAt(v.x,v.y,v.z).getType()==material,"Full shell in "+facing);
                build.invoke(probe.plugin(),p,arena,material);check(count(p,material)==5,"Duplicate build charges nothing");
                Bukkit.getPluginManager().callEvent(new BlockBreakEvent(manual,p));check(manual.isEmpty(),"Purchased block can be broken");
                Map<Integer,Long> attacks=(Map<Integer,Long>)field(arena,"lastDefenseAttack");
                attacks.put(team,((Number)field(probe.plugin(),"ticks")).longValue());
                build.invoke(probe.plugin(),p,arena,material);check(manual.isEmpty()&&count(p,material)==5,"Pressure blocks repair without payment");
                attacks.remove(team);
                // An occupied cell must not trap the player and must refund its material.
                probe.tp(p,manual.getLocation().add(.5,0,.5));
                build.invoke(probe.plugin(),p,arena,material);check(manual.isEmpty()&&count(p,material)==5,"Occupied cell refunded");
                probe.tp(p,foot.getLocation().add(.5,0,3.5));
                build.invoke(probe.plugin(),p,arena,material);check(manual.getType()==material&&count(p,material)==4,"Repair costs one block");
            }finally{
                Array.set(beds,team,originalBed);anchors[team]=originalAnchor;
                for(BlockState state:original)state.update(true,false);
                placed.retainAll(prior);
            }
        }else if(args[2].equals("bow")){
            Player target=Bukkit.getPlayerExact(args[3]);
            probe.tp(p,new Location(p.getWorld(),.5,121,3.5));
            probe.tp(target,new Location(p.getWorld(),.5,121,-3.5));
            p.closeInventory();p.getInventory().clear();p.getInventory().setHeldItemSlot(0);
            p.getInventory().setItem(0,new ItemStack(Material.BOW));p.getInventory().setItem(1,new ItemStack(Material.ARROW,8));
            target.setHealth(20);target.setNoDamageTicks(0);
        }else if(args[2].equals("cleanup")){
            Map<?,?> projectiles=(Map<?,?>)field(arena,"projectiles");
            check(projectiles.isEmpty(),"Projectile registry cleared after hit");
        }else throw new IllegalArgumentException("Unknown preview check");
        probe.reply(p,"PREVIEW_"+args[2].toUpperCase(Locale.ROOT));
    }
}
