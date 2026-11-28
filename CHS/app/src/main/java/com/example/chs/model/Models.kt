package com.example.chs.model

import java.time.Instant

/** Parametrul masurat. */
enum class Metric(val title: String, val unit: String, val averageLabel: String, val disclaimer: String) {
    PULSE("Puls", "bpm", "Puls mediu", "Măsurătorile sunt orientative și nu reprezintă un diagnostic medical."),
    OXYGEN(
        "Oxigen (SpO₂)", "%", "Saturație medie",
        "SpO₂ este estimat din lumina roșie și infraroșie a senzorului, fără calibrare medicală. Valorile sunt orientative și nu reprezintă un diagnostic medical."
    ),
}

/** De unde provine o masuratoare. */
enum class Source(val label: String) {
    PHONE("Telefon"),
    DEVICE("VitalSense"),
}

data class Reading(val time: Instant, val value: Int, val source: Source = Source.PHONE)

data class Profile(val id: Long, val name: String, val age: Int?, val description: String, val isSample: Boolean)
