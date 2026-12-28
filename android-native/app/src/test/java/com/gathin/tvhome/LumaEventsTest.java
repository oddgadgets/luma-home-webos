package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.json.JSONObject;
import org.junit.Test;

public class LumaEventsTest {
    @Test public void tileIdsDropTheInternalPrefix() {
        assertEquals("soundbar.HDMI_IN1", LumaEvents.tileId(LumaHome.REMOTE + "soundbar.HDMI_IN1"));
        assertEquals("app.netflix", LumaEvents.tileId(LumaHome.REMOTE + "app.netflix"));
        assertEquals("com.example.player", LumaEvents.tileId("com.example.player"));
    }

    @Test public void eventDataNamesWhatHappenedAndWhere() throws Exception {
        JSONObject data = LumaEvents.data(LumaEvents.APP_OPENED, LumaEvents.TV, "com.webos.app.hdmi2", null, "Living room");
        assertEquals("app_opened", data.getString("action"));
        assertEquals("tv", data.getString("where"));
        assertEquals("com.webos.app.hdmi2", data.getString("id"));
        assertEquals("", data.getString("name"));
        assertEquals("Living room", data.getString("device"));
        assertEquals(200, LumaEvents.data(LumaEvents.TILE_PRESSED, null, "x", "y".repeat(300), "").getString("name").length());
        assertEquals("streamer", LumaEvents.data(LumaEvents.TILE_PRESSED, null, "x", "", "").getString("where"));
    }

    @Test public void theIntegrationGetsTheIdAsItem() throws Exception {
        JSONObject message = LumaEvents.message(LumaEvents.data(LumaEvents.TILE_PRESSED, LumaEvents.TV, "soundbar.HDMI_IN1", "Switch 2", ""));
        assertEquals("soundbar.HDMI_IN1", message.getString("item"));
        assertFalse(message.has("id"));
    }

    @Test public void nothingToNameSendsNothing() {
        assertNull(LumaEvents.data(LumaEvents.TILE_PRESSED, LumaEvents.STREAMER, "", "Name", ""));
        assertNull(LumaEvents.data(null, LumaEvents.STREAMER, "id", "Name", ""));
    }
}
