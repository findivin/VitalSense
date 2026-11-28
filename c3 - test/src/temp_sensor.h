// =================================================
// temp_sensor.h - VitalSense
// DS18B20: temperatura pielii (filtrata, cu detectie de stabilitate).
// =================================================

#pragma once

#include "vitals.h"

namespace TempSensor {

    bool begin();

    // Apelat din loop(); nu blocheaza (conversie asincrona)
    void update();

    TempData data();

}
