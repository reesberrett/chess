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
            connectionManager.sendToRoot(context, new ErrorMessage("Error: " + e.getMessage()));
        }
    }

    public void onClose(WsCloseContext context) {
        connectionManager.removeSessionFromAll(context);
    }

    public void onError(WsErrorContext context) {
        if (context.error() != null) {
            context.error().printStackTrace();
        }
    }

    private void handleConnect(WsContext context, ConnectCommand command) throws IOException, DataAccessException {
        AuthData auth = authDAO.getAuth(command.getAuthToken());
        if (auth == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Invalid auth token"));
            return;
        }
        GameData gameData = gameDAO.getGame(command.getGameID());
        if (gameData == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game not found"));
            return;
        }

        connectionManager.add(command.getGameID(), context);
        connectionManager.sendToRoot(context, new LoadGameMessage(gameData.game()));

        String username = auth.username();
        String role = "an observer";
        if (username.equals(gameData.whiteUsername())) {
            role = "White";
        } else if (username.equals(gameData.blackUsername())) {
            role = "Black";
        }

        connectionManager.broadcast(command.getGameID(), context,
                new NotificationMessage(username + " joined the game as " + role));
    }

    private void handleMakeMove(WsContext context, MakeMoveCommand command) throws IOException, DataAccessException {
        AuthData auth = authDAO.getAuth(command.getAuthToken());
        if (auth == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Invalid auth token"));
            return;
        }
        GameData gameData = gameDAO.getGame(command.getGameID());
        if (gameData == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game not found"));
            return;
        }

        ChessGame game = gameData.game();
        if (game.gameOver()) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game is already over"));
            return;
        }

        String username = auth.username();
        ChessGame.TeamColor playerColor = getPlayerColor(username, gameData);
        if (playerColor == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Observers cannot make moves"));
            return;
        }
        if (game.getTeamTurn() != playerColor) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Not your turn"));
            return;
        }

        try {
            game.makeMove(command.getMove());
        } catch (InvalidMoveException e) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Invalid move"));
            return;
        }

        ChessGame.TeamColor opponentColor = (playerColor == ChessGame.TeamColor.WHITE)
                ? ChessGame.TeamColor.BLACK : ChessGame.TeamColor.WHITE;
        String opponentName = (opponentColor == ChessGame.TeamColor.WHITE)
                ? gameData.whiteUsername() : gameData.blackUsername();

        String statusNotification = null;
        if (game.isInCheckmate(opponentColor)) {
            game.setGameOver(true);
            statusNotification = opponentName + " is in checkmate!";
        } else if (game.isInStalemate(opponentColor)) {
            game.setGameOver(true);
            statusNotification = "Game ended in stalemate!";
        } else if (game.isInCheck(opponentColor)) {
            statusNotification = opponentName + " is in check!";
        }

        gameDAO.updateGame(new GameData(gameData.gameID(), gameData.whiteUsername(),
                gameData.blackUsername(), gameData.gameName(), game));

        connectionManager.broadcastAll(command.getGameID(), new LoadGameMessage(game));
        connectionManager.broadcast(command.getGameID(), context,
                new NotificationMessage(username + " moved " + command.getMove().toString()));

        if (statusNotification != null) {
            connectionManager.broadcastAll(command.getGameID(), new NotificationMessage(statusNotification));
        }
    }

    private void handleLeave(WsContext context, LeaveCommand command) throws IOException, DataAccessException {
        AuthData auth = authDAO.getAuth(command.getAuthToken());
        if (auth == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Invalid auth token"));
            return;
        }
        GameData gameData = gameDAO.getGame(command.getGameID());
        if (gameData == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game not found"));
            return;
        }

        String username = auth.username();
        String white = username.equals(gameData.whiteUsername()) ? null : gameData.whiteUsername();
        String black = username.equals(gameData.blackUsername()) ? null : gameData.blackUsername();

        gameDAO.updateGame(new GameData(gameData.gameID(), white, black, gameData.gameName(), gameData.game()));
        connectionManager.remove(command.getGameID(), context);
        connectionManager.broadcast(command.getGameID(), context, new NotificationMessage(username + " left the game"));
    }

    private void handleResign(WsContext context, ResignCommand command) throws DataAccessException {
        AuthData auth = authDAO.getAuth(command.getAuthToken());
        if (auth == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Invalid auth token"));
            return;
        }
        GameData gameData = gameDAO.getGame(command.getGameID());
        if (gameData == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game not found"));
            return;
        }

        String username = auth.username();
        if (getPlayerColor(username, gameData) == null) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Observers cannot resign"));
            return;
        }

        ChessGame game = gameData.game();
        if (game.gameOver()) {
            connectionManager.sendToRoot(context, new ErrorMessage("Error: Game is already over"));
            return;
        }

        game.setGameOver(true);
        gameDAO.updateGame(new GameData(gameData.gameID(), gameData.whiteUsername(),
                gameData.blackUsername(), gameData.gameName(), game));
        connectionManager.broadcastAll(command.getGameID(), new NotificationMessage(username + " resigned the game"));
    }

    private ChessGame.TeamColor getPlayerColor(String username, GameData gameData) {
        if (username.equals(gameData.whiteUsername())) {
            return ChessGame.TeamColor.WHITE;
        }
        if (username.equals(gameData.blackUsername())) {
            return ChessGame.TeamColor.BLACK;
        }
        return null;
    }
}
