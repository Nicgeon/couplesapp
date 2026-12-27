package de.nicgeon.couplesapp.render

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import de.nicgeon.couplesapp.core.data.AppDatabase
import de.nicgeon.couplesapp.core.network.PetResponse
import de.nicgeon.couplesapp.pet.PetPhase
import de.nicgeon.couplesapp.pet.PetPose
import de.nicgeon.couplesapp.pet.petRig
import de.nicgeon.couplesapp.pet.petShape
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Der Zwischenspeicher mit mehreren Haustieren gegen eine echte Datenbank, und die Teile, aus denen die Laufpose entsteht (beides braucht Android). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PetCacheTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
    private val dao = db.petDao()

    @After fun close() = db.close()

    private fun pet(id: String, first: Boolean, name: String = id, hunger: Int = 50) = PetResponse(id = id, first = first, name = name, species = "cat", hunger = hunger, happiness = 50, canFeedAgainAt = null, canPlayAgainAt = null, canPetAgainAt = null)
    private suspend fun ids() = dao.observeAll().first().map { it.petId }

    @Test fun `die Liste bleibt in der Reihenfolge des Einzugs`() = runBlocking {
        dao.replaceAll(listOf(pet("a", true), pet("b", false), pet("c", false)))
        assertEquals(listOf("a", "b", "c"), ids())
        assertEquals("a", dao.get()!!.petId)
        assertEquals("a", dao.observe().first()!!.petId)

        // Eine Live-Meldung zu einem Tier ändert nur seinen Stand, nicht seinen Platz
        dao.save(pet("b", false, hunger = 90)); dao.save(pet("a", true, hunger = 10))
        assertEquals(listOf("a", "b", "c"), ids())
        assertEquals(90, dao.byId("b")!!.hunger); assertEquals(10, dao.get()!!.hunger)

        // Ein neues kommt hinten an, was der Server nicht mehr nennt, verschwindet
        dao.save(pet("d", false))
        assertEquals(listOf("a", "b", "c", "d"), ids())
        dao.replaceAll(listOf(pet("a", true)))
        assertEquals(listOf("a"), ids())
    }

    @Test fun `ein erstes Tier ohne oder mit alter Kennung wird ersetzt, nicht verdoppelt`() = runBlocking {
        dao.save(pet("", true, name = "Alt"))
        dao.save(pet("a", true))
        assertEquals(listOf("a"), ids())
        // Kommt die Meldung zu einem weiteren Tier zuerst, steht das erste trotzdem vorn
        dao.replaceAll(emptyList()); dao.save(pet("b", false)); dao.save(pet("a", true))
        assertEquals(listOf("a", "b"), ids())
    }

    @Test fun `die Laufpose findet Schwanz, Rumpf und Bauch in jeder Grafik`() {
        for (species in listOf("cat", "dog")) for (dark in listOf(false, true)) for (phase in PetPhase.BABY..PetPhase.OLD) for (coat in listOf("honey", "night", "mint")) {
            val shape = petShape(app, species, PetPose.IDLE, coat, dark, phase)
            val name = "$species, dunkel $dark, Phase $phase, $coat"
            assertNotNull("$name: Schwanz", shape.paths[1].stroke)
            assertNotNull("$name: Rumpf", shape.paths[2].fill)
            assertNotNull("$name: Bauch", shape.paths[3].fill)
            assertNotNull(petRig(species, PetPose.IDLE))
        }
        assertNull(petRig("cat", PetPose.AWAY))
    }
}
