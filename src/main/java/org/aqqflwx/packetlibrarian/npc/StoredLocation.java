package org.aqqflwx.packetlibrarian.npc;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** NPC position as stored in locations.yml; refers to the world by name, so it may be unloaded. */
record StoredLocation(@Nullable String world, double x, double y, double z, float yaw) {

    static @NotNull StoredLocation of(@NotNull Location location) {
        return new StoredLocation(location.getWorld().getName(),
                location.getX(), location.getY(), location.getZ(), location.getYaw());
    }

    static @NotNull StoredLocation read(@NotNull ConfigurationSection section) {
        return new StoredLocation(section.getString("world"),
                section.getDouble("x"), section.getDouble("y"), section.getDouble("z"),
                (float) section.getDouble("yaw"));
    }

    void write(@NotNull ConfigurationSection section) {
        section.set("world", world);
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
        section.set("yaw", (double) yaw);
    }

    @NotNull Location toLocation(@NotNull World loadedWorld) {
        return new Location(loadedWorld, x, y, z, yaw, 0.0f);
    }
}
