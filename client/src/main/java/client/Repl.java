package client;

import java.util.Scanner;

public class Repl {
    private final PreLoginClient preLoginClient;
    private final PostLoginClient postLoginClient;
    private final GameplayClient gameplayClient;
    private State state = State.SIGNEDOUT;

    public enum State { SIGNEDOUT, SIGNEDIN, GAMEPLAY }

    public Repl(String serverUrl) {
        var facade = new ServerFacade(serverUrl);
        this.preLoginClient = new PreLoginClient(facade, this);
        this.postLoginClient = new PostLoginClient(facade, this);
        this.gameplayClient = new GameplayClient(serverUrl, this);
    }

    public void run() {
        System.out.println("♕ Welcome to 240 Chess. Type 'help' to get started.");
        Scanner scanner = new Scanner(System.in);
        var result = "";

        while (!result.equals("quit")) {
            printPrompt();
            String line = scanner.nextLine();
            try {
                result = switch (state) {
                    case SIGNEDOUT -> preLoginClient.eval(line);
                    case SIGNEDIN -> postLoginClient.eval(line);
                    case GAMEPLAY -> gameplayClient.eval(line);
                };
                if (!result.equals("quit") && !result.isEmpty()) {
                    System.out.println(result);
                }
            } catch (Throwable e) {
                System.out.println(e.getMessage());
            }
        }
    }

    public void setState(State newState, String authToken) {
        this.state = newState;
        if (newState == State.SIGNEDIN || newState == State.SIGNEDOUT) {
            postLoginClient.setAuthToken(authToken);
        }
    }

    public void enterGameplay(String authToken, int gameID, boolean whiteView) throws ResponseException {
        this.state = State.GAMEPLAY;
        gameplayClient.enterGame(authToken, gameID, whiteView);
    }

    private void printPrompt() {
        String status = switch (state) {
            case SIGNEDOUT -> "[LOGGED_OUT]";
            case SIGNEDIN -> "[LOGGED_IN]";
            case GAMEPLAY -> "[IN_GAME]";
        };
        System.out.print("\n" + status + " >>> ");
    }
}