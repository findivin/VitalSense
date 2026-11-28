// =================================================
// pulse_sensor.cpp - VitalSense
//
// Lantul de prelucrare (100 Hz):
//   IR/RED brut -> eliminare DC -> trece-jos 2 etape -> detectie varf
//   -> validare interval (IBI) -> BPM
//   -> raport R pe ciclu -> SpO2 (curba Maxim, necalibrata)
// =================================================

#include "pulse_sensor.h"
#include "config.h"

#include <Wire.h>
#include <MAX30105.h>

namespace {

    MAX30105 sensor;

    bool sensorOK = false;

    // Filtre
    float ppgDC = 0, ppgLP1 = 0, ppgLP = 0;
    float redDC = 0, redLP1 = 0, redLP = 0;
    float ppgPrev1 = 0, ppgPrev2 = 0;
    float peakAmp = 0;               // prag adaptiv
    float perfusionIndex = 0;

    // Timp in esantioane (nu millis(): FIFO-ul livreaza in pachete)
    unsigned long sampleCount = 0;
    unsigned long fingerSince = 0;
    unsigned long lastBeatSample = 0;
    unsigned long lastAcceptedSample = 0;
    bool fingerPresent = false;

    // Intervale intre batai
    float ibiBuffer[IBI_SIZE];
    uint8_t ibiCount = 0;
    uint8_t ibiIndex = 0;
    uint8_t consecutiveRejects = 0;
    uint32_t beatsAccepted = 0;
    uint32_t beatsRejected = 0;

    float bpm = 0;
    bool bpmStable = false;

    // Extremele ciclului cardiac curent
    float cycleIrMax = -1e9, cycleIrMin = 1e9;
    float cycleRedMax = -1e9, cycleRedMin = 1e9;

    // SpO2
    float rBuffer[R_SIZE];
    uint8_t rCount = 0;
    uint8_t rIndex = 0;
    float ratioR = 0;
    float spo2 = 0;
    bool spo2Valid = false;

    uint32_t irValue = 0;
    uint32_t redValue = 0;

    // ---------------------------------------------

    bool initHardware() {

        if (!sensor.begin(Wire, I2C_SPEED_STANDARD)) {
            Serial.println("[EROARE] MAX30102 nedetectat!");
            return false;
        }

        sensor.setup(
            0x3F,   // curent LED ~12.6 mA
            4,      // media a 4 esantioane
            2,      // mod SpO2: RED + IR
            400,    // 400 esantioane/s => 100 Hz dupa mediere
            411,    // pulse width 411 us (18 biti)
            16384   // ADC range maxim
        );

        Serial.println("[OK] MAX30102 initializat!");

        return true;
    }

    void resetPulse() {

        ibiCount = ibiIndex = consecutiveRejects = 0;
        peakAmp = 0;
        ppgLP1 = ppgLP = ppgPrev1 = ppgPrev2 = 0;
        perfusionIndex = 0;
        bpm = 0;
        bpmStable = false;

        redLP1 = redLP = 0;
        rCount = rIndex = 0;
        ratioR = 0;
        spo2 = 0;
        spo2Valid = false;
    }

    // Mediana unui vector mic (maxim 8 elemente)
    float medianOf(const float *values, uint8_t count) {

        float sorted[8];

        for (uint8_t i = 0; i < count; i++) sorted[i] = values[i];

        for (uint8_t i = 1; i < count; i++) {

            float key = sorted[i];
            int j = i - 1;

            while (j >= 0 && sorted[j] > key) {
                sorted[j + 1] = sorted[j];
                j--;
            }

            sorted[j + 1] = key;
        }

        return sorted[count / 2];
    }

    void resetCycle() {
        cycleIrMax = cycleRedMax = -1e9;
        cycleIrMin = cycleRedMin = 1e9;
    }

