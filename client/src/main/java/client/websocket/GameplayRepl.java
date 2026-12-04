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

    public void run() {

    }

    private void handleMoveInput(String[] tokens) throws Exception {

    }

    private void handleHighlightInput(String[] tokens) {

    }

    private ChessPosition parsePosition(String position) {
        if (position.length() != 2) {
            throw new IllegalArgumentException("Invalid coordinate: " + position);
        }
        int col = Character.toLowerCase(position.charAt(0)) - 'a' + 1;
        int row = Character.getNumericValue(position.charAt(1));
        if (col < 1 || col > 8 || row < 1 || row > 8) {
            throw new IllegalArgumentException("Coordinate out of bounds: " + position);
        }
        return new ChessPosition(row, col);
    }

    private ChessPiece.PieceType parsePromotion(String piece) {
        return switch (piece.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> throw new IllegalArgumentException("Invalid promotion piece: " + piece);
        };
    }

    private void printHelp() {
        System.out.println("""
                help                  - Show available commands
                redraw                - Redraw the chess board
                move <from> <to> [p]  - Make a move (e.g., move e2 e4, or move e7 e8 q)
                highlight <pos>       - Highlight legal moves for a piece (e.g., highlight e2)
                resign                - Forfeit the game
                leave                 - Exit the game back to post-login menu
                """);
    }
}
