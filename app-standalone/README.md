# Thingino BLE (standalone test app)

Separate package (`com.thingino.ble`, label **Thingino BLE**) built from the same
ATBM6461 BLE provisioning code as the thingino-app prototype, so it installs
alongside the normal app and appears as its own launcher icon.

Build:

```
echo "sdk.dir=/path/to/android-sdk" > local.properties
JAVA_HOME=/path/to/jdk-21 ./gradlew assembleDebug
```

APK: https://github.com/CapnRon/thingino-app/releases/tag/thingino-ble-setup-1

Camera prerequisites: `AT+WIFI_STOP` then `AT+BLE_SMT_START` (advertises
service 0xFAC1 as "AltoBeam"). See ../docs/BLE-PROVISIONING.md.
