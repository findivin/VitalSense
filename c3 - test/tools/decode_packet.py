#!/usr/bin/env python3
"""
Decodeaza un pachet VitalSense "Live" (20 bytes) copiat din nRF Connect.

Utilizare:
    python3 tools/decode_packet.py 01-F7-04-00-AE-02-D6-03-8F-0C-23-00-0E-00-05-00-3C-00-00-00

Accepta si formatul cu spatii sau fara separatori, cu/ fara "0x".
Formatul e descris in src/ble_protocol.h.
"""

import struct
import sys

FLAGS = [
    "PULSE_OK", "FINGER", "BPM_VALID", "SPO2_VALID",
    "TEMP_OK", "TEMP_VALID", "TEMP_STABLE", "MOTION_OK",
]
FLAGS2 = ["UNSTABLE", "SATURATED", "CALIBRATED"]
ACTIVITY = ["REPAUS", "USOR", "ACTIV"]


def parse_hex(text: str) -> bytes:
    cleaned = text.lower().replace("0x", "")
    for sep in "-: ,":
        cleaned = cleaned.replace(sep, "")
    return bytes.fromhex(cleaned)


def decode(data: bytes) -> None:
    if len(data) != 20:
        sys.exit(f"Eroare: pachetul are {len(data)} bytes, trebuie 20.")

    (version, flags, flags2, activity, bpm, spo2, temp,
     pi, rms, seq, uptime) = struct.unpack("<BBBBHHhHHHI", data)

    def has(bit):
        return bool(flags & (1 << bit))

    print(f"Versiune protocol : {version}")
    print(f"Flags             : {[n for i, n in enumerate(FLAGS) if flags & (1 << i)]}")
    print(f"Flags2            : {[n for i, n in enumerate(FLAGS2) if flags2 & (1 << i)]}")
    print(f"BPM               : {bpm / 10:.1f}" if has(2) else "BPM               : invalid")
    print(f"SpO2 (estimare)   : {spo2 / 10:.1f} %" if has(3) else "SpO2              : invalid")
    print(f"Temperatura       : {temp / 100:.2f} C" if has(5) else "Temperatura       : invalida")
    print(f"PI                : {pi / 100:.2f} %")
    act = ACTIVITY[activity] if activity < 3 else f"necunoscut ({activity})"
    print(f"Activitate        : {act} (RMS {rms / 1000:.3f} g)")
    print(f"Secventa          : {seq}")
    print(f"Uptime            : {uptime} s")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    decode(parse_hex(" ".join(sys.argv[1:])))
