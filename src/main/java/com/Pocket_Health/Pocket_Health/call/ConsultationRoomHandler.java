package com.Pocket_Health.Pocket_Health.call;

import jakarta.websocket.Session;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Relays chat messages and WebRTC call setup between the two people in a consultation.
 * Audio and video never pass through here; browsers exchange them directly (or via TURN).
 *
 * Nothing is stored or logged: rooms live in memory while someone is connected, and message content is
 * forwarded and forgotten. Rooms are local to this process, so run a single backend instance.
 */
@Component
public class ConsultationRoomHandler extends TextWebSocketHandler {

    static final String TICKET_ATTR = "callTicket";

    private static final Set<String> RELAYED = Set.of("chat", "offer", "answer", "ice", "media");
    private static final int MAX_MESSAGE_CHARS = 64 * 1024; // session descriptions can reach tens of KB
    private static final int MAX_CHAT_CHARS = 4000;
    /** Clients ping every 20s, but browsers throttle background tabs to about one timer a minute. */
    private static final long IDLE_TIMEOUT_MS = 150_000;

    private static final class Room {
        final UUID patientUserId;
        final UUID providerUserId;
        final Map<RoomRole, WebSocketSession> members = new ConcurrentHashMap<>();

        Room(CallTicketStore.Ticket t) {
            patientUserId = t.patientUserId();
            providerUserId = t.providerUserId();
        }
    }

    private final Map<UUID, Room> rooms = new ConcurrentHashMap<>();
    private final JsonMapper json = JsonMapper.builder().build();

    @Override
    public void afterConnectionEstablished(WebSocketSession raw) {
        CallTicketStore.Ticket t = ticket(raw);
        raw.setTextMessageSizeLimit(MAX_MESSAGE_CHARS);
        if (raw instanceof NativeWebSocketSession n) {
            Session s = n.getNativeSession(Session.class);
            if (s != null) s.setMaxIdleTimeout(IDLE_TIMEOUT_MS);
        }
        WebSocketSession session = new ConcurrentWebSocketSessionDecorator(raw, 10_000, 512 * 1024);

        WebSocketSession[] previous = new WebSocketSession[1];
        WebSocketSession[] peer = new WebSocketSession[1];
        rooms.compute(t.consultationId(), (id, room) -> {
            if (room == null) room = new Room(t);
            previous[0] = room.members.put(t.role(), session);
            peer[0] = room.members.get(t.role().other());
            return room;
        });

        // Same person joined again (second tab, or a reconnect): the newest connection wins.
        if (previous[0] != null) {
            send(previous[0], Map.of("type", "replaced"));
            close(previous[0]);
        }
        // The peer must hear about the newcomer first: the newcomer sends its offer once it gets "joined".
        if (peer[0] != null) send(peer[0], Map.of("type", "peer-joined"));
        send(session, Map.of("type", "joined", "role", t.role().json(), "peerPresent", peer[0] != null));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        JsonNode node;
        try {
            node = json.readTree(message.getPayload());
        } catch (JacksonException e) {
            return;
        }
        String type = node.path("type").asString("");
        if (!RELAYED.contains(type)) return; // includes "ping", which only keeps the connection alive

        CallTicketStore.Ticket t = ticket(session);
        Room room = rooms.get(t.consultationId());
        if (room == null) return;
        WebSocketSession self = room.members.get(t.role());
        if (self == null || !self.getId().equals(session.getId())) return; // replaced connection

        WebSocketSession peer = room.members.get(t.role().other());
        boolean tooLong = type.equals("chat") && node.path("text").asString("").length() > MAX_CHAT_CHARS;
        boolean delivered = peer != null && !tooLong && send(peer, message);
        if (!delivered && type.equals("chat")) {
            send(self, Map.of("type", "undelivered", "id", node.path("id").asString("")));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        CallTicketStore.Ticket t = ticket(session);
        WebSocketSession[] peer = new WebSocketSession[1];
        rooms.computeIfPresent(t.consultationId(), (id, room) -> {
            WebSocketSession current = room.members.get(t.role());
            if (current == null || !current.getId().equals(session.getId())) return room; // already replaced
            room.members.remove(t.role());
            peer[0] = room.members.get(t.role().other());
            return room.members.isEmpty() ? null : room;
        });
        if (peer[0] != null) send(peer[0], Map.of("type", "peer-left"));
    }

    /** Sends everyone out of the room once the consultation is completed or cancelled. */
    public void endRoom(UUID consultationId) {
        Room room = rooms.remove(consultationId);
        if (room == null) return;
        room.members.values().forEach(s -> {
            send(s, Map.of("type", "ended"));
            close(s);
        });
    }

    /** Consultations where the other person is in the room and this user isn't. */
    public List<UUID> waitingFor(UUID userId) {
        return rooms.entrySet().stream()
                .filter(e -> {
                    Room r = e.getValue();
                    return isWaiting(r, RoomRole.PATIENT, r.patientUserId, userId)
                            || isWaiting(r, RoomRole.PROVIDER, r.providerUserId, userId);
                })
                .map(Map.Entry::getKey)
                .toList();
    }

    private static boolean isWaiting(Room room, RoomRole role, UUID roleUserId, UUID userId) {
        return roleUserId.equals(userId) && !room.members.containsKey(role) && room.members.containsKey(role.other());
    }

    private static CallTicketStore.Ticket ticket(WebSocketSession session) {
        return (CallTicketStore.Ticket) session.getAttributes().get(TICKET_ATTR);
    }

    private void send(WebSocketSession session, Map<String, Object> payload) {
        send(session, new TextMessage(json.writeValueAsString(payload)));
    }

    private static boolean send(WebSocketSession session, TextMessage message) {
        if (!session.isOpen()) return false;
        try {
            session.sendMessage(message);
            return true;
        } catch (IOException | RuntimeException e) {
            close(session); // broken or too slow; afterConnectionClosed tidies up
            return false;
        }
    }

    private static void close(WebSocketSession session) {
        try {
            session.close();
        } catch (IOException ignored) {
            // already gone
        }
    }
}
