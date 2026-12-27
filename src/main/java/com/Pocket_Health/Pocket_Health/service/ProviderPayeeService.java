package com.Pocket_Health.Pocket_Health.service;

import com.Pocket_Health.Pocket_Health.entity.Provider;
import com.Pocket_Health.Pocket_Health.entity.ProviderPayee;
import com.Pocket_Health.Pocket_Health.repository.ProviderPayeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProviderPayeeService {

    private final ProviderPayeeRepository payeeRepository;
    private final ProviderService providerService;

    /** Null when nothing has been saved yet. */
    public ProviderPayee get(UUID providerId) {
        providerService.requireEditable(providerId);
        return payeeRepository.findByProvider_ProviderId(providerId).orElse(null);
    }

    /** Saves all details at once. A blank account number keeps the saved one, unless the bank changed. */
    public ProviderPayee save(UUID providerId, Map<String, Object> body) {
        Provider provider = providerService.requireEditable(providerId);
        ProviderPayee payee = payeeRepository.findByProvider_ProviderId(providerId).orElseGet(ProviderPayee::new);

        String payeeName = required(body, "payeeName", "Account name");
        String bankName = required(body, "bankName", "Bank name");
        String accountNumber = text(body, "accountNumber");
        String kraPin = text(body, "kraPin");

        if (accountNumber != null) {
            accountNumber = accountNumber.replaceAll("[\\s-]", "");
            if (!accountNumber.matches("[A-Za-z0-9]{5,34}"))
                throw new IllegalArgumentException("Account number must be 5 to 34 letters or digits");
        } else if (payee.getAccountNumber() == null) {
            throw new IllegalArgumentException("Account number is required");
        } else if (!bankName.equalsIgnoreCase(payee.getBankName())) {
            throw new IllegalArgumentException("Enter the account number for the new bank");
        }
        if (kraPin != null) {
            kraPin = kraPin.toUpperCase(Locale.ROOT);
            if (!kraPin.matches("[A-Z][0-9]{9}[A-Z]"))
                throw new IllegalArgumentException("KRA PIN should look like A123456789B");
        }

        payee.setProvider(provider);
        payee.setPayeeName(payeeName);
        payee.setBankName(bankName);
        payee.setBankBranch(text(body, "bankBranch"));
        payee.setKraPin(kraPin);
        if (accountNumber != null) payee.setAccountNumber(accountNumber);
        return payeeRepository.save(payee);
    }

    private static String text(Map<String, Object> body, String key) {
        Object raw = body.get(key);
        return raw == null || raw.toString().isBlank() ? null : raw.toString().trim();
    }

    private static String required(Map<String, Object> body, String key, String label) {
        String value = text(body, key);
        if (value == null) throw new IllegalArgumentException(label + " is required");
        return value;
    }
}
