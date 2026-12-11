package client;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import model.GameData;
import model.ListGameResult;
import model.LoginResult;
import model.RegisterResult;
import ui.ConsoleView;
import websocket.ResponseException;
import websocket.commands.ConnectCommand;
import websocket.commands.LeaveCommand;
import websocket.commands.MakeMoveCommand;
import websocket.commands.ResignCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;
import java.util.Scanner;

public class CommandManager implements MessageObserver{
    private final HashMap<String, Command> commands = new HashMap<>();
    private final ServerFacade serverFacade;
    private final WebSocketFacade webSocketFacade;
    private ArrayList<GameData> gameList;
    private final ConsoleView view;

    public ChessGame.TeamColor getLastDrawColor() {
        return lastDrawColor;
    }

    private ChessGame.TeamColor lastDrawColor = ChessGame.TeamColor.WHITE;
    private int lastDrawID;

    public CommandManager(CommandHandler quitFunc, ServerFacade serverFacade, ConsoleView view, WebSocketFacade webSocketFacade) {
        commands.put("register", new Command(3, "Expected: <username> <password> <email>", this::register));
        commands.put("login", new Command(2, "Expected: <username> <password>", this::login));
        commands.put("move", new Command(2, "Expected: <start position> <end position>", this::makeMove));
        commands.put("create", new Command(1, "Expected: <name of new game>", this::create));
        commands.put("observe", new Command(1, "Expected: <Game Number>", this::observe));
        commands.put("play", new Command(1, "Expected: <Game Number> <White | Black>", this::join));
        commands.put("highlight", new Command(1, "Expected: <position>", this::highlightMoves));
        commands.put("leave", new Command(0, "", params -> leave()));
        commands.put("resign", new Command(0, "", params -> resign()));
        commands.put("list", new Command(0, "", params -> list()));
        commands.put("logout", new Command(0, "", params -> logout()));
        commands.put("help", new Command(0, "", params -> help()));
        commands.put("redraw", new Command(0, "", params -> redrawBoard()));
        commands.put("quit", new Command(0, "", quitFunc));
        this.serverFacade = serverFacade;
        this.webSocketFacade = webSocketFacade;
        this.view = view;
    }

    private String highlightMoves(String[] params) {
        int i;
        int j = Character.getNumericValue(params[0].charAt(1));
        i = alphaToNum(params[0].charAt(0));
        ChessPosition position = new ChessPosition(j,i);

        view.drawBoard(gameList.get(lastDrawID).game(),getLastDrawColor(),position);
        return "";
    }

    private String resign() throws IOException {
        System.out.println("Are you sure? yes/no\n");
        String line = new Scanner(System.in).nextLine();
        String[] tokens = line.trim().split("\\s+");
        String confirmationResponse = tokens[0].toLowerCase();
        if (confirmationResponse.equals("yes")) {
            webSocketFacade.sendCommand(new ResignCommand(serverFacade.getAuthToken(),gameList.get(lastDrawID).gameID()));
        }
        return "";
    }

