package de.tum.cloudDatabases;

import de.tum.cloudDatabases.exceptions.EchoClientException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Scanner;
import java.util.logging.*;

/**
 * <h3>EchoClient</h3>
 * The echo client is a simple console user interface that perpetually
 * prompts its user for a request, forwards the request to a server,
 * then displays the server's response. It is TCP based
 *
 * @author Haidari Roland
 * @author Di Toro Camila
 * @author Eckert Leo
 * @version 1.0
 * @since   2023-05-02
 */
public class EchoClient {

    private static final String prompt = "EchoClient> ";
    public static final String echoFile = "echoClient.log";
    public static final Level defaultLogLevel = Level.ALL;
    public static ArrayList<RangeObject> serverRanges = new ArrayList<>();
    private static final Logger logger = Logger.getLogger(EchoClient.class.getName());

    public static void main(String[] args) {
        setUpLogging();

        IOSocket ioSocket = new IOSocket();
        Boolean[] finished = {false};
        Scanner sc = new Scanner(System.in);
        System.out.print(prompt);

        while(sc.hasNextLine()) {
            try {
                logger.log(Level.FINEST, "Reading user command");
                String[] userInput = sc.nextLine().split("\\s+", 2);
                logger.log(Level.FINEST, "Parsing user command: " + String.join(" ", userInput));
                Command c = Command.fromString(userInput[0]);

                logger.log(Level.FINEST, "Running user command", c.toString());
                String message = c.run(ioSocket, userInput.length > 1 ? userInput[1] : "", finished);
                System.out.print(prompt + message);

            } catch (EchoClientException e) {
                System.out.println(prompt + "Error: " + e.getMessage());
            } catch (Exception e) {
                System.out.println(prompt + "Unknown error: " + e.getMessage());
            }
            //check if quit was called
            if (finished[0]) {
                break;
            }
            // prompt for next input
            System.out.print(prompt);
        }
    }

    public static void setUpLogging(){
        try {
            Logger root = Logger.getLogger(EchoClient.class.getName());
            root.setLevel(defaultLogLevel);
            for (Handler handler : root.getHandlers()) {
                handler.setLevel(defaultLogLevel);
                root.removeHandler(handler); //Do not log to stdout
            }

            //Set file for logging
            FileHandler fileTxt = new FileHandler(echoFile);
            fileTxt.setFormatter(new SimpleFormatter());
            root.addHandler(fileTxt);
        } catch (IOException e) {
            logger.warning("Failed to initialize file handler");
        }
    }
}