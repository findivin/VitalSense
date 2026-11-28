// =================================================
// main.cpp - VitalSense
// ESP32-C3 SuperMini + MAX30102 + MPU6500 + DS18B20
//
// Aici doar pornim modulele si le apelam periodic.
// Logica fiecarui senzor e in fisierul lui.
// =================================================

#include <Arduino.h>

#include "config.h"
#include "vitals.h"
#include "pulse_sensor.h"
#include "motion_sensor.h"
#include "temp_sensor.h"
#include "serial_report.h"
#include "ble_service.h"

// Adunam datele de la toti senzorii intr-o singura structura
Vitals collectVitals() {

    Vitals v;

    v.pulse = PulseSensor::data();
    v.motion = MotionSensor::data();
    v.temp = TempSensor::data();

    return v;
}

void setup() {

    Serial.begin(115200);
    delay(2000);

    Serial.println();
    Serial.println("====================================");
    Serial.println("      VITALSENSE SYSTEM V" VITALSENSE_VERSION);
    Serial.println("           ESP32-C3 MINI");
    Serial.println("====================================");
    Serial.println("\nInitializare senzori...\n");

    bool maxOK = PulseSensor::begin();    // I2C hardware, GPIO 6/8
    bool mpuOK = MotionSensor::begin();   // I2C software, GPIO 4/5
    bool dsOK = TempSensor::begin();      // 1-Wire, GPIO 10

    Serial.println("\n========== STATUS SISTEM ==========");
    Serial.printf("MPU6500: %s\n", mpuOK ? "OK" : "EROARE");
    Serial.printf("MAX30102: %s\n", maxOK ? "OK" : "EROARE");
    Serial.printf("DS18B20: %s\n", dsOK ? "OK" : "EROARE");
    Serial.println("===================================");

    // BLE porneste chiar daca un senzor lipseste: aplicatia vede
    // starea fiecarui senzor in flag-urile pachetului
    BleService::begin();
}

void loop() {

    // Fiecare modul isi gestioneaza singur ritmul de citire
    PulseSensor::update();    // continuu (FIFO 100 Hz)
    MotionSensor::update();   // 25 Hz
    TempSensor::update();     // ~1 Hz
    BleService::update();     // reconectare

    static unsigned long lastBle = 0;

    if (millis() - lastBle >= BLE_PERIOD_MS) {
        lastBle = millis();
        BleService::publish(collectVitals());
    }

    static unsigned long lastReport = 0;

    if (millis() - lastReport >= REPORT_PERIOD_MS) {
        lastReport = millis();
        SerialReport::print(collectVitals());
    }
}
