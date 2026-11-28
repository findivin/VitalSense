#include <Arduino.h>
#include <Wire.h>
#include <MAX30105.h>
#include <OneWire.h>
#include <DallasTemperature.h>

// =================================================
// VITALSENSE V1.1 - ESP32-C3 MINI
// =================================================

// MPU6500 - I2C SOFTWARE
#define MPU_SDA 4
#define MPU_SCL 5
#define MPU_ADDR 0x68

// MAX30102 - I2C HARDWARE
#define MAX_SDA 6
#define MAX_SCL 8

// DS18B20 - ONEWIRE
#define DS_PIN 10

// =================================================
// MAX30102
// =================================================

MAX30105 maxSensor;

bool maxOK = false;

// Pune 1 ca sa vezi semnalul filtrat (pentru debug / grafic)
#define DEBUG_PPG 0

// Configuratie: 400 esantioane/s, media a cate 4 => 100 Hz efectiv
const float PPG_FS = 100.0;               // frecventa efectiva [Hz]
const float SAMPLE_MS = 1000.0 / PPG_FS;  // 10 ms intre esantioane

// Praguri
const uint32_t FINGER_THRESHOLD = 50000;  // sub asta: deget absent
const uint32_t SATURATION_LEVEL = 250000; // ADC 18 biti satureaza la 262143
const float MIN_IBI_MS = 333;             // 180 BPM
const float MAX_IBI_MS = 1500;            // 40 BPM
const float IBI_TOLERANCE = 0.25;         // +/- 25% fata de mediana
const unsigned long SETTLE_SAMPLES = 150; // 1.5 s stabilizare filtre

// Filtre (float, ca sa nu pierdem precizie)
float ppgDC = 0;      // componenta continua (nivelul mediu)
float ppgLP = 0;      // semnal pulsatil filtrat
float ppgPrev1 = 0;   // ultimele 2 valori, pentru detectia varfului
float ppgPrev2 = 0;
float peakAmp = 0;    // amplitudinea medie a varfurilor (prag adaptiv)

// Timp masurat in esantioane, nu cu millis()
unsigned long sampleCount = 0;
unsigned long fingerSince = 0;
unsigned long lastBeatSample = 0;
bool fingerPresent = false;

// Intervale intre batai (IBI = inter-beat interval)
const byte IBI_SIZE = 8;
float ibiBuffer[IBI_SIZE];
byte ibiCount = 0;
byte ibiIndex = 0;
byte consecutiveRejects = 0;

unsigned long beatsAccepted = 0;
unsigned long beatsRejected = 0;

float bpm = 0;        // BPM filtrat (media IBI acceptate)
bool bpmStable = false;

uint32_t irValue = 0;
uint32_t redValue = 0;

// =================================================
// DS18B20
// =================================================

OneWire oneWire(DS_PIN);
DallasTemperature tempSensor(&oneWire);

bool dsOK = false;
float temperature = NAN;

unsigned long tempRequestTime = 0;
bool tempPending = false;

const unsigned long TEMP_INTERVAL = 250;

// =================================================
// MPU6500 - I2C SOFTWARE
// =================================================

bool mpuOK = false;

// Elibereaza linia SDA
void sdaRelease() {
    pinMode(MPU_SDA, INPUT_PULLUP);
}

// Trage SDA la LOW
void sdaLow() {
    digitalWrite(MPU_SDA, LOW);
    pinMode(MPU_SDA, OUTPUT);
}

// Elibereaza linia SCL
void sclRelease() {
    pinMode(MPU_SCL, INPUT_PULLUP);
}

// Trage SCL la LOW
void sclLow() {
    digitalWrite(MPU_SCL, LOW);
    pinMode(MPU_SCL, OUTPUT);
}

// Intarziere I2C
void i2cDelay() {
    delayMicroseconds(5);
}

// START
void softI2CStart() {
    sdaRelease();
    sclRelease();
    i2cDelay();

    sdaLow();
    i2cDelay();

    sclLow();
}

// STOP
void softI2CStop() {
    sdaLow();
    i2cDelay();

    sclRelease();
    i2cDelay();

    sdaRelease();
    i2cDelay();
}

// Scriere byte
bool softI2CWrite(byte data) {

    for (int i = 7; i >= 0; i--) {

        if (data & (1 << i)) {
            sdaRelease();
        } else {
            sdaLow();
        }

        i2cDelay();

        sclRelease();
        i2cDelay();

        sclLow();
    }

    // Citire ACK
    sdaRelease();
    i2cDelay();

    sclRelease();
    i2cDelay();

    bool ack = (digitalRead(MPU_SDA) == LOW);

    sclLow();

    return ack;
}

