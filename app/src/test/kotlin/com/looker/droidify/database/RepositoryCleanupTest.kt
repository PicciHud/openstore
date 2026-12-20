package com.looker.droidify.database

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.looker.droidify.database.table.DatabaseHelper
import com.looker.droidify.model.Repository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Default repositories removed from the list, and how an upgrade treats them. */
@RunWith(RobolectricTestRunner::class)
class RepositoryCleanupTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    /** The database as the previous app version left it: same name, version 6. */
    private class OldDatabaseHelper(context: Context) :
        SQLiteOpenHelper(context, "droidify", null, 6) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(Database.Schema.Repository.formatCreateTable(Database.Schema.Repository.name))
            db.execSQL(Database.Schema.Product.formatCreateTable(Database.Schema.Product.name))
            db.execSQL(Database.Schema.Category.formatCreateTable(Database.Schema.Category.name))
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    /** Builds the old database with the given (address, enabled) repositories, returns their ids. */
    private fun oldDatabaseWith(vararg repos: Pair<String, Boolean>): Map<String, Long> {
        val helper = OldDatabaseHelper(context)
        val db = helper.writableDatabase
        val ids = repos.associate { (address, enabled) ->
            address to Database.RepositoryAdapter.put(
                Repository.defaultRepository(
                    address = address,
                    name = "Test",
                    description = "",
                    enabled = enabled,
                    fingerprint = "",
                ),
                database = db,
            ).id
        }
        helper.close()
        return ids
    }

    /** Opens the database with the current helper, running the upgrade from version 6. */
    private fun upgrade(): Pair<DatabaseHelper, SQLiteDatabase> {
        val helper = DatabaseHelper(context)
        return helper to helper.writableDatabase
    }

    private fun deletedFlag(db: SQLiteDatabase, id: Long): Int =
        db.rawQuery(
            "SELECT ${Database.Schema.Repository.ROW_DELETED} FROM ${Database.Schema.Repository.name}" +
                " WHERE ${Database.Schema.Repository.ROW_ID} = ?",
            arrayOf(id.toString()),
        ).use { cursor: Cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    @Test
    fun `new installations do not include the removed repositories`() {
        val addresses = Repository.defaultRepositories.map { it.address }
        for (removed in Repository.addressesToRemove()) {
            assertFalse("$removed must not be a default anymore", removed in addresses)
        }
        // Brave Stable and TwinHelix stay
        assertTrue("https://brave-browser-apk-release.s3.brave.com/fdroid/repo" in addresses)
        assertTrue("https://fdroid.twinhelix.com/fdroid/repo" in addresses)
    }

    @Test
    fun `the removal list covers exactly the removed defaults`() {
        assertEquals(
            setOf(
                "https://brave-browser-apk-beta.s3.brave.com/fdroid/repo",
                "https://brave-browser-apk-nightly.s3.brave.com/fdroid/repo",
                "https://www.cromite.org/fdroid/repo",
                "https://f-droid.monerujo.io/fdroid/repo",
                "https://nanolx.org/fdroid/repo",
                "https://repo.netsyms.com/fdroid/repo",
                "https://raw.githubusercontent.com/chrisgch/tca/master/fdroid/repo",
                "https://guardianproject-wind.s3.amazonaws.com/fdroid/repo",
                "https://fdroid.typeblog.net",
            ),
            Repository.addressesToRemove().toSet(),
        )
        assertTrue(Repository.defaultRepositories.none { it.address in Repository.addressesToRemove() })
    }

    @Test
    fun `upgrade marks a disabled listed repository as deleted`() {
        val address = "https://www.cromite.org/fdroid/repo"
        val ids = oldDatabaseWith(address to false)
        val (helper, db) = upgrade()
        assertTrue(helper.updated)
        assertEquals(1, deletedFlag(db, ids.getValue(address)))
        helper.close()
    }

    @Test
    fun `upgrade keeps an enabled listed repository`() {
        val address = "https://www.cromite.org/fdroid/repo"
        val ids = oldDatabaseWith(address to true)
        val (helper, db) = upgrade()
        assertTrue(helper.updated)
        assertEquals(0, deletedFlag(db, ids.getValue(address)))
        helper.close()
    }

    @Test
    fun `upgrade keeps a disabled repository with an unlisted address`() {
        val address = "https://f-droid.org/repo"
        val ids = oldDatabaseWith(address to false)
        val (helper, db) = upgrade()
        assertTrue(helper.updated)
        assertEquals(0, deletedFlag(db, ids.getValue(address)))
        helper.close()
    }
}
