package com.Pocket_Health.Pocket_Health.call;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One-time, short-lived tickets for opening the room WebSocket. Browsers can't send an
 * Authorization header on a WebSocket, and putting the JWT in the URL would leak it into access logs.
 * Memory only: never persisted.
 */
@Component
public class CallTicketStore {

    private static final long TTL_SECONDS = 60;

    public record Ticket(UUID consultationId, RoomRole role, UUID patientUserId, UUID providerUserId, Instant expiresAt) {}

    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();

    public String issue(UUID consultationId, RoomRole role, UUID patientUserId, UUID providerUserId) {
        Instant now = Instant.now();
        tickets.values().removeIf(t -> t.expiresAt().isBefore(now));
        String id = UUID.randomUUID().toString(); // SecureRandom-backed
        tickets.put(id, new Ticket(consultationId, role, patientUserId, providerUserId, now.plusSeconds(TTL_SECONDS)));
        return id;
    }

    /** Returns the ticket and invalidates it, or null when unknown or expired. */
    public Ticket redeem(String id) {
        if (id == null) return null;
        Ticket t = tickets.remove(id);
        return t == null || t.expiresAt().isBefore(Instant.now()) ? null : t;
    }
}
