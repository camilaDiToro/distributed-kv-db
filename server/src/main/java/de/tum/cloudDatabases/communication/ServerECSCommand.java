package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.KVObject;
import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.KVStore;
import de.tum.cloudDatabases.exceptions.ECSCommandException;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

public enum ServerECSCommand {

    ADD_SUCCESS() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            String[] splitInput = ecsInput.split(" ");
            store.setStartWrite(splitInput[0]);

            String trimmedText = splitInput[1];
            if (trimmedText.endsWith("\r\n")) {
                trimmedText = trimmedText.substring(0, trimmedText.length() - 2);
            }

            store.setEndWrite(trimmedText);
            if (store.getStartWrite().equals(store.getEndWrite())) {
                store.setStopped(false);
            }
        }
    },
    ADD_UPDATE() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            store.setLocked(true);
            String[] splitInput = ecsInput.replace("\r\n", "").split("\\s+");
            String newStart = splitInput[0];
            ArrayList<KVObject<String, String>> outdatedValues = store.getAllInRange(newStart, store.getEndWrite());
            store.setStartWrite(newStart);

            String newServerIP = splitInput[1];
            int newServerPort = Integer.parseInt(splitInput[2]);

            logger.log(Level.INFO, "Connecting to new server: IP = {0}, Port = {1}", new Object[]{newServerIP, newServerPort});

            //say hi to next server (STEP 4)
            try {
                Socket newServerSocket = new Socket(newServerIP, newServerPort);
                IOServerSocket newIOServerSocket = new IOServerSocket(newServerSocket);
                String serverConnectedMessage = newIOServerSocket.receive();

                // STEP 5
                if (!serverConnectedMessage.equals("Connected.")) {
                    logger.log(Level.SEVERE, "Could not verify connection with the socket!");
                }

                logger.log(Level.INFO, "Sending transfer signal to the new server");

                newIOServerSocket.println("KVSERVER_TRANSFER"); // signal that it is a transfer and not a client

                newIOServerSocket.receive(); // comes with ranges that are ignored, because they are not necessary

                logger.log(Level.INFO, "Performing data transfer to the new server");

                //do transfer
                newIOServerSocket.sendObject(outdatedValues);
                String successMessage = newIOServerSocket.receive();
                if (!successMessage.equals("KVSERVER_TRANSFER_COMPLETE")) {
                    //ERROR SHOULD NOT HAPPEN, BUT MAYBE RETRY
                }

                //invalidate all outdated Values
                for (KVObject<String, String> o : outdatedValues) {
                    store.delete(o.getKey());
                    logger.log(Level.INFO, "Deleted key {0} from server of range {1} - {2}",
                            new Object[]{o.getKey(), store.getStartWrite(), store.getEndWrite()});
                }

            } catch (IOException e) {
                throw new RuntimeException(e);
            } finally {
                store.setLocked(false);
            }

            logger.log(Level.INFO, "ADD_SUCCESS() method completed");
        }

    },
    UPDATE_OTHERS() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            String tmp = ecsInput.split("KEY_RANGE ")[1];
            if (tmp.contains(" KEY_RANGE_READ ")) {
                String[] splitranges = tmp.split(" KEY_RANGE_READ ");
                store.setAllServers(splitranges[0]);
                store.setAllReadRanges(splitranges[1]);
            } else {
                store.setAllServers(tmp);
            }

        }
    },

    ADD_UPDATE_READ() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            String[] splitInput = ecsInput.replace("\r\n", "").split("\\s+");
            String ip1 = splitInput[0];
            int port1 = Integer.parseInt(splitInput[1]);
            String ip2 = splitInput[2];
            int port2 = Integer.parseInt(splitInput[3]);

            logger.log(Level.INFO, "Connecting to new server: IP = {0}, Port = {1}", new Object[]{ip1, port1});

            try {
                // Server 1
                // STEP 1
                Socket serverSocket1 = new Socket(ip1, port1);
                IOServerSocket IOServerSocket1 = new IOServerSocket(serverSocket1);
                String serverConnectedMessage = IOServerSocket1.receive();

                if (!serverConnectedMessage.equals("Connected.")) {
                    logger.log(Level.SEVERE, "Could not verify connection with the socket!");
                }

                logger.log(Level.INFO, "Sending transfer signal to the server 1");

                IOServerSocket1.println("GET_ALL_WRITE_RANGE");

                // STEP 2
                Object receivedObject = IOServerSocket1.receiveObject();
                logger.log(Level.INFO, "Received object from socket");

                if (!(receivedObject instanceof ArrayList)) {
                    logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
                }

                ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;
                for (KVObject<String, String> o : valuesToStore) {
                    store.putNotRange(o.getKey(), o.getValue());
                }
                logger.log(Level.INFO, "Stored values in the store from server 1");

                // Server 2
                // STEP 1
                logger.log(Level.INFO, "Connecting to new server: IP = {0}, Port = {1}", new Object[]{ip2, port2});


                Socket serverSocket2 = new Socket(ip2, port2);
                IOServerSocket IOServerSocket2 = new IOServerSocket(serverSocket2);
                serverConnectedMessage = IOServerSocket2.receive();

                if (!serverConnectedMessage.equals("Connected.")) {
                    logger.log(Level.SEVERE, "Could not verify connection with the socket!");
                }

                logger.log(Level.INFO, "Sending transfer signal to the server 2");

                IOServerSocket2.println("GET_ALL_WRITE_RANGE");

                // STEP 2
                receivedObject = IOServerSocket2.receiveObject();
                logger.log(Level.INFO, "Received object from socket");

                if (!(receivedObject instanceof ArrayList)) {
                    logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
                }

                valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;
                for (KVObject<String, String> o : valuesToStore) {
                    store.putNotRange(o.getKey(), o.getValue());
                }
                logger.log(Level.INFO, "Stored values in the store from Server 2");

                // STEP 3
                socket.println("READY");

            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    },
    /**
     * READ_RANGE receives start, end, n1ip n1p n2ip n2p as arguments and deletes everything outside write and read range
     * n1ip n1p n2ip n2p are stored for later use in the deletion phase
     */
    READ_RANGE() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            // process arguments
            String[] splitInput = ecsInput.replace("\r\n", "").split("\\s+");
            store.setStartRead(splitInput[0]);
            store.setEndRead(splitInput[1]);
            String ip1 = splitInput[2];
            int port1 = Integer.parseInt(splitInput[3]);
            String ip2 = splitInput[4];
            int port2 = Integer.parseInt(splitInput[5]);
            store.setN1(new ServerNeighbour(ip1, port1));
            store.setN2(new ServerNeighbour(ip2, port2));
            // remove everything outside current read or write range
            store.cleanup();
        }
    },

    /**
     * DELETE_UPDATE_RANGE receives a new startRead and ip and port from a
     * server that it needs to get all writeValues from to replicate
     */
    DELETE_UPDATE_READ() {
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            // Process arguments
            String[] splitInput = ecsInput.replace("\r\n", "").split("\\s+");
            store.setStartRead(splitInput[0]);

            ServerNeighbour replicasServerInfo = new ServerNeighbour(splitInput[1], Integer.parseInt(splitInput[2]));

            try {
                Socket replicaServerSocket = new Socket(replicasServerInfo.ip(), replicasServerInfo.port());
                IOServerSocket replicaServer = new IOServerSocket(replicaServerSocket);

                // Receive welcome message
                if (!replicaServer.receive().equals("Connected.")) {
                    logger.log(Level.SEVERE, "Could not verify connection with the socket!");
                }

                logger.log(Level.INFO, "Sending transfer signal to the server");
                replicaServer.println("GET_ALL_WRITE_RANGE");

                Object receivedObject = replicaServer.receiveObject();
                logger.log(Level.INFO, "Received object from socket");

                if (!(receivedObject instanceof ArrayList)) {
                    logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
                }

                ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;
                for (KVObject<String, String> o : valuesToStore) {
                    store.putNotRange(o.getKey(), o.getValue());
                }
                logger.log(Level.INFO, "Stored values in the store from server 1");

            } catch (IOException e) {
                throw new RuntimeException(e);
            }

        }

    },

    DELETE_REPLICA() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            store.setLocked(true);
            store.setN1(null);
            store.setN2(null);
            // Read range and Write range will be the same
            store.setEndRead(store.getEndWrite());
            // Everything outside new range will be deleted
            store.cleanup();
            store.setLocked(false);
        }
    },

    DELETE_SUCCESS() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            // 2. Receive DELETE_SUCCESS <ip> <port> from the ecs.
            String[] splitLine = ecsInput.split("\\s+");
            if (splitLine.length < 2) {
                logger.log(Level.SEVERE, "Missing arguments while trying to delete kvs. Received " + ecsInput + " instead of <ip> <port>");
            }

            // Try to connect to the server that will receive the data.
            String newServerIP = splitLine[0];
            int newServerPort = Integer.parseInt(splitLine[1]);

            Socket newServerSocket = null;
            try {
                newServerSocket = new Socket(newServerIP, newServerPort);
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Error while trying to connect to the kvs that should receive the data after kvs deletion");
            }
            IOServerSocket newIOServerSocket = new IOServerSocket(newServerSocket);
            String serverMessage = newIOServerSocket.receive();

            // 3. Receive the welcome msg from the kvs that will receive the data.
            if (!serverMessage.equals("Connected.")) {
                logger.log(Level.INFO, "Welcome message \"Connected.\" expected, but instead received: " + serverMessage);
            }

            ArrayList<KVObject<String, String>> data = store.getAllData();
            // 4. Send the new start and all the data to the other kvs
            //    Format: DELETE_UPDATE <new_start> <data>
            newIOServerSocket.println("DELETE_UPDATE " + store.getStartWrite());
            newIOServerSocket.sendObject(data);

            // 5. Wait for the success msg form the other kvs
            serverMessage = newIOServerSocket.receive();
            if (!serverMessage.equals("SUCCESS")) {
                logger.log(Level.SEVERE, "Expected message \"SUCCESS\", but instead received: "
                        + serverMessage + ". Kvs might have not been able to store the data");
            }

            // 6. Send success msg to ecs
            socket.println("SUCCESS");
            socket.disconnect();
        }
    },

    EXCHANGE_RANGES() {
        @Override
        public void run(IOServerSocket socket, String ecsInput, KVStore store) {
            // 1. Receive EXCHANGE_RANGES <ip> <port> from the ecs.
            String[] splitLine = ecsInput.split("\\s+");
            if (splitLine.length < 2) {
                logger.log(Level.SEVERE, "Missing arguments while trying to delete kvs. Received " + ecsInput + " instead of <ip> <port>");
            }

            // Try to connect to the server that will receive the data.
            String newServerIP = splitLine[0];
            int newServerPort = Integer.parseInt(splitLine[1]);

            Socket newServerSocket = null;
            try {
                newServerSocket = new Socket(newServerIP, newServerPort);
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Error while trying to connect to the kvs that should receive the data after kvs deletion");
                return;
            }

            IOServerSocket newIOServerSocket = new IOServerSocket(newServerSocket);
            String serverMessage = newIOServerSocket.receive();

            // 2. Receive the welcome msg from the kvs that will receive the data.
            if (serverMessage == null || !serverMessage.equals("Connected.\r\n")) {
                logger.log(Level.INFO, "Welcome message \"Connected.\" expected, but instead received: " + serverMessage);
            }

            // 3. Indicate to the other kvs that we are going to exchange ranges
            newIOServerSocket.println("EXCHANGE_RANGES_SERVER");

            // 4. Receive the data
            Object receivedObject = newIOServerSocket.receiveObject();
            logger.log(Level.INFO, "Received data to replicate from kvs");

            if (!(receivedObject instanceof ArrayList)) {
                logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
            }

            // 5. Send the data
            ArrayList<KVObject<String, String>> writeValues = store.getAllWriteRange();
            newIOServerSocket.sendObject(writeValues);

            // 6. Store the data
            ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;

            for (KVObject<String, String> o : valuesToStore) {
                store.putNotRange(o.getKey(), o.getValue());
            }
        }
    };

    private static final Logger logger = Logger.getLogger(KVServer.class.getName());


    public static ServerECSCommand fromString(String command) {
        try {
            return valueOf(command.toUpperCase());
        } catch (Exception e) {
            throw new ECSCommandException("The command " + command + "is not valid");
        }
    }

    public abstract void run(IOServerSocket socket, String ecsInput, KVStore store);
}
