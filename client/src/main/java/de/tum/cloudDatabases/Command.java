package de.tum.cloudDatabases;

import de.tum.cloudDatabases.exceptions.EchoClientException;
import de.tum.cloudDatabases.exceptions.WrongArgumentsCountException;

import java.util.*;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * <h3>EchoClient Commands</h3>
 * List of the commands the EchoClient can handle:
 * {@link #CONNECT}
 * {@link #DISCONNECT}
 * {@link #SEND}
 * {@link #LOGLEVEL}
 * {@link #HELP}
 * {@link #QUIT}
 * {@link #GET}
 * {@link #PUT}
 * {@link #DELETE}
 *
 * @author Haidari Roland
 * @author Di Toro Camila
 * @author Eckert Leo
 * @version 1.0
 * @since 2023-05-02
 */
public enum Command {

    CONNECT() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (socket.isConnected()) {
                logger.log(Level.WARNING, "Already connected to a server, disconnect first");
                return "Already connected to a server, disconnect first";
            }

            StringTokenizer tk = new StringTokenizer(userInput);
            if (tk.countTokens() != 2) {
                logger.log(Level.SEVERE, "Connect command expects 2 arguments");
                throw new WrongArgumentsCountException("Connect command expects 2 arguments");
            }

            String host = tk.nextToken();
            String port = tk.nextToken();
            socket.connect(host, port);

            logger.log(Level.INFO, "Connected to server: {0}:{1}", new Object[]{host, port});

            String welcome = socket.receive();

            logger.log(Level.INFO, "Received welcome message: {0}", welcome);

            socket.println("keyrange");
            String ranges = socket.receive();

            while (!ranges.endsWith("\r\n")) {
                ranges = ranges.concat(socket.receive());
            }

            Command.updateRanges(ranges);

            logger.log(Level.INFO, "Updated ranges: {0}", ranges);

            return welcome;
        }
    },
    DISCONNECT() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (!socket.isConnected()) {
                logger.log(Level.WARNING, "No connection established");
                return "There is no connection established";
            }

            socket.disconnect();

            logger.log(Level.INFO, "Disconnected successfully");

            return "Disconnected successfully\r\n";
        }
    },

    SEND() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (!socket.isConnected()) {
                logger.log(Level.SEVERE, "Not connected");
                throw new EchoClientException("Not connected");
            }

            logger.log(Level.INFO, "Sending message: {0}", userInput);
            socket.println(userInput);

            String response = socket.receive();

            while (!response.endsWith("\r\n")) {
                response = response.concat(socket.receive());
            }

            logger.log(Level.INFO, "Received response: {0}", response);

            return response;
        }
    },


    LOGLEVEL() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            StringTokenizer tk = new StringTokenizer(userInput);

            if (tk.countTokens() != 1) {
                logger.log(Level.SEVERE, "logLevel command expects 1 argument");
                throw new WrongArgumentsCountException("logLevel command expects 1 argument");
            }

            String token = tk.nextToken().toUpperCase();
            Level newLevel;

            try {
                newLevel = Level.parse(token);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "The level {0} is not valid", token);
                throw new EchoClientException("The level " + token + " is not valid");
            }

            Logger rootLogger = Logger.getLogger(EchoClient.class.getName());
            Level previousLevel = rootLogger.getLevel();

            rootLogger.setLevel(newLevel);
            for (Handler handler : rootLogger.getHandlers()) {
                handler.setLevel(newLevel);
            }

            logger.log(Level.INFO, "Log level set from {0} to {1}", new Object[]{previousLevel.getName(), newLevel.getName()});

            return "loglevel set from " + previousLevel.getName() + " to " + newLevel.getName() + "\r\n";
        }
    },

    HELP() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            return """

                    connect <addrs> <port>  -  Tries to establish a TCP connection to the echo server based\s
                    on the given server address and the port number of the echo service.
                    disconnect  -  Tries to disconnect from the connected server.\s
                    send <message>  -  Sends a text message to the echo server according to the
                    communication protocol.\s
                    logLevel <level>  -  Sets the logger to the specified log level.\s
                    help  -  Prints help text.\s
                    quit  -  Tears down the active connection to the server and exits the
                    program execution.\s
                    put <key> <val>  -  Inserts a key-value pair into the storage server data structures..\s
                    get <key>  -  Retrieves the value for the given key from the storage server.\s
                    """
                    ;
        }
    },
    QUIT() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (socket.isConnected()) {
                logger.log(Level.INFO, "Disconnecting from the server");
                socket.disconnect();
            }

            logger.log(Level.INFO, "Setting finished flag to true");
            finished[0] = true;

            logger.log(Level.INFO, "Application exit!");
            return "Application exit!\r\n";
        }
    },

    DELETE() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (!socket.isConnected()) {
                logger.log(Level.SEVERE, "Not connected");
                throw new EchoClientException("Not connected");
            }

            StringTokenizer tk = new StringTokenizer(userInput);
            String command;

            if (tk.countTokens() == 1) {
                command = "delete " + userInput;
            } else {
                logger.log(Level.SEVERE, "delete command expects 1 argument");
                throw new WrongArgumentsCountException("delete command expects 1 argument");
            }

            Command.connectToRightServer(userInput, socket);

            logger.log(Level.INFO, "Sending command: {0}", command);
            socket.println(command);

            String response = socket.receive();

            while (!response.endsWith("\r\n")) {
                response = response.concat(socket.receive());
            }
            return Command.handleResponse(response, command, Command.DELETE, socket, userInput, finished);
        }
    },

    PUT() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (!socket.isConnected()) {
                logger.log(Level.SEVERE, "Not connected");
                throw new EchoClientException("Not connected");
            }

            StringTokenizer tk = new StringTokenizer(userInput);
            String key = userInput.split(" ")[0];
            String command;

            if (tk.countTokens() >= 2) {
                command = "put " + userInput;
            } else {
                logger.log(Level.SEVERE, "put command expects 2 arguments");
                throw new WrongArgumentsCountException("put command expects 2 arguments");
            }

            Command.connectToRightServer(key, socket);

            logger.log(Level.INFO, "Sending command: {0}", command);
            socket.println(command);

            String response = socket.receive();

            while (!response.endsWith("\r\n")) {
                response = response.concat(socket.receive());
            }

            return Command.handleResponse(response, command, Command.PUT, socket, userInput, finished);
        }
    },

    GET() {
        @Override
        public String run(IOSocket socket, String userInput, Boolean[] finished) {
            if (!socket.isConnected()) {
                logger.log(Level.SEVERE, "Not connected");
                throw new EchoClientException("Not connected");
            }

            StringTokenizer tk = new StringTokenizer(userInput);
            String key = userInput.split(" ")[0];
            String command;

            if (tk.countTokens() == 1) {
                command = "get " + userInput;
            } else {
                logger.log(Level.SEVERE, "get command expects 1 argument");
                throw new WrongArgumentsCountException("get command expects 1 argument");
            }

            Command.connectToRightServer(key, socket);

            logger.log(Level.INFO, "Sending command: {0}", command);
            socket.println(command);

            String response = socket.receive();

            while (!response.endsWith("\r\n")) {
                response = response.concat(socket.receive());
            }

            return Command.handleResponse(response, command, Command.GET, socket, userInput, finished);
        }
    };


    Command() {

    }

    public static Command fromString(String command) {
        try {
            return valueOf(command.toUpperCase());
        } catch (Exception e) {
            return HELP;
        }
    }

    static String performBackOff(IOSocket socket, String command, Command commandType, String userInput) {
        // inspired by [https://stackoverflow.com/questions/66447260/exponential-backoff-algorithm-with-full-jitter-java-implementation]
        int maxRetries = 10;
        int delayMillis = 1000;
        Random random = new Random();

        for (int i = 0; i < maxRetries; i++) {
            socket.println(command);

            String response = socket.receive();

            if (!response.equals("server_stopped")) {
                if (response.equals("server_not_responsible") || response.equals("server_write_lock")) {
                    commandType.run(socket, userInput, null);
                }
                return response;
            } else {
                logger.log(Level.INFO, "Action failed! Retrying in {0} milliseconds...", delayMillis);

                // Calculate the back-off delay with jitter
                int backOffDelayMillis = (int) (delayMillis * Math.pow(2, i));
                int jitter = random.nextInt(delayMillis / 2);
                int totalDelayMillis = backOffDelayMillis + jitter;

                try {
                    Thread.sleep(totalDelayMillis);
                } catch (InterruptedException ignored) {
                }
            }
        }

        logger.log(Level.WARNING, "Command was unsuccessful: {0}", command);
        return "command unsuccessful";
    }


    private static final Logger logger = Logger.getLogger(EchoClient.class.getName());

    private static void updateRanges(String ranges) {
        String[] splitRanges = ranges.replace("\r\n", "").trim().split(";", -1);

        // Convert String to RangeObjects <end> <ip> <port>
        ArrayList<RangeObject> newList = new ArrayList<>();
        newList.addAll(
                Arrays.stream(splitRanges).map(entry -> {
                    if (entry.trim().length() > 2) {
                        String[] splitEntry = entry.split(",");
                        if (splitEntry.length > 1) {
                            String ip = splitEntry[2].split(":")[0];
                            String port = splitEntry[2].split(":")[1];
                            return new RangeObject(splitEntry[0], splitEntry[1], ip, port);
                        } else {
                            System.out.println("PROBLEM");
                        }
                    }
                    return null;
                }).filter(Objects::nonNull).toList()
        );


        newList.sort(Comparator.comparing(RangeObject::getRangeEnd));

        EchoClient.serverRanges = newList;
        logger.log(Level.INFO, "Ranges updated: {0}", EchoClient.serverRanges);
    }


    public static RangeObject findRange(String key) {
        for (int i = 0; i < EchoClient.serverRanges.size(); i++) {
            RangeObject currentObject = EchoClient.serverRanges.get(i);
            if (isKeyInRange(KeyHasher.md5hash(key), currentObject.getRangeStart(), currentObject.getRangeEnd())) {
                logger.log(Level.INFO, "Key {0} found in range {1}", new Object[]{key, currentObject});
                return currentObject;
            }
        }

        logger.log(Level.INFO, "Key {0} not found in any range. Returning null", new Object[]{key});
        return null;
    }


    public static boolean isKeyInRange(String key, String start, String end) {
        if (start.compareTo(end) < 0) {
            return start.compareTo(key) < 0 && end.compareTo(key) >= 0;
        } else if (start.compareTo(end) == 0) {
            return true;
        } else {
            return start.compareTo(key) < 0 || end.compareTo(key) >= 0;
        }
    }

    public static String handleResponse(String response, String command, Command commandType, IOSocket socket, String userInput, Boolean[] finished) {
        switch (response) {
            case "server_stopped\r\n" -> {
                logger.log(Level.INFO, "Server is stopped");
                return Command.performBackOff(socket, command, commandType, userInput);
            }
            case "server_not_responsible\r\n" -> {
                logger.log(Level.INFO, "Server is not responsible");
                // Request the key range from the server
                socket.println("keyrange");
                // Receive the new key ranges from the server
                String newRanges = socket.receive();

                while (!newRanges.endsWith("\r\n")) {
                    newRanges = newRanges.concat(socket.receive());
                }
                // Update the socket's ranges with the new key ranges
                Command.updateRanges(newRanges);
                // Resend
                return commandType.run(socket, userInput, finished);
            }
            case "server_write_lock\r\n" -> {
                logger.log(Level.INFO, "Server is in write lock mode");
                return Command.performBackOff(socket, command, commandType, userInput);
            }
            default -> {
                return response;
            }
        }
    }

    public static void connectToRightServer(String userInput, IOSocket socket) {
        RangeObject newServer = Command.findRange(userInput);

        // Connect to right server
        if (!Objects.equals(socket.getIP(), newServer.getIpAddress()) || !Integer.toString(socket.getPort()).equals(newServer.getPort())) {
            logger.log(Level.INFO, "Disconnecting from current server: {0}:{1}", new Object[]{socket.getIP(), socket.getPort()});
            socket.disconnect();

            logger.log(Level.INFO, "Connecting to new server: {0}:{1}", new Object[]{newServer.getIpAddress(), newServer.getPort()});
            socket.connect(newServer.getIpAddress(), newServer.getPort());

            // Receive Welcome message from newServer
            String welcomeMessage = socket.receive();
            logger.log(Level.INFO, "Received welcome message from new server: {0}", welcomeMessage);
        }
    }


    /**
     * This method is used to run a specific command.
     * Each command has its own implementation.
     *
     * @param socket    to interact with the server
     * @param userInput the data the user inputted in the command line
     * @return the string to be shown in the terminal
     */
    public abstract String run(IOSocket socket, String userInput, Boolean[] finished);
}
