package client;

import com.google.gson.Gson;
import jakarta.websocket.*;
import websocket.ResponseException;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

public class WebSocketFacade extends Endpoint {

    Session session;
    MessageObserver notificationObserver;

    public WebSocketFacade(String url, MessageObserver notificationObserver) throws ResponseException, URISyntaxException, DeploymentException, IOException {

            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            this.notificationObserver = notificationObserver;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, message -> {
                        ServerMessage notification = new Gson().fromJson(message, ServerMessage.class);
                        notificationObserver.notify(notification);
            });
    }

        //Endpoint requires this method, but you don't have to do anything
        @Override
        public void onOpen(Session session, EndpointConfig endpointConfig){
        }



        public void sendCommand(UserGameCommand command) throws IOException {
            Gson gson = new Gson();
            String json= gson.toJson(command);
            session.getBasicRemote().sendText(json);
        }
}