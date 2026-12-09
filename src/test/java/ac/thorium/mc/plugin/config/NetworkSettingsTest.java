package ac.thorium.mc.plugin.config;

import ac.thorium.mc.proto.NetworkConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NetworkSettingsTest {

    @Test
    void tempbanFallsBackToBanMessagePlusExpiry() {
        NetworkSettings s = new NetworkSettings();
        s.apply(NetworkConfig.newBuilder().setBanMessage("&cBanned").setStoreChat(true).build());
        assertTrue(s.storeChat());
        assertEquals("&cBanned\n&7Expires: %expires%", s.tempbanMessage());
        s.apply(NetworkConfig.newBuilder().setBanMessage("&cBanned").setTempbanMessage("T").setMuteMessage("M").setWarnMessage("W").build());
        assertEquals("T", s.tempbanMessage());
        assertEquals("M", s.muteMessage());
        assertEquals("W", s.warnMessage());
    }
}
