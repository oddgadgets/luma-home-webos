package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RoomControlsOfflineTest {
    @Test public void saysWhyRoomControlsCantOpen() {
        assertEquals("Room controls: Home Assistant is offline.", LumaRemoteOverlay.unavailable("Home Assistant is offline."));
        assertEquals("Room controls: Home Assistant didn't answer.", LumaRemoteOverlay.unavailable(null));
    }
}
