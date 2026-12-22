package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.item.type.ItemTypes;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Builds and sends spawn/metadata/teleport packets for the plugin's virtual entities. */
@UtilityClass
public class PacketFactory {

    /**
     * Client-side entity ids count down from a large offset so they can never
     * collide with real ids, which the server assigns counting up from zero.
     */
    private final AtomicInteger ENTITY_IDS = new AtomicInteger(Integer.MAX_VALUE / 2);

    public int nextEntityId() {
        return ENTITY_IDS.getAndDecrement();
    }

    /** Display entities exist since 1.19.4; older clients may join through ViaVersion. */
    public boolean supportsDisplayEntities(@NotNull Player player) {
        User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
        return user == null || user.getClientVersion().isNewerThanOrEquals(ClientVersion.V_1_19_4);
    }

    /** Spawns a TextDisplay plate (1.19.4+ clients). Returns its entity id. */
    public int spawnPlate(@NotNull Player player,
                          double x, double y, double z,
                          @NotNull Component text,
                          int bgColor, float scale, byte textFlags) {
        int entityId = nextEntityId();

        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(
                entityId, Optional.of(UUID.randomUUID()), EntityTypes.TEXT_DISPLAY,
                new Vector3d(x, y, z),
                0f, 0f, 0f, 0, Optional.empty()
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, spawn);

        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(8, EntityDataTypes.INT, 0));                                       // interpolation delay
        meta.add(new EntityData<>(9, EntityDataTypes.INT, 3));                                       // interpolation duration
        meta.add(new EntityData<>(12, EntityDataTypes.VECTOR3F, new Vector3f(scale, scale, scale))); // scale
        meta.add(new EntityData<>(15, EntityDataTypes.BYTE, (byte) 3));                              // billboard = CENTER
        meta.add(new EntityData<>(17, EntityDataTypes.FLOAT, 1.0f));                                 // view range
        meta.add(new EntityData<>(23, EntityDataTypes.ADV_COMPONENT, text));                         // text
        meta.add(new EntityData<>(25, EntityDataTypes.INT, bgColor));                                // background color
        meta.add(new EntityData<>(27, EntityDataTypes.BYTE, textFlags));                             // shadow / see-through

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, meta));
        return entityId;
    }

    /** Spawns one invisible armor stand hologram line (pre-1.19.4 fallback). */
    public int spawnHologramLine(@NotNull Player player,
                                 double x, double y, double z,
                                 @NotNull Component text) {
        int entityId = nextEntityId();

        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(
                entityId, Optional.of(UUID.randomUUID()), EntityTypes.ARMOR_STAND,
                new Vector3d(x, y, z),
                0f, 0f, 0f, 0, Optional.empty()
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, spawn);

        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(0, EntityDataTypes.BYTE, (byte) 0x20));                          // invisible
        meta.add(new EntityData<>(2, EntityDataTypes.OPTIONAL_ADV_COMPONENT, Optional.of(text)));  // custom name
        meta.add(new EntityData<>(3, EntityDataTypes.BOOLEAN, true));                              // name visible
        meta.add(new EntityData<>(5, EntityDataTypes.BOOLEAN, true));                              // no gravity
        meta.add(new EntityData<>(15, EntityDataTypes.BYTE, (byte) 0x11));                         // small + marker

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, meta));
        return entityId;
    }

    /**
     * Spawns a fake dropped item (enchanted book) with NoGravity — a smooth
     * floating orb for pre-1.19.4 clients. Unlike experience orbs, item entities fully respect
     * NoGravity on the client, so there is no jitter from client-side physics.
     */
    public int spawnFloatingOrb(@NotNull Player player, double x, double y, double z) {
        int entityId = nextEntityId();

        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(
                entityId, Optional.of(UUID.randomUUID()), EntityTypes.ITEM,
                new Vector3d(x, y, z),
                0f, 0f, 0f, 0, Optional.empty()
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, spawn);

        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(5, EntityDataTypes.BOOLEAN, true));             // no gravity
        meta.add(new EntityData<>(8, EntityDataTypes.ITEMSTACK, enchantedBook())); // displayed item

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, meta));
        return entityId;
    }

    /**
     * Spawns an ItemDisplay book (1.19.4+ clients) that stays at the orbit center;
     * the orbit itself is the display's translation, see {@link #moveOrbDisplay}.
     */
    public int spawnOrbDisplay(@NotNull Player player, @NotNull Vector3d center,
                               @NotNull Vector3f offset, @NotNull Quaternion4f rotation,
                               int interpolationTicks) {
        int entityId = nextEntityId();

        WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(
                entityId, Optional.of(UUID.randomUUID()), EntityTypes.ITEM_DISPLAY,
                center,
                0f, 0f, 0f, 0, Optional.empty()
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, spawn);

        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(9, EntityDataTypes.INT, interpolationTicks));     // interpolation duration
        meta.add(new EntityData<>(11, EntityDataTypes.VECTOR3F, offset));           // translation
        meta.add(new EntityData<>(13, EntityDataTypes.QUATERNION, rotation));       // left rotation
        meta.add(new EntityData<>(23, EntityDataTypes.ITEMSTACK, enchantedBook())); // displayed item
        meta.add(new EntityData<>(24, EntityDataTypes.BYTE, (byte) 7));             // display context = GROUND

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, meta));
        return entityId;
    }

    /** Starts a client-side interpolation of the display towards the given offset and rotation. */
    public void moveOrbDisplay(@NotNull Player player, int entityId,
                               @NotNull Vector3f offset, @NotNull Quaternion4f rotation) {
        List<EntityData<?>> meta = new ArrayList<>();
        meta.add(new EntityData<>(8, EntityDataTypes.INT, 0));                // start interpolating now
        meta.add(new EntityData<>(11, EntityDataTypes.VECTOR3F, offset));     // translation
        meta.add(new EntityData<>(13, EntityDataTypes.QUATERNION, rotation)); // left rotation

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, meta));
    }

    private ItemStack enchantedBook() {
        return ItemStack.builder().type(ItemTypes.ENCHANTED_BOOK).amount(1).build();
    }

    public void teleportEntity(@NotNull Player player, int entityId,
                               double x, double y, double z) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityTeleport(entityId, new Vector3d(x, y, z), 0f, 0f, false));
    }

    public void destroyEntities(@NotNull Player player, int... ids) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerDestroyEntities(ids));
    }
}
