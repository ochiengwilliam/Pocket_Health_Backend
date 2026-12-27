package com.Pocket_Health.Pocket_Health.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

/**
 * Who gets paid for a provider's work, and into which bank account. Kept apart from Provider because
 * provider records are visible to patients; the full account number is never sent in a response.
 */
@Entity
@Table(name = "provider_payee")
@Getter @Setter @NoArgsConstructor
public class ProviderPayee {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "payee_id", updatable = false, nullable = false)
    private UUID payeeId;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id", nullable = false, unique = true)
    private Provider provider;

    /** Name on the bank account. */
    @Column(name = "payee_name", nullable = false)
    private String payeeName;

    @Column(name = "kra_pin", length = 11)
    private String kraPin;

    @Column(name = "bank_name", nullable = false)
    private String bankName;

    @Column(name = "bank_branch")
    private String bankBranch;

    @JsonIgnore
    @Column(name = "account_number", nullable = false, length = 34)
    private String accountNumber;

    /** Last four characters only, enough to recognise the account. */
    public String getAccountNumberMasked() {
        return "\u2022\u2022\u2022\u2022" + accountNumber.substring(accountNumber.length() - 4);
    }
}
