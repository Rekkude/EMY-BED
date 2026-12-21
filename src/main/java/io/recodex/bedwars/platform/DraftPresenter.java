package io.recodex.bedwars.platform;
import io.recodex.bedwars.core.PowerDraft;
import java.util.UUID;
import java.util.function.IntConsumer;
import org.bukkit.entity.Player;

/** UI transport independent of game rules. Selection callbacks only carry an index. */
interface DraftPresenter {
    boolean show(Player player,PowerDraft.Offer offer,IntConsumer selected);
}
