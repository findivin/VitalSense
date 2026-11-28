// =================================================
// serial_report.cpp - VitalSense
// =================================================

#include "serial_report.h"
#include "config.h"
#include "ble_service.h"

namespace {

    void printPulse(const PulseData &p) {

        Serial.println("\n[MAX30102 - PULS]");

        if (!p.sensorOK) {
            Serial.println("Senzor indisponibil.");
            return;
        }

        Serial.printf("IR: %lu\n", p.ir);
        Serial.printf("RED: %lu\n", p.red);

        if (!p.fingerPresent) {

            Serial.println("Aseaza degetul pe senzor.");

        } else if (p.saturated) {

            Serial.println("[ATENTIE] Semnal saturat - apasa mai usor.");

        } else if (p.signalUnstable) {

            Serial.println("Semnal instabil - tine degetul nemiscat.");

        } else if (!p.bpmValid) {

            Serial.printf(
                "Se masoara... (%d/%d batai valide)\n",
                p.beatsCollected, BPM_MIN_BEATS
            );

        } else {

            Serial.printf("BPM: %.0f\n", p.bpm);

            if (p.spo2Valid) {
                Serial.printf(
                    "SpO2: %.0f %% (estimare, R = %.3f)\n",
                    p.spo2, p.ratioR
                );
            } else {
                Serial.printf(
                    "SpO2: se masoara... (%d/%d cicluri, R = %.3f)\n",
                    p.spo2Cycles, R_SIZE, p.ratioR
                );
            }
        }

        Serial.printf(
            "Batai acceptate: %lu | respinse: %lu\n",
            p.beatsAccepted, p.beatsRejected
        );

        if (p.fingerPresent && p.perfusionIndex > 0) {
            Serial.printf(
                "Calitate semnal (PI): %.2f %%%s\n",
                p.perfusionIndex,
                p.perfusionIndex > PI_MAX ? " - miscare!" :
                p.perfusionIndex < PI_MIN ? " - semnal slab" : ""
            );
        }
    }

    void printMotion(const MotionData &m) {

        Serial.println("\n[MPU6500 - MISCARE]");

        if (!m.sensorOK) {
            Serial.println("Senzor indisponibil.");
            return;
        }

        const char *levelNames[3] = {"REPAUS", "USOR", "ACTIV"};

        Serial.printf(
            "Accel: X %.2f | Y %.2f | Z %.2f g\n",
            m.acc[0], m.acc[1], m.acc[2]
        );

        Serial.printf(
            "Gyro: X %.2f | Y %.2f | Z %.2f grade/s%s\n",
            m.gyro[0], m.gyro[1], m.gyro[2],
            m.calibrated ? "" : " (necalibrat)"
        );

        Serial.printf(
            "Acceleratie dinamica: %.3f g | RMS 1s: %.3f g\n",
            m.dynamicAcc, m.activityRMS
        );

        Serial.printf("Activitate: %s\n", levelNames[m.activity]);

        Serial.printf(
            "Timp: repaus %lus | usor %lus | activ %lus | erori: %lu\n",
            m.secondsInLevel[0], m.secondsInLevel[1], m.secondsInLevel[2],
            m.readErrors
        );
    }

    void printTemp(const TempData &t) {

        Serial.println("\n[DS18B20 - TEMPERATURA]");

        if (!t.valid) {
            Serial.println("Temperatura indisponibila.");
            return;
        }

        Serial.printf(
            "Temperatura: %.2f C (brut: %.4f C)\n",
            t.celsius, t.raw
        );

        if (t.stable) {
            Serial.println("Stare: stabila");
        } else if (t.historyCount < DS_HISTORY) {
            Serial.printf(
                "Stare: se stabilizeaza... (%d/%d s)\n",
                t.historyCount, DS_HISTORY
            );
        } else {
            Serial.println("Stare: in schimbare (variatie > 0.2 C in 30 s)");
        }

        Serial.printf(
            "Citiri: %lu | respinse: %lu\n",
            t.readings, t.rejected
        );
    }

}

namespace SerialReport {

    void print(const Vitals &v) {

        Serial.println();
        Serial.println("====================================");
        Serial.println("        VITALSENSE DATA");
        Serial.println("====================================");

        printPulse(v.pulse);
        printMotion(v.motion);
        printTemp(v.temp);

        Serial.println("\n[BLE]");
        Serial.printf(
            "Stare: %s | pachete trimise: %lu\n",
            BleService::isConnected() ? "CONECTAT" : "astept conexiune...",
            BleService::packetsSent()
        );

        Serial.println("====================================");
    }

}
