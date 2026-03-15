package de.tum.cloudDatabases.communication;

import de.tum.cloudDatabases.KVObject;
import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.KVStore;
import de.tum.cloudDatabases.KeyHasher;
import de.tum.cloudDatabases.exceptions.KVServerException;
import de.tum.cloudDatabases.exceptions.ServerCommandException;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public enum ServerCommand {

    PUT() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.PUT_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            if (ServerCommand.stopWriting(store, socket)) {
                return;
            }

            String[] input = userInput.split("\\s+", 2);
            if (input.length < 2) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.PUT_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            String key = input[0];
            String value = input[1];
            String keyHash = KeyHasher.md5hash(key);
            logger.log(Level.FINE, "Executing: put " + key + "(hash: " + keyHash + ") " + input[1]);
            KVMessage<String, String> message = store.put(keyHash, value);
            message.setKey(key);
            socket.println(message.toString());

            //only propagate if server was responsible
            if (!(message.getMessageStatus() == KVMessage.MessageStatus.PUT_UPDATE || message.getMessageStatus() == KVMessage.MessageStatus.PUT_SUCCESS)) {
                return;
            }

            ServerNeighbour n1 = store.getN1();
            ServerNeighbour n2 = store.getN2();

            // only propagate changes if there are more than two servers
            if (n1 == null || n2 == null) return;
            PropagateChange p1 = new PropagateChange(n1, "put_read " + userInput);
            new Thread(p1).start();
            PropagateChange p2 = new PropagateChange(n2, "put_read " + userInput);
            new Thread(p2).start();

        }
    },
    PUT_READ() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.PUT_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            if (ServerCommand.stopWriting(store, socket)) {
                return;
            }

            String[] input = userInput.split("\\s+", 2);
            if (input.length < 2) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.PUT_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            String key = input[0];
            String value = input[1];
            String keyHash = KeyHasher.md5hash(key);
            logger.log(Level.FINE, "Executing: put_read " + key + "(hash: " + keyHash + ") " + input[1]);
            KVMessage<String, String> message = store.put_read(keyHash, value);
            message.setKey(key);
            socket.println(message.toString());
        }
    },
    GET() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.GET_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            if (store.isStopped()) {
                logger.log(Level.INFO, "Server is stopped. Sending server_stopped response");
                socket.println("server_stopped");
                return;
            }

            StringTokenizer tk = new StringTokenizer(userInput);

            if (tk.countTokens() != 1) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.GET_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            String key = tk.nextToken();
            String trimmedText = key;
            if (trimmedText.endsWith("\r\n")) {
                key = trimmedText.substring(0, trimmedText.length() - 2);
            }

            String keyHash = KeyHasher.md5hash(key);
            logger.log(Level.FINE, "Executing: get {0} with hash: {1}", new Object[]{key, keyHash});

            KVMessage<String, String> message = store.get(keyHash);
            message.setKey(key);
            socket.println(message.toString());
        }
    },
    DELETE() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            if (ServerCommand.stopWriting(store, socket)) {
                logger.log(Level.INFO, "Server is stopped for writing. Returning without executing delete operation.");
                return;
            }

            StringTokenizer tk = new StringTokenizer(userInput);

            if (tk.countTokens() != 1) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            String key = tk.nextToken();
            String keyHash = KeyHasher.md5hash(key);
            logger.log(Level.FINE, "Executing: delete {0} hash: {1}", new Object[]{key, keyHash});

            KVMessage<String, String> message = store.delete(keyHash);
            message.setKey(key);
            socket.println(message.toString());

            ServerNeighbour n1 = store.getN1();
            ServerNeighbour n2 = store.getN2();

            // only propagate changes if there are more than two servers
            if (n1 == null || n2 == null) return;
            PropagateChange p1 = new PropagateChange(n1, "put_delete " + userInput);
            new Thread(p1).start();
            PropagateChange p2 = new PropagateChange(n2, "put_delete " + userInput);
            new Thread(p2).start();
        }

    },
    DELETE_READ() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            if (ServerCommand.stopWriting(store, socket)) {
                logger.log(Level.INFO, "Server is stopped for writing. Returning without executing delete operation.");
                return;
            }

            StringTokenizer tk = new StringTokenizer(userInput);

            if (tk.countTokens() != 1) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            String key = tk.nextToken();
            String keyHash = KeyHasher.md5hash(key);
            logger.log(Level.FINE, "Executing: delete {0} hash: {1}", new Object[]{key, keyHash});

            KVMessage<String, String> message = store.delete_read(keyHash);
            message.setKey(key);
            socket.println(message.toString());
        }
    },

    KEYRANGE() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            logger.log(Level.INFO, "Sending all server information to client");
            socket.println(store.getAllServers());
        }

    },

    KEYRANGE_READ() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            if (!socket.isConnected()) {
                KVMessage<String, String> message = new KVMessage<>(KVMessage.MessageStatus.ERROR, null, null);
                socket.println(message.toString());
                return;
            }

            logger.log(Level.INFO, "Sending all read range information to client");
            socket.println(store.getAllReadRanges());
        }
    },
    KVSERVER_TRANSFER() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            socket.println("GET_ALL " + store.getStartWrite() + " " + store.getEndWrite());
            logger.log(Level.INFO, "Sent GET_ALL command to socket");

            Object receivedObject = socket.receiveObject();
            logger.log(Level.INFO, "Received object from socket");

            if (!(receivedObject instanceof ArrayList)) {
                logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
            }

            ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;
            socket.println("KVSERVER_TRANSFER_COMPLETE");
            logger.log(Level.INFO, "Sent KVSERVER_TRANSFER_COMPLETE command to socket");

            for (KVObject<String, String> o : valuesToStore) {
                store.put(o.getKey(), o.getValue());
            }
            logger.log(Level.INFO, "Stored values in the store");

            ecsSocket.println("CONNECT_SUCCESS");
            logger.log(Level.INFO, "Notified ECS server about success");
            store.setStopped(false);
        }
    },

    GET_ALL_WRITE_RANGE() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            ArrayList<KVObject<String, String>> writeValues = store.getAllWriteRange();
            socket.sendObject(writeValues);
            // TODO maybe a success message here?
        }
    },

    DELETE_UPDATE() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            store.setLocked(true);
            store.setStartWrite(userInput.trim());

            logger.log(Level.INFO, "Receiving object");
            Object receivedObject = socket.receiveObject();
            logger.log(Level.INFO, "Object received", receivedObject);

            if (!(receivedObject instanceof ArrayList)) {
                logger.log(Level.SEVERE, "Received data in an invalid format. An ArrayList was expected");
                throw new KVServerException("Received data to be stored in an invalid format");
            }

            ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;
            for (KVObject<String, String> o : valuesToStore) {
                store.put(o.getKey(), o.getValue());
            }
            logger.log(Level.INFO, "Stored values in the store");

            socket.println("SUCCESS");
            logger.log(Level.INFO, "Sent success message to the other KV servers");

            store.setLocked(false);
        }

    },

    EXCHANGE_RANGES_SERVER() {
        @Override
        public void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket) {
            // 4. Send the data
            ArrayList<KVObject<String, String>> writeValues = store.getAllWriteRange();
            socket.sendObject(writeValues);

            // 5. Receive the data
            Object receivedObject = socket.receiveObject();
            logger.log(Level.INFO, "Received data to replicate from kvs");
            System.out.println("Received data to replicate from kvs");
            if (!(receivedObject instanceof ArrayList)) {
                logger.log(Level.SEVERE, "Received object is not an instance of ArrayList");
            }

            ArrayList<KVObject<String, String>> valuesToStore = (ArrayList<KVObject<String, String>>) receivedObject;

            for (KVObject<String, String> o : valuesToStore) {
                store.put(o.getKey(), o.getValue());
            }


        }
    };

    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    private static boolean stopWriting(KVStore store, IOServerSocket socket) {
        if (store.isStopped()) {
            socket.println("server_stopped");
            logger.info("Server is stopped. Writing operations are not allowed.");
            return true;
        }
        if (store.isLocked()) {
            socket.println("server_write_lock");
            logger.info("Server is locked for write operations.");
        }
        return false;
    }


    ServerCommand() {

    }

    public static ServerCommand fromString(String command) {
        try {
            return valueOf(command.toUpperCase());
        } catch (Exception e) {
            throw new ServerCommandException("The command " + command + "is not valid");
        }
    }

    /**
     * This method is used to run a specific server command.
     *
     * @param socket to interact with the client
     */
    public abstract void run(IOServerSocket socket, String userInput, KVStore store, IOServerSocket ecsSocket);
}
