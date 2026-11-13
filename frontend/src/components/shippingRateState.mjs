export const normalizeShippingRate = x => ({
    ...x,
    large_fee: x.large_fee ?? 0,
    large_extra_days: x.large_extra_days ?? 0,
    special_fee: x.special_fee ?? x.bulky_fee,
    special_extra_days: x.special_extra_days ?? x.bulky_extra_days
});
export function shippingRatePayload(r) {
    return {
        regularFee: r.regular_fee,
        freeThreshold: r.free_threshold,
        bulkyFee: r.bulky_fee,
        minDays: r.min_days,
        maxDays: r.max_days,
        bulkyExtraDays: r.bulky_extra_days,
        largeFee: r.large_fee,
        largeExtraDays: r.large_extra_days,
        specialFee: r.special_fee,
        specialExtraDays: r.special_extra_days
    };
}
