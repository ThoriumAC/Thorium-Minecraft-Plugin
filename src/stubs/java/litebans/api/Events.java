package litebans.api;

public final class Events {
    public static Events get() { throw new UnsupportedOperationException("stub"); }
    public void register(Listener listener) { throw new UnsupportedOperationException("stub"); }
    public void unregister(Listener listener) { throw new UnsupportedOperationException("stub"); }

    public abstract static class Listener {
        public void entryAdded(Entry entry) {}
        public void entryRemoved(Entry entry) {}
        public void broadcastSent(String message, String type) {}
    }
}
