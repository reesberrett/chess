package client.websocket;

import chess.*;
import client.websocket.*;
import websocket.commands.*;
import websocket.messages.*;

import java.util.*;

public class GameplayRepl implements ServerMessageObserver {
    private final WebSocketCommunicator ws;
    private final String authToken;
    private final int gameID;
    private final ChessGame.TeamColor perspective;
    private ChessGame currentGame;

    public GameplayRepl(String serverUrl, String authToken, int gameID, ChessGame.TeamColor perspective) throws Exception {
        this.authToken = authToken;
        this.gameID = gameID;
        this.perspective = perspective;
        this.ws = new WebSocketCommunicator(serverUrl, this);
        this.ws.sendCommand(new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameID));
    }

    @Override
    public void notify(ServerMessage message) {

    }
}
