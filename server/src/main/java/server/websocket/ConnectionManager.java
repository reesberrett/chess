package server.websocket;

import com.google.gson.Gson;
import io.javalin.websocket.WsContext;
import websocket.messages.ServerMessage;

import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    //Maps gameID -> (sessionId -> WsContext)
    private final ConcurrentHashMap<Integer, ConcurrentHashMap<String, WsContext>> gameConnections = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();

    public void add(int gameID, WsContext ctx) {
        gameConnections.computeIfAbsent(gameID, k -> new ConcurrentHashMap<>())
                .put(ctx.sessionId(), ctx);
    }

    public void remove(int gameID, WsContext ctx) {
        var sessions = gameConnections.get(gameID);
        if (sessions != null) {
            sessions.remove(ctx.sessionId());
        }
    }

    public void removeSessionFromAll(WsContext ctx) {
        for (var sessions : gameConnections.values()) {
            sessions.remove(ctx.sessionId());
        }
    }

    public void sendToRoot(WsContext ctx, ServerMessage message) {
        if (ctx.session.isOpen()) {
            ctx.send(gson.toJson(message));
        }
    }

    public void broadcast(int gameID, WsContext excludeCtx, ServerMessage message) {
        var sessions = gameConnections.get(gameID);
        if (sessions == null) {
            return;
        }

        String json = gson.toJson(message);
        String excludeId = (excludeCtx != null) ? excludeCtx.sessionId() : null;

        for (WsContext ctx : sessions.values()) {
            if (ctx.session.isOpen() && !ctx.sessionId().equals(excludeId)) {
                ctx.send(json);
            }
        }
    }

    public void broadcastAll(int gameID, ServerMessage message) {
        broadcast(gameID, null, message);
    }
}