# ATBM6461 BLE provisioning

Bluetooth Low Energy investigation and WiFi provisioning for the ATBM6461
WiFi/MCU SoC used in the Wansview A1 / T23ZN camera, starting from the
Septekon firmware bundle and ending with a working provisioning tool.

Short version: the camera ships two NimBLE 4.2 applications — a **BLE HID
mouse demo** (scaffolding) and **`ble_smart_cfg`**, the real WiFi provisioning
app behind service `0xFAC1`. The provisioning frame format was recovered from
the Septekon/AJCloud Android app, verified on hardware, and is implemented
here. The MCU only applies credentials while it is *not* already provisioned,
so the tool resets the stored WiFi first.

## Quick start

```bash
pip install pyserial bleak

# reset stored WiFi, provision over BLE, verify the join
python3 src/ble_provision.py --ssid <name> --psk <pass> --yes
```

Requirements: the MCU UART console (default `/dev/ttyUSB1`, 115200) for the
reset/verify steps, a BLE adapter, and `--yes` (the reset clears the stored
WiFi). Use `--no-reset` when the MCU is already in the fresh state
(SSID shows `wifi_atbm`).

## What is in here

```
src/ble_provision.py        one-command provisioning (UART reset + BLE + verify)
src/ble_smartcfg.py         frame builder, BLE discovery and provisioning
src/extract_mcu_bundle.py   unpack system/mcu_fw/mcu_fw.bin -> CODE1/CODE2
docs/BLE-PROVISIONING.md    GATT, frame format, ack format, verified procedure
docs/INVESTIGATION.md       full story: firmware comparison, app analysis, tests
docs/AT-COMMANDS.md         BLE/provisioning AT commands observed on the MCU
docs/TRANSCRIPT-ble-provision.txt   captured TX/RX of a successful run
firmware/                   Septekon 1.0.9u1 and stock 1.0.6u7 bundles + images
```

## Android app prototype

`app-prototype/` contains the additive BLE module for
[`thingino/thingino-app`](https://github.com/thingino/thingino-app):
`AtbmSmartConfig` (frame builder, verified byte-for-byte against the hardware
capture), `AtbmBleProvisioner` (scan 0xFAC1/`AltoBeam`, write frames, ack) and a
minimal `AtbmProvisionActivity`. It builds with `./gradlew assembleDebug` and is
ready for a phone test; see `app-prototype/README.md`.

## Verified result

```
7 frames -> 7 acks -> AT+WIFI_STATUS: [connect] ssid:[nighthawk]
bssid:[a0:04:60:21:64:1e] enctype:WPA_WPA2_PSK
```

The credentials persist across cold boots (3/3 pings after power cycle).

## Firmware versions

| | Septekon 1.0.9u1 | stock 1.0.6u7 |
|---|---|---|
| bundle | `septekon_1.0.9u1_mcu_fw.bin` (690,200 B) | `1.0.6u7_mcu_fw.bin` (680,472 B) |
| SDK | 2.10, Apr 21 2026 | 2.0.5, Nov 10 2025 |
| CODE1 md5 | `f4a6b8f6…` | `a9c204e1…` |
| CODE2 md5 | `0e740917…` | `3bfea557…` |

1.0.9 adds the BLE HID-mouse demo (`AT+BLE_MOUSE_START`, `get-ble-version`,
HCI tracing) on top of the NimBLE stack; the provisioning app is present in
both. Details and evidence in `docs/INVESTIGATION.md`.

## Safety / privacy

* The reset clears the stored WiFi; the tool refuses without `--yes`.
* Never commit credentials. Full flash dumps contain the SSID/PSK in clear
  (the stock dump we worked from had placeholder `AC88U003 / 12345678`).
* The firmware images here are vendor firmware captured from devices, for
  research/recovery only.
