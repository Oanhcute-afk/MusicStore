export const INVENTORY_PAGE_SIZE = 20;
export const INVENTORY_SEARCH_DELAY_MS = 250;
export function validInventoryAdjustment(qty, reason) {
    return !(!Number.isInteger(Number(qty)) || Number(qty) < 1 || reason.trim().length < 5);
}
