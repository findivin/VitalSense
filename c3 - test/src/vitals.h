// =================================================
// vitals.h - VitalSense
// Structurile de date pe care le produce fiecare senzor.
// Restul programului (afisare, BLE) citeste DOAR aceste structuri,
// nu variabilele interne ale senzorilor.
// =================================================

#pragma once

#include <Arduino.h>

// Nivel de activitate
enum ActivityLevel : uint8_t {
    ACTIVITY_REST = 0,
    ACTIVITY_LIGHT = 1,
    ACTIVITY_ACTIVE = 2
};

// MAX30102
struct PulseData {
    bool sensorOK = false;
    bool fingerPresent = false;
    bool saturated = false;

    uint32_t ir = 0;
    uint32_t red = 0;

    float bpm = 0;
    bool bpmValid = false;
    bool signalUnstable = false;   // avea ritm, dar nu mai gaseste batai
    uint8_t beatsCollected = 0;    // progres pana la BPM valid

    float spo2 = 0;                // ESTIMARE necalibrata
    bool spo2Valid = false;
    float ratioR = 0;
    uint8_t spo2Cycles = 0;

    float perfusionIndex = 0;      // calitatea semnalului [%]

    uint32_t beatsAccepted = 0;
    uint32_t beatsRejected = 0;
};

// DS18B20
struct TempData {
    bool sensorOK = false;
    bool valid = false;            // exista o valoare filtrata
    bool stable = false;           // variatie < 0.2 C in 30 s

    float celsius = NAN;           // valoare filtrata
    float raw = NAN;               // ultima citire acceptata
    uint8_t historyCount = 0;

    uint32_t readings = 0;
    uint32_t rejected = 0;
};

// MPU6500
struct MotionData {
    bool sensorOK = false;
    bool calibrated = false;

    float acc[3] = {0, 0, 0};      // [g], netezita
    float gyro[3] = {0, 0, 0};     // [grade/s], fara offset

    float dynamicAcc = 0;          // [g], fara gravitatie
    float activityRMS = 0;         // [g], pe ultima secunda
    ActivityLevel activity = ACTIVITY_REST;

    uint32_t secondsInLevel[3] = {0, 0, 0};
    uint32_t readErrors = 0;
};

// Tot ce stie dispozitivul la un moment dat
struct Vitals {
    PulseData pulse;
    TempData temp;
    MotionData motion;
};
