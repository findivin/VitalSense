// =================================================
// serial_report.h - VitalSense
// Afisarea datelor in Serial Monitor (pentru teste si debug).
// =================================================

#pragma once

#include "vitals.h"

namespace SerialReport {

    void print(const Vitals &v);

}
