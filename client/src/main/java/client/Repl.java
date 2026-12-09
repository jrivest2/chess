package client;

import chess.ChessGame;
import model.GameData;
import ui.ConsoleView;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.Arrays;
import java.util.Scanner;

public class Repl implements MessageObserver {
    private final ServerFacade serverFacade;
    private final ConsoleView view;
    private final CommandManager commandManager;


    public enum State {QUIT,PRE_LOGIN,POST_LOGIN}
    private State state = State.PRE_LOGIN;
    private WebSocketFacade webSocketFacade;

    public Repl(ServerFacade serverFacade, ConsoleView view, WebSocketFacade webSocketFacade) {
        this.serverFacade = serverFacade;
        this.webSocketFacade = webSocketFacade;
        this.webSocketFacade.setNotificationObserver(this);
        this.view = view;
        this.commandManager = new CommandManager(params->{
            state = State.QUIT;
            return "";
        }, this.serverFacade, this.view, this.webSocketFacade);
    }

    public void run(Scanner scanner) {
        view.welcome();
        while (state!=State.QUIT) {
            String line = scanner.nextLine();

            try {
                parse(line);
            } catch (Throwable e) {
                view.error(e.toString());
            }
        }
        view.quit();
    }

    private void parse(String input) {
        try {
            String[] tokens = input.trim().split("\\s+");
            String cmdName = (tokens.length > 0) ? tokens[0].toLowerCase() : "";
            String[] params = Arrays.copyOfRange(tokens,1,tokens.length);
            var command = commandManager.get(cmdName);
            if (params.length < command.requiredParams()) {
                view.usage(command.usage());
            } else {
                view.success(command.handler().run(params));
            }
        } catch (Exception e) {
            view.error(e.getMessage());
        }
    }


    @Override
    public void notify(ServerMessage notification) {
        switch (notification.getServerMessageType()) {
            case NOTIFICATION -> System.out.println(((NotificationMessage)notification).getMessage());
            case ERROR -> System.out.println(((ErrorMessage)notification).getMessage());
            case LOAD_GAME -> {
                ChessGame.TeamColor color = commandManager.getLastDrawColor();
                GameData game = ((LoadGameMessage)notification).getGameData();
                commandManager.updateGameinList(game, game.gameID());
                view.drawBoard(game.game(),color);
            }
        }
    }
}
