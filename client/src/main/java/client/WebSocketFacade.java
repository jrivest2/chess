package client;

import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.ResponseException;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

public class WebSocketFacade extends Endpoint {

    Session session;
    MessageObserver notificationObserver;
    private URI socketURI;
    private WebSocketContainer container;

    public WebSocketFacade(String url) throws ResponseException, URISyntaxException, DeploymentException, IOException {

        url = url.replace("http", "ws");
        socketURI = new URI(url + "/ws");
        this.notificationObserver = notificationObserver;

        container = ContainerProvider.getWebSocketContainer();



    }

    //Endpoint requires this method, but you don't have to do anything
    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig){
    }
    @OnError
    public void onError(Session session, Throwable throwable) {
        throwable.printStackTrace();
    }

    public void setNotificationObserver(MessageObserver notificationObserver) {
        this.notificationObserver = notificationObserver;
        Gson gson = new Gson();
        // Set incoming message handler
        this.session.addMessageHandler(new MessageHandler.Whole<String>() {
            @Override
            public void onMessage(String message) {
                ServerMessage notification = gson.fromJson(message, ServerMessage.class);
                notification = switch (notification.getServerMessageType()) {
                    case NOTIFICATION -> gson.fromJson(message, NotificationMessage.class);
                    case LOAD_GAME -> gson.fromJson(message, LoadGameMessage.class);
                    case ERROR -> gson.fromJson(message, ErrorMessage.class);
                };
                notificationObserver.notify(notification);
            }
        });
    }

    public void sendCommand(UserGameCommand command) throws IOException {
        Gson gson = new Gson();
        String json= gson.toJson(command);
        session.getBasicRemote().sendText(json);
    }

    public void connectToSocket() throws DeploymentException, IOException {
        this.session = container.connectToServer(this, socketURI);
    }
}