package com.looker.droidify.utility.serialization

import com.fasterxml.jackson.core.JsonGenerator
import com.fasterxml.jackson.core.JsonParser
import com.looker.droidify.model.ProductPreference
import com.looker.droidify.utility.common.extension.forEachKey

fun ProductPreference.serialize(generator: JsonGenerator) {
    generator.writeBooleanField("ignoreUpdates", ignoreUpdates)
    generator.writeNumberField("ignoreVersionCode", ignoreVersionCode)
    generator.writeBooleanField("excludeFromAutoUpdate", excludeFromAutoUpdate)
}

fun JsonParser.productPreference(): ProductPreference {
    var ignoreUpdates = false
    var ignoreVersionCode = 0L
    // Absent in preferences saved before this choice existed: included in automatic updates.
    var excludeFromAutoUpdate = false
    forEachKey {
        when {
            it.boolean("ignoreUpdates") -> ignoreUpdates = valueAsBoolean
            it.number("ignoreVersionCode") -> ignoreVersionCode = valueAsLong
            it.boolean("excludeFromAutoUpdate") -> excludeFromAutoUpdate = valueAsBoolean
            else -> skipChildren()
        }
    }
    return ProductPreference(ignoreUpdates, ignoreVersionCode, excludeFromAutoUpdate)
}
