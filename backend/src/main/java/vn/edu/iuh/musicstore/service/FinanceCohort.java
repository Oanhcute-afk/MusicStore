package vn.edu.iuh.musicstore.service;

/** Order completion cohort used in financial reports. Alias o is required. */
public final class FinanceCohort {
    private FinanceCohort() {}
    // A refund before delivery is not a completed sale and must not produce a COGS loss.
    public static final String FULL_CASE_REFUND = """
        (o.status='CANCELLED' AND o.completed_at IS NOT NULL
         AND o.refunded_amount=o.total_amount
         AND EXISTS(SELECT 1 FROM order_cases oc WHERE oc.order_id=o.id AND oc.status='CLOSED' AND oc.decision='REFUND')
         AND EXISTS(SELECT 1 FROM order_items ri WHERE ri.order_id=o.id AND ri.refunded_quantity>0)
         AND NOT EXISTS(SELECT 1 FROM order_items ri WHERE ri.order_id=o.id AND ri.refunded_quantity<ri.quantity))
        """;
    public static final String DATE = "(CASE WHEN " + FULL_CASE_REFUND + " THEN COALESCE(o.completed_at,o.finalized_at,o.cancelled_at) ELSE COALESCE(o.completed_at,o.finalized_at) END)";
    public static final String ELIGIBLE = "((o.status='DELIVERED' AND COALESCE(o.completed_at,o.finalized_at) IS NOT NULL) OR " + FULL_CASE_REFUND
        + ")"
        + " AND EXISTS(SELECT 1 FROM payments p WHERE p.order_id=o.id AND p.status IN ('PAID','REFUNDED'))";
}