// Citire byte
byte softI2CRead(bool sendAck) {

    byte data = 0;

    sdaRelease();

    for (int i = 7; i >= 0; i--) {

        sclRelease();
        i2cDelay();

        if (digitalRead(MPU_SDA)) {
            data |= (1 << i);
        }

        sclLow();
        i2cDelay();
    }

    // ACK sau NACK
    if (sendAck) {
        sdaLow();
    } else {
        sdaRelease();
    }

    sclRelease();
    i2cDelay();

    sclLow();

    sdaRelease();

    return data;
}

// Scriere registru MPU
bool mpuWriteRegister(byte reg, byte value) {

    softI2CStart();

    bool ok = softI2CWrite(MPU_ADDR << 1);

    ok &= softI2CWrite(reg);

    ok &= softI2CWrite(value);

    softI2CStop();

    return ok;
}

// Citire registru MPU
bool mpuReadRegisters(
    byte reg,
    byte *buffer,
    byte length
) {

    softI2CStart();

    if (!softI2CWrite(MPU_ADDR << 1)) {
        softI2CStop();
        return false;
    }

    if (!softI2CWrite(reg)) {
        softI2CStop();
        return false;
    }

    // Repeated START
    softI2CStart();

    if (!softI2CWrite((MPU_ADDR << 1) | 1)) {
        softI2CStop();
        return false;
    }

    for (byte i = 0; i < length; i++) {
        buffer[i] = softI2CRead(i < length - 1);
    }

    softI2CStop();

    return true;
}

// Citire valoare pe 16 biti
int16_t combineBytes(byte highByte, byte lowByte) {

    return (int16_t)((highByte << 8) | lowByte);
}

// =================================================
// INITIALIZARE MPU6500
// =================================================

bool initMPU() {

    pinMode(MPU_SDA, INPUT_PULLUP);
    pinMode(MPU_SCL, INPUT_PULLUP);

    delay(50);

    byte identity = 0;

    if (!mpuReadRegisters(0x75, &identity, 1)) {
        Serial.println("[EROARE] MPU6500 nu raspunde!");
        return false;
    }

    Serial.print("MPU6500 WHO_AM_I: 0x");
    Serial.println(identity, HEX);

    if (identity != 0x70) {
        Serial.println("[EROARE] Identificare MPU6500 invalida!");
        return false;
    }

    // Trezire senzor
    if (!mpuWriteRegister(0x6B, 0x00)) {
        return false;
    }

    delay(100);

    // Accelerometru +/- 2g
    mpuWriteRegister(0x1C, 0x00);

    // Giroscop +/- 250 grade/s
    mpuWriteRegister(0x1B, 0x00);

    Serial.println("[OK] MPU6500 initializat!");

    return true;
}

// =================================================
// CITIRE MPU6500
// =================================================

bool readMPU(
    float &ax,
    float &ay,
    float &az,
    float &gx,
    float &gy,
    float &gz
) {

    byte data[14];

    if (!mpuReadRegisters(0x3B, data, 14)) {
        return false;
    }

    int16_t rawAX = combineBytes(data[0], data[1]);
    int16_t rawAY = combineBytes(data[2], data[3]);
    int16_t rawAZ = combineBytes(data[4], data[5]);

    int16_t rawGX = combineBytes(data[8], data[9]);
    int16_t rawGY = combineBytes(data[10], data[11]);
    int16_t rawGZ = combineBytes(data[12], data[13]);

    ax = rawAX / 16384.0;
    ay = rawAY / 16384.0;
    az = rawAZ / 16384.0;

    gx = rawGX / 131.0;
    gy = rawGY / 131.0;
    gz = rawGZ / 131.0;

    return true;
}

// =================================================
// INITIALIZARE MAX30102
// =================================================

bool initMAX() {

    if (!maxSensor.begin(Wire, I2C_SPEED_STANDARD)) {

        Serial.println("[EROARE] MAX30102 nedetectat!");

        return false;
    }

    maxSensor.setup(
        0x3F,   // Curent LED ~12.6 mA
        4,      // Media a 4 esantioane
        2,      // Mod SpO2: RED + IR
        400,    // 400 esantioane/s => 100 Hz dupa mediere
        411,    // Pulse width 411 us (rezolutie 18 biti)
        16384   // ADC range maxim
    );

    Serial.println("[OK] MAX30102 initializat!");

    return true;
}

// =================================================
// PROCESARE MAX30102
// =================================================

// Reseteaza tot calculul de puls (deget ridicat)
void resetPulse() {

    ibiCount = 0;
    ibiIndex = 0;
    consecutiveRejects = 0;
    peakAmp = 0;
    ppgLP = ppgPrev1 = ppgPrev2 = 0;
    bpm = 0;
    bpmStable = false;
}

