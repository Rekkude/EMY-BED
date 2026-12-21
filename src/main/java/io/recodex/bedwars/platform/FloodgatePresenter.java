package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.PowerDraft;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Optional native form integration without a bundled API. Java GUI remains fallback. */
final class FloodgatePresenter implements DraftPresenter {
    private final Plugin owner;
    private boolean warned;
    FloodgatePresenter(Plugin owner){this.owner=owner;}
    private static Object call(Object obj,String name,Object...args)throws ReflectiveOperationException{
        outer:for(Method m:obj.getClass().getMethods()){
            if(!m.getName().equals(name)||m.getParameterCount()!=args.length)continue;
            Class<?>[] types=m.getParameterTypes();for(int i=0;i<args.length;i++)if(args[i]!=null&&!types[i].isAssignableFrom(args[i].getClass()))continue outer;
            if(!Modifier.isPublic(m.getDeclaringClass().getModifiers()))m.setAccessible(true);
            return m.invoke(obj,args);
        }
        throw new NoSuchMethodException(name);
    }
    @Override public boolean show(Player player,PowerDraft.Offer offer,IntConsumer selected){
        if(!Bukkit.getPluginManager().isPluginEnabled("floodgate"))return false;
        try{
            ClassLoader loader=Bukkit.getPluginManager().getPlugin("floodgate").getClass().getClassLoader();
            Class<?> apiClass=Class.forName("org.geysermc.floodgate.api.FloodgateApi",true,loader);
            Object api=apiClass.getMethod("getInstance").invoke(null);UUID id=player.getUniqueId();
            if(!Boolean.TRUE.equals(call(api,"isFloodgatePlayer",id)))return false;
            Class<?> form=Class.forName("org.geysermc.cumulus.form.SimpleForm",true,loader);
            Object builder=form.getMethod("builder").invoke(null);
            call(builder,"title","FRACTURE · Poder");
            call(builder,"content","Elige una carta. Reemplaza la anterior; el plazo sigue corriendo.");
            for(PowerDraft.Card c:offer.choices)call(builder,"button",c.title+"\n"+c.description);
            Consumer<Object> callback=response->{
                try{
                    Object value=call(response,"clickedButtonId");int index=((Number)value).intValue();
                    // Floodgate callback may arrive on a network thread. Only schedule pure index.
                    Bukkit.getScheduler().runTask(owner,()->selected.accept(index));
                }catch(Exception ignored){}
            };
            call(builder,"validResultHandler",callback);
            Object built=call(builder,"build");
            Object result=call(api,"sendForm",id,built);
            return !(result instanceof Boolean)||Boolean.TRUE.equals(result);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            if(!warned){warned=true;owner.getLogger().warning("Formulario Floodgate no disponible; se usara GUI/seleccion por comando: "+e.getClass().getSimpleName());}
            return false;
        }
    }
}
