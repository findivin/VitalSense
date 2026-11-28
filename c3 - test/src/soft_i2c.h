// =================================================
// soft_i2c.h - VitalSense
// I2C implementat "de mana" pe 2 pini oarecare (bit-banging).
// Folosit pentru MPU6500, pentru ca ESP32-C3 are un singur
// controler I2C hardware, ocupat de MAX30102.
// =================================================

#pragma once

#include <Arduino.h>

class SoftI2C {
public:
    SoftI2C(uint8_t sdaPin, uint8_t sclPin);

    // Elibereaza liniile (pull-up)
    void begin();

    // Scrie un registru. Intoarce true daca dispozitivul a confirmat (ACK).
    bool writeRegister(uint8_t addr, uint8_t reg, uint8_t value);

    // Citeste 'length' registre consecutive incepand cu 'reg'.
    bool readRegisters(uint8_t addr, uint8_t reg, uint8_t *buffer, uint8_t length);

private:
    uint8_t _sda;
    uint8_t _scl;

    void sdaRelease();
    void sdaLow();
    void sclRelease();
    void sclLow();
    void delayHalfBit();

    void start();
    void stop();
    bool writeByte(uint8_t data);
    uint8_t readByte(bool sendAck);
};
