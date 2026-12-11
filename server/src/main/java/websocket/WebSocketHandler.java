package websocket;
import chess.ChessGame;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.sql.SqlAuthDAO;
import dataaccess.sql.SqlGameDAO;
import model.AuthData;
import model.GameData;
import org.jetbrains.annotations.NotNull;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;

import java.io.IOException;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    private final ConnectionManager connections;
    private final SqlGameDAO gameDAO = new SqlGameDAO();
    private final SqlAuthDAO authDao = new SqlAuthDAO();
    private final Gson gson = new Gson();
    public WebSocketHandler(ConnectionManager connections){
        this.connections = connections;
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");
    }

    @Override
    public void handleConnect(@NotNull WsConnectContext wsConnectContext) throws Exception {
        wsConnectContext.enableAutomaticPings();
        System.out.println("WebSocket connected");
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) throws Exception {
        try {
            UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
            var connection = new SessionConnection(ctx.session);
            switch (command.getCommandType()) {
                case CONNECT -> {
                    GameData game = gameDAO.getGame(command.getGameID());
                    connect(command, connection, game);

                }
                case LEAVE -> {
                    leave(connection, command);
                    ctx.closeSession();
                }
                case MAKE_MOVE -> makeMove(ctx.message(), connection);
                case RESIGN -> resign(command, connection);
            }
        } catch (Exception e) {
            e.printStackTrace(); // Check your test console output for this!
            throw new Exception("Error: " + e.getMessage());
        }
    }

    private void resign(UserGameCommand cmd, SessionConnection connection) throws IOException {
        int id = cmd.getGameID();
        String user;
        GameData game = gameDAO.getGame(id);
        if (game.game().isGameover()) {
            connection.send(gson.toJson(new ErrorMessage("Cannot resign from previously ended game")));
        } else {
            try {
                user = authDao.getAuth(cmd.getAuthToken()).username();
            } catch (Exception e) {
                connection.send(gson.toJson(new ErrorMessage("Please sign in")));
                return;
            }
            if (!user.equals(game.whiteUsername()) && !user.equals(game.blackUsername())) {
                connection.send(gson.toJson(new ErrorMessage("Observers cannot make moves")));
                return;
            }
            game.game().setGameover(true);
            gameDAO.putGame(game.game(),game.gameID());
            this.connections.broadcastAll(new NotificationMessage(user + " has resigned"), connections.getID(connection));
        }
    }

    private void makeMove(String message, SessionConnection connection) throws InvalidMoveException, IOException {
        try {
            MakeMoveCommand cmd = gson.fromJson(message, MakeMoveCommand.class);
            int id = cmd.getGameID();
            GameData game = gameDAO.getGame(id);
            String user;
            try {
                user = authDao.getAuth(cmd.getAuthToken()).username();
            } catch (Exception e) {
                connection.send(gson.toJson(new ErrorMessage("Please sign in")));
                return;
            }
            if (game.game().isInCheckmate(ChessGame.TeamColor.BLACK)
                    || game.game().isInCheckmate(ChessGame.TeamColor.WHITE)
                    || game.game().isInStalemate(ChessGame.TeamColor.BLACK)
                    || game.game().isInStalemate(ChessGame.TeamColor.WHITE)
                    || game.game().isGameover()) {
                connection.send(gson.toJson(new ErrorMessage("Game is already over. No moves left.")));
                game.game().setGameover(true);
                gameDAO.putGame(game.game(),game.gameID());
                return;
            }
            ChessGame.TeamColor userColor;
            if (user.equals(game.whiteUsername())) { userColor = ChessGame.TeamColor.WHITE; }
            else if (user.equals(game.blackUsername())) { userColor = ChessGame.TeamColor.BLACK; }
            else {
                connection.send(gson.toJson(new ErrorMessage("Observers cannot make moves")));
                return;
            }
            if (game.game().getTeamTurn() != userColor) {
                connection.send(gson.toJson(new ErrorMessage("It is not your turn. Please wait.")));
                return;
            }
            game.game().makeMove(cmd.getMove());
            gameDAO.putGame(game.game(), id);
            this.connections.broadcastAll(connection, new NotificationMessage(
                    user + " made a move: " + cmd.getMove().getStartPosition() + " to "
                            + cmd.getMove().getEndPosition()),connections.getID(connection));
            this.connections.broadcastAll(new LoadGameMessage(game), connections.getID(connection));

            if (game.game().isInCheckmate(ChessGame.TeamColor.BLACK)
                    || game.game().isInCheckmate(ChessGame.TeamColor.WHITE)
                    || game.game().isInStalemate(ChessGame.TeamColor.BLACK)
                    || game.game().isInStalemate(ChessGame.TeamColor.WHITE)) {
                if (game.game().isInCheckmate(ChessGame.TeamColor.BLACK)) {
                    this.connections.broadcastAll(new NotificationMessage(game.blackUsername() + " is in CheckMate!\nGame Over"), connections.getID(connection));
                    return;
                } else if (game.game().isInCheckmate(ChessGame.TeamColor.WHITE)) {
                    this.connections.broadcastAll(new NotificationMessage(game.whiteUsername() + " is in CheckMate!\nGame Over"), connections.getID(connection));
                    return;
                } else {
                    this.connections.broadcastAll(new NotificationMessage("Game over. No moves left."), connections.getID(connection));
                }
            }

            if (game.game().isInCheck(ChessGame.TeamColor.BLACK)){
                this.connections.broadcastAll(new NotificationMessage(
                        "Black Player: " + game.blackUsername() + " is in Check!"), connections.getID(connection));
                return;
            } else if (game.game().isInCheck(ChessGame.TeamColor.WHITE)){
                this.connections.broadcastAll(new NotificationMessage(
                        "White Player: " + game.whiteUsername() + " is in Check!"), connections.getID(connection));
                return;
            }
        } catch (InvalidMoveException e) {
            connection.send(gson.toJson(new ErrorMessage("Invalid move")));
        }
    }

    private void connect(UserGameCommand cmd, SessionConnection connection, GameData game) throws IOException {
        try {
            String msg;
            String tkn = cmd.getAuthToken();
            AuthData auth = authDao.getAuth(tkn);
            String user = auth.username();
            String whtUser = game.whiteUsername();
            String blkUser = game.blackUsername();
            if (user.equals(whtUser)) {
                msg = user + " joined the game as the White Player";
            } else if (user.equals(blkUser)) {
                msg = user + " joined the game as the Black Player";
            } else {
                msg = user + " joined the game as an Observer";
            }

            connections.add(connection,cmd.getGameID());
            this.connections.broadcastAll(connection, new NotificationMessage(msg), cmd.getGameID());
            connection.send(gson.toJson(new LoadGameMessage(game)));
        } catch (Exception e) {
            connection.send(gson.toJson(new ErrorMessage("Game not found")));
        }
    }

    private void leave(SessionConnection connection, UserGameCommand cmd) {
        if (connection.isOpen()) {
            String tkn = cmd.getAuthToken();
            AuthData auth = authDao.getAuth(tkn);
            String user = auth.username();
            this.connections.broadcastAll(connection, new NotificationMessage(user + " left game"),connections.getID(connection));
            this.connections.remove(connection);
            String color;
            GameData game = gameDAO.getGame(cmd.getGameID());
            String whtUser = game.whiteUsername();
            String blkUser = game.blackUsername();
            if (user.equals(whtUser)) { color = "white"; }
            else if (user.equals(blkUser)) {color = "black"; }
            else { return; }
            gameDAO.joinGame(color,game.gameID(),null);
        }
    }
}
