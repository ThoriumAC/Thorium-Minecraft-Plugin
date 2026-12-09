package ac.thorium.mc.plugin.integration;

public interface ModerationBridge {
    String name();

    boolean importsKicks();

    void start(BridgeContext ctx) throws Exception;

    void stop();
}
