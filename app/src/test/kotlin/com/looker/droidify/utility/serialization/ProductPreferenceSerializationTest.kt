package com.looker.droidify.utility.serialization

import com.looker.droidify.model.ProductPreference
import com.looker.droidify.utility.common.extension.Json
import com.looker.droidify.utility.common.extension.parseDictionary
import com.looker.droidify.utility.common.extension.writeDictionary
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import org.junit.jupiter.api.Test

/** Per-app preferences as stored in SharedPreferences (content/ProductPreferences.kt). */
class ProductPreferenceSerializationTest {

    private fun parse(json: String): ProductPreference =
        Json.factory.createParser(json).use { it.parseDictionary { productPreference() } }

    private fun write(preference: ProductPreference): String =
        ByteArrayOutputStream().apply {
            Json.factory.createGenerator(this).use { it.writeDictionary(preference::serialize) }
        }.toString(Charsets.UTF_8.name())

    @Test
    fun `preferences saved before the exclusion keep apps in automatic updates`() {
        assertEquals(
            ProductPreference(ignoreUpdates = true, ignoreVersionCode = 5L),
            parse("""{"ignoreUpdates":true,"ignoreVersionCode":5}"""),
        )
    }

    @Test
    fun `the exclusion from automatic updates survives a round trip`() {
        val preference = ProductPreference(false, 0L, excludeFromAutoUpdate = true)
        assertEquals(preference, parse(write(preference)))
    }
}
