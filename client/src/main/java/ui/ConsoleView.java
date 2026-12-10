package ui;

import chess.ChessBoard;
import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPosition;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collection;

public class ConsoleView {

    private final PrintStream out;

    public ConsoleView(PrintStream out) {
        this.out = out;
    }

    public void welcome() {
        print(EscapeSequences.BLACK_KING + " Welcome to Chess! " + EscapeSequences.BLACK_KING
                + "\nTry \"login <username> <password>\" or ask for \"help\".\n");
        printPrompt(EscapeSequences.RESET_TEXT_COLOR, "");
    }

    public void success(String message) {
        printPrompt(EscapeSequences.SET_TEXT_COLOR_BLUE, message);
    }

    public void usage(String message) {
        printPrompt(EscapeSequences.SET_TEXT_COLOR_BLUE, message);
    }

    public void error(String message) {
        printPrompt(EscapeSequences.SET_TEXT_COLOR_RED, message);
    }

    public void quit() {
        print(EscapeSequences.SET_TEXT_COLOR_GREEN + "Goodbye! " + EscapeSequences.WHITE_KING + "\n" + EscapeSequences.RESET_TEXT_COLOR);
    }

    // Overloaded drawBoard for Highlighting Legal Moves
    public void drawBoard(ChessGame game, ChessGame.TeamColor perpsective) {
        drawBoard(game, perpsective, null);
    }

    public void drawBoard(ChessGame game, ChessGame.TeamColor perspective, ChessPosition position) {
        ArrayList<ChessPosition> validMoves = new ArrayList<>();
        if (position != null && game.getBoard().getPiece(position) != null) {
            Collection<ChessMove> moves = game.validMoves(position);
        System.out.println("pos=" + position + " | validMoves=" + validMoves);
            if (moves != null) {
                for (ChessMove move : moves) {
                    validMoves.add(move.getEndPosition());
                }
            }
        }

        System.out.flush();
        System.out.println("\n");
        ChessBoard board = game.getBoard();
        String[] letters = {"\u2001","a "," b ","  c ","  d  "," e ",
                "  f ","\u2001g ","\u2001 h ","\u2001"};
        String[] blackPerspLetters = {"\u2001","\u2001 a ","\u2001b ","  c ","d ","  e  ",
                "   f ","  g","h ","\u2001"};
        int[] nums = {0,1,2,3,4,5,6,7,8,9};
        int modular;
        if (perspective != ChessGame.TeamColor.WHITE) {modular = 0;}
        else {modular = 1;}
        if (perspective != ChessGame.TeamColor.WHITE) {
            drawLoop(blackPerspLetters,board,perspective,nums,modular,position,validMoves);
        } else {
            drawLoop(letters,board,perspective,nums,modular,position,validMoves);
        }
        resetColors();
        System.out.print('\n');
    }

    private void drawLoop(String[] letters, ChessBoard board, ChessGame.TeamColor perspective, int[] nums, int modular, ChessPosition position, ArrayList<ChessPosition> validMoves) {
        boolean checkTeam = perspective == ChessGame.TeamColor.WHITE;
        int i_start = checkTeam ? 9 : 0;
        int j_start = checkTeam ? 0 : 9;
        int iter = checkTeam ? 1 : -1;
        int whtIter = checkTeam ? -1 : 1;

        for (int i = i_start; checkTeam ? i > -1 : i < 10; i+= whtIter) {
            for (int j = j_start; checkTeam ? j < 10 : j > -1; j+= iter) {
                ChessPosition currentPos = new ChessPosition(i,j);
                boolean isLightSquare = (i % 2 == modular && j % 2 == modular || i == j || i % 2 != modular && j % 2 != modular);
                if (i == 0 || i == 9 || j == 0 || j == 9) {
                    print(EscapeSequences.SET_BG_COLOR_LIGHT_GREY);
                } else if (currentPos.equals(position)) {
                    print(EscapeSequences.SET_BG_COLOR_MAGENTA);
                } else if (validMoves.contains(currentPos)) {
                    print(isLightSquare ? EscapeSequences.SET_BG_COLOR_GREEN : EscapeSequences.SET_BG_COLOR_DARK_GREEN);
                }
                else if (isLightSquare) {
                    print(EscapeSequences.SET_BG_COLOR_DARK_GREY);
                } else {
                    print(EscapeSequences.SET_BG_COLOR_BLACK);
                }
                if (i == 0 || i == 9) {
                    if (j == 0 || j == 9) {
                        print(EscapeSequences.EMPTY);
                        resetColors();
                        continue;
                    } else {
                        print(letters[j]);
                    }
                } else if (j == 0 || j == 9) {
                    print("\u2001" + String.valueOf(nums[i]) + "\u2001");
                } else if (board.getPiece(new ChessPosition(i,j)) == null) {
                    print(EscapeSequences.EMPTY);
                    resetColors();
                } else {
                    ChessGame.TeamColor color = board.getPiece(new ChessPosition(i, j)).getTeamColor();
                    print(EscapeSequences.SET_TEXT_COLOR_WHITE);
                    printPiece(board,i,j, color);
                }
                resetColors();
            }
            print("\n");
        }
    }

    private void printPiece(ChessBoard board, int i, int j, ChessGame.TeamColor color) {
        switch (board.getPiece(new ChessPosition(i, j)).getPieceType()) {
            case PAWN -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_PAWN);
                } else {
                    print(EscapeSequences.BLACK_PAWN);
                }
            }
            case QUEEN -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_QUEEN);
                } else {
                    print(EscapeSequences.BLACK_QUEEN);
                }
            }
            case KING -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_KING);
                } else {
                    print(EscapeSequences.BLACK_KING);
                }
            }
            case ROOK -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_ROOK);
                } else {
                    print(EscapeSequences.BLACK_ROOK);
                }
            }
            case BISHOP -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_BISHOP);
                } else {
                    print(EscapeSequences.BLACK_BISHOP);
                }
            }
            case KNIGHT -> {
                if (color != ChessGame.TeamColor.WHITE) {
                    print(EscapeSequences.WHITE_KNIGHT);
                } else {
                    print(EscapeSequences.BLACK_KNIGHT);
                }
            }
        }
    }

    private void resetColors() {
        print(EscapeSequences.RESET_TEXT_COLOR
                + EscapeSequences.RESET_BG_COLOR
                + EscapeSequences.RESET_TEXT_BLINKING
                + EscapeSequences.RESET_TEXT_BOLD_FAINT
                + EscapeSequences.RESET_TEXT_ITALIC
                + EscapeSequences.RESET_TEXT_UNDERLINE);
    }

    private void printPrompt(String color, String message) {
        print(color + message);
        print("\n" + EscapeSequences.RESET_TEXT_COLOR + "> ");
    }

    // Synchronized so we don't interleave messages from notifications
    private synchronized void print(String msg) {
        out.print(msg);
    }
}