// Mediana intervalelor salvate
float ibiMedian() {

    float sorted[IBI_SIZE];

    for (byte i = 0; i < ibiCount; i++) {
        sorted[i] = ibiBuffer[i];
    }

    // Insertion sort (maxim 8 elemente)
    for (byte i = 1; i < ibiCount; i++) {

        float key = sorted[i];
        int j = i - 1;

        while (j >= 0 && sorted[j] > key) {
            sorted[j + 1] = sorted[j];
            j--;
        }

        sorted[j + 1] = key;
    }

    return sorted[ibiCount / 2];
}

// Valideaza un interval nou intre batai
void handleBeat(float ibiMs) {

    // 1. Limite fiziologice
    if (ibiMs < MIN_IBI_MS || ibiMs > MAX_IBI_MS) {
        beatsRejected++;
        return;
    }

    // 2. Comparatie cu mediana (dupa ce avem cel putin 3 intervale)
    if (ibiCount >= 3) {

        float median = ibiMedian();

        if (fabs(ibiMs - median) > IBI_TOLERANCE * median) {

            beatsRejected++;
            consecutiveRejects++;

            // Daca ritmul chiar s-a schimbat, o luam de la capat
            if (consecutiveRejects >= 3) {
                ibiCount = 0;
                ibiIndex = 0;
                consecutiveRejects = 0;
                bpmStable = false;
            }

            return;
        }
    }

    // 3. Interval acceptat
    consecutiveRejects = 0;
    beatsAccepted++;

    ibiBuffer[ibiIndex] = ibiMs;
    ibiIndex = (ibiIndex + 1) % IBI_SIZE;

    if (ibiCount < IBI_SIZE) ibiCount++;

    float sum = 0;

    for (byte i = 0; i < ibiCount; i++) {
        sum += ibiBuffer[i];
    }

    bpm = 60000.0 / (sum / ibiCount);
    bpmStable = (ibiCount >= 5);
}

// Prelucreaza un esantion IR (apelat de 100 ori pe secunda)
void processPPGSample(uint32_t ir) {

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
        ppgDC = ir;               // pornim filtrul direct de la nivelul actual
        lastBeatSample = 0;
    }

    // --- Filtru 1: eliminare componenta continua (trece-sus ~0.3 Hz) ---
    ppgDC += 0.02 * (ir - ppgDC);

    // Sangele absoarbe IR => la fiecare bataie IR scade. Inversam semnul
    // ca bataia sa apara ca varf pozitiv.
    float ac = ppgDC - ir;

    // --- Filtru 2: trece-jos ~5.7 Hz (elimina zgomotul rapid) ---
    ppgLP += 0.3 * (ac - ppgLP);

#if DEBUG_PPG
    Serial.printf(">ppg:%.1f\n>prag:%.1f\n", ppgLP, peakAmp * 0.5);
#endif

    // Asteptam stabilizarea filtrelor dupa asezarea degetului
    if (sampleCount - fingerSince < SETTLE_SAMPLES) {
        ppgPrev2 = ppgPrev1;
        ppgPrev1 = ppgLP;
        return;
    }

    // --- Detectie varf: esantionul anterior e maxim local ---
    bool isPeak = (ppgPrev1 > ppgPrev2) && (ppgPrev1 >= ppgLP);

    if (isPeak && ppgPrev1 > 0) {

        float sinceLast = (sampleCount - 1 - lastBeatSample) * SAMPLE_MS;

        // Prag adaptiv: varful trebuie sa aiba macar jumatate din
        // amplitudinea obisnuita; perioada refractara 333 ms
        if (ppgPrev1 > peakAmp * 0.5 && sinceLast >= MIN_IBI_MS) {

            // Adaptam amplitudinea de referinta
            if (peakAmp == 0) peakAmp = ppgPrev1;
            else peakAmp += 0.2 * (ppgPrev1 - peakAmp);

            if (lastBeatSample != 0) {
                handleBeat(sinceLast);
            }

            lastBeatSample = sampleCount - 1;
        }
    }

    // Daca nu mai gasim batai, coboram treptat pragul
    if ((sampleCount - lastBeatSample) * SAMPLE_MS > MAX_IBI_MS) {
        peakAmp *= 0.99;
    }

    ppgPrev2 = ppgPrev1;
    ppgPrev1 = ppgLP;
}

void processMAX() {

    if (!maxOK) return;

    maxSensor.check();

    while (maxSensor.available()) {

        irValue = maxSensor.getFIFOIR();
        redValue = maxSensor.getFIFORed();

        processPPGSample(irValue);

        maxSensor.nextSample();
    }
}
// =================================================
// INITIALIZARE DS18B20
// =================================================

