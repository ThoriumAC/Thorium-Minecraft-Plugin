package ac.thorium.mc.api.event;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class ThoriumChatLogEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private String message;
    private final boolean mutedByThorium;
    private final boolean cancelledByOther;
    private boolean cancelled;

    public ThoriumChatLogEvent(Player player, String message, boolean mutedByThorium, boolean cancelledByOther) {
        super(!Bukkit.isPrimaryThread());
        this.player = player; this.message = message; this.mutedByThorium = mutedByThorium; this.cancelledByOther = cancelledByOther;
    }

    public Player getPlayer() { return player; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message == null ? "" : message; }
    public boolean isMutedByThorium() { return mutedByThorium; }
    public boolean isCancelledByOther() { return cancelledByOther; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
