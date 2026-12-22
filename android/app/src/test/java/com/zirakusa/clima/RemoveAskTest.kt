package com.zirakusa.clima

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import com.zirakusa.clima.data.City
import com.zirakusa.clima.data.Places
import com.zirakusa.clima.data.SharedValues
import com.zirakusa.clima.mcp.RemoveAsk
import com.zirakusa.clima.mcp.RemovePlaceReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** weather_place_remove asks on the phone: the notification removes nothing; only its «Quitar» does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "es")
class RemoveAskTest {
    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val quito = City(3652462, "Quito", -0.2299, -78.5249, "Pichincha", "Ecuador")
    private val loja = City(3654665, "Loja", -3.9931, -79.2042, "Loja", "Ecuador")

    @Test fun theNotificationAsksAndOnlyTheTapRemoves() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val places = Places(SharedValues(app))
        places.add(quito); places.add(loja)
        assertTrue(RemoveAsk.post(app, quito))
        val posted = shadowOf(manager).allNotifications.single()
        assertEquals("¿Quitar Quito?", posted.extras.getString("android.title"))
        assertEquals("Quitar", posted.actions.single().title.toString())
        assertEquals(2, places.list().size)                                                   // asking removed nothing
        RemovePlaceReceiver().onReceive(app, Intent("otra.accion").putExtra(RemoveAsk.EXTRA_ID, quito.id))
        RemovePlaceReceiver().onReceive(app, Intent(RemoveAsk.ACTION))                       // no place named
        assertEquals(2, places.list().size)
        RemovePlaceReceiver().onReceive(app, Intent(RemoveAsk.ACTION).putExtra(RemoveAsk.EXTRA_ID, quito.id))
        assertEquals(listOf("Loja"), places.list().map { it.name })
        assertEquals(0, shadowOf(manager).size())
    }

    @Test fun withoutNotificationsItCannotAsk() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Places(SharedValues(app)).add(quito)
        assertFalse(RemoveAsk.post(app, quito))
        assertEquals(0, shadowOf(manager).size())
        assertEquals(1, Places(SharedValues(app)).list().size)
    }
}
