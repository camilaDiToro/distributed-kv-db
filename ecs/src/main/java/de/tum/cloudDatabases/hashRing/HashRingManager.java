package de.tum.cloudDatabases.hashRing;

import de.tum.cloudDatabases.ECS.ECServer;
import de.tum.cloudDatabases.communication.IOECSSocket;
import de.tum.cloudDatabases.monitoring.HeartBeatChecker;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * <h3>HashRingManager</h3>
 * <p>
 * Handles KVServers addition and deletion by using a HashRing
 *
 * @author Di Toro Camila
 * @version 1.0
 * @since 2023-06-03
 */
public class HashRingManager {

    private final HashRing hashRing = new HashRing();
    private final ReentrantLock lock = new ReentrantLock();
    private HeartBeatChecker beatChecker;
    private static final Logger logger = Logger.getLogger(ECServer.class.getName());

    public HashRingManager() {
        beatChecker = new HeartBeatChecker(this);
    }

    public void addServer(IOECSSocket server) {
        lock.lock();
        try {

            /*******************************************************************
             *                            DATA TRANSFER
             * ****************************************************************/
            // 1. KV Server connects to ECS
            logger.log(Level.FINE, String.format("Adding kv server of ip %s, port %d and hash %s to the hash ring", server.getIp(), server.getPort(), server.getMd5Hash()));

            // Add the server to the hashRing
            HashRingNodePair pair = hashRing.addServer(server);
            HashRingNode newServer = pair.getFirstNode();

            System.out.println("ADD_SERVER ECS 1");

            // Special case: when the first node is added indicate the other servers to exchange their data.
            // Do it before sending the data to the third server so that the data can be exchanged all at once.
            if (hashRing.size() == 3) {
                HashRingNodePair previousNodes = hashRing.getPreviousNodes(newServer);
                IOECSSocket s = previousNodes.getFirstNode().getSocket();
                IOECSSocket s2 = previousNodes.getSecondNode().getSocket();
                s2.println(String.format("EXCHANGE_RANGES %s %d", s.getIp(), s.getPort()));
            }

            // 2. Tell the new server its ranges of ips
            // Message "ADD_SUCCESS <start> <end>"
            String sending = "ADD_SUCCESS " + newServer.getStart() + " " + newServer.getSocket().getMd5Hash();
            newServer.getSocket().println(sending);

            // 3. Tell the next server in the hashRing that its range is different
            HashRingNode updatedServer = pair.getSecondNode();

            // In case it is the first server
            if (updatedServer.getSocket().getMd5Hash().equals(newServer.getSocket().getMd5Hash())) {
                updatedServer.getSocket().println("UPDATE_OTHERS KEY_RANGE " + hashRing.getSerializedData());
                return;
            }

            logger.log(Level.FINE, String.format("The kv server of ip %s, port %d and hash %s was updated",
                    updatedServer.getSocket().getIp(), updatedServer.getSocket().getPort(), updatedServer.getSocket().getMd5Hash()));


            // The new server needs to know its new range of data and the ip and port of the new server to
            // send the data
            // Message "ADD_UPDATE <new_start> <new_server_ip>:<new_server_port>"
            updatedServer.getSocket().println("ADD_UPDATE " + updatedServer.getStart() + " "
                    + newServer.getSocket().getIp() + " " + newServer.getSocket().getPort());


            //Steps 4 to 7 KvServer - KvServer communication

            // 8. Check if the data has been properly transferred between servers.
            String msg = newServer.getSocket().receive();

            if (msg == null || !msg.trim().equals("CONNECT_SUCCESS")) {
                hashRing.removeServer(server);
                logger.log(Level.FINE, String.format("kv server of ip %s, port %d and hash %s did not send the msg CONNECT_SUCCESS. Instead it sent: %s",
                        server.getIp(), server.getPort(), server.getMd5Hash(), msg));
                return;
            }

            logger.log(Level.FINE, String.format("kv server of ip %s, port %d and hash %s successfully added to de hash ring",
                    server.getIp(), server.getPort(), server.getMd5Hash()));
            // 9. Each server receives a message with this format
            // <start>, <end>, <ip:port> ; <start>, <end>, <ip:port> ; ...
            logger.log(Level.FINE, "Updating others... ");
            String serializedData = hashRing.getSerializedData();

            /*******************************************************************
             *                           REPLICATION
             * ****************************************************************/

            if (hashRing.size() < 3) {
                for (HashRingNode node : hashRing) {
                    // The message UPDATE_OTHERS means that the server that receives this just needs to change the
                    // ranges for other servers that has stored. The data that stores does not change.
                    node.getSocket().println("UPDATE_OTHERS KEY_RANGE " + serializedData);
                }
                return;
            }

            HashRingNodePair previousNodes = hashRing.getPreviousNodes(newServer);

            if (previousNodes == null) {
                logger.log(Level.SEVERE, String.format("kv server of ip %s, port %d and hash %s was not found in the hashRing",
                        server.getIp(), server.getPort(), server.getMd5Hash()));
                return;
            }

            // 1. The added server receives the ip and port of the servers whose data needs to request
            // Message: ADD_UPDATE_READ <ip1> <port1> <ip2> <port2>
            // Note: ip1 port1 corresponds to the nearest neighbour
            sending = String.format("ADD_UPDATE_READ %s %d %s %d",
                    previousNodes.getFirstNode().getSocket().getIp(),
                    previousNodes.getFirstNode().getSocket().getPort(),
                    previousNodes.getSecondNode().getSocket().getIp(),
                    previousNodes.getSecondNode().getSocket().getPort());
            newServer.getSocket().println(sending);

            // 2. Server requests the data -> kvserver job

            System.out.println("ADD_SERVER ECS 9");
            // 3. Wait until the server is ready
            // Expected message: READY
            msg = newServer.getSocket().receive();

            if (msg == null || !msg.trim().equals("READY")) {
                hashRing.removeServer(server);
                logger.log(Level.FINE, String.format("kv server of ip %s, port %d and hash %s did not send the msg READY. Instead it sent: %s",
                        server.getIp(), server.getPort(), server.getMd5Hash(), msg));
                return;
            }

            // 4. Update the read ranges of the 3 relevant servers (1 added and 2 next servers)
            // Message: READ_RANGE <start> <end> <n1ip> <n1port> <n1ip> <n2ip> <n2port>
            HashRingNodePair nextNodes = hashRing.getNextNodes(newServer);
            HashRingNodePair nextnextNodes = hashRing.getNextNodes(nextNodes.getSecondNode());
            HashRingNodePair prevprevNodes = hashRing.getPreviousNodes(previousNodes.getSecondNode());
            sending = String.format("READ_RANGE %s %s %s %d %s %d \r\n",
                    previousNodes.getSecondNode().getStart(),
                    newServer.getStart(),
                    nextNodes.getFirstNode().getSocket().getIp(),
                    nextNodes.getFirstNode().getSocket().getPort(),
                    nextNodes.getSecondNode().getSocket().getIp(),
                    nextNodes.getSecondNode().getSocket().getPort());
            newServer.getSocket().println(sending);

            // Note: n1ip n1port corresponds to the nearest neighbour

            nextNodes.getFirstNode().getSocket().println(
                    String.format("READ_RANGE %s %s %s %d %s %d \r\n",
                            previousNodes.getFirstNode().getStart(),
                            nextNodes.getFirstNode().getStart(),
                            nextNodes.getSecondNode().getSocket().getIp(),
                            nextNodes.getSecondNode().getSocket().getPort(),
                            nextnextNodes.getFirstNode().getSocket().getIp(),
                            nextnextNodes.getFirstNode().getSocket().getPort()
                    )
            );

            nextNodes.getSecondNode().getSocket().println(
                    String.format("READ_RANGE %s %s %s %d %s %d \r\n",
                            newServer.getStart(),
                            nextNodes.getSecondNode().getStart(),
                            nextnextNodes.getFirstNode().getSocket().getIp(),
                            nextnextNodes.getFirstNode().getSocket().getPort(),
                            nextnextNodes.getSecondNode().getSocket().getIp(),
                            nextnextNodes.getSecondNode().getSocket().getPort()
                    )
            );
            //update read range of previous nodes so they know who to propagate changes to
            previousNodes.getFirstNode().getSocket().println(
                    String.format("READ_RANGE %s %s %s %d %s %d \r\n",
                            prevprevNodes.getFirstNode().getStart(),
                            previousNodes.getFirstNode().getStart(),
                            newServer.getSocket().getIp(),
                            newServer.getSocket().getPort(),
                            nextNodes.getFirstNode().getSocket().getIp(),
                            nextNodes.getFirstNode().getSocket().getPort()
                    )
            );
            previousNodes.getSecondNode().getSocket().println(
                    String.format("READ_RANGE %s %s %s %d %s %d \r\n",
                            prevprevNodes.getSecondNode().getStart(),
                            previousNodes.getSecondNode().getStart(),
                            previousNodes.getFirstNode().getSocket().getIp(),
                            previousNodes.getFirstNode().getSocket().getPort(),
                            newServer.getSocket().getIp(),
                            newServer.getSocket().getPort()
                    )
            );


            // 5. Notify everybody of the changes
            // Message: UPDATE_OTHERS KEY_RANGE <start>,<end>,<ip:port>;... KEY_RANGE_READ <start>,<end>,<ip:port>;...
            String keyRangeRead = hashRing.getSerializedDataReadRange();
            for (HashRingNode node : hashRing) {
                node.getSocket().println("UPDATE_OTHERS KEY_RANGE " + serializedData + " KEY_RANGE_READ " + keyRangeRead);
            }


        } finally {
            lock.unlock();
        }
    }