    private int alphaToNum(char col) {
        return switch (col) {
            case 'a' -> 1;
            case 'b' -> 2;
            case 'c' -> 3;
            case 'd' -> 4;
            case 'e' -> 5;
            case 'f' -> 6;
            case 'g' -> 7;
            case 'h' -> 8;
            default -> 9;
        };
    }
    private String makeMove(String[] params) throws IOException {
        int iStart;
        int jStart = Character.getNumericValue(params[0].charAt(1));
        iStart = alphaToNum(params[0].charAt(0));
        int iEnd;
        int jEnd = Character.getNumericValue(params[1].charAt(1));
        iEnd = alphaToNum(params[1].charAt(0));
        if (iStart > 8 || Character.isLetter(jStart) || iEnd > 8
                || Character.isLetter(jEnd) || 1 > jStart
                || jStart > 8 || 1 > jEnd || jEnd > 8) {
            return "Invalid Move";
        }

        ChessPosition startPos = new ChessPosition(jStart,iStart);
        ChessPosition endPos = new ChessPosition(jEnd,iEnd);
        ChessPiece.PieceType promote = null;
        if ((jEnd == 1 || jEnd == 8)
                && gameList.get(lastDrawID).game().getBoard().getPiece(startPos).getPieceType() == ChessPiece.PieceType.PAWN) {
            System.out.println("What piece would like to Promote to? queen/knight/bishop/rook\n");
            String line = new Scanner(System.in).nextLine();
            String[] tokens = line.trim().split("\\s+");
            String promotionResponse = tokens[0].toLowerCase();
            promote = switch (promotionResponse) {
                case "queen" -> ChessPiece.PieceType.QUEEN;
                case "knight" -> ChessPiece.PieceType.KNIGHT;
                case "bishop" -> ChessPiece.PieceType.BISHOP;
                case "rook" -> ChessPiece.PieceType.ROOK;
                default ->  null;
            };
        }
        ChessMove move = new ChessMove(startPos,endPos,promote);

        webSocketFacade.sendCommand(new MakeMoveCommand(serverFacade.getAuthToken(),gameList.get(lastDrawID).gameID(), move));
        return "";
    }

    private String leave() throws IOException {
        webSocketFacade.sendCommand(new LeaveCommand(serverFacade.getAuthToken(),lastDrawID));
        return "You have left the game: " + gameList.get(lastDrawID).gameName();
    }

    private String redrawBoard() {
        view.drawBoard(gameList.get(lastDrawID).game(),lastDrawColor);
        return "";
    }

