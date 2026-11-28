# ATBM6461 AT commands relevant to BLE / provisioning

Observed on 1.0.9u1 (SDK 2.10) through the MCU UART console, 115200 8N1.
The console echoes commands, answers `+OK` or `+ERR / Unknown cmd: …`, and
interleaves WiFi driver logs.

## BLE

| command | observed behaviour |
|---|---|
| `AT+BLE_ENABLE` | BLE enable flag |
| `AT+BLE_START` | start BLE |
| `AT+BLE_MOUSE_START` | starts the HID-mouse demo; advertises as **HID Mouse** (no HID GATT service) |
| `AT+BLE_SMT_START` | starts `ble_smart_cfg`; prints `ble_smart_cfg_startup!`; advertises as **AltoBeam** with service `0xFAC1` |
| `AT+BLE_SMT_STOP` | stops it (`+OK`, `ble smart cfg err(0xF6)` if it was not running) |
| `AT+BLE_SCAN_SHOW` | scan display |
| `AT+DTM_RX_START`, `AT+DTM_TX_START`, `AT+DTM_STOP` | BLE Direct Test Mode (RF test) |
| `AT+MATTER` | Matter-related command present in the build |

## WiFi provisioning / reset

| command | observed behaviour |
|---|---|
| `AT+WIFI_JOIN_AP=<ssid>,<psk>` | joins immediately, `+OK`, DHCP, `WIFI_CONNECT_GOT_IP`; stores the credentials (persists across cold boots) |
| `AT+WIFI_DISCONNECT` | disconnects |
| `AT+WIFI_STATUS` | `[STA mode]`, `mac`, `status`, `ssid`, `bssid`, `channel`, `enctype` |
| `AT+FLASH_CONFIG_RESET` + `AT+REBOOT` | clears the stored WiFi; after reboot `ssid:[wifi_atbm]`, `status:[not connect]` — the fresh-config state |
| `AT+RESTORE` | restore defaults (did not reliably clear the stored SSID on its own) |
| `AT+SMART_CFG_START` / `AT+SMART_CFG_STOP` | WiFi SmartConfig: disconnects and scans channels 1–13 (`START_SMARTCONFIG scan`); needs a compatible sender |
| `AT+AP_TOUCH_START` / `AT+AP_TOUCH_STOP` | provisioning over the camera's own soft-AP; logs `AP TOUCH SUCCESS/FAIL`, `+AP_TOUCH:1/2/3` |
| `AT+REBOOT` | reboot |

## Info / diagnostics

| command | output |
|---|---|
| `AT+GET_SDK_VER` | `SDK_VER:2.10,TIME:Apr 21 2026 …` (1.0.6u7: 2.0.5) |
| `AT+GET_VER` | `ATBM:6461 fwVer:=IOT=RF=Ares_AX … SDK ver:0.1.0` |
| `AT+WIFI_GET_FWINFO` | AT/SDK/compile version |
| `AT+GET_GPIO_INFO`, `AT+GPIO_READ`, `AT+GPIO_WRITE`, `AT+GPIO_SET_DIR`, `AT+GPIO_TOGGLE`, `AT+GPIO_INT` | GPIO access on the MCU (the MCU has no reset button) |
| `AT+FLASH_4M_TEST` | destructive flash R/W/erase test — never run |

## Notes

* The command set is large (210 commands on 1.0.9u1): sockets, `AT+PING`,
  iperf, DNS, SNTP, SPI/I2C tests, ADC/temperature, PTA coexistence.
* The app and our tools use the UART only for reset/verify; the credentials
  themselves go over BLE (`0xFAC2`).
* Reset clears the stored WiFi — do not run it on a camera you cannot
  re-provision.
