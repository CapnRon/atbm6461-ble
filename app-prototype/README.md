# thingino-app prototype: BLE provisioning (ATBM6461)

Additive module for `thingino/thingino-app`, scoped to **BLE provisioning only**
(no flashing/UART code). Files go to
`app/src/main/java/com/thingino/app/provision/atbm/`; manifest additions in
`manifest-snippet.xml`.

## Status

* Builds: `./gradlew assembleDebug` with AGP 8.7.3 / Kotlin 2.0.21 / JDK 21,
  SDK platform 34 + build-tools 34.0.0.
* Frame builder verified against hardware: all 7 frames byte-identical to the
  captured provision exchange (see `docs/TRANSCRIPT-ble-provision.txt`), plus
  multi-chunk indexing.
* Debug APK built (not committed): installable on a phone for the end-to-end
  test.

## Test procedure

1. Put the camera's MCU into the fresh state (over UART):
   `AT+FLASH_CONFIG_RESET`, `AT+REBOOT` -> SSID becomes `wifi_atbm`.
2. Start the setup app so it advertises service 0xFAC1 / name `AltoBeam`:
   `AT+BLE_SMT_START`.
3. Install the APK and open the screen:

   ```
   adb install -r thingino-app-ble-debug.apk
   adb shell am start -n com.thingino.app/.provision.atbm.AtbmProvisionActivity
   ```

4. Enter SSID/password, grant the Bluetooth permission, tap **Provision over BLE**.
   The status line shows scan -> connect -> frames -> result.
5. Verify on the camera: `AT+WIFI_STATUS` reports `connect` and the SSID.

## Limitations

* Fresh MCU only (the firmware ignores provisioning once provisioned).
* The prototype does not start the MCU's smart-config mode; step 2 is manual
  until the firmware starts it automatically on an unprovisioned boot.
* Plaintext mode only (devices advertising encryptionType 0).
* The scanner matches the advertisement (name `AltoBeam` or UUIDs
  `bbb0/bbb1/ccc0/ddd0`); the provisioning GATT service is `0xFAC1`.
* This is a prototype for the maintainer review; upstream has no LICENSE yet.
