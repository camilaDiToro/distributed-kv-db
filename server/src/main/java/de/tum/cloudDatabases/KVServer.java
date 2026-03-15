package de.tum.cloudDatabases;

import de.tum.cloudDatabases.arguments.ServerArgumentsParser;
import de.tum.cloudDatabases.communication.ECServerHandler;
import de.tum.cloudDatabases.communication.IOServerSocket;
import de.tum.cloudDatabases.communication.KVClientHandler;
import de.tum.cloudDatabases.exceptions.KVServerException;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * <h3>KVServer</h3>
 * This Java file implements a NoSQL database server that accepts
 * PUT, GET, and DELETE commands from multiple clients simultaneously.
 * Data is stored as key-value pairs in disk storage.
 * Clients can connect via TCP and modify data in real-time..
 *
 * @author Eckert Leo
 * @version 1.0
 * @since 2023-05-08
 */
public class KVServer implements Runnable {

    private static final Logger logger = Logger.getLogger(KVServer.class.getName());
    private final String[] args;

    public final ReentrantLock writeLock;
    private InetAddress ip;
    private int port;

    public KVServer(String[] args) {
        this.args = args;
        this.writeLock = new ReentrantLock();
    }

    @Override
    public void run() {

        ServerSocket kvServer = null;
        Socket ecServer;
        final ServerArgumentsParser parser = new ServerArgumentsParser(args);

        // If the user wants to read the available cl arguments, print them and finish the program.
        if (parser.displayHelp()) {
            System.out.println(ServerArgumentsParser.getServerHelp());
            return;
        }


        try {
            // set up logLevel, logFile, create persistenceDirectory and boostrapServer
            parser.setUp();
            KVStore store = new KVStore(parser.getDirectory(), parser.getCacheSize());
            store.setCacheMode(parser.getCacheStrategy());

            logger.log(Level.INFO, "Creating server socket in port " + parser + " and address " + parser.getAddress());


            this.ip = parser.getAddress();
            this.port = parser.getPort();

            logger.log(Level.INFO, "creating ecs socket");
            System.out.println("IP: " + parser.getBootstrapServerIP() + ">>>port:" + parser.getBootstrapServerPort());
            logger.log(Level.INFO, "IP: " + parser.getBootstrapServerIP() + ">>>port:" + parser.getBootstrapServerPort());
            ecServer = new Socket(parser.getBootstrapServerIP(), parser.getBootstrapServerPort());

            // handle ECS commands on a different thread
            ECServerHandler ecsHandler = new ECServerHandler(ecServer, this, store);
            Thread ecsThread = new Thread(ecsHandler);
            ecsThread.start();

            kvServer = new ServerSocket(parser.getPort(), 50, this.ip);

            //check if server was restarted to be sure that interrupt has been caught
            kvServer.setSoTimeout(2000);
            kvServer.setReuseAddress(true);

            while (!Thread.interrupted()) {
                try {
                    Socket client = kvServer.accept();
                    KVClientHandler clientHandler = new KVClientHandler(client, store, ecsHandler.getSocket());
                    new Thread(clientHandler).start();
                } catch (InterruptedIOException ignored) {
                } // allow !Tread.interrupted() to be run
            }

            // controlled shutdown
            logger.log(Level.INFO,"Controlled shutdown -> persist cache");
            store.persistCache();
            handleServerDeletion(ecsHandler, store, ecsThread);
            logger.log(Level.SEVERE, "SHUTTING DOWN SERVER");

        } catch (KVServerException | IOException e) {
            logger.log(Level.SEVERE,"Error connecting to ecs or client " + e.getMessage());
            e.printStackTrace();
            logger.log(Level.WARNING, e.getMessage());
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Unknown error: " + e.getMessage());
            logger.log(Level.FINEST, Arrays.toString(e.getStackTrace()));
        } finally {
            if (kvServer != null) {
                try {
                    logger.log(Level.FINER, "Closing server");
                    kvServer.close();
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error while closing the server " + e.getMessage());
                }
            }
        }
    }

    private void handleServerDeletion(ECServerHandler ecsHandler, KVStore store, Thread ecsThread){
        store.setLocked(true);
        IOServerSocket ecsSocket = ecsHandler.getSocket();
        // 1. Send the DELETE msg to the ecs.
        ecsSocket.println("DELETE");
        try {
            ecsThread.join();
        } catch (InterruptedException e) {
            logger.log(Level.SEVERE, "Could not join threads", e);
        }
    }

    public InetAddress getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }
}
