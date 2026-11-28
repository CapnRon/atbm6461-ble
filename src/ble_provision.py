#!/usr/bin/env python3
"""Provision WiFi on an ATBM6461 camera over BLE SmartConfig.

Fresh-state requirement: the MCU only applies credentials when it is not
already provisioned (firmware guard ble_smart_info.step >= BUSY). With
--reset the tool clears the stored WiFi over the UART first:

    AT+FLASH_CONFIG_RESET   (stored SSID becomes the default "wifi_atbm")
    AT+REBOOT

Then it starts BLE SmartConfig over the UART, sends the frames recovered
from the Septekon/AJCloud app to service 0xFAC1, and verifies the join with
AT+WIFI_STATUS.

requires: pyserial, bleak, and a BLE adapter
"""
import argparse
import asyncio
import sys
import time

import serial

from ble_smartcfg import provision, find_device

SMT_START = b"AT+BLE_SMT_START\r"
STATUS = b"AT+WIFI_STATUS\r"


def uart(port: str, cmd: bytes, wait: float = 1.5) -> bytes:
    s = serial.Serial(port, 115200, timeout=0.3)
    try:
        s.reset_input_buffer()
        s.write(cmd)
        s.flush()
        b = b""
        t = time.time()
        while time.time() - t < wait:
            b += s.read(s.in_waiting or 1)
        return b
    finally:
        s.close()


def reset_wifi(port: str):
    print("resetting stored WiFi (AT+FLASH_CONFIG_RESET + AT+REBOOT)")
    uart(port, b"AT+FLASH_CONFIG_RESET\r", 1.0)
    uart(port, b"AT+REBOOT\r", 0.5)
    time.sleep(12)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--ssid", required=True)
    ap.add_argument("--psk", required=True)
    ap.add_argument("--port", default="/dev/ttyUSB1", help="MCU UART console")
    ap.add_argument("--addr", help="BLE address (default: discover AltoBeam/0xFAC1)")
    ap.add_argument("--language", default="en")
    ap.add_argument("--region", default="US")
    ap.add_argument("--no-reset", dest="reset", action="store_false")
    ap.add_argument("--delay", type=float, default=0.3)
    ap.add_argument("--listen", type=float, default=6.0)
    ap.add_argument("--wait", type=float, default=40.0)
    ap.add_argument("--yes", action="store_true")
    args = ap.parse_args()

    if not args.yes:
        print("refusing without --yes (resets the stored WiFi config)")
        return 2

    if args.reset:
        reset_wifi(args.port)

    print("starting BLE smart-config mode")
    uart(args.port, SMT_START, 1.0)

    addr = args.addr or asyncio.run(find_device(10.0))
    if not addr:
        print("ERROR: no BLE device advertising 0xFAC1 / AltoBeam", file=sys.stderr)
        return 3

    print(f"provisioning {args.ssid!r} over BLE at {addr}")
    frames, acks = asyncio.run(provision(addr, args.ssid, args.psk,
                                         args.language, args.region,
                                         delay=args.delay, listen=args.listen))
    print(f"sent {len(frames)} frames, received {len(acks)} ack(s)")
    if not acks:
        print("ERROR: no ACKs (is the MCU in smart-config mode?)", file=sys.stderr)
        return 4

    print("waiting for the MCU to join")
    deadline = time.time() + args.wait
    while time.time() < deadline:
        txt = uart(args.port, STATUS, 1.5).decode("latin1")
        if "connect]" in txt and args.ssid in txt:
            for line in txt.splitlines():
                if any(k in line for k in ("status", "ssid", "bssid")):
                    print("  " + line.strip())
            print("provisioned and connected")
            return 0
        time.sleep(2)
    print("ERROR: did not connect within the timeout", file=sys.stderr)
    return 5


if __name__ == "__main__":
    sys.exit(main())
