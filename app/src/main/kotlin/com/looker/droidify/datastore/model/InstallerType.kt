package com.looker.droidify.datastore.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = InstallerTypeSerializer::class)
enum class InstallerType {
    LEGACY,
    SESSION,
    SHIZUKU,
    ROOT,
    ;

    companion object {
        val Default: InstallerType
            get() = SESSION

        /** Reads old LEGACY values as SESSION; unknown or missing values use the safe default. */
        fun fromStoredName(name: String?): InstallerType = when (name) {
            "LEGACY" -> SESSION
            else -> entries.firstOrNull { it.name == name } ?: Default
        }
    }
}

/** Writes the current installer names and migrates LEGACY to SESSION when reading old state. */
object InstallerTypeSerializer : KSerializer<InstallerType> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        "com.looker.droidify.datastore.model.InstallerType",
        PrimitiveKind.STRING,
    )

    override fun serialize(encoder: Encoder, value: InstallerType) {
        val storedValue = if (value == InstallerType.LEGACY) InstallerType.SESSION else value
        encoder.encodeString(storedValue.name)
    }

    override fun deserialize(decoder: Decoder): InstallerType =
        InstallerType.fromStoredName(decoder.decodeString())
}