    private String join(String[] params) throws ResponseException {
        GameData game;
        try {
            game = gameList.get(Integer.parseInt(params[0])-1);
            lastDrawID = Integer.parseInt(params[0])-1;
        } catch (Exception e) {
            throw new ResponseException(ResponseException.Code.ClientError,
                    "The Game ID needs to be a number in the list of games. Try \"list\"");
        }
        if (Objects.equals(params[1], "white")) {
            lastDrawColor = ChessGame.TeamColor.WHITE;
        } else if (params[1].equals("black")) {
            lastDrawColor = ChessGame.TeamColor.BLACK;
        } else {
            throw new ResponseException(ResponseException.Code.ClientError,
                    "The Team Color needs to be \"white\" or \"black\"");
        }
        try {
            serverFacade.join(params[1],game.gameID());
            webSocketFacade.connectToSocket();
            this.webSocketFacade.setNotificationObserver(this);
            webSocketFacade.sendCommand(new ConnectCommand(serverFacade.getAuthToken(),game.gameID()));
            return "You have joined the game";
        } catch (Exception e) {
            if (e.getMessage().contains("403")){
                throw new ResponseException(ResponseException.Code.ClientError,"That Team color is already taken.");
            }
        }
        return "";
    }
    private String observe(String[] params) throws ResponseException {
        GameData game;
        try {
            game = gameList.get(Integer.parseInt(params[0])-1);
            lastDrawID = Integer.parseInt(params[0])-1;
            webSocketFacade.connectToSocket();
            this.webSocketFacade.setNotificationObserver(this);
            webSocketFacade.sendCommand(new ConnectCommand(serverFacade.getAuthToken(),game.gameID()));
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (Exception e) {
            throw new ResponseException(ResponseException.Code.ClientError,
                    "The Game ID needs to be a number in the list of games. Try \"list\"");
        }
//        view.drawBoard(game.game(), ChessGame.TeamColor.WHITE);
        lastDrawColor = ChessGame.TeamColor.WHITE;
        return "Enjoy the game!";
    }

    private String help() {
        if (!serverFacade.isSignedIn()) {
            return """
                    register <USERNAME> <PASSWORD> <EMAIL> - to create an account
                    login <USERNAME> <PASSWORD> - to play chess
                    quit - exit the chess program
                    help - display possible commands
                    """;
        }
        try {
            webSocketFacade.session.isOpen();
        } catch (Exception e) {
            return """
                create <NAME> - creates a new game with a given name
                list - lists all games
                play <ID> <White | Black> - joins an existing chess game as the selected color
                observe <ID> - Watch an ongoing chess game
                logout - logs out the current user to switch users or quit
                help - displays possible commands
                """;
        }
        if (webSocketFacade.session.isOpen()) {
            return """
                redraw - redraws the current state of the board
                leave - leaves the game without ending it
                highlight <position> - shows valid moves for the piece at the given position
                help - displays possible commands
                (for players only):
                move <starting position> <ending position> - moves the piece at start position to end position
                resign - forfeit the game
                """;
        }
        return """
                create <NAME> - creates a new game with a given name
                list - lists all games
                play <ID> <White | Black> - joins an existing chess game as the selected color
                observe <ID> - Watch an ongoing chess game
                logout - logs out the current user to switch users or quit
                help - displays possible commands
                """;
    }
    private String logout() throws ResponseException {
        serverFacade.logout();
        return "You have logged out successfully.";
    }
    private String list() throws ResponseException {
        ListGameResult list;
        try {
            list = serverFacade.list();
        } catch (Exception e) {
            if (e.getMessage().contains("401")){
                throw new ResponseException(ResponseException.Code.AuthError,"Unauthorized. Please login");
            }
            throw new ResponseException(ResponseException.Code.ServerError,
                    "Something went wrong with the server. Please try again later");
        }
        this.gameList = list.games();
        if (list.games().isEmpty()) {
            return "No games available at the moment.";
        }
        var result = buildList(list);
        return result.toString();
    }

    private StringBuilder buildList(ListGameResult list) {
        var result = new StringBuilder();
        for (int i = 0; i < list.games().size(); i++) {
            GameData game = list.games().get(i);
            String whiteUser = game.whiteUsername() != null ? game.whiteUsername() : "...";
            String blackUser = game.blackUsername() != null ? game.blackUsername() : "...";
            result.append(String.format("Game %2d:\nName: %s\nWhite User: %s\nBlack User: %s\n\n", i + 1, game.gameName(), whiteUser,
                    blackUser));
            if (i + 1 != list.games().size()) {result.append("\n");}
        }
        return result;
    }

    private String create(String[] params) throws ResponseException {
        serverFacade.create(params);
        return "Game " + params[0] + " created.";
    }

    private String login(String[] params) throws ResponseException {
        LoginResult result;
        try {
            result = serverFacade.login(params);
            return "You are logged in as " + result.username();
        } catch (Exception e) {
            if (e.getMessage().contains("401")){
                throw new ResponseException(ResponseException.Code.AuthError,"Invalid username or password");
            }
            if (e.getMessage().contains("500")){
                throw new ResponseException(ResponseException.Code.ServerError,"Something went wrong. Please try again.");
            }
        }
        return "";
    }

    private String register(String[] params) throws ResponseException {
        RegisterResult result;
        try {
            result = serverFacade.register(params);
            return "You are logged in as " + result.username();
        } catch (Exception e) {
            if (e.getMessage().contains("403")){
                throw new ResponseException(ResponseException.Code.ClientError,
                        "That username is already taken");
            }
            if (e.getMessage().contains("500")){
                throw new ResponseException(ResponseException.Code.ServerError,"Something went wrong. Please try again.");
            }
        }
        return "";
    }



    public Command get(String name) {
        return commands.get(name) == null ? commands.get("help") : commands.get(name);
    }

    public void updateGameinList(GameData game, int gameID) {
        for (int i = 0; i < gameList.size(); i++) {
            if (gameList.get(i).gameID() == gameID) {
                gameList.set(i,game);
            }
        }
    }

    @Override
    public void notify(ServerMessage notification) {
        switch (notification.getServerMessageType()) {
            case NOTIFICATION -> System.out.println(((NotificationMessage)notification).getMessage());
            case ERROR -> System.out.println(((ErrorMessage)notification).getMessage());
            case LOAD_GAME -> {
                ChessGame.TeamColor color = getLastDrawColor();
                GameData game = ((LoadGameMessage)notification).getGameData();
                updateGameinList(game, game.gameID());
                view.drawBoard(game.game(),color);
            }
        }
    }
}
