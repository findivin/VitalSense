// =================================================
// ble_protocol.h - VitalSense
// Formatul datelor trimise prin BLE. ACEST FISIER E "CONTRACTUL"
// cu aplicatia Android: orice modificare aici trebuie facuta si in
// parserul din aplicatie (si crescut PROTOCOL_VERSION).
//
// Toate valorile multi-byte sunt little-endian (ordinea nativa ESP32).
// =================================================

#pragma once

#include <Arduino.h>

// UUID-uri (128 biti, generate aleator pentru VitalSense)
#define VS_SERVICE_UUID   "77640001-6f68-4405-8f91-f3ae0157a34c"
#define VS_LIVE_UUID      "77640002-6f68-4405-8f91-f3ae0157a34c"  // READ + NOTIFY
#define VS_INFO_UUID      "77640003-6f68-4405-8f91-f3ae0157a34c"  // READ

constexpr uint8_t PROTOCOL_VERSION = 1;

// ---- flags (byte 1) ----
constexpr uint8_t FLAG_PULSE_OK     = 1 << 0;  // MAX30102 functioneaza
constexpr uint8_t FLAG_FINGER       = 1 << 1;  // deget pe senzor
constexpr uint8_t FLAG_BPM_VALID    = 1 << 2;
constexpr uint8_t FLAG_SPO2_VALID   = 1 << 3;
constexpr uint8_t FLAG_TEMP_OK      = 1 << 4;  // DS18B20 functioneaza
constexpr uint8_t FLAG_TEMP_VALID   = 1 << 5;
constexpr uint8_t FLAG_TEMP_STABLE  = 1 << 6;
constexpr uint8_t FLAG_MOTION_OK    = 1 << 7;  // MPU6500 functioneaza

// ---- flags2 (byte 2) ----
constexpr uint8_t FLAG2_UNSTABLE    = 1 << 0;  // semnal puls instabil
constexpr uint8_t FLAG2_SATURATED   = 1 << 1;  // apasare prea puternica
constexpr uint8_t FLAG2_CALIBRATED  = 1 << 2;  // giroscop calibrat

// Pachetul "Live" - 20 bytes, incape in MTU-ul implicit BLE (23 - 3)
//
// | Offset | Tip    | Camp          | Unitate / scalare            |
// |--------|--------|---------------|------------------------------|
// | 0      | uint8  | version       | = PROTOCOL_VERSION           |
// | 1      | uint8  | flags         | vezi FLAG_*                  |
// | 2      | uint8  | flags2        | vezi FLAG2_*                 |
// | 3      | uint8  | activity      | 0 repaus, 1 usor, 2 activ    |
// | 4      | uint16 | bpm_x10       | BPM * 10                     |
// | 6      | uint16 | spo2_x10      | % * 10                       |
// | 8      | int16  | temp_x100     | grade C * 100                |
// | 10     | uint16 | pi_x100       | % * 100                      |
// | 12     | uint16 | act_rms_x1000 | g * 1000                     |
// | 14     | uint16 | sequence      | +1 la fiecare pachet         |
// | 16     | uint32 | uptime_s      | secunde de la pornire        |
//
// Un camp e valabil DOAR daca flag-ul lui e setat; altfel e 0.
struct __attribute__((packed)) LivePacket {
    uint8_t version;
    uint8_t flags;
    uint8_t flags2;
    uint8_t activity;
    uint16_t bpm_x10;
    uint16_t spo2_x10;
    int16_t temp_x100;
    uint16_t pi_x100;
    uint16_t act_rms_x1000;
    uint16_t sequence;
    uint32_t uptime_s;
};

static_assert(sizeof(LivePacket) == 20, "LivePacket trebuie sa aiba 20 bytes");
