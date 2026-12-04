package server.websocket;

import com.google.gson.Gson;
import org.eclipse.jetty.websocket.api.Session;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final ConcurrentHashMap<Integer, Set<Session>> gameConnections = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();

    public void add(int gameID, Session session) {
        gameConnections.computeIfAbsent(gameID, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    public void remove(int gameID, Session session) {
        Set<Session> sessions = gameConnections.get(gameID);
        if (sessions != null) {
            sessions.remove(session);
        }
    }

    public void removeSessionFromAll(Session session) {
        for (Set<Session> sessions : gameConnections.values()) {
            sessions.remove(session);
        }
    }

    public void sendToRoot(Session session, ServerMessage message) throws IOException {
        if (session.isOpen()) {
            session.getRemote().sendString(gson.toJson(message));
        }
    }

    public void broadcast(int gameID, Session excludeSession, ServerMessage message) throws IOException {
        Set<Session> sessions = gameConnections.get(gameID);
        if (sessions == null) return;

        String json = gson.toJson(message);
        for (Session session : sessions) {
            if (session.isOpen() && !session.equals(excludeSession)) {
                session.getRemote().sendString(json);
            }
        }
    }

    public void broadcastAll(int gameID, ServerMessage message) throws IOException {
        broadcast(gameID, null, message);
    }
}