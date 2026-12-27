package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.web.SavedLogin
import com.example.data.web.SavedLoginStore
import com.example.data.web.SecretBox
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavedLoginStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private class ReversingBox(var broken: Boolean = false) : SecretBox {
        override fun seal(plain: String) = plain.reversed()
        override fun open(sealed: String): String {
            check(!broken) { "key is gone" }
            return sealed.reversed()
        }
    }

    // One test: the DataStore behind the class is a process-wide singleton.
    @Test
    fun `saves sealed, survives a lost key, and clears`() = runBlocking {
        val box = ReversingBox()
        val store = SavedLoginStore(context, box)
        assertNull(store.load())

        store.save(SavedLogin("minh", "matkhau-123"))
        assertEquals(SavedLogin("minh", "matkhau-123"), store.load())

        val file = File(context.filesDir, "datastore/hh3d_saved_login.preferences_pb")
        assertTrue(file.exists())
        assertFalse(file.readText(Charsets.ISO_8859_1).contains("matkhau-123"))
        assertFalse(SavedLogin("minh", "matkhau-123").toString().contains("matkhau"))

        box.broken = true
        assertNull(store.load())
        box.broken = false

        store.clear()
        assertNull(store.load())
    }

    @Test
    fun `backup rules leave out the login and the web session`() {
        val resources = context.resources
        listOf(com.example.R.xml.backup_rules to 1, com.example.R.xml.data_extraction_rules to 2).forEach { (id, sections) ->
            val excluded = mutableListOf<String>()
            val parser = resources.getXml(id)
            while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "exclude") {
                    excluded += parser.getAttributeValue(null, "path")
                }
            }
            assertEquals(sections, excluded.count { it == "datastore/hh3d_saved_login.preferences_pb" })
            assertEquals(sections, excluded.count { it == "datastore/hh3d_web_session.preferences_pb" })
        }
    }
}
