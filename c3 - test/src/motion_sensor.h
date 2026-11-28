// =================================================
// motion_sensor.h - VitalSense
// MPU6500: acceleratie, giroscop, nivel de activitate.
// =================================================

#pragma once

#include "vitals.h"

namespace MotionSensor {

    // Initializeaza si calibreaza giroscopul (placa NEMISCATA ~1 s)
    bool begin();

    // Apelat din loop(); citeste senzorul la 25 Hz
    void update();

    // Ultimele valori
    MotionData data();

}
