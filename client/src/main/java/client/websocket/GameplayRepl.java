package client.websocket;

import chess.*;
import client.BoardDrawer;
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
        System.out.println();
        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                LoadGameMessage loadMsg = (LoadGameMessage) message;
                this.currentGame = loadMsg.getGame();
                boolean whiteView = (perspective == ChessGame.TeamColor.WHITE);
                BoardDrawer.drawBoard(currentGame.getBoard(), whiteView);
            }
            case NOTIFICATION -> System.out.println(((NotificationMessage) message).getMessage());
            case ERROR -> System.out.println(((ErrorMessage) message).getErrorMessage());
        }
        System.out.print("\n[IN_GAME] >>> ");
    }

    public void run() {
        Scanner scanner = new Scanner(System.in);
        boolean inGame = true;
        while (inGame) {
            System.out.print("\n[IN_GAME] >>> ");
            String line = scanner.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }
            inGame = evalCommand(line, scanner);
        }
    }

    private boolean evalCommand(String line, Scanner scanner) {
        String[] tokens = line.split("\\s+");
        String cmd = tokens[0].toLowerCase();

        try {
            switch (cmd) {
                case "help" -> printHelp();
                case "redraw" -> handleRedraw();
                case "leave" -> {
                    ws.sendCommand(new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameID));
                    ws.close();
                    return false;
                }
                case "resign" -> handleResign(scanner);
                case "move" -> handleMoveInput(tokens);
                case "highlight" -> handleHighlightInput(tokens);
                default -> System.out.println("Unknown command. Type 'help' for available commands.");
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
        return true;
    }

    private void handleRedraw() {
        if (currentGame != null) {
            boolean whiteView = (perspective == ChessGame.TeamColor.WHITE);
            BoardDrawer.drawBoard(currentGame.getBoard(), whiteView);
        } else {
            System.out.println("No game loaded yet.");
        }
    }

    private void handleResign(Scanner scanner) throws Exception {
        System.out.print("Are you sure you want to resign? (yes/no): ");
        if (scanner.nextLine().trim().equalsIgnoreCase("yes")) {
            ws.sendCommand(new UserGameCommand(UserGameCommand.CommandType.RESIGN, authToken, gameID));
        } else {
            System.out.println("Resignation cancelled.");
        }
    }

    private void handleMoveInput(String[] tokens) throws Exception {
        if (tokens.length < 3 || tokens.length > 4) {
            System.out.println("Usage: move <from> <to> [promotion: q/r/b/n]");
            return;
        }

        //case for castling O-O? O-O-O?

        ChessPosition start = parsePosition(tokens[1]);
        ChessPosition end = parsePosition(tokens[2]);
        ChessPiece.PieceType promo = (tokens.length == 4) ? parsePromotion(tokens[3]) : null;

        ws.sendCommand(new MakeMoveCommand(authToken, gameID, new ChessMove(start, end, promo)));
    }

    private void handleHighlightInput(String[] tokens) {
        if (tokens.length != 2) {
            System.out.println("Usage: highlight <position>");
            return;
        }
        if (currentGame == null) {
            System.out.println("No game loaded yet.");
            return;
        }
        ChessPosition pos = parsePosition(tokens[1]);
        Collection<ChessMove> moves = currentGame.validMoves(pos);
        Set<ChessPosition> destinations = new HashSet<>();
        if (moves != null) {
            for (ChessMove m : moves) {
                destinations.add(m.getEndPosition());
            }
        }
        boolean whiteView = (perspective == ChessGame.TeamColor.WHITE);
        BoardDrawer.drawBoard(currentGame.getBoard(), whiteView, pos, destinations);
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