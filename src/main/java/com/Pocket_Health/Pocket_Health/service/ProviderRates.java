package com.Pocket_Health.Pocket_Health.service;

import com.Pocket_Health.Pocket_Health.entity.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * A provider's rates: one for each kind of visit (in-person / virtual, regular / review), plus an
 * optional percentage discount taken off all of them. A blank rate means "on request".
 */
public final class ProviderRates {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_RATE = new BigDecimal("9999999999.99"); // NUMERIC(12,2)

    private ProviderRates() {}

    /** What a patient pays for an in-person appointment, after any discount; null when no rate is set. */
    public static BigDecimal inPersonFee(Provider p, String visitType) {
        return discounted(VisitTypes.REVIEW.equals(visitType) ? p.getRateInPersonReview() : p.getRateInPersonRegular(), p);
    }

    /** What a patient pays for a virtual consultation, after any discount; null when no rate is set. */
    public static BigDecimal virtualFee(Provider p, String visitType) {
        return discounted(VisitTypes.REVIEW.equals(visitType) ? p.getRateVirtualReview() : p.getRateVirtualRegular(), p);
    }

    private static BigDecimal discounted(BigDecimal rate, Provider p) {
        if (rate == null) return null;
        BigDecimal discount = p.getDiscountPercent() != null ? p.getDiscountPercent() : BigDecimal.ZERO;
        return rate.multiply(HUNDRED.subtract(discount)).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    /** Applies whichever rate fields are present in a request body; blank clears a field. */
    public static void apply(Provider p, Map<String, Object> body) {
        if (body.containsKey("rateInPersonRegular")) p.setRateInPersonRegular(rate(body.get("rateInPersonRegular")));
        if (body.containsKey("rateInPersonReview"))  p.setRateInPersonReview(rate(body.get("rateInPersonReview")));
        if (body.containsKey("rateVirtualRegular"))  p.setRateVirtualRegular(rate(body.get("rateVirtualRegular")));
        if (body.containsKey("rateVirtualReview"))   p.setRateVirtualReview(rate(body.get("rateVirtualReview")));
        if (body.containsKey("discountPercent"))
            p.setDiscountPercent(number(body.get("discountPercent"), "Discount", HUNDRED, "Discount must be between 0 and 100%"));

        // The original single rate is kept as the lowest one, for anything that still reads it.
        p.setRates(Stream.of(p.getRateInPersonRegular(), p.getRateInPersonReview(),
                        p.getRateVirtualRegular(), p.getRateVirtualReview())
                .filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(null));
    }

    private static BigDecimal rate(Object raw) {
        return number(raw, "Rate", MAX_RATE, "Rates must be zero or more");
    }

    private static BigDecimal number(Object raw, String label, BigDecimal max, String rangeMessage) {
        if (raw == null || raw.toString().isBlank()) return null;
        BigDecimal value;
        try {
            value = new BigDecimal(raw.toString().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a number");
        }
        if (value.signum() < 0 || value.compareTo(max) > 0) throw new IllegalArgumentException(rangeMessage);
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}