bool initDS() {

    tempSensor.begin();

    if (tempSensor.getDeviceCount() == 0) {

        Serial.println("[EROARE] DS18B20 nedetectat!");

        return false;
    }

    tempSensor.setResolution(10);

    tempSensor.setWaitForConversion(false);

    tempSensor.requestTemperatures();

    tempRequestTime = millis();

    tempPending = true;

    Serial.println("[OK] DS18B20 initializat!");

    return true;
}

// =================================================
// PROCESARE TEMPERATURA
// =================================================

void processTemperature() {

    if (!dsOK) return;

    if (
        tempPending &&
        millis() - tempRequestTime >= TEMP_INTERVAL
    ) {

        float newTemperature =
            tempSensor.getTempCByIndex(0);

        if (
            newTemperature != DEVICE_DISCONNECTED_C &&
            newTemperature >= -55 &&
            newTemperature <= 125
        ) {

            temperature = newTemperature;
        }

        tempSensor.requestTemperatures();

        tempRequestTime = millis();
    }
}

// =================================================
// AFISARE DATE
// =================================================

void printData() {

    Serial.println();
    Serial.println("====================================");
    Serial.println("        VITALSENSE DATA");
    Serial.println("====================================");

    // MAX30102
    Serial.println("\n[MAX30102 - PULS]");

    if (maxOK) {

        Serial.print("IR: ");
        Serial.println(irValue);

        Serial.print("RED: ");
        Serial.println(redValue);

        if (!fingerPresent) {

            Serial.println("Aseaza degetul pe senzor.");

        } else if (irValue > SATURATION_LEVEL) {

            Serial.println("[ATENTIE] Semnal saturat - apasa mai usor.");

        } else if (!bpmStable) {

            Serial.printf(
                "Se masoara... (%d/5 batai valide)\n",
                ibiCount
            );

        } else {

            Serial.printf("BPM: %.0f\n", bpm);
        }

        Serial.printf(
            "Batai acceptate: %lu | respinse: %lu\n",
            beatsAccepted, beatsRejected
        );

    } else {
        Serial.println("Senzor indisponibil.");
    }

    // MPU6500
    Serial.println("\n[MPU6500 - MISCARE]");

    if (mpuOK) {

        float ax, ay, az;
        float gx, gy, gz;

        if (readMPU(ax, ay, az, gx, gy, gz)) {

            Serial.printf(
                "Accel: X %.2f | Y %.2f | Z %.2f g\n",
                ax, ay, az
            );

            Serial.printf(
                "Gyro: X %.2f | Y %.2f | Z %.2f grade/s\n",
                gx, gy, gz
            );

        } else {

            Serial.println("Eroare citire MPU6500.");
        }

    } else {
        Serial.println("Senzor indisponibil.");
    }

    // DS18B20
    Serial.println("\n[DS18B20 - TEMPERATURA]");

    if (dsOK && !isnan(temperature)) {

        Serial.print("Temperatura: ");
        Serial.print(temperature, 2);
        Serial.println(" C");

    } else {

        Serial.println("Temperatura indisponibila.");
    }

    Serial.println("====================================");
}

// =================================================
// SETUP
// =================================================

void setup() {

    Serial.begin(115200);

    delay(2000);

    Serial.println();
    Serial.println("====================================");
    Serial.println("      VITALSENSE SYSTEM V1.1");
    Serial.println("           ESP32-C3 MINI");
    Serial.println("====================================");

    Serial.println("\nInitializare senzori...\n");

    // MAX30102 pe magistrala hardware GPIO 6/8
    Wire.begin(MAX_SDA, MAX_SCL);
    Wire.setClock(100000);

    delay(100);

    maxOK = initMAX();

    // MPU6500 pe magistrala software GPIO 4/5
    mpuOK = initMPU();

    // DS18B20 pe GPIO 10
    dsOK = initDS();

    Serial.println("\n========== STATUS SISTEM ==========");

    Serial.printf("MPU6500: %s\n", mpuOK ? "OK" : "EROARE");
    Serial.printf("MAX30102: %s\n", maxOK ? "OK" : "EROARE");
    Serial.printf("DS18B20: %s\n", dsOK ? "OK" : "EROARE");

    Serial.println("===================================");

}

// =================================================
// LOOP
// =================================================

void loop() {

    // Citire continua MAX30102
    processMAX();

    // Citire temperatura asincrona
    processTemperature();

    // Afisare la fiecare secunda
    static unsigned long lastPrint = 0;

    if (millis() - lastPrint >= 1000) {

        lastPrint = millis();

        printData();
    }
}