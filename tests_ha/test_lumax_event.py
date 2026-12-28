"""LumaX's screen events reach Home Assistant's bus as lumax_event, also for a user who isn't an admin."""
from homeassistant.setup import async_setup_component

from custom_components.luma_home import websocket


async def test_lumax_event_is_fired(hass, hass_ws_client, hass_read_only_access_token):
    assert await async_setup_component(hass, "websocket_api", {})
    websocket.async_register(hass)
    seen = []
    hass.bus.async_listen("lumax_event", seen.append)
    client = await hass_ws_client(hass, hass_read_only_access_token)

    await client.send_json({"id": 1, "type": "luma_home/lumax/event", "action": "tile_pressed", "where": "tv",
                            "item": "soundbar.HDMI_IN1", "name": "Switch 2", "device": "Streamer"})
    assert (await client.receive_json())["success"]
    await hass.async_block_till_done()
    assert [event.data for event in seen] == [{"action": "tile_pressed", "where": "tv", "id": "soundbar.HDMI_IN1",
                                               "name": "Switch 2", "device": "Streamer"}]

    await client.send_json({"id": 2, "type": "luma_home/lumax/event", "action": "nope", "where": "tv", "item": "x"})
    assert not (await client.receive_json())["success"]
