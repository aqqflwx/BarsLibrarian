package org.aqqflwx.packetlibrarian.npc;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.entity.villager.VillagerData;
import com.github.retrooper.packetevents.protocol.entity.villager.profession.VillagerProfessions;
import com.github.retrooper.packetevents.protocol.entity.villager.type.VillagerTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Client-side librarian villager. No real entity ever exists on the server —
 * spawning, equipment and head rotation are all done with packets.
 */
@Getter
public class LibrarianNpc {

    private final int id;
    private final int entityId;
    private final UUID uuid;
    private final Location location;

    public LibrarianNpc(int id, @NotNull Location location) {
        this.id = id;
        this.location = location.clone();
        this.entityId = PacketFactory.nextEntityId();
        this.uuid = UUID.randomUUID();
    }

    public void spawn(@NotNull Player player) {
        float yaw = location.getYaw();

        WrapperPlayServerSpawnEntity spawnPacket = new WrapperPlayServerSpawnEntity(
                entityId,
                Optional.of(uuid),
                EntityTypes.VILLAGER,
                new Vector3d(location.getX(), location.getY(), location.getZ()),
                0.0f,
                yaw,
                yaw,
                0,
                Optional.empty()
        );
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, spawnPacket);

        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData<>(4, EntityDataTypes.BOOLEAN, true));       // silent
        metadata.add(new EntityData<>(5, EntityDataTypes.BOOLEAN, true));       // no gravity
        metadata.add(new EntityData<>(15, EntityDataTypes.BYTE, (byte) 0x01));  // mob flags: NoAI
        metadata.add(new EntityData<>(18, EntityDataTypes.VILLAGER_DATA,       // master librarian
                new VillagerData(VillagerTypes.SAVANNA, VillagerProfessions.LIBRARIAN, 5)));
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityMetadata(entityId, metadata));

        // Decorative lingering potion in the main hand
        ItemStack potion = new ItemStack(Material.LINGERING_POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.setBasePotionType(PotionType.LEAPING);
        potion.setItemMeta(meta);

        Equipment equipment = new Equipment(EquipmentSlot.MAIN_HAND,
                SpigotConversionUtil.fromBukkitItemStack(potion));
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityEquipment(entityId, Collections.singletonList(equipment)));

        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityHeadLook(entityId, yaw));
    }

    public void destroy(@NotNull Player player) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerDestroyEntities(entityId));
    }

    public void spawnForAll() {
        if (location.getWorld() == null) {
            return;
        }
        for (Player player : location.getWorld().getPlayers()) {
            spawn(player);
        }
    }

    public void destroyForAll() {
        if (location.getWorld() == null) {
            return;
        }
        for (Player player : location.getWorld().getPlayers()) {
            destroy(player);
        }
    }
}
