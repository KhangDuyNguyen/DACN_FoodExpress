package vn.hutech.foodexpress.driver.notification

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.Callable

class DriverAlertLedgerTest {
    @Test fun multipleSourcesOnlyClaimAnOfferOnce() {
        val ledger=DriverAlertLedger();val pool=Executors.newFixedThreadPool(4)
        try { assertEquals(1,pool.invokeAll((1..40).map{Callable{ledger.claim(true,12)}}).count{it.get()}) }
        finally { pool.shutdownNow() }
        assertTrue(ledger.hasOffer(12))
    }
    @Test fun offerIdentityDoesNotCollideWithInboxIdentity() {
        val ledger=DriverAlertLedger();assertTrue(ledger.claim(true,12));assertTrue(ledger.claim(false,12))
        assertFalse(ledger.claim(true,12));assertTrue(ledger.claim(true,13))
    }
    @Test fun logoutOrChangedSessionClearsTheLedger() {
        val ledger=DriverAlertLedger();assertTrue(ledger.claim(true,12));ledger.clear();assertFalse(ledger.hasOffer(12));assertTrue(ledger.claim(true,12))
    }
}