    public void deleteServer(IOECSSocket server) {
        lock.lock();
        try {
            // 1. KV Server sends delete command
            logger.log(Level.FINE, String.format("Deleting kv server of ip %s, port %d and hash %s from the hash ring", server.getIp(), server.getPort(), server.getMd5Hash()));
            HashRingNode updated = hashRing.removeServer(server);

            // Nothing to be updated (last server is deleted or trying to delete a server that does not exist.)
            if (updated == null) {
                logger.log(Level.FINE, "Nothing to be updated, server deleted");
                return;
            }

            // 2. Notify the deleted server that the deletion was successful and let him know who he has to send
            // its data to
            // Message "DELETE_SUCCESS <ip> <port>"
            server.println("DELETE_SUCCESS " + updated.getSocket().getIp() + " " + updated.getSocket().getPort());

            // Steps 3 to 5 KvServer - KvServer communication

            // firstNode = kvs2 , secondNode = kvs1
            HashRingNodePair previousNodes = hashRing.getPreviousNodes(updated);

            // Special case: 3rd server is deleted, no more replication needs to be done
            if (hashRing.size() == 2) {
                previousNodes.getFirstNode().getSocket().println("DELETE_REPLICA");
                previousNodes.getSecondNode().getSocket().println("DELETE_REPLICA");
            }
            // If there are more than 2 servers replicas need to be updated
            else if (hashRing.size() > 2) {
                HashRingNodePair nextNodes = hashRing.getNextNodes(updated);
                HashRingNode kvs1 = previousNodes.getSecondNode();
                HashRingNode kvs2 = previousNodes.getFirstNode();

                // 7. Send to "server4" its new readStart and the ip port of the kvs it needs to request data to replicate (kvs1)
                // Message: DELETE_UPDATE_READ <newStart> <ip> <port>
                updated.getSocket().println(String.format("DELETE_UPDATE_READ %s %s %d",
                        kvs1.getStart(), kvs1.getSocket().getIp(), kvs1.getSocket().getPort()));

                // 7. Send to "server5" its new readStart and the ip port of the kvs it needs to request data to replicate (kvs2)
                nextNodes.getFirstNode().getSocket().println(String.format("DELETE_UPDATE_READ %s %s %d",
                        kvs2.getStart(), kvs2.getSocket().getIp(), kvs2.getSocket().getPort()));
            }
            // If there is just one server left, nothing needs to be done.
            // The case of deleting the last server was handled before.

            // 8. KvServer - KvServer communication

            // 9. Each server receives a message with this format
            // <start>, <end>, <ip:port> ; <start>, <end>, <ip:port> ; ...
            logger.log(Level.FINE, "Updating others... ");
            String s = hashRing.getSerializedData();
            if (hashRing.size() > 2) {
                s = s.concat(" KEY_RANGE_READ " + hashRing.getSerializedDataReadRange());
            }
            for (HashRingNode node : hashRing) {
                // The message UPDATE_OTHERS means that the server that receives this just needs to change the
                // ranges for other servers that has stored. The data that stores does not change.
                if (!node.getSocket().getMd5Hash().equals(updated.getSocket().getMd5Hash())) {
                    node.getSocket().println("UPDATE_OTHERS KEY_RANGE " + s);
                }
            }
        } finally {
            lock.unlock();
        }
    }

