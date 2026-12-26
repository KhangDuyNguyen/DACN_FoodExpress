package vn.hutech.foodexpress.customer.checkout.ui

/** Approximate/stale results are not silently used for delivery pricing. */
internal fun customerFixUsable(lat: Double, lng: Double, accuracyMeters: Double, ageMillis: Long): Boolean =
    lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0 &&
        accuracyMeters.isFinite() && accuracyMeters in 0.0..200.0 && ageMillis in 0L..30_000L
