// =================================================
// ble_service.cpp - VitalSense
// Biblioteca BLE inclusa in Arduino-ESP32 3.x (stiva NimBLE pe ESP32-C3).
// =================================================

#include "ble_service.h"
#include "ble_protocol.h"
#include "config.h"

#include <BLEDevice.h>
#include <BLEServer.h>

namespace {

    BLEServer *server = nullptr;
    BLECharacteristic *liveChar = nullptr;
    BLECharacteristic *infoChar = nullptr;

    // Modificate din callback-urile BLE (alt task) => volatile
    volatile bool connected = false;
    volatile bool restartAdvertising = false;
    volatile unsigned long disconnectTime = 0;

    uint16_t sequence = 0;
    uint32_t sent = 0;

    // Evenimente de conectare / deconectare
    class ServerCallbacks : public BLEServerCallbacks {

        void onConnect(BLEServer *s) override {
            connected = true;
            Serial.println("[BLE] Telefon conectat.");
        }

        void onDisconnect(BLEServer *s) override {
            connected = false;
            disconnectTime = millis();
            restartAdvertising = true;
            Serial.println("[BLE] Telefon deconectat.");
        }
    };

    // Conversie float -> intreg scalat, cu limitare la domeniul tipului
    uint16_t toU16(float value, float scale) {
        float v = value * scale + 0.5;
        if (v < 0) return 0;
        if (v > 65535) return 65535;
        return (uint16_t)v;
    }

    int16_t toI16(float value, float scale) {
        float v = value * scale;
        v += (v >= 0) ? 0.5 : -0.5;
        if (v < -32768) return -32768;
        if (v > 32767) return 32767;
        return (int16_t)v;
    }

    LivePacket buildPacket(const Vitals &v) {

        LivePacket p = {};

        p.version = PROTOCOL_VERSION;

        const PulseData &pu = v.pulse;
        const TempData &t = v.temp;
        const MotionData &m = v.motion;

        if (pu.sensorOK)      p.flags |= FLAG_PULSE_OK;
        if (pu.fingerPresent) p.flags |= FLAG_FINGER;
        if (pu.bpmValid)      p.flags |= FLAG_BPM_VALID;
        if (pu.spo2Valid)     p.flags |= FLAG_SPO2_VALID;
        if (t.sensorOK)       p.flags |= FLAG_TEMP_OK;
        if (t.valid)          p.flags |= FLAG_TEMP_VALID;
        if (t.stable)         p.flags |= FLAG_TEMP_STABLE;
        if (m.sensorOK)       p.flags |= FLAG_MOTION_OK;

        if (pu.signalUnstable) p.flags2 |= FLAG2_UNSTABLE;
        if (pu.saturated)      p.flags2 |= FLAG2_SATURATED;
        if (m.calibrated)      p.flags2 |= FLAG2_CALIBRATED;

        // Valorile invalide raman 0 (aplicatia se uita la flag-uri)
        if (pu.bpmValid)  p.bpm_x10 = toU16(pu.bpm, 10);
        if (pu.spo2Valid) p.spo2_x10 = toU16(pu.spo2, 10);
        if (t.valid)      p.temp_x100 = toI16(t.celsius, 100);
        if (pu.fingerPresent) p.pi_x100 = toU16(pu.perfusionIndex, 100);

        if (m.sensorOK) {
            p.activity = m.activity;
            p.act_rms_x1000 = toU16(m.activityRMS, 1000);
        }

        p.sequence = sequence++;
        p.uptime_s = millis() / 1000;

        return p;
    }

}

// =================================================
// API PUBLIC
// =================================================

namespace BleService {

    void begin() {

        BLEDevice::init(BLE_DEVICE_NAME);

        server = BLEDevice::createServer();
        server->setCallbacks(new ServerCallbacks());

        BLEService *service = server->createService(VS_SERVICE_UUID);

        // Datele live: telefonul se aboneaza (NOTIFY) sau citeste (READ).
        // NimBLE adauga automat descriptorul 0x2902 pentru NOTIFY.
        liveChar = service->createCharacteristic(
            VS_LIVE_UUID,
            BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY
        );

        // Informatii despre dispozitiv (text, doar citire)
        infoChar = service->createCharacteristic(
            VS_INFO_UUID,
            BLECharacteristic::PROPERTY_READ
        );

        String info = String("VitalSense v") + VITALSENSE_VERSION +
                      " | protocol " + PROTOCOL_VERSION;
        infoChar->setValue(info);

        LivePacket empty = {};
        empty.version = PROTOCOL_VERSION;
        liveChar->setValue((uint8_t *)&empty, sizeof(empty));

        service->start();

        // Advertising = dispozitivul anunta periodic "sunt aici"
        BLEAdvertising *adv = BLEDevice::getAdvertising();
        adv->addServiceUUID(VS_SERVICE_UUID);
        adv->setScanResponse(true);   // numele intra in raspunsul la scanare
        BLEDevice::startAdvertising();

        Serial.printf("[BLE] Advertising pornit ca \"%s\"\n", BLE_DEVICE_NAME);
    }

    void update() {

        // Asteptam putin dupa deconectare, apoi ne facem din nou vizibili
        if (restartAdvertising && millis() - disconnectTime >= 500) {
            restartAdvertising = false;
            server->startAdvertising();
            Serial.println("[BLE] Advertising repornit.");
        }
    }

    void publish(const Vitals &v) {

        if (liveChar == nullptr) return;

        LivePacket p = buildPacket(v);

        // Valoarea e disponibila si pentru READ, chiar fara conexiune
        liveChar->setValue((uint8_t *)&p, sizeof(p));

        if (connected) {
            liveChar->notify();
            sent++;
        }
    }

    bool isConnected() {
        return connected;
    }

    uint32_t packetsSent() {
        return sent;
    }

}
