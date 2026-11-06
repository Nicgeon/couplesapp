package de.nicgeon.couplesapp.account

import de.nicgeon.couplesapp.R
import de.nicgeon.couplesapp.TestStrings
import de.nicgeon.couplesapp.core.i18n.t
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Das Konto in drei Gruppen: jede Seite steht genau einmal da, und nichts, was zu einem Feature gehört, steht noch im Konto. */
class AccountGroupsTest {
    @Before fun strings() = TestStrings.install()

    @Test fun `drei Gruppen in fester Reihenfolge`() {
        assertEquals(listOf(t(R.string.account_group_we), t(R.string.account_group_app), t(R.string.account_group_data)), accountGroups().map { it.label })
        assertEquals(listOf("Wir", "App", "Konto und Daten"), accountGroups().map { it.label })
    }

    @Test fun `jede Seite steht in genau einer Gruppe`() {
        val listed = ACCOUNT_GROUPS.flatMap { it.pages }
        assertEquals(AccountPage.entries.toSet(), listed.toSet())
        assertEquals("keine Seite doppelt", listed.size, listed.toSet().size)
    }

    @Test fun `die Gruppen ordnen die Seiten nach dem Plan`() {
        assertEquals(listOf(AccountPage.PROFILE, AccountPage.COUPLE), ACCOUNT_GROUPS[0].pages)
        assertEquals(listOf(AccountPage.APPEARANCE, AccountPage.NOTIFICATIONS, AccountPage.WIDGETS), ACCOUNT_GROUPS[1].pages)
        assertEquals(listOf(AccountPage.SECURITY, AccountPage.DATA, AccountPage.CONNECTION, AccountPage.ABOUT), ACCOUNT_GROUPS[2].pages)
    }

    @Test fun `jede Zeile fuehrt auf ihre Seite zurueck`() {
        val byTarget = AccountPage.entries.associateBy { it.target }
        assertEquals("jedes Ziel gehört zu einer Seite", AccountPage.entries.size, byTarget.size)
        accountGroups().flatMap { it.rows }.forEach { row ->
            val page = byTarget.getValue(row.target)
            assertEquals(page.label, row.title)
            assertEquals(page.subtitle, row.sub)
            assertTrue(row.chip == null)
        }
    }

    @Test fun `die Seiten, die zu einem Feature gehoeren, sind nicht mehr im Konto`() {
        val names = AccountPage.entries.map { it.name }
        listOf("QUIZZES", "VOUCHERS", "MEMORIES").forEach { assertTrue("$it gehört zu seinem Feature", it !in names) }
    }
}