    // SpO2 din ciclul cardiac care tocmai s-a incheiat
    void handleSpO2Cycle() {

        float acIr = cycleIrMax - cycleIrMin;
        float acRed = cycleRedMax - cycleRedMin;

        if (acIr <= 0 || acRed <= 0 || ppgDC <= 0 || redDC <= 0) return;

        // Ratio of ratios
        float r = (acRed / redDC) / (acIr / ppgDC);

        if (r < 0.02 || r > 1.84) return;                              // in afara tabelei Maxim
        if (perfusionIndex < PI_MIN || perfusionIndex > PI_MAX) return; // slab / miscare

        if (rCount >= 3 && fabs(r - medianOf(rBuffer, rCount)) > R_TOLERANCE) {
            return;                                                     // artefact
        }

        rBuffer[rIndex] = r;
        rIndex = (rIndex + 1) % R_SIZE;
        if (rCount < R_SIZE) rCount++;

        ratioR = medianOf(rBuffer, rCount);

        // Curba empirica Maxim (comentariu din spo2_algorithm.cpp)
        float s = -45.060 * ratioR * ratioR + 30.354 * ratioR + 94.845;
        if (s > 100) s = 100;

        spo2 = s;
        spo2Valid = (rCount >= R_SIZE) && (s >= SPO2_MIN_VALID);
    }

    // Valideaza un interval nou; true daca bataia e acceptata
    bool handleBeat(float ibiMs) {

        // 1. Limite fiziologice
        if (ibiMs < MIN_IBI_MS || ibiMs > MAX_IBI_MS) {
            beatsRejected++;
            return false;
        }

        // 2. Comparatie cu mediana
        if (ibiCount >= 3) {

            float median = medianOf(ibiBuffer, ibiCount);

            if (fabs(ibiMs - median) > IBI_TOLERANCE * median) {

                beatsRejected++;
                consecutiveRejects++;

                // Ritmul chiar s-a schimbat => de la capat
                if (consecutiveRejects >= 3) {
                    ibiCount = ibiIndex = consecutiveRejects = 0;
                    bpmStable = false;
                }

                return false;
            }
        }

        // 3. Acceptat
        consecutiveRejects = 0;
        beatsAccepted++;

        ibiBuffer[ibiIndex] = ibiMs;
        ibiIndex = (ibiIndex + 1) % IBI_SIZE;
        if (ibiCount < IBI_SIZE) ibiCount++;

        float sum = 0;
        for (uint8_t i = 0; i < ibiCount; i++) sum += ibiBuffer[i];

        bpm = 60000.0 / (sum / ibiCount);
        bpmStable = (ibiCount >= BPM_MIN_BEATS);

        return true;
    }

