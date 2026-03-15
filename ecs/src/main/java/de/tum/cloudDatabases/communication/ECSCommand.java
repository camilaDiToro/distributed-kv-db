package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.exceptions.ECSException;
import de.tum.cloudDatabases.hashRing.HashRingManager;

import java.util.StringTokenizer;

/**
 * <h3>ECServer Commands</h3>
 * List of the commands the ECServer can handle:
 * {@link #DELETE}
 *
 *
 * @author Di Toro Camila
 * @version 1.0
 * @since   2023-06-03
 */
public enum ECSCommand {

    CONNECT() {
        @Override
        public boolean run(IOECSSocket socket, String userInput, HashRingManager hashRingManager) {
            StringTokenizer tk = new StringTokenizer(userInput);
            if(tk.countTokens()!=2){
                throw new ECSException("CONNECT command expects two arguments: ip port");
            }
            String ip = tk.nextToken();
            String port = tk.nextToken();

            socket.init(port);
            hashRingManager.addServer(socket);
            return false;
        }
    },
    DELETE() {
        @Override
        public boolean run(IOECSSocket socket, String userInput, HashRingManager hashRingManager) {
            hashRingManager.deleteServer(socket);
            return true;
        }
    },
    BEAT(){
        @Override
        public boolean run(IOECSSocket socket, String userInput, HashRingManager hashRingManager) {
            socket.beat();
            return false;
            //return true;
        }
    };

    ECSCommand() {

    }

    public static ECSCommand fromString(String command) {
        try {
            return valueOf(command.toUpperCase());
        } catch (Exception e) {
            throw new ECSException("The command " + command + " is not valid");
        }
    }

    /**
     * This method is used to run a specific ECS command.
     * Each command has its own implementation.
     * @param socket to interact with the server
     * @param userInput the data the user inputted in the command line
     * @param hashRingManager to handle server addition/deletion
     */
    public abstract boolean run(IOECSSocket socket, String userInput, HashRingManager hashRingManager);
}
