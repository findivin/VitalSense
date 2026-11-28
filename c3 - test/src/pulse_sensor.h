// =================================================
// pulse_sensor.h - VitalSense
// MAX30102: puls (BPM), SpO2 estimat, indice de perfuzie.
// =================================================

#pragma once

#include "vitals.h"

namespace PulseSensor {

    // Porneste magistrala I2C hardware si configureaza senzorul
    bool begin();

    // Apelat din loop() cat mai des; goleste FIFO-ul senzorului
    void update();

    PulseData data();

}
