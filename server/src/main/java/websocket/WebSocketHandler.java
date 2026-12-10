package websocket;
import com.google.gson.Gson;
import dataaccess.sql.SqlAuthDAO;
import dataaccess.sql.SqlGameDAO;
import model.AuthData;
import model.GameData;
import org.jetbrains.annotations.NotNull;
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
            case MAKE_MOVE -> makeMove(ctx.message(),connection);
            case RESIGN -> resign(command.getGameID(),connection);
        }
    }

    private void resign(Integer gameID, SessionConnection connection) {
    }

    private void makeMove(String message, SessionConnection connection) {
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
            this.connections.broadcastAll(connection, new NotificationMessage("Player left game"),connections.getID(connection));
            this.connections.remove(connection);
            String color;
            String tkn = cmd.getAuthToken();
            AuthData auth = authDao.getAuth(tkn);
            String user = auth.username();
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
