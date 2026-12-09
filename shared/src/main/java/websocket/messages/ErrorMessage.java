package websocket.messages;

public class ErrorMessage extends ServerMessage {
    private String errorMessage;
    public ErrorMessage(String errorMessage) {
        super(ServerMessageType.ERROR);
        this.errorMessage = "Error: " + errorMessage;
    }
    public String getErrorMessage() {
        return this.errorMessage;
    }

    public String getMessage() {
        return this.errorMessage;
    }
}
