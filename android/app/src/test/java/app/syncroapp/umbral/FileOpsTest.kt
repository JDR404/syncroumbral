package app.syncroapp.umbral

import android.content.Context
import android.os.Environment
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowEnvironment
import java.io.File

/** Archivos pedidos por el PC, en Android 8, 11 y 15. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 35])
class FileOpsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val root: File get() = Environment.getExternalStorageDirectory().canonicalFile

    @Before
    fun allow() {
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED)
        ShadowEnvironment.addExternalDir("interno") // sin él, Android 11+ no sabe qué volumen comprobar
        setManager(true)
        root.mkdirs()
    }

    /** «Acceso a todos los archivos» de Android 11+, tal como lo guarda el sistema. */
    private fun setManager(on: Boolean) {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.app.AppOpsManager::class.java)).setMode(
            "android:manage_external_storage", android.os.Process.myUid(), ctx.packageName,
            if (on) android.app.AppOpsManager.MODE_ALLOWED else android.app.AppOpsManager.MODE_ERRORED,
        )
    }

    @After
    fun clean() {
        root.listFiles()?.forEach { it.deleteRecursively() }
    }

    private fun op(name: String, vararg args: Pair<String, Any>) =
        FileOps.handle(ctx, name, JSONObject().apply { args.forEach { put(it.first, it.second) } })

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private fun upload(path: String, data: ByteArray, chunk: Int = 1 shl 20) {
        var off = 0
        do {
            val n = minOf(chunk, data.size - off)
            op("write", "path" to path, "offset" to off.toLong(), "data" to b64(data.copyOfRange(off, off + n)), "final" to (off + n == data.size))
            off += n
        } while (off < data.size)
    }

    @Test
    fun emptyAndLargeFilesArriveIntact() {
        upload("vacío.bin", ByteArray(0))
        assertEquals(0L, File(root, "vacío.bin").length())
        val big = ByteArray(5 * 1024 * 1024 + 7) { (it * 31).toByte() }
        upload("fotos/grande — ñ 漢字.bin", big)
        assertArrayEquals(big, File(root, "fotos/grande — ñ 漢字.bin").readBytes())
        // La lectura nunca devuelve más que el tope por petición.
        val r = op("read", "path" to "fotos/grande — ñ 漢字.bin", "offset" to 0L, "len" to Int.MAX_VALUE)
        assertEquals(2 * 1024 * 1024, r.getInt("n"))
        assertFalse(r.getBoolean("eof"))
    }

    @Test
    fun interruptedUploadNeverLeavesAFinalFileAndAbortKeepsTheOriginal() {
        File(root, "a.txt").writeText("original")
        op("write", "path" to "a.txt", "offset" to 0L, "data" to b64("nue".toByteArray()), "final" to false)
        assertEquals("original", File(root, "a.txt").readText())
        assertEquals("los temporales no se listan", 1, op("ls", "path" to "").getJSONArray("items").length())
        op("abort", "path" to "a.txt")
        assertEquals("original", File(root, "a.txt").readText())
        assertEquals(1, root.listFiles()!!.size)
    }

    @Test
    fun nothingEscapesTheSharedStorage() {
        for (bad in listOf("..", "../x", "a/../../x", "/../../etc/hosts", "..\\..\\x")) {
            val e = runCatching { FileOps.resolve(bad) }
            // En este sistema de pruebas «\» puede ser un nombre corriente: lo que importa es que nunca salga de la raíz.
            e.getOrNull()?.let { assertTrue(bad, it.path.startsWith(root.path + File.separator)) }
        }
        assertThrows(IllegalArgumentException::class.java) { op("delete", "path" to "") }
        assertThrows(IllegalArgumentException::class.java) { op("rename", "path" to "", "name" to "x") }
        File(root, "a").writeText("1")
        for (n in listOf("", "  ", "b/c", "..\\c")) {
            assertThrows(n, IllegalArgumentException::class.java) { op("rename", "path" to "a", "name" to n) }
        }
    }

    @Test
    fun renameNeverOverwritesAndAFolderIsNotReplacedByAFile() {
        File(root, "a").writeText("1")
        File(root, "b").writeText("2")
        assertThrows(IllegalStateException::class.java) { op("rename", "path" to "a", "name" to "b") }
        assertEquals("2", File(root, "b").readText())
        File(root, "carpeta").mkdir()
        assertThrows(IllegalArgumentException::class.java) {
            op("write", "path" to "carpeta", "offset" to 0L, "data" to "", "final" to true)
        }
        assertTrue(File(root, "carpeta").isDirectory)
    }

    @Test
    @Config(sdk = [30, 35])
    fun revokingFileAccessStopsEveryOperation() {
        File(root, "a").writeText("1")
        setManager(false)
        for (name in listOf("ls", "read", "write", "delete", "rename", "mkdir", "abort")) {
            assertThrows(name, IllegalStateException::class.java) { op(name, "path" to "a") }
        }
        assertTrue(File(root, "a").exists())
    }
}
