export function buildRewardPayload(reward) {
    return {
        ...reward,
        maxDiscount: reward.maxDiscount === '' ? null : reward.maxDiscount,
        usageLimit: reward.usageLimit === '' ? null : reward.usageLimit
    };
}
