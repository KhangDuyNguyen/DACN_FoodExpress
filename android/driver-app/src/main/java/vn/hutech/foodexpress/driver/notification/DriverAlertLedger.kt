package vn.hutech.foodexpress.driver.notification

/** A session's FCM and polling paths share one alert identity, separate from inbox IDs. */
internal class DriverAlertLedger {
    private val identities = linkedSetOf<Pair<Boolean, Long>>()
    @Synchronized fun claim(offer: Boolean, identity: Long): Boolean {
        if (identities.size >= 200 && (offer to identity) !in identities) identities.remove(identities.first())
        return identities.add(offer to identity)
    }
    @Synchronized fun hasOffer(identity: Long) = (true to identity) in identities
    @Synchronized fun clear() = identities.clear()
}
