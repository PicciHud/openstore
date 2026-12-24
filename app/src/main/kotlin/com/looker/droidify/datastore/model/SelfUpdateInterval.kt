package com.looker.droidify.datastore.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@Serializable(with = SelfUpdateIntervalSerializer::class)
enum class SelfUpdateInterval(val duration: Duration) {
    HOURLY(1.hours),
    EVERY_6_HOURS(6.hours),
    EVERY_12_HOURS(12.hours),
    DAILY(1.days),
    WEEKLY(7.days),
    ;

    companion object {
        fun fromStoredName(name: String?): SelfUpdateInterval =
            entries.firstOrNull { it.name == name } ?: DAILY
    }
}

object SelfUpdateIntervalSerializer : KSerializer<SelfUpdateInterval> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        "com.looker.droidify.datastore.model.SelfUpdateInterval",
        PrimitiveKind.STRING,
    )

    override fun serialize(encoder: Encoder, value: SelfUpdateInterval) =
        encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): SelfUpdateInterval =
        SelfUpdateInterval.fromStoredName(decoder.decodeString())
}