    void processSample(uint32_t ir, uint32_t red) {

        sampleCount++;

        // --- Detectie deget ---
        if (ir < FINGER_THRESHOLD) {
            if (fingerPresent) {
                fingerPresent = false;
                resetPulse();
            }
            return;
        }

        if (!fingerPresent) {
            fingerPresent = true;
            fingerSince = sampleCount;
            ppgDC = ir;
            redDC = red;
            lastBeatSample = 0;
            resetCycle();
        }

        // --- Eliminare DC (trece-sus ~0.3 Hz) ---
        ppgDC += 0.02 * (ir - ppgDC);
        redDC += 0.02 * (red - redDC);

        // Inversam: bataia apare ca varf pozitiv
        float ac = ppgDC - ir;
        float redAc = redDC - red;

        // --- Trece-jos 2 etape (~3 Hz) ---
        ppgLP1 += 0.25 * (ac - ppgLP1);
        ppgLP  += 0.25 * (ppgLP1 - ppgLP);
        redLP1 += 0.25 * (redAc - redLP1);
        redLP  += 0.25 * (redLP1 - redLP);

#if DEBUG_PPG
        Serial.printf(">ppg:%.1f\n>prag:%.1f\n", ppgLP, peakAmp * 0.5);
#endif

        // Stabilizare filtre dupa asezarea degetului
        if (sampleCount - fingerSince < SETTLE_SAMPLES) {
            ppgPrev2 = ppgPrev1;
            ppgPrev1 = ppgLP;
            resetCycle();
            lastAcceptedSample = sampleCount;
            return;
        }

        // --- Detectie varf ---
        bool isPeak = (ppgPrev1 > ppgPrev2) && (ppgPrev1 >= ppgLP);

        if (isPeak) {

            float sinceLast = (sampleCount - 1 - lastBeatSample) * SAMPLE_MS;
            float prominence = ppgPrev1 - cycleIrMin;

            // Perioada refractara adaptiva (60% din intervalul obisnuit)
            float minGap = MIN_IBI_MS;

            if (ibiCount >= 3) {
                float adaptiveGap = 0.6 * medianOf(ibiBuffer, ibiCount);
                if (adaptiveGap > minGap) minGap = adaptiveGap;
            }

            if (prominence > peakAmp * 0.5 && sinceLast >= minGap) {

                if (peakAmp == 0) peakAmp = prominence;
                else peakAmp += 0.2 * (prominence - peakAmp);

                float pi = 100.0 * (cycleIrMax - cycleIrMin) / ppgDC;

                if (lastBeatSample != 0 && handleBeat(sinceLast)) {
                    perfusionIndex = pi;
                    handleSpO2Cycle();
                    lastAcceptedSample = sampleCount;
                }

                lastBeatSample = sampleCount - 1;
                resetCycle();
            }
        }

        // Extremele ciclului curent
        if (ppgLP > cycleIrMax) cycleIrMax = ppgLP;
        if (ppgLP < cycleIrMin) cycleIrMin = ppgLP;
        if (redLP > cycleRedMax) cycleRedMax = redLP;
        if (redLP < cycleRedMin) cycleRedMin = redLP;

        // Fara batai => coboram pragul treptat
        if ((sampleCount - lastBeatSample) * SAMPLE_MS > MAX_IBI_MS) {
            peakAmp *= 0.99;
        }

        // Fara bataie acceptata de 4 s => valorile vechi expira
        if ((sampleCount - lastAcceptedSample) * SAMPLE_MS > STALE_MS) {
            bpmStable = false;
            spo2Valid = false;
        }

        ppgPrev2 = ppgPrev1;
        ppgPrev1 = ppgLP;
    }

}

// =================================================
// API PUBLIC
// =================================================

namespace PulseSensor {

    bool begin() {

        Wire.begin(MAX_SDA, MAX_SCL);
        Wire.setClock(100000);
        delay(100);

        sensorOK = initHardware();

        return sensorOK;
    }

    void update() {

        if (!sensorOK) {

            static unsigned long lastRetry = 0;

            if (millis() - lastRetry >= SENSOR_RETRY_MS) {
                lastRetry = millis();
                sensorOK = initHardware();
                if (sensorOK) resetPulse();
            }

            return;
        }

        sensor.check();

        while (sensor.available()) {

            irValue = sensor.getFIFOIR();
            redValue = sensor.getFIFORed();

            processSample(irValue, redValue);

            sensor.nextSample();
        }
    }

    PulseData data() {

        PulseData d;

        d.sensorOK = sensorOK;
        d.fingerPresent = fingerPresent;
        d.saturated = irValue > SATURATION_LEVEL;

        d.ir = irValue;
        d.red = redValue;

        d.bpm = bpm;
        d.bpmValid = bpmStable && fingerPresent;
        d.signalUnstable = fingerPresent && !bpmStable && ibiCount >= BPM_MIN_BEATS;
        d.beatsCollected = ibiCount;

        d.spo2 = spo2;
        d.spo2Valid = spo2Valid && d.bpmValid;
        d.ratioR = ratioR;
        d.spo2Cycles = rCount;

        d.perfusionIndex = perfusionIndex;

        d.beatsAccepted = beatsAccepted;
        d.beatsRejected = beatsRejected;

        return d;
    }

}
