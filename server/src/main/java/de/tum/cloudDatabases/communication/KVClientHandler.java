package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.KVStore;
import de.tum.cloudDatabases.exceptions.IOServerSocketException;
import de.tum.cloudDatabases.exceptions.ServerCommandException;

import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class KVClientHandler implements Runnable {
    private final IOServerSocket socket;
    private final IOServerSocket ecsSocket;
    private final KVStore store;
    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    public KVClientHandler(Socket socket, KVStore store, IOServerSocket ecsHandlerSocket) {
        this.socket = new IOServerSocket(socket);
        this.ecsSocket = ecsHandlerSocket;
        this.store = store;
    }

    public void run() {
        try {
            socket.println("Connected.");
            String line;
            while ((line = socket.receive()) != null) {
                logger.log(Level.FINEST, "Reading client command");
                String[] input = line.split("\\s+", 2);
                logger.log(Level.FINEST, "Parsing client command: " + String.join(" ", input));
                ServerCommand c = ServerCommand.fromString(input[0]);

                logger.log(Level.FINEST, "Running client command");
                c.run(socket, input.length > 1 ? input[1] : "", store, ecsSocket);
            }
            socket.disconnect();
        } catch (ServerCommandException e) {
            KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.ERROR, null, "invalid command");
            socket.println(message.toString());
        } catch (IOServerSocketException e) {
            logger.log(Level.WARNING, e.getMessage());
        }


    }
}
