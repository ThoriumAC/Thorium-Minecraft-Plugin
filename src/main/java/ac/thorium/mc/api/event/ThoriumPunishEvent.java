package ac.thorium.mc.api.event;

import ac.thorium.mc.api.ThoriumApi;
import org.bukkit.Bukkit;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class ThoriumPunishEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID player;
    private final String playerName;
    private final ThoriumApi.Action action;
    private final String reason;
    private final String issuer;
    private final long expiresAtMs;
    private final boolean automatic;
    private boolean cancelled;

    public ThoriumPunishEvent(UUID player, String playerName, ThoriumApi.Action action, String reason, String issuer, long expiresAtMs, boolean automatic) {
        super(!Bukkit.isPrimaryThread());
        this.player = player; this.playerName = playerName; this.action = action; this.reason = reason; this.issuer = issuer;
        this.expiresAtMs = expiresAtMs; this.automatic = automatic;
    }

    public UUID getPlayerUuid() { return player; }
    public String getPlayerName() { return playerName; }
    public ThoriumApi.Action getAction() { return action; }
    public String getReason() { return reason; }
    public String getIssuer() { return issuer; }
    public long getExpiresAtMs() { return expiresAtMs; }
    public boolean isAutomatic() { return automatic; }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
