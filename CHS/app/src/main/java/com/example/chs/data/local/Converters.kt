package com.example.chs.data.local

import androidx.room.TypeConverter
import com.example.chs.model.Metric
import com.example.chs.model.Source
import java.time.Instant

/** Room stocheaza doar tipuri simple; aici convertim tipurile noastre. */
class Converters {
    @TypeConverter fun instantToMillis(value: Instant): Long = value.toEpochMilli()
    @TypeConverter fun millisToInstant(value: Long): Instant = Instant.ofEpochMilli(value)

    // Salvam numele enum-ului (ex: "PULSE"), nu pozitia, ca reordonarea sa nu strice datele
    @TypeConverter fun metricToName(value: Metric): String = value.name
    @TypeConverter fun nameToMetric(value: String): Metric = Metric.valueOf(value)

    @TypeConverter fun sourceToName(value: Source): String = value.name
    @TypeConverter fun nameToSource(value: String): Source =
        Source.entries.firstOrNull { it.name == value } ?: Source.PHONE
}
