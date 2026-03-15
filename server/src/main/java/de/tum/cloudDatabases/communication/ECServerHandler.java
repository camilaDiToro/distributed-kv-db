package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.KVStore;
import de.tum.cloudDatabases.monitoring.HeartBeatScheduler;

import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ECServerHandler implements Runnable {
    private final IOServerSocket socket;
    private final KVServer server;
    private final KVStore store;
    private final Logger logger = Logger.getLogger(KVServer.class.getName());

    public ECServerHandler(Socket socket, KVServer server, KVStore store) {
        this.socket = new IOServerSocket(socket);
        this.server = server;
        this.store = store;
    }

    @Override
    public void run() {
        String line;
        logger.log(Level.INFO, "Started ECS thread");
        socket.println("CONNECT " + server.getIp() + " " + server.getPort());
        HeartBeatScheduler beatScheduler = new HeartBeatScheduler(socket);
        while ((line = socket.receive()) != null && !Thread.interrupted()) {
            while (!line.endsWith("\r\n")) {
                line = line.concat(socket.receive());
            }
            logger.log(Level.INFO, "ECS: RECEIVED: " + line);
            String[] splitLine = line.split("\\s+", 2);
            ServerECSCommand command = ServerECSCommand.fromString(splitLine[0]);
            logger.log(Level.INFO, "ECS: Executing command: " + command.toString());
            command.run(socket, splitLine[1], store);
            logger.log(Level.INFO, "ECS: Command execution complete");
        }
    }


    public IOServerSocket getSocket() {
        return socket;
    }
}
