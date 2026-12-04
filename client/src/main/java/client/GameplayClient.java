package client;

import chess.*;
import client.websocket.*;
import websocket.commands.*;
import websocket.messages.*;

import java.util.*;

public class GameplayClient implements ServerMessageObserver {
    private final String serverUrl;
    private final Repl repl;
    private WebSocketCommunicator ws;
    private String authToken;
    private int gameID;
    private boolean whiteView;
    private ChessGame currentGame;

    public GameplayClient(String serverUrl, Repl repl) {
        this.serverUrl = serverUrl;
        this.repl = repl;
    }

    public void enterGame(String authToken, int gameID, boolean whiteView) throws ResponseException {
        this.authToken = authToken;
        this.gameID = gameID;
        this.whiteView = whiteView;
        this.currentGame = null;
        try {
            this.ws = new WebSocketCommunicator(serverUrl, this);
            this.ws.sendCommand(new ConnectCommand(authToken, gameID));
        } catch (Exception e) {
            throw new ResponseException(500, "Failed to connect to game: " + e.getMessage());
        }
    }

    public String eval(String input) throws ResponseException {
        var tokens = input.trim().split("\\s+");
        var cmd = (tokens.length > 0 && !tokens[0].isEmpty()) ? tokens[0].toLowerCase() : "help";
        var params = Arrays.copyOfRange(tokens, 1, tokens.length);

        return switch (cmd) {
            case "help" -> help();
            case "redraw" -> redrawBoard();
            case "leave" -> leaveGame();
            case "resign" -> resignGame();
            case "move" -> makeMove(params);
            case "highlight" -> highlightMoves(params);
            default -> "Unknown command. Type 'help' for available commands.";
        };
    }

    private String redrawBoard() {
        if (currentGame == null) {
            return "No game loaded yet.";
        }
        BoardDrawer.drawBoard(currentGame.getBoard(), whiteView);
        return "";
    }

    private String leaveGame() throws ResponseException {
        try {
            ws.sendCommand(new LeaveCommand(authToken, gameID));
            ws.close();
        } catch (Exception e) {
            throw new ResponseException(500, e.getMessage());
        }
        repl.setState(Repl.State.SIGNEDIN, authToken);
        return "Left the game.";
    }

    private String resignGame() throws ResponseException {
        System.out.print("Are you sure you want to resign? (yes/no): ");
        Scanner scanner = new Scanner(System.in);
        if (!scanner.nextLine().trim().equalsIgnoreCase("yes")) {
            return "Resignation cancelled.";
        }
        try {
            ws.sendCommand(new ResignCommand(authToken, gameID));
        } catch (Exception e) {
            throw new ResponseException(500, e.getMessage());
        }
        return "";
    }

    private String makeMove(String... params) throws ResponseException {
        if (params.length < 2 || params.length > 3) {
            throw new ResponseException(400, "Expected: move <FROM> <TO> [PROMOTION: q|r|b|n]");
        }
        ChessPosition start = parsePosition(params[0]);
        ChessPosition end = parsePosition(params[1]);
        ChessPiece.PieceType promo = (params.length == 3) ? parsePromotion(params[2]) : null;

        try {
            ws.sendCommand(new MakeMoveCommand(authToken, gameID, new ChessMove(start, end, promo)));
        } catch (Exception e) {
            throw new ResponseException(500, e.getMessage());
        }
        return "";
    }

    private String highlightMoves(String... params) throws ResponseException {
        if (params.length != 1) {
            throw new ResponseException(400, "Expected: highlight <POSITION>");
        }
        if (currentGame == null) {
            return "No game loaded yet.";
        }
        ChessPosition pos = parsePosition(params[0]);
        Collection<ChessMove> valid = currentGame.validMoves(pos);
        Set<ChessPosition> destinations = new HashSet<>();
        if (valid != null) {
            for (ChessMove move : valid) {
                destinations.add(move.getEndPosition());
            }
        }
        BoardDrawer.drawBoard(currentGame.getBoard(), whiteView, pos, destinations);
        return "";
    }

    private ChessPosition parsePosition(String coord) throws ResponseException {
        if (coord.length() != 2) {
            throw new ResponseException(400, "Invalid coordinate: " + coord);
        }
        int col = Character.toLowerCase(coord.charAt(0)) - 'a' + 1;
        int row = Character.getNumericValue(coord.charAt(1));
        if (col < 1 || col > 8 || row < 1 || row > 8) {
            throw new ResponseException(400, "Coordinate out of bounds: " + coord);
        }
        return new ChessPosition(row, col);
    }

    private ChessPiece.PieceType parsePromotion(String p) throws ResponseException {
        return switch (p.toLowerCase()) {
            case "q" -> ChessPiece.PieceType.QUEEN;
            case "r" -> ChessPiece.PieceType.ROOK;
            case "b" -> ChessPiece.PieceType.BISHOP;
            case "n" -> ChessPiece.PieceType.KNIGHT;
            default -> throw new ResponseException(400, "Promotion must be q, r, b, or n");
        };
    }

    public String help() {
        return """
                Available commands:
                  help                        - display available commands
                  redraw                      - redraw the chess board
                  move <FROM> <TO> [q|r|b|n]  - make a move (e.g., move e2 e4)
                  highlight <POS>             - highlight legal moves for a piece (e.g., highlight e2)
                  resign                      - forfeit the game
                  leave                       - exit the game""";
    }

    @Override
    public void notify(ServerMessage message) {
        System.out.println();
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadMsg = (LoadGameMessage) message;
                this.currentGame = loadMsg.getGame();
                BoardDrawer.drawBoard(currentGame.getBoard(), whiteView);
            }
            case NOTIFICATION -> System.out.println(((NotificationMessage) message).getMessage());
            case ERROR -> System.out.println(((ErrorMessage) message).getErrorMessage());
        }
        System.out.print("\n[IN_GAME] >>> ");
    }
}