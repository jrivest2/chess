package websocket.messages;

public class LoadGameMessage extends ServerMessage {
    public LoadGameMessage(int game) {
        super(ServerMessageType.LOAD_GAME);
    }
}
