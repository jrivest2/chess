package websocket;
import com.google.gson.Gson;
import io.javalin.http.Context;
import org.jetbrains.annotations.NotNull;
import websocket.commands.UserGameCommand;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import websocket.messages.NotificationMessage;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    private final ConnectionManager connections;
    public WebSocketHandler(ConnectionManager connections){
        this.connections = connections;
    }

    public void handleMessage(Context ctx) {

    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");
        leave(new SessionConnection(ctx.session));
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
                connect(command.getGameID(), connection);
            }
            case LEAVE -> {
                leave(connection);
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

    private void connect(Integer gameID, SessionConnection connection) {
        connections.add(connection,gameID);
    }

    private void leave(SessionConnection connection) {
        if (connection.isOpen()) {
            this.connections.broadcastAll(new NotificationMessage("Player left game"),connections.getID(connection));
            this.connections.remove(connection);
        }
    }
}
