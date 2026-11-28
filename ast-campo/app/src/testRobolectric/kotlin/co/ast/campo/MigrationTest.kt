package co.ast.campo

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import co.ast.campo.data.AstDatabase
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Protege los datos del usuario: se crea una base con la estructura EXACTA de una versión anterior (leída de los
 * esquemas exportados por Room), se llena con proyectos y fotos, se abre con la versión actual y se comprueba que
 * no se perdió nada y que la columna nueva queda vacía y utilizable.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val app get() = ApplicationProvider.getApplicationContext<AstApp>()
    private val dbName = "migration_test.db"

    @Before fun clean() {
        app.getDatabasePath(dbName).parentFile!!.mkdirs()
        app.deleteDatabase(dbName)
    }

    private fun createOldDatabase(version: Int) {
        val schemaFile = File(System.getProperty("user.dir"), "schemas/co.ast.campo.data.AstDatabase/$version.json")
        val schema = JSONObject(schemaFile.readText()).getJSONObject("database")
        val raw = SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath(dbName), null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val e = entities.getJSONObject(i)
            val table = e.getString("tableName")
            raw.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
            val idx = e.optJSONArray("indices")
            if (idx != null) for (k in 0 until idx.length()) raw.execSQL(idx.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table))
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) raw.execSQL(setup.getString(i))

        raw.execSQL("INSERT INTO folders(id,parentId,name,createdAt) VALUES (1,NULL,'Granja Solar X',1000)")
        raw.execSQL("INSERT INTO folders(id,parentId,name,createdAt) VALUES (2,1,'Pruebas eléctricas',2000)")
        val cols = "id,folderId,mediaUri,displayName,takenAt,latitude,longitude,accuracyM,temperatureC,temperatureSource,originalPath,width,height,sizeBytes" +
            if (version >= 2) ",place" else ""
        val place = if (version >= 2) ",'Calle 72, Barranquilla'" else ""
        raw.execSQL("INSERT INTO photos($cols) VALUES (10,2,'content://media/external/images/media/10','Granja Solar X_Pruebas eléctricas_001.jpg',5000,10.96854,-74.78132,8.5,31.0,'NETWORK','/data/o/10.jpg',4000,3000,5000000$place)")
        raw.execSQL("INSERT INTO photos($cols) VALUES (11,2,'content://media/external/images/media/11','Granja Solar X_Pruebas eléctricas_002.jpg',6000,NULL,NULL,NULL,NULL,'NONE',NULL,4000,3000,4800000${if (version >= 2) ",NULL" else ""})")
        raw.version = version
        raw.close()
    }

    private fun openWithCurrentVersion() =
        Room.databaseBuilder(app, AstDatabase::class.java, dbName).addMigrations(*AstDatabase.ALL_MIGRATIONS).allowMainThreadQueries().build()

    private fun assertDataSurvived(db: AstDatabase, expectPlace: Boolean) = runBlocking {
        val folders = db.folders().getAll().sortedBy { it.id }
        assertEquals(listOf("Granja Solar X", "Pruebas eléctricas"), folders.map { it.name })
        assertEquals(1L, folders[1].parentId)
        val a = db.photos().get(10)!!
        assertEquals("Granja Solar X_Pruebas eléctricas_001.jpg", a.displayName)
        assertEquals(10.96854, a.latitude!!, 0.0)
        assertEquals(31.0, a.temperatureC!!, 0.0)
        assertEquals("NETWORK", a.temperatureSource)
        assertEquals("/data/o/10.jpg", a.originalPath)
        assertEquals(4000, a.width)
        assertEquals(if (expectPlace) "Calle 72, Barranquilla" else null, a.place)
        assertNull(a.note)
        val b = db.photos().get(11)!!
        assertNull(b.latitude); assertNull(b.note)
        // la columna nueva funciona sobre datos viejos
        db.photos().setNote(10, "Revisar el aislamiento")
        assertEquals("Revisar el aislamiento", db.photos().get(10)!!.note)
        assertNull(db.photos().get(11)!!.note)
        assertEquals(2, db.photos().inFolders(listOf(2)).size)
    }

    @Test fun upgradesFromVersion2KeepingEverything() {
        createOldDatabase(2)
        val db = openWithCurrentVersion()
        assertDataSurvived(db, expectPlace = true)
        db.close()
    }

    @Test fun upgradesFromVersion1OfTheOriginalRelease() {
        createOldDatabase(1)
        val db = openWithCurrentVersion()
        assertDataSurvived(db, expectPlace = false)
        db.close()
    }

    @Test fun reopeningAfterUpgradeKeepsTheNote() = runBlocking {
        createOldDatabase(2)
        openWithCurrentVersion().also { it.photos().setNote(10, "Nota persistente"); it.close() }
        val again = openWithCurrentVersion()
        assertEquals("Nota persistente", again.photos().get(10)!!.note)
        again.close()
    }
}
