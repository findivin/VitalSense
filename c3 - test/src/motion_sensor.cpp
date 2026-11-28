// =================================================
// motion_sensor.cpp - VitalSense
// =================================================

#include "motion_sensor.h"
#include "config.h"
#include "soft_i2c.h"

// Registre MPU6500 (din Register Map)
namespace {

    constexpr uint8_t REG_CONFIG        = 0x1A;
    constexpr uint8_t REG_GYRO_CONFIG   = 0x1B;
    constexpr uint8_t REG_ACCEL_CONFIG  = 0x1C;
    constexpr uint8_t REG_ACCEL_CONFIG2 = 0x1D;
    constexpr uint8_t REG_ACCEL_XOUT_H  = 0x3B;
    constexpr uint8_t REG_PWR_MGMT_1    = 0x6B;
    constexpr uint8_t REG_WHO_AM_I      = 0x75;

    constexpr uint8_t MPU6500_ID = 0x70;

    constexpr float ACC_SCALE = 16384.0;   // LSB/g la +/- 2g
    constexpr float GYRO_SCALE = 131.0;    // LSB/(grade/s) la +/- 250

    // --- Stare interna (vizibila doar in acest fisier) ---

    SoftI2C bus(MPU_SDA, MPU_SCL);

    bool sensorOK = false;
    bool calibrated = false;

    float gyroBias[3] = {0, 0, 0};

    float accLP[3] = {0, 0, 0};
    float gravity[3] = {0, 0, 0};
    float gyroC[3] = {0, 0, 0};
    bool filtersReady = false;

    float dynAcc = 0;

    float actSumSq = 0;
    uint8_t actSamples = 0;
    float activityRMS = 0;
    ActivityLevel activity = ACTIVITY_REST;

    uint32_t secondsInLevel[3] = {0, 0, 0};

    uint8_t failCount = 0;
    uint32_t readErrors = 0;

    // ---------------------------------------------

    int16_t combineBytes(uint8_t high, uint8_t low) {
        return (int16_t)((high << 8) | low);
    }

    bool initHardware() {

        bus.begin();
        delay(50);

        uint8_t identity = 0;

        if (!bus.readRegisters(MPU_ADDR, REG_WHO_AM_I, &identity, 1)) {
            Serial.println("[EROARE] MPU6500 nu raspunde!");
            return false;
        }

        Serial.printf("MPU6500 WHO_AM_I: 0x%02X\n", identity);

        if (identity != MPU6500_ID) {
            Serial.println("[EROARE] Identificare MPU6500 invalida!");
            return false;
        }

        // Trezire senzor
        if (!bus.writeRegister(MPU_ADDR, REG_PWR_MGMT_1, 0x00)) {
            return false;
        }

        delay(100);

        bool ok = true;

        ok &= bus.writeRegister(MPU_ADDR, REG_ACCEL_CONFIG, 0x00);   // +/- 2g
        ok &= bus.writeRegister(MPU_ADDR, REG_GYRO_CONFIG, 0x00);    // +/- 250 grade/s
        ok &= bus.writeRegister(MPU_ADDR, REG_CONFIG, 0x04);         // DLPF giroscop ~20 Hz
        ok &= bus.writeRegister(MPU_ADDR, REG_ACCEL_CONFIG2, 0x04);  // DLPF accel ~21 Hz

        if (!ok) {
            Serial.println("[EROARE] Configurare MPU6500 esuata!");
            return false;
        }

        failCount = 0;
        filtersReady = false;

        Serial.println("[OK] MPU6500 initializat!");

        return true;
    }

    bool readRaw(float acc[3], float gyro[3]) {

        uint8_t d[14];

        if (!bus.readRegisters(MPU_ADDR, REG_ACCEL_XOUT_H, d, 14)) {
            return false;
        }

        // d[6], d[7] = temperatura interna (nefolosita)
        for (uint8_t k = 0; k < 3; k++) {
            acc[k] = combineBytes(d[2 * k], d[2 * k + 1]) / ACC_SCALE;
            gyro[k] = combineBytes(d[8 + 2 * k], d[9 + 2 * k]) / GYRO_SCALE;
        }

        return true;
    }

