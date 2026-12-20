package com.looker.droidify.database

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.database.Database.jsonParse
import com.looker.droidify.database.table.DatabaseHelper
import com.looker.droidify.model.Repository
import com.looker.droidify.utility.common.extension.asSequence
import com.looker.droidify.utility.serialization.repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Repositories added after a release: the signer they pin, and how a new installation and an
 * upgrade take them.
 */
@RunWith(RobolectricTestRunner::class)
class RepositoryAdditionsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class StoredRepository(
        val enabled: Boolean,
        val deleted: Boolean,
        val address: String,
    )

    /** The database as the previous app version left it: same name, version 8. */
    private class OldDatabaseHelper(context: Context) :
        SQLiteOpenHelper(context, "droidify", null, 8) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(Database.Schema.Repository.formatCreateTable(Database.Schema.Repository.name))
            db.execSQL(Database.Schema.Product.formatCreateTable(Database.Schema.Product.name))
            db.execSQL(Database.Schema.Category.formatCreateTable(Database.Schema.Category.name))
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    @Test
    fun `the added repositories pin their signer, stay disabled and are absent from the base list`() {
        val added = Repository.newRepos()
        assertEquals(EXPECTED.keys, added.map { it.address }.toSet())
        for (repository in added) {
            assertEquals(
                "fingerprint of ${repository.address}",
                EXPECTED.getValue(repository.address),
                repository.fingerprint,
            )
            assertFalse("enabled ${repository.address}", repository.enabled)
            // A repository in both lists would be stored twice by a new installation.
            assertTrue(
                "already in the defaults: ${repository.address}",
                Repository.defaultRepositories.none { it.address == repository.address },
            )
        }
    }

    @Test
    fun `a new installation stores them once and disabled`() {
        val helper = DatabaseHelper(context)
        val stored = repositories(helper.writableDatabase)
        helper.close()

        assertEquals(stored.size, stored.distinctBy { it.address }.size)
        for (address in EXPECTED.keys) {
            val matches = stored.filter { it.address == address }
            assertEquals("stored $address", 1, matches.size)
            assertFalse("enabled $address", matches.single().enabled)
        }
        assertTrue(stored.single { it.address == "https://f-droid.org/repo" }.enabled)
    }

    @Test
    fun `an upgrade adds them once and disabled without touching a stored choice`() {
        val helper = OldDatabaseHelper(context)
        val db = helper.writableDatabase
        // A repository the user added himself, and one of the new ones he already enabled.
        db.insertRepository("https://example.test/repo", enabled = true)
        db.insertRepository("https://fdroid.hddq.org/repo", enabled = true)
        helper.close()

        val current = DatabaseHelper(context)
        val stored = repositories(current.writableDatabase)
        current.close()

        assertEquals(stored.size, stored.distinctBy { it.address }.size)
        for (address in EXPECTED.keys - "https://fdroid.hddq.org/repo") {
            val matches = stored.filter { it.address == address }
            assertEquals("stored $address", 1, matches.size)
            assertFalse("enabled $address", matches.single().enabled)
        }
        // His own repository and his choice about Restoid stay as they were.
        assertTrue(stored.single { it.address == "https://example.test/repo" }.enabled)
        assertEquals(1, stored.count { it.address == "https://fdroid.hddq.org/repo" })
        assertTrue(stored.single { it.address == "https://fdroid.hddq.org/repo" }.enabled)
    }

    private fun SQLiteDatabase.insertRepository(address: String, enabled: Boolean) {
        Database.RepositoryAdapter.put(
            Repository.defaultRepository(
                address = address,
                name = "Test",
                description = "",
                enabled = enabled,
                fingerprint = "",
            ),
            database = this,
        )
    }

    private fun repositories(db: SQLiteDatabase): List<StoredRepository> = db.query(
        Database.Schema.Repository.name,
        arrayOf(
            Database.Schema.Repository.ROW_ENABLED,
            Database.Schema.Repository.ROW_DELETED,
            Database.Schema.Repository.ROW_DATA,
        ),
        null,
        null,
        null,
        null,
        null,
    ).use { cursor: Cursor ->
        cursor.asSequence().map { row ->
            StoredRepository(
                enabled = row.getInt(0) != 0,
                deleted = row.getInt(1) != 0,
                address = row.getBlob(2).jsonParse { json -> json.repository() }.address,
            )
        }.filter { !it.deleted }.toList()
    }

    private companion object {
        /** The signer the index of each repository is checked against. */
        val EXPECTED = mapOf(
            "https://fdroid.byarchitect.org/fdroid/repo" to
                "50941BDAC56B056A520ABFA3FC7DAAB789DEE5B83B295DA54A1961C7BC8A91C9",
            "https://pimpinpumpkin.github.io/Vela/repo" to
                "F374920F2F5F38D7508D0B042125B8EAF23CF0F06FA7490280FB77115BB091DE",
            "https://fdroid.hddq.org/repo" to
                "A0B4263C095D99C34423F4171D458930CD4167C154A79D38DFC9F6EC0925A595",
        )
    }
}
