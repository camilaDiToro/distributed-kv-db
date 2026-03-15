package de.tum.cloudDatabases;

import de.tum.cloudDatabases.ECS.ECServer;
import de.tum.cloudDatabases.communication.ECSCommand;
import de.tum.cloudDatabases.communication.IOECSSocket;
import de.tum.cloudDatabases.exceptions.ECSException;
import de.tum.cloudDatabases.exceptions.HashRingException;
import de.tum.cloudDatabases.hashRing.HashRingManager;

import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class KVServerHandler implements Runnable {

    private final IOECSSocket server;
    private final HashRingManager hrManager;
    private boolean finished;
    private static final Logger LOGGER = Logger.getLogger(ECServer.class.getName());

    public KVServerHandler(Socket socket, HashRingManager hrManager) {
        this.server = new IOECSSocket(socket);
        this.hrManager = hrManager;
        this.finished = false;
    }

    @Override
    public void run() {
        try {
            String line;
            while ((line = server.receive()) != null && !finished) {
                LOGGER.log(Level.FINEST, "Reading KVServer command");
                String[] input = line.split("\\s+", 2);
                LOGGER.log(Level.FINEST, "Parsing KVServer command: " + String.join(" ", input));
                ECSCommand c = ECSCommand.fromString(input[0]);

                LOGGER.log(Level.FINEST, "Running KVServer command");
                finished = c.run(server, input.length > 1 ? input[1] : "", hrManager);
            }
            hrManager.deleteServer(server);
        } catch (ECSException | HashRingException e) {
            LOGGER.log(Level.WARNING, e.getMessage());
        }
    }
}
