package server.websocket;

import chess.*;
import com.google.gson.Gson;
import dataaccess.AuthDAO;
import dataaccess.GameDAO;
import io.javalin.websocket.*;
import model.*;
import service.exceptions.DataAccessException;
import websocket.commands.*;
import websocket.messages.*;
import org.eclipse.jetty.websocket.api.Session;

import java.time.Duration;
import java.io.IOException;



public class WebSocketHandler {
    private final ConnectionManager connectionManager = new ConnectionManager();
    private final Gson gson = new Gson();
    private final AuthDAO authDAO;
    private final GameDAO gameDAO;

    public WebSocketHandler(AuthDAO authDAO, GameDAO gameDAO) {
        this.authDAO = authDAO;
        this.gameDAO = gameDAO;
    }

    public void onConnect(WsConnectContext context) {
        context.session.setIdleTimeout(Duration.ofMinutes(10));
    }

    public void onMessage(WsMessageContext context) {
        Session session = context.session;
        try {
            String message = context.message();
            UserGameCommand baseCommand = gson.fromJson(message, UserGameCommand.class);
            switch (baseCommand.getCommandType()) {
                case CONNECT -> handleConnect(context, gson.fromJson(message, ConnectCommand.class));
                case MAKE_MOVE -> handleMakeMove(context, gson.fromJson(message, MakeMoveCommand.class));
                case LEAVE -> handleLeave(context, gson.fromJson(message, LeaveCommand.class));
                case RESIGN -> handleResign(context, gson.fromJson(message, ResignCommand.class));
            }
        } catch (Exception e) {
            try {
                connectionManager.sendToRoot(session, new ErrorMessage("Error: " + e.getMessage()));
            } catch (IOException ioException) {
                ioException.printStackTrace();
            }
        }
    }

    public void onClose(WsCloseContext context) {
        connectionManager.removeSessionFromAll(context.session);
    }

    public void onError(WsErrorContext context) {
        if (context.error() != null) {
            context.error().printStackTrace();
        }
    }

    private void handleConnect(WsContext context, ConnectCommand command) throws DataAccessException {

    }

    private void handleMakeMove(WsContext context, MakeMoveCommand command) throws DataAccessException {

    }

    private void handleLeave(WsContext context, LeaveCommand command) throws DataAccessException {

    }

    private void handleResign(WsContext context, ResignCommand command) throws DataAccessException {

    }
}
