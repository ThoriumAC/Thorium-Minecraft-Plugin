package ac.thorium.mc.plugin.capture;

import ac.thorium.mc.proto.Outbound;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OutboundImpulseTest {
    @Test
    void impulseCarriesIdAndDelta() {
        Outbound o = OutboundCapture.impulse(7, 0.5, -1.25, 3).build();
        assertEquals(Outbound.KindCase.ENTITY_IMPULSE, o.getKindCase());
        assertEquals(7, o.getEntityImpulse().getId());
        assertEquals(0.5, o.getEntityImpulse().getDelta().getX());
        assertEquals(-1.25, o.getEntityImpulse().getDelta().getY());
        assertEquals(3, o.getEntityImpulse().getDelta().getZ());
    }

    @Test
    void impulsePacketIsCaptured() {
        assertTrue(OutboundCapture.HANDLED.contains(PacketType.Play.Server.ADD_ENTITY_MOTION));
    }

    @Test
    void spinAttackPoseIsRiptide() {
        assertTrue(pose(EntityPose.SPIN_ATTACK).getRiptiding());
        assertFalse(pose(EntityPose.CROAKING).getRiptiding());
    }

    private static ac.thorium.mc.proto.EntityMetadata pose(EntityPose p) {
        List<EntityData<?>> d = Collections.<EntityData<?>>singletonList(new EntityData<>(6, null, p));
        return MetadataDecoder.decode(1, d).build();
    }
}
