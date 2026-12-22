package org.aqqflwx.packetlibrarian.util;

import lombok.experimental.UtilityClass;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@UtilityClass
public class SoundUtil {

    private final float VOLUME = 0.3f;

    /** Plays a sound by raw key; a malformed key in config must never break gameplay. */
    public void playSound(@NotNull Player player, @Nullable String soundKey) {
        if (soundKey == null || soundKey.isEmpty()) {
            return;
        }
        try {
            player.playSound(Sound.sound(Key.key(soundKey), Sound.Source.MASTER, VOLUME, 1f));
        } catch (InvalidKeyException ignored) {
        }
    }
}
