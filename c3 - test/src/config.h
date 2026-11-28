// =================================================
// config.h - VitalSense
// Toate pinii, pragurile si constantele intr-un singur loc.
// Daca vrei sa ajustezi ceva (prag, pin, interval), o faci AICI.
// =================================================

#pragma once

#include <Arduino.h>

// =================================================
// VERSIUNE
// =================================================

#define VITALSENSE_VERSION "1.3"

// =================================================
// PINI (ESP32-C3 SuperMini)
// =================================================

// MAX30102 - I2C hardware
constexpr uint8_t MAX_SDA = 6;
constexpr uint8_t MAX_SCL = 8;   // GPIO 8 = strapping pin + LED pe placa

// MPU6500 - I2C software
constexpr uint8_t MPU_SDA = 4;
constexpr uint8_t MPU_SCL = 5;
constexpr uint8_t MPU_ADDR = 0x68;

// DS18B20 - 1-Wire
constexpr uint8_t DS_PIN = 10;

// =================================================
// GENERAL
// =================================================

constexpr unsigned long SENSOR_RETRY_MS = 5000;   // reincercare senzor pierdut
constexpr unsigned long REPORT_PERIOD_MS = 1000;  // afisare Serial

// =================================================
// BLE
// =================================================

#define BLE_DEVICE_NAME "VitalSense"
constexpr unsigned long BLE_PERIOD_MS = 1000;     // un pachet pe secunda

// Pune 1 ca sa vezi semnalul PPG filtrat (Teleplot)
#define DEBUG_PPG 0

// =================================================
// MAX30102 - PULS SI SpO2
// =================================================

// 400 esantioane/s, media a cate 4 => 100 Hz efectiv
constexpr float PPG_FS = 100.0;
constexpr float SAMPLE_MS = 1000.0 / PPG_FS;

constexpr uint32_t FINGER_THRESHOLD = 20000;   // fara deget IR ~350
constexpr uint32_t SATURATION_LEVEL = 250000;  // ADC 18 biti: max 262143
constexpr float MIN_IBI_MS = 333;              // 180 BPM
constexpr float MAX_IBI_MS = 1500;             // 40 BPM
constexpr float IBI_TOLERANCE = 0.25;          // +/- 25% fata de mediana
constexpr unsigned long SETTLE_SAMPLES = 150;  // 1.5 s stabilizare filtre
constexpr float STALE_MS = 4000;               // fara bataie valida => invalid

constexpr uint8_t IBI_SIZE = 8;                // intervale pentru media BPM
constexpr uint8_t BPM_MIN_BEATS = 5;           // batai necesare pentru BPM

constexpr uint8_t R_SIZE = 8;                  // cicluri pentru SpO2
constexpr float R_TOLERANCE = 0.15;            // abatere maxima R fata de mediana
constexpr float PI_MIN = 0.05;                 // [%] sub: semnal slab
constexpr float PI_MAX = 3.0;                  // [%] peste: miscare
constexpr float SPO2_MIN_VALID = 80;           // sub: considerat artefact

// =================================================
// DS18B20 - TEMPERATURA
// =================================================

constexpr uint8_t DS_RESOLUTION = 12;          // pas 0.0625 C, max 750 ms
constexpr unsigned long DS_CONVERSION_MS = 800;

constexpr float DS_POWER_ON_VALUE = 85.0;      // valoare dupa reset
constexpr float DS_MIN_VALID = 0.0;
constexpr float DS_MAX_VALID = 50.0;
constexpr float DS_MAX_JUMP = 2.0;             // salt maxim intre 2 citiri [C]
constexpr uint8_t DS_MAX_FAILS = 5;

constexpr float DS_EMA_ALPHA = 0.3;            // constanta de timp ~3 s
constexpr uint8_t DS_HISTORY = 30;             // fereastra stabilitate [s]
constexpr float DS_STABLE_BAND = 0.2;          // variatie maxima [C]

// =================================================
// MPU6500 - MISCARE
// =================================================

constexpr unsigned long MPU_PERIOD_MS = 40;    // 25 Hz
constexpr uint8_t MPU_MAX_FAILS = 10;

// Praguri activitate (RMS acceleratie dinamica pe 1 s, in g)
constexpr float ACT_LIGHT = 0.03;
constexpr float ACT_ACTIVE = 0.15;
