# Investigation: from the Septekon firmware to working BLE provisioning

All facts below were established on real hardware / real firmware files; hashes
are in `firmware/`.

## 1. Sources

* **Septekon flash dump** — the camera's SoC rootfs contained
  `system/mcu_fw/mcu_fw.bin` with `mcu_fw.ini: VERSION=1.0.9u1`
  (690,200 B, md5 `3fdb422141dc8083234b9a468fbfdfcf`). This is the newer MCU
  bundle the Septekon variant shipped, newer than our unit's stock firmware.
* **Stock bundle from our unit's rootfs** — `VERSION=1.0.6u7`
  (680,472 B, md5 `d86d89245c7168dfef1ce204bfaccd69`).
* **Septekon Android app** — `net.ajcloud.septekon` 2.0.26072902
  (`Septekon_2.0.26072902_APKPure.xapk`, base APK 184 MB, split
  `config.armeabi_v7a.apk`).

## 2. Bundle format (both versions)

```
0x000  5a 47 f2 10            magic
0x014  u32 le                 compressed CODE1 size
0x018  u32 le                 compressed CODE2 size
0x200  zlib stream            CODE1 (196,608 B)
...    zlib stream            CODE2 (1,834,520 B), 0x200-byte aligned
```

`src/extract_mcu_bundle.py` unpacks them. Verified: the 1.0.6u7 bundle
decompresses to exactly our unit's CODE1/CODE2 (`a9c204e1…`, `3bfea557…`),
so the stock bundle is the same firmware the camera ran.

Sizes are identical across versions (196,608 / 1,834,520) — same memory map.

## 3. Firmware comparison (1.0.6u7 -> 1.0.9u1)

Strings delta: CODE1 +143/−145, CODE2 +422/−286. Notable additions:

* `AT+BLE_MOUSE_START`, `BLE_Mouse_Start!`, `blemouse_tx_reset`,
  `get-ble-version` / `cmd_get_ble_version`, BLE build/version banner,
  `hcicmd,ocf…,ogf…` tracing
* NimBLE source path `…/ble-host/nimble_v42/user_app/hid_mouse_demo/…`
* `AT+AJC_REBOOT_TEST`, `EN_FEM[%d]` (external front-end module enable)
* build: `atbm_iot SDK version:"2.10"`, AT `1.0.0.0`, Apr 21 2026

Both versions contain the NimBLE 4.2 host and the provisioning app
`…/user_app/ble_smart_cfg/ble_smart_cfg` (`ble_smart_cfg_startup!`,
`ble_smart_info.step`, `BLE_SMART_CFG_STATUS_BUSY`, `ble notify ok`,
`ssid %s ssid_len %d passwd %s pwdlen %d,key_mgmt %d`,
`WIFI connect ok!!!`).

## 4. The "mouse" question

`AT+BLE_MOUSE_START` starts BLE advertising named **"HID Mouse"**, but the
GATT database contains no HID service (only `1801`, `180A`, `FAC1`) — the
name is cosmetic. It is an SDK demo compiled alongside the provisioning app,
not a camera feature and not a data tunnel. The real BLE application is
`ble_smart_cfg`; `AT+BLE_SMT_START` brings it up (`ble_smart_cfg_startup!`,
advertising name **AltoBeam**).

## 5. GATT (from the device)

| item | UUID |
|---|---|
| service | `0000fac1-0000-1000-8000-00805f9b34fb` |
| write | `0000fac2-0000-1000-8000-00805f9b34fb` |
| notify | `0000fac3-0000-1000-8000-00805f9b34fb` |

The Septekon app scans for a device advertising this service
(`ScanFilter.setServiceUuid(fac1)`) and parses version/wifiType/
encryptionType from the advertisement.

## 6. App analysis

`unzip xapk` -> base APK -> 12 DEX files. `strings` showed the same
`0000fac1/fac2/fac3` UUIDs. `apktool d -r` + `jadx --single-class`
decompiled the class
`net.ajcloud.wansviewplus.main.device.add.bluetooth.BluetoothCmd`
(obfuscated `db.a`), which contains the whole protocol:

* `l()` builds the start packet `[0, seq, 0, 0x11]`
* `t()` builds the end packet `[flag, seq, 0, 0xEE]`
* `m(len, index, payload)` = checksum: last two hex digits of
  `len + index + sum(payload)`, i.e. `& 0xFF`
* `u()` language (type 4), `x()` region (type 5)
* `y()` ssid (type 1, 14-byte chunks, 1-based index)
* `w()` password (announce `[0, seq, 0, 2]`, then type 2, 14-byte chunks)
* `z()` token (separate type; not needed for WiFi)
* `r()` writes each packet to the characteristic
* encryption: flag byte `1` when `encryptionType == 0`; type 1 encrypts each
  field with the app-side cipher `wc.i` keyed by `deviceSn` (not reversed)

The app's `BluetoothScanModel` / `db.b` glue calls
`BluetoothCmd.o(ssid, password, token, language, region, encryptionType, deviceSn)`.

## 7. Device experiments

1. **Already provisioned:** frames are ACKed (`[flag, seq, 0, type, 0x00]`)
   but the stored SSID does not change — the firmware ignores provisioning
   while `ble_smart_info.step >= BLE_SMART_CFG_STATUS_BUSY`.
2. **`AT+RESTORE`, `AT+FLASH_CONFIG_RESET`** on a running MCU did not clear
   the runtime SSID. **`AT+FLASH_CONFIG_RESET` followed by `AT+REBOOT` does**:
   after the reboot the SSID is the default **`wifi_atbm`** — a true
   fresh-config state (this is the same pair a SoC-side "reset WiFi" button
   would issue; the SoC driver `atbm6461_wifi_sdio` contains those strings
   and sends them over WSM).
3. **Fresh state + BLE:** 7 frames -> 7 ACKs -> the MCU joins and reports
   `status connect, ssid nighthawk, enctype WPA_WPA2_PSK`; persists across
   cold boots (3/3 pings).
4. AP Touch (`AT+AP_TOUCH_*`, `+AP_TOUCH:1/2/3`) is another provisioning
   path (phone joins the camera's own soft-AP); not required here.

## 8. Open questions

* Encrypted provisioning (`encryptionType == 1`, cipher `wc.i` with the
  deviceSn key) — only plaintext was needed and verified.
* Token field semantics (`z()`) and cloud registration.
* Exact SoC-side reset button GPIO (vendor board DTS and the full vendor
  rootfs are not in the partitions we have; the app/cloud reset uses
  protobuf `ResetRequest`, and the equivalent local action is the
  `AT+FLASH_CONFIG_RESET` + `AT+REBOOT` pair above).
* AP Touch message format (`ap_touch message format err`, `AP TOUCH SUCCESS`).

## 9. Tooling provenance

* Frames tested with `bleak` over a Realtek RTL8761BU (BT 5.4) adapter.
* Raw GATT discovery also done with `gatttool`/`bluetoothctl`.
* App bundle decoded with `apktool 2.7.0` and `jadx 1.5.0`.
* Firmware flashed/verified with the ATBM6461 UART flasher
  (`atbm6461-flasher` repo); 1.0.9u1 booted and ran on the camera.
