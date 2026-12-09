package client;

import chess.*;
import jakarta.websocket.DeploymentException;
import ui.ConsoleView;
import websocket.ResponseException;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Scanner;

public class ClientMain {
    public static void main(String[] args) throws ResponseException, DeploymentException, URISyntaxException, IOException {
        String serverUrl = "http://localhost:8080";
        if (args.length == 1) {
            serverUrl = args[0];
        }
        var piece = new ChessPiece(ChessGame.TeamColor.WHITE, ChessPiece.PieceType.PAWN);
        System.out.println("♕ 240 Chess Client: " + piece);
        Repl repl = new Repl(new ServerFacade(serverUrl), new ConsoleView(System.out), new WebSocketFacade(serverUrl));
        repl.run(new Scanner(System.in));
    }
}
