// =================================================
// soft_i2c.cpp - VitalSense
// =================================================

#include "soft_i2c.h"

SoftI2C::SoftI2C(uint8_t sdaPin, uint8_t sclPin)
    : _sda(sdaPin), _scl(sclPin) {}

void SoftI2C::begin() {
    pinMode(_sda, INPUT_PULLUP);
    pinMode(_scl, INPUT_PULLUP);
}

// I2C foloseste "open drain": linia e trasa la LOW sau lasata libera,
// iar rezistorul de pull-up o aduce la HIGH.

void SoftI2C::sdaRelease() {
    pinMode(_sda, INPUT_PULLUP);
}

void SoftI2C::sdaLow() {
    digitalWrite(_sda, LOW);
    pinMode(_sda, OUTPUT);
}

void SoftI2C::sclRelease() {
    pinMode(_scl, INPUT_PULLUP);
}

void SoftI2C::sclLow() {
    digitalWrite(_scl, LOW);
    pinMode(_scl, OUTPUT);
}

void SoftI2C::delayHalfBit() {
    delayMicroseconds(5);
}

// START: SDA coboara in timp ce SCL e HIGH
void SoftI2C::start() {
    sdaRelease();
    sclRelease();
    delayHalfBit();

    sdaLow();
    delayHalfBit();

    sclLow();
}

// STOP: SDA urca in timp ce SCL e HIGH
void SoftI2C::stop() {
    sdaLow();
    delayHalfBit();

    sclRelease();
    delayHalfBit();

    sdaRelease();
    delayHalfBit();
}

bool SoftI2C::writeByte(uint8_t data) {

    for (int i = 7; i >= 0; i--) {

        if (data & (1 << i)) sdaRelease();
        else sdaLow();

        delayHalfBit();

        sclRelease();
        delayHalfBit();

        sclLow();
    }

    // Al 9-lea bit: dispozitivul trage SDA la LOW = ACK
    sdaRelease();
    delayHalfBit();

    sclRelease();
    delayHalfBit();

    bool ack = (digitalRead(_sda) == LOW);

    sclLow();

    return ack;
}

uint8_t SoftI2C::readByte(bool sendAck) {

    uint8_t data = 0;

    sdaRelease();

    for (int i = 7; i >= 0; i--) {

        sclRelease();
        delayHalfBit();

        if (digitalRead(_sda)) data |= (1 << i);

        sclLow();
        delayHalfBit();
    }

    // ACK = mai vreau date, NACK = ultimul byte
    if (sendAck) sdaLow();
    else sdaRelease();

    sclRelease();
    delayHalfBit();

    sclLow();
    sdaRelease();

    return data;
}

bool SoftI2C::writeRegister(uint8_t addr, uint8_t reg, uint8_t value) {

    start();

    bool ok = writeByte(addr << 1);
    ok &= writeByte(reg);
    ok &= writeByte(value);

    stop();

    return ok;
}

bool SoftI2C::readRegisters(uint8_t addr, uint8_t reg, uint8_t *buffer, uint8_t length) {

    start();

    if (!writeByte(addr << 1) || !writeByte(reg)) {
        stop();
        return false;
    }

    // Repeated START, apoi adresa cu bitul de citire
    start();

    if (!writeByte((addr << 1) | 1)) {
        stop();
        return false;
    }

    for (uint8_t i = 0; i < length; i++) {
        buffer[i] = readByte(i < length - 1);
    }

    stop();

    return true;
}
