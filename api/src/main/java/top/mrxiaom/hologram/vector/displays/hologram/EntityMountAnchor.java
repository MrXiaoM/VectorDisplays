package top.mrxiaom.hologram.vector.displays.hologram;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import me.tofaa.entitylib.meta.EntityMeta;
import me.tofaa.entitylib.meta.other.InteractionMeta;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * 基于交互实体实现的锚点实体
 * 通常用于设置负高度，将乘客原点降到玩家眼部
 */
@ApiStatus.Internal
public final class EntityMountAnchor extends AbstractEntity<EntityMountAnchor> {
    private final InteractionMeta meta;
    private final Player player;
    private final EyeHeightFilter eyeHeight = new EyeHeightFilter();
    private float passengerOffset;

    public EntityMountAnchor(@NotNull DisplayRoot root) {
        super(RenderMode.VIEWER_LIST);
        this.player = root.getPlayer();
        this.meta = (InteractionMeta) EntityMeta.createMeta(entityID, EntityTypes.INTERACTION);
        setDisplayRoot(root);
        passengerOffset = eyeHeight.reset((float) player.getEyeHeight(), (float) player.getHeight());
        addViewer(player);
    }

    @Override
    protected EntityType getEntityType() {
        return EntityTypes.INTERACTION;
    }

    public void refreshPassengerOffset() {
        boolean dead = isDead();
        float eye = (float) player.getEyeHeight();
        float seat = (float) player.getHeight();
        float offset = dead ? eyeHeight.reset(eye, seat) : eyeHeight.tick(eye, seat, player.getPing());
        if (Float.compare(passengerOffset, offset) == 0) return;
        passengerOffset = offset;
        if (!dead) update();
    }

    @ApiStatus.Internal
    public static final class EyeHeightFilter {
        private static final int QUIET_TICKS = 4;
        private static final float MAX_RAISE = .075f, MAX_LOWER = .095f;
        private float target;
        private float nextEyeHeight;
        private int leadTicks;
        private int age;
        private boolean rapidChange;
        private boolean initialized;

        public float reset(float eye, float seat) {
            float offset = checkedOffset(eye, seat);
            target = nextEyeHeight = eye;
            leadTicks = 0;
            age = QUIET_TICKS;
            rapidChange = false;
            initialized = true;
            return offset;
        }

        public float tick(float eye, float seat, int ping) {
            if (!initialized) return reset(eye, seat);
            float stable = checkedOffset(eye, seat);
            if (eye != target) {
                rapidChange = age < QUIET_TICKS;
                age = 0;
                target = eye;
                leadTicks = (int) Math.min(8L, (Math.max(0, ping) + 25L) / 50L);
            }
            if (age < QUIET_TICKS) age++;
            if (Math.abs(nextEyeHeight - target) < 1f / 1024f) nextEyeHeight = target;
            float nudge = rapidChange ? 0 : Math.max(-MAX_LOWER, Math.min(MAX_RAISE,
                    Math.scalb(nextEyeHeight - target, -leadTicks)));
            nextEyeHeight += (target - nextEyeHeight) * .5f;
            return stable + nudge;
        }

        private static float checkedOffset(float eye, float seat) {
            float offset = eye - seat;
            if (!Float.isFinite(offset)) {
                throw new IllegalArgumentException("玩家眼部骑乘偏移必须是有限值");
            }
            return offset;
        }
    }

    @Override
    public @Nullable PacketWrapper<?> buildSpawnPacket() {
        if (location == null) return null;
        Location position = player.getLocation();
        return new WrapperPlayServerSpawnEntity(entityID, Optional.of(UUID.randomUUID()), EntityTypes.INTERACTION,
                new Vector3d(position.getX(), position.getY() + player.getHeight(), position.getZ()),
                0, 0, 0, 0, Optional.empty());
    }

    @Override
    protected @NotNull InteractionMeta createMeta() {
        applyCommonMeta(meta);
        meta.setInvisible(true);
        meta.setHasNoGravity(true);
        meta.setWidth(0);
        meta.setHeight(passengerOffset);
        meta.setResponsive(false);
        return meta;
    }
}
