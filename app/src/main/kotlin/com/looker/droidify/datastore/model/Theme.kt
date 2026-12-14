package com.looker.droidify.datastore.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = ThemeSerializer::class)
enum class Theme {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        /**
         * The theme stored under [name]. The black themes were removed: AMOLED reads as DARK and
         * SYSTEM_BLACK as SYSTEM. An unknown name reads as SYSTEM.
         */
        fun fromStoredName(name: String?): Theme = when (name) {
            "AMOLED" -> DARK
            "SYSTEM_BLACK" -> SYSTEM
            else -> entries.firstOrNull { it.name == name } ?: SYSTEM
        }
    }
}

/** Writes the theme by name, as before; reads the removed black themes too (backups). */
object ThemeSerializer : KSerializer<Theme> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.looker.droidify.datastore.model.Theme", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Theme) = encoder.encodeString(value.name)

    override fun deserialize(decoder: Decoder): Theme = Theme.fromStoredName(decoder.decodeString())
}
