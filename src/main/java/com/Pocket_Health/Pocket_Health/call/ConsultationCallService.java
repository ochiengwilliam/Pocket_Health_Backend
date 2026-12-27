package com.Pocket_Health.Pocket_Health.call;

import com.Pocket_Health.Pocket_Health.entity.Consultation;
import com.Pocket_Health.Pocket_Health.exception.ProfileAccessDeniedException;
import com.Pocket_Health.Pocket_Health.security.ProfileAccessGuard;
import com.Pocket_Health.Pocket_Health.service.ConsultationService;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConsultationCallService {

    /** Matches the browser's RTCIceServer shape. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record IceServer(List<String> urls, String username, String credential) {}

    public record RoomAccess(String ticket, String role, List<IceServer> iceServers) {}

    private final ConsultationService consultationService;
    private final ProfileAccessGuard profileAccessGuard;
    private final CallTicketStore tickets;
    private final ConsultationRoomHandler rooms;

    @Value("${app.calls.stun-urls:}")
    private List<String> stunUrls;
    @Value("${app.calls.turn-urls:}")
    private List<String> turnUrls;
    @Value("${app.calls.turn-username:}")
    private String turnUsername;
    @Value("${app.calls.turn-credential:}")
    private String turnCredential;

    /** Only the patient's account and the provider may enter; admins can see the record but not the call. */
    public RoomAccess requestAccess(UUID consultationId) {
        Consultation c = consultationService.getById(consultationId);
        UUID userId = profileAccessGuard.currentUserId();
        UUID patientUserId = c.getPatientProfile().getUser().getUserId();
        UUID providerUserId = c.getProvider().getUser().getUserId();

        RoomRole role;
        if (userId.equals(providerUserId)) role = RoomRole.PROVIDER;
        else if (userId.equals(patientUserId)) role = RoomRole.PATIENT;
        else throw new ProfileAccessDeniedException("Only the patient and the provider can join this consultation");

        if (ConsultationService.isClosed(c.getStatus())) {
            throw new IllegalStateException("This consultation is already " + c.getStatus());
        }
        String ticket = tickets.issue(consultationId, role, patientUserId, providerUserId);
        return new RoomAccess(ticket, role.json(), iceServers());
    }

    public List<UUID> waitingForMe() {
        return rooms.waitingFor(profileAccessGuard.currentUserId());
    }

    private List<IceServer> iceServers() {
        List<IceServer> servers = new ArrayList<>();
        if (!stunUrls.isEmpty()) servers.add(new IceServer(stunUrls, null, null));
        if (!turnUrls.isEmpty()) servers.add(new IceServer(turnUrls, turnUsername, turnCredential));
        return servers;
    }
}
