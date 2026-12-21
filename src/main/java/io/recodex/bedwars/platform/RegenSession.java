package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.InnerRegen;
import org.bukkit.Location;

final class RegenSession {
    final InnerRegen state=new InnerRegen();
    Location origin;
    boolean sneaking;
}