    public void checkBeats() {
        boolean updates = false;
        for(HashRingNode node : hashRing){
            if(!node.getSocket().checkBeat()){
                updates = true;
                HashRingNode updated = hashRing.removeServer(node.getSocket());

                if(updated != null){
                    // firstNode = kvs2 , secondNode = kvs1
                    HashRingNodePair previousNodes = hashRing.getPreviousNodes(updated);

                    // Special case: 3rd server is deleted, no more replication needs to be done
                    if (hashRing.size() == 2) {
                        previousNodes.getFirstNode().getSocket().println("DELETE_REPLICA");
                        previousNodes.getSecondNode().getSocket().println("DELETE_REPLICA");
                    }
                    // If there are more than 2 servers replicas need to be updated
                    else if (hashRing.size() > 2) {
                        HashRingNodePair nextNodes = hashRing.getNextNodes(updated);
                        HashRingNode kvs1 = previousNodes.getSecondNode();
                        HashRingNode kvs2 = previousNodes.getFirstNode();

                        // 7. Send to "server4" its new readStart and the ip port of the kvs it needs to request data to replicate (kvs1)
                        // Message: DELETE_UPDATE_READ <newStart> <ip> <port>
                        updated.getSocket().println(String.format("DELETE_UPDATE_READ %s %s %d",
                                kvs1.getStart(), kvs1.getSocket().getIp(), kvs1.getSocket().getPort()));

                        // 7. Send to "server5" its new readStart and the ip port of the kvs it needs to request data to replicate (kvs2)
                        nextNodes.getFirstNode().getSocket().println(String.format("DELETE_UPDATE_READ %s %s %d",
                                kvs2.getStart(), kvs2.getSocket().getIp(), kvs2.getSocket().getPort()));
                    }
                    // If there is just one server left, nothing needs to be done.
                }
            }
        }
        if(updates){
            logger.log(Level.FINE, "Updating others... ");
            String s = hashRing.getSerializedData();
            if (hashRing.size() > 2) {
                s = s.concat(" KEY_RANGE_READ " + hashRing.getSerializedDataReadRange());
            }
            for (HashRingNode node : hashRing) {
                node.getSocket().println("UPDATE_OTHERS KEY_RANGE " + s);
            }
        }
    }
}
