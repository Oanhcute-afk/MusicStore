export const assignable = new Set(['PENDING', 'CONFIRMED', 'PREPARING', 'INFO_INVALID', 'CANCEL_REQUESTED', 'READY_TO_SHIP']);
export function canProcess(order, user) {
    return user?.role !== 'STAFF' || !order.processingStaffId || Number(order.processingStaffId) === Number(user.id);
}
