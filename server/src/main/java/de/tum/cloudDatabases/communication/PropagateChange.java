package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.KVServer;

import java.io.IOException;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PropagateChange implements Runnable {
    private ServerNeighbour neighbour;
    private String message;
    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    public PropagateChange(ServerNeighbour neighbour, String message) {
        this.neighbour = neighbour;
        this.message = message;
    }

    @Override
    public void run() {
        try {
            // Connect to two neighbours
            logger.info("Connecting to neighbour...");
            IOServerSocket n1Socket = new IOServerSocket(new Socket(neighbour.ip(), neighbour.port()));

            // Read welcome messages
            n1Socket.receive();

            // Send put request
            logger.info("Sending put/delete request...");
            n1Socket.println(message);

            // Receive reponse
            n1Socket.receive();

            // Close connections
            logger.info("Closing connection to neighbour...");
            n1Socket.disconnect();

        } catch (IOException e) {
            logger.log(Level.SEVERE, "An error occurred while propagating the changes to the neighbour", e);
        }
    }
}
