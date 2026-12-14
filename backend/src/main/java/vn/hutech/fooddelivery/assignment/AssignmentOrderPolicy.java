package vn.hutech.fooddelivery.assignment;

import java.util.Set;

/** Assignment may run while the merchant prepares; delivery transitions remain owned by Order. */
final class AssignmentOrderPolicy {
    static final Set<String> ASSIGNABLE_STATES = Set.of("PLACED", "PREPARING", "READY_FOR_PICKUP");

    private AssignmentOrderPolicy() {}

    static boolean allows(String status) {
        return status != null && ASSIGNABLE_STATES.contains(status);
    }
}
