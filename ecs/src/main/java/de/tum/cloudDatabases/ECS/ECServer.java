package de.tum.cloudDatabases.ECS;

import de.tum.cloudDatabases.KVServerHandler;
import de.tum.cloudDatabases.exceptions.ECSException;
import de.tum.cloudDatabases.exceptions.HashRingException;
import de.tum.cloudDatabases.hashRing.HashRingManager;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ECServer implements Runnable {

    private static final Logger logger = Logger.getLogger(ECServer.class.getName());
    private final String[] args;

    public ECServer(String[] args) {
        this.args = args;
    }

    @Override
    public void run() {

        ServerSocket ecServer = null;
        final ECSArgumentParser parser = new ECSArgumentParser(args);

        // If the user wants to read the available cl arguments, print them and finish the program.
        if (parser.displayHelp()) {
            System.out.println(ECSArgumentParser.getHelp());
            return;
        }


        try {
            // set up logLevel, logFile, create persistenceDirectory and boostrapServer
            parser.setUp();

            logger.log(Level.INFO, "Creating server socket in port " + parser + " and address " + parser.getAddress());
            HashRingManager hashRingManager = new HashRingManager();
            ecServer = new ServerSocket(parser.getPort(), 50, parser.getAddress());

            // check if server was restarted to be sure that interrupt has been caught
            ecServer.setSoTimeout(2000);
            ecServer.setReuseAddress(true);

            while (!Thread.interrupted()) {
                try {
                    Socket kvServer = ecServer.accept();
                    KVServerHandler serverHandler = new KVServerHandler(kvServer, hashRingManager);
                    new Thread(serverHandler).start();
                } catch (InterruptedIOException ignored) {
                } // allow !Tread.interrupted() to be run
            }

            // controlled shutdown
            // TODO check what to do
            logger.log(Level.SEVERE, "SHUTTING DOWN SERVER");

        } catch (ECSException | HashRingException | IOException e) {
            logger.log(Level.WARNING, e.getMessage());
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Unknown error: " + e.getMessage());
            logger.log(Level.FINEST, Arrays.toString(e.getStackTrace()));
        } finally {
            if (ecServer != null) {
                try {
                    logger.log(Level.FINER, "Closing ecServer");
                    ecServer.close();
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error while closing the ecServer " + e.getMessage());
                }
            }
        }
    }
}
