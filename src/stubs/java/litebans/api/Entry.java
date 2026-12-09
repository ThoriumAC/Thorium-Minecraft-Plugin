package litebans.api;

public final class Entry {
    public long getId() { return 0; }
    public String getType() { return null; }
    public String getUuid() { return null; }
    public String getReason() { return null; }
    public String getExecutorName() { return null; }
    public String getExecutorUUID() { return null; }
    public String getRemovedByName() { return null; }
    public long getDateStart() { return 0; }
    public long getDateEnd() { return 0; }
    public boolean isPermanent() { return false; }
    public boolean isIpban() { return false; }
    public boolean isActive() { return false; }
}
