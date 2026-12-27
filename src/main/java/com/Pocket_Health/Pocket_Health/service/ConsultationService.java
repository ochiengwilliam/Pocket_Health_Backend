package com.Pocket_Health.Pocket_Health.service;

import com.Pocket_Health.Pocket_Health.call.ConsultationRoomHandler;
import com.Pocket_Health.Pocket_Health.entity.Consultation;
import com.Pocket_Health.Pocket_Health.entity.Profile;
import com.Pocket_Health.Pocket_Health.entity.Provider;
import com.Pocket_Health.Pocket_Health.exception.ProfileAccessDeniedException;
import com.Pocket_Health.Pocket_Health.repository.ConsultationRepository;
import com.Pocket_Health.Pocket_Health.repository.ProfileRepository;
import com.Pocket_Health.Pocket_Health.repository.ProviderRepository;
import com.Pocket_Health.Pocket_Health.security.ProfileAccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConsultationService {

    private final ConsultationRepository consultationRepository;
    private final ProfileRepository profileRepository;
    private final ProviderRepository providerRepository;
    private final ProfileAccessGuard profileAccessGuard;
    private final ConsultationRoomHandler rooms;

    public Consultation create(Map<String, Object> body) {
        Profile profile = profileAccessGuard.requireOwnedProfile(UUID.fromString((String) body.get("patientProfileId")));
        Provider provider = providerRepository.findById(UUID.fromString((String) body.get("providerId")))
                .orElseThrow(() -> new RuntimeException("Provider not found"));

        String visitType = VisitTypes.normalize(body.get("visitType"));
        Consultation consultation = Consultation.builder()
                .patientProfile(profile)
                .provider(provider)
                .callType((String) body.get("callType"))
                .startedAt(body.get("startedAt") != null ? OffsetDateTime.parse((String) body.get("startedAt")) : null)
                .endedAt(body.get("endedAt") != null ? OffsetDateTime.parse((String) body.get("endedAt")) : null)
                .status(body.get("status") != null ? (String) body.get("status") : "scheduled")
                .visitType(visitType)
                .agreedFee(ProviderRates.virtualFee(provider, visitType))
                .build();
        return consultationRepository.save(consultation);
    }

    public List<Consultation> getAll() { return consultationRepository.findAll(); }

    /** Readable (and updatable) by the patient's account, the provider and admins only. */
    public Consultation getById(UUID id) {
        Consultation c = consultationRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Consultation not found"));
        UUID userId = profileAccessGuard.currentUserId();
        if (!userId.equals(c.getPatientProfile().getUser().getUserId())
                && !userId.equals(c.getProvider().getUser().getUserId())
                && !profileAccessGuard.isAdmin()) {
            throw new ProfileAccessDeniedException("You are not part of this consultation");
        }
        return c;
    }

    public static boolean isClosed(String status) {
        return "completed".equals(status) || "cancelled".equals(status);
    }

    public List<Consultation> getByProfile(UUID profileId) {
        profileAccessGuard.requireOwnedProfile(profileId);
        return consultationRepository.findByPatientProfile_ProfileId(profileId);
    }

    public List<Consultation> getByProvider(UUID providerId) {
        return consultationRepository.findByProvider_ProviderId(providerId);
    }

    public Consultation update(UUID id, Map<String, Object> body) {
        Consultation c = getById(id);
        boolean wasCompleted = "completed".equals(c.getStatus());
        if (body.containsKey("status"))    c.setStatus((String) body.get("status"));
        if (body.containsKey("startedAt")) c.setStartedAt(OffsetDateTime.parse((String) body.get("startedAt")));
        if (body.containsKey("visitType")) {
            String visitType = VisitTypes.normalize(body.get("visitType"));
            if (!visitType.equals(c.getVisitType())) c.setAgreedFee(ProviderRates.virtualFee(c.getProvider(), visitType));
            c.setVisitType(visitType);
        }
        if (body.containsKey("endedAt"))   c.setEndedAt(OffsetDateTime.parse((String) body.get("endedAt")));
        // The charge is worked out here, never taken from the request.
        if (!wasCompleted && "completed".equals(c.getStatus())) {
            c.setAmountCharged(c.getAgreedFee() != null ? c.getAgreedFee()
                    : ProviderRates.virtualFee(c.getProvider(), c.getVisitType()));
        }
        Consultation saved = consultationRepository.save(c);
        if (isClosed(saved.getStatus())) rooms.endRoom(id);
        return saved;
    }
}
