package client.websocket;

import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.*;

import java.io.IOException;
import java.net.URI;

public class WebSocketCommunicator extends Endpoint {
    private final Session session;
    private final Gson gson = new Gson();

    public WebSocketCommunicator(String serverUrl, ServerMessageObserver observer) throws Exception {
        String wsUrl = serverUrl.replace("http", "ws") + "/ws";
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        this.session = container.connectToServer(this, new URI(wsUrl));

        this.session.addMessageHandler(new MessageHandler.Whole<String>() {
            @Override
            public void onMessage(String message) {
                ServerMessage base = gson.fromJson(message, ServerMessage.class);
                ServerMessage parsed = switch (base.getServerMessageType()) {
                    case LOAD_GAME -> gson.fromJson(message, LoadGameMessage.class);
                    case ERROR -> gson.fromJson(message, ErrorMessage.class);
                    case NOTIFICATION -> gson.fromJson(message, NotificationMessage.class);
                };
                observer.notify(parsed);
            }
        });
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {

    }

    public void sendCommand(UserGameCommand command) throws IOException {
        this.session.getBasicRemote().sendText(gson.toJson(command));
    }

    public void close() throws IOException {
        if (this.session != null && this.session.isOpen()) {
            this.session.close();
        }
    }
}