    // Offsetul giroscopului; repetam daca placa s-a miscat
    bool calibrate() {

        const int N = 100;

        for (int attempt = 1; attempt <= 3; attempt++) {

            Serial.printf(
                "Calibrare MPU6500 (incercarea %d/3) - nu misca placa...\n",
                attempt
            );

            float sum[3] = {0, 0, 0};
            float minMag = 10, maxMag = 0;
            int good = 0;

            for (int i = 0; i < N; i++) {

                float a[3], g[3];

                if (readRaw(a, g)) {

                    for (uint8_t k = 0; k < 3; k++) sum[k] += g[k];

                    float mag = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
                    if (mag < minMag) minMag = mag;
                    if (mag > maxMag) maxMag = mag;

                    good++;
                }

                delay(10);
            }

            if (good >= N * 0.9 && (maxMag - minMag) < 0.05) {

                for (uint8_t k = 0; k < 3; k++) gyroBias[k] = sum[k] / good;

                Serial.printf(
                    "[OK] Offset giroscop: X %.2f | Y %.2f | Z %.2f grade/s\n",
                    gyroBias[0], gyroBias[1], gyroBias[2]
                );

                return true;
            }

            Serial.println("[ATENTIE] Miscare detectata in timpul calibrarii.");
        }

        Serial.println("[ATENTIE] Calibrare esuata - giroscopul ramane necorectat.");

        return false;
    }

    void processSample(const float a[3], const float g[3]) {

        if (!filtersReady) {
            for (uint8_t k = 0; k < 3; k++) {
                accLP[k] = a[k];
                gravity[k] = a[k];
            }
            filtersReady = true;
        }

        for (uint8_t k = 0; k < 3; k++) {
            accLP[k] += 0.5 * (a[k] - accLP[k]);       // netezire zgomot
            gravity[k] += 0.02 * (a[k] - gravity[k]);  // gravitatie (~2 s)
            gyroC[k] = g[k] - gyroBias[k];             // fara offset
        }

        // Acceleratia dinamica = acceleratie - gravitatie
        float dx = accLP[0] - gravity[0];
        float dy = accLP[1] - gravity[1];
        float dz = accLP[2] - gravity[2];

        dynAcc = sqrt(dx * dx + dy * dy + dz * dz);

        // RMS pe 1 secunda => nivel de activitate
        actSumSq += dynAcc * dynAcc;
        actSamples++;

        if (actSamples >= 1000 / MPU_PERIOD_MS) {

            activityRMS = sqrt(actSumSq / actSamples);

            if (activityRMS >= ACT_ACTIVE) activity = ACTIVITY_ACTIVE;
            else if (activityRMS >= ACT_LIGHT) activity = ACTIVITY_LIGHT;
            else activity = ACTIVITY_REST;

            secondsInLevel[activity]++;

            actSumSq = 0;
            actSamples = 0;
        }
    }

}

// =================================================
// API PUBLIC
// =================================================

namespace MotionSensor {

    bool begin() {

        sensorOK = initHardware();

        if (sensorOK) calibrated = calibrate();

        return sensorOK;
    }

    void update() {

        // Senzor pierdut: reincercam periodic
        if (!sensorOK) {

            static unsigned long lastRetry = 0;

            if (millis() - lastRetry >= SENSOR_RETRY_MS) {
                lastRetry = millis();
                sensorOK = initHardware();
            }

            return;
        }

        static unsigned long lastRead = 0;

        if (millis() - lastRead < MPU_PERIOD_MS) return;

        lastRead = millis();

        float a[3], g[3];

        if (!readRaw(a, g)) {

            readErrors++;
            failCount++;

            if (failCount >= MPU_MAX_FAILS) {
                Serial.println("[EROARE] MPU6500 nu mai raspunde!");
                sensorOK = false;
            }

            return;
        }

        failCount = 0;

        processSample(a, g);
    }

    MotionData data() {

        MotionData d;

        d.sensorOK = sensorOK;
        d.calibrated = calibrated;

        for (uint8_t k = 0; k < 3; k++) {
            d.acc[k] = accLP[k];
            d.gyro[k] = gyroC[k];
            d.secondsInLevel[k] = secondsInLevel[k];
        }

        d.dynamicAcc = dynAcc;
        d.activityRMS = activityRMS;
        d.activity = activity;
        d.readErrors = readErrors;

        return d;
    }

}
