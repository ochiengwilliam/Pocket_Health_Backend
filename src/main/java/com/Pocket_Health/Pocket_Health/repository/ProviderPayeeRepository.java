package com.Pocket_Health.Pocket_Health.repository;

import com.Pocket_Health.Pocket_Health.entity.ProviderPayee;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface ProviderPayeeRepository extends JpaRepository<ProviderPayee, UUID> {
    Optional<ProviderPayee> findByProvider_ProviderId(UUID providerId);
}
