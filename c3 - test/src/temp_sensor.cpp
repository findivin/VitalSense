// =================================================
// temp_sensor.cpp - VitalSense
// =================================================

#include "temp_sensor.h"
#include "config.h"

#include <OneWire.h>
#include <DallasTemperature.h>

namespace {

    OneWire oneWire(DS_PIN);
    DallasTemperature ds(&oneWire);

    DeviceAddress address;           // adresa unica pe 64 biti

    bool sensorOK = false;

    float tempRaw = NAN;
    float temperature = NAN;

    float history[DS_HISTORY];
    uint8_t histCount = 0;
    uint8_t histIndex = 0;
    bool stable = false;

    uint8_t failCount = 0;
    uint8_t jumpCount = 0;
    uint32_t readings = 0;
    uint32_t rejected = 0;

    unsigned long requestTime = 0;

    // ---------------------------------------------

    bool initHardware() {

        ds.begin();

        if (ds.getDeviceCount() == 0 || !ds.getAddress(address, 0)) {
            Serial.println("[EROARE] DS18B20 nedetectat!");
            return false;
        }

        // Primul byte 0x28 = familia DS18B20
        Serial.print("DS18B20 adresa: ");
        for (uint8_t i = 0; i < 8; i++) Serial.printf("%02X", address[i]);
        Serial.println();

        ds.setResolution(address, DS_RESOLUTION);

        Serial.printf(
            "DS18B20 rezolutie: %d biti | alimentare: %s\n",
            ds.getResolution(address),
            ds.isParasitePowerMode() ? "parazita" : "normala (VCC)"
        );

        // Nu blocam programul cat timp senzorul converteste
        ds.setWaitForConversion(false);
        ds.requestTemperaturesByAddress(address);
        requestTime = millis();

        failCount = 0;

        Serial.println("[OK] DS18B20 initializat!");

        return true;
    }

    void updateStability(float value) {

        history[histIndex] = value;
        histIndex = (histIndex + 1) % DS_HISTORY;

        if (histCount < DS_HISTORY) histCount++;

        if (histCount < DS_HISTORY) {
            stable = false;
            return;
        }

        float minT = history[0];
        float maxT = history[0];

        for (uint8_t i = 1; i < DS_HISTORY; i++) {
            if (history[i] < minT) minT = history[i];
            if (history[i] > maxT) maxT = history[i];
        }

        stable = (maxT - minT) < DS_STABLE_BAND;
    }

    void handleReading(float t) {

        readings++;

        // 1. Erori biblioteca (-127, -253, -254) si valoarea de reset 85.0
        if (t <= DEVICE_DISCONNECTED_C || t == DS_POWER_ON_VALUE) {
            rejected++;
            failCount++;
            return;
        }

        failCount = 0;

        // 2. In afara domeniului util
        if (t < DS_MIN_VALID || t > DS_MAX_VALID) {
            rejected++;
            return;
        }

        // 3. Salt brusc; 3 la rand = schimbare reala
        if (!isnan(tempRaw) && fabs(t - tempRaw) > DS_MAX_JUMP) {
            rejected++;
            jumpCount++;
            if (jumpCount < 3) return;
        }

        jumpCount = 0;
        tempRaw = t;

        // 4. Netezire exponentiala
        if (isnan(temperature)) temperature = t;
        else temperature += DS_EMA_ALPHA * (t - temperature);

        updateStability(temperature);
    }

}

// =================================================
// API PUBLIC
// =================================================

namespace TempSensor {

    bool begin() {
        sensorOK = initHardware();
        return sensorOK;
    }

    void update() {

        if (!sensorOK) {

            static unsigned long lastRetry = 0;

            if (millis() - lastRetry >= SENSOR_RETRY_MS) {
                lastRetry = millis();
                sensorOK = initHardware();
            }

            return;
        }

        if (millis() - requestTime < DS_CONVERSION_MS) return;

        handleReading(ds.getTempC(address));

        if (failCount >= DS_MAX_FAILS) {

            Serial.println("[EROARE] DS18B20 nu mai raspunde!");

            sensorOK = false;
            temperature = tempRaw = NAN;
            histCount = 0;
            stable = false;
            return;
        }

        // Pornim urmatoarea conversie
        ds.requestTemperaturesByAddress(address);
        requestTime = millis();
    }

    TempData data() {

        TempData d;

        d.sensorOK = sensorOK;
        d.valid = sensorOK && !isnan(temperature);
        d.stable = stable;
        d.celsius = temperature;
        d.raw = tempRaw;
        d.historyCount = histCount;
        d.readings = readings;
        d.rejected = rejected;

        return d;
    }

}
