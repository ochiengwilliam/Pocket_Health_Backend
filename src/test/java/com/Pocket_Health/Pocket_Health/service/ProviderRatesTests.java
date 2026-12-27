package com.Pocket_Health.Pocket_Health.service;

import com.Pocket_Health.Pocket_Health.entity.Provider;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ProviderRatesTests {

    private static Provider withRates(Object discount) {
        Provider p = new Provider();
        Map<String, Object> body = new HashMap<>();
        body.put("rateInPersonRegular", 2000);
        body.put("rateInPersonReview", 1500);
        body.put("rateVirtualRegular", "999.99");
        body.put("rateVirtualReview", null);
        body.put("discountPercent", discount);
        ProviderRates.apply(p, body);
        return p;
    }

    @Test
    void eachVisitTypeHasItsOwnRate() {
        Provider p = withRates(null);
        assertEquals(new BigDecimal("2000.00"), ProviderRates.inPersonFee(p, "regular"));
        assertEquals(new BigDecimal("1500.00"), ProviderRates.inPersonFee(p, "review"));
        assertEquals(new BigDecimal("999.99"), ProviderRates.virtualFee(p, "regular"));
        assertNull(ProviderRates.virtualFee(p, "review"));
        assertEquals(new BigDecimal("999.99"), p.getRates());
    }

    @Test
    void discountAppliesToEveryRate() {
        Provider p = withRates("12.5");
        assertEquals(new BigDecimal("1750.00"), ProviderRates.inPersonFee(p, "regular"));
        assertEquals(new BigDecimal("1312.50"), ProviderRates.inPersonFee(p, "review"));
        assertEquals(new BigDecimal("874.99"), ProviderRates.virtualFee(p, "regular"));
        assertNull(ProviderRates.virtualFee(p, "review"));
        assertEquals(new BigDecimal("0.00"), ProviderRates.inPersonFee(withRates(100), "regular"));
    }

    @Test
    void badNumbersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> withRates(101));
        assertThrows(IllegalArgumentException.class, () -> withRates(-1));
        assertThrows(IllegalArgumentException.class, () -> withRates("abc"));
        assertThrows(IllegalArgumentException.class,
                () -> ProviderRates.apply(new Provider(), Map.of("rateVirtualReview", -5)));
    }
}
