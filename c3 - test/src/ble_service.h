// =================================================
// ble_service.h - VitalSense
// ESP32 ca server BLE: trimite datele senzorilor catre telefon.
// =================================================

#pragma once

#include "vitals.h"

namespace BleService {

    // Porneste BLE si incepe advertising-ul ("ma vede telefonul")
    void begin();

    // Apelat din loop(); reporneste advertising-ul dupa deconectare
    void update();

    // Trimite un pachet nou (notify + actualizeaza valoarea pentru READ)
    void publish(const Vitals &v);

    bool isConnected();
    uint32_t packetsSent();

}
