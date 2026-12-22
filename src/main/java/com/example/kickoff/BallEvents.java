package com.example.kickoff;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

/** Server-side bits that aren't on the ball itself. */
public class BallEvents {
    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        // the ball notices its owner is gone on its next tick
    }
}
