package de.tum.cloudDatabases.hashRing;

import de.tum.cloudDatabases.communication.IOECSSocket;

import java.util.LinkedList;
import java.util.ListIterator;

/**
 * <h3>HashRing</h3>
 * Consistent Hashing is a distributed hashing scheme that operates independently of the number of servers
 * or objects in a distributed hash table by assigning them a position on an abstract circle, or hash ring.
 * This allows servers and objects to scale without affecting the overall system.
 * <p>
 * This implementation uses Message Digest Algorithm 5 (MD5) for all hash operations.
 * The position of a particular storage server is calculated by hashing its address and port (<IP>:<Port>).
 *
 * @author Di Toro Camila
 * @version 1.0
 * @since 2023-06-03
 */
public class HashRing extends LinkedList<HashRingNode> {

    public HashRingNodePair addServer(IOECSSocket socket) {

        HashRingNode newNode = new HashRingNode(socket);

        ListIterator<HashRingNode> iterator = this.listIterator();
        HashRingNode next = null;
        HashRingNode previous = null;

        while (iterator.hasNext()) {
            previous = next;
            next = iterator.next();
            if (newNode.compareTo(next) <= 0) {
                iterator.previous();
                break;
            }
        }

        iterator.add(newNode);

        if (!iterator.hasNext()) {
            previous = next;
            next = this.getFirst();
        }

        //The range of the new node starts in the hash of the previous one
        if (previous != null) {
            newNode.setStart(previous.getSocket().getMd5Hash());
        }
        // Since the range is circular, the previous of the first node is the last node
        else {
            newNode.setStart(this.getLast().getSocket().getMd5Hash());
        }

        // The next node start hash has to be updated as well,
        next.setStart(newNode.getSocket().getMd5Hash());

        //Return the new node and the next node that has changes
        return new HashRingNodePair(newNode, next);
    }

    public HashRingNode removeServer(IOECSSocket socket) {
        if (this.isEmpty()) {
            return null;
        }

        HashRingNode toDelete = new HashRingNode(socket);
        if (this.size() == 1) {
            this.remove(toDelete);
            return null;
        }

        ListIterator<HashRingNode> iterator = this.listIterator();
        HashRingNode next = null;
        HashRingNode previous;

        while (true) {
            previous = next;
            next = iterator.next();
            if (toDelete.compareTo(next) == 0) {
                iterator.remove();
                next = iterator.hasNext() ? iterator.next() : this.getFirst();
                break;
            } else if (!iterator.hasNext()) {
                return null;
            }
        }

        previous = previous != null ? previous : this.getLast();

        // The next node start hash has to be updated
        next.setStart(previous.getSocket().getMd5Hash());
        return next;
    }

    public HashRingNodePair getPreviousNodes(HashRingNode node){
        if(size()<3){
            return null;
        }
        ListIterator<HashRingNode> iterator = this.listIterator(size());

        boolean found = false;
        while(iterator.hasPrevious() && !found){
            if(iterator.previous().equals(node)){
                found = true;
            }
        }

        if(!found){
            return null;
        }

        HashRingNodePair toReturn = new HashRingNodePair();
        if(iterator.hasPrevious()){
            toReturn.setFirstNode(iterator.previous());
        }else{
            iterator = this.listIterator(size());
            toReturn.setFirstNode(iterator.previous());
        }
        if(iterator.hasPrevious()){
            toReturn.setSecondNode(iterator.previous());
        }else{
            iterator = this.listIterator(size());
            toReturn.setSecondNode(iterator.previous());
        }
        return toReturn;
    }

    public HashRingNodePair getNextNodes(HashRingNode node){
        if(size()<3){
            return null;
        }

        ListIterator<HashRingNode> iterator = this.listIterator();
        boolean found = false;
        while(iterator.hasNext() && !found){
            if(iterator.next().equals(node)){
                found = true;
            }
        }

        if(!found){
            return null;
        }
        HashRingNodePair toReturn = new HashRingNodePair();
        if(iterator.hasNext()){
            toReturn.setFirstNode(iterator.next());
        }else{
            iterator = this.listIterator();
            toReturn.setFirstNode(iterator.next());
        }
        if(iterator.hasNext()){
            toReturn.setSecondNode(iterator.next());
        }else{
            iterator = this.listIterator();
            toReturn.setSecondNode(iterator.next());
        }
        return toReturn;
    }



    public String getSerializedData() {
        StringBuilder sb = new StringBuilder();
        for (HashRingNode node : this) {
            IOECSSocket s = node.getSocket();
            sb.append(String.format("%s,%s,%s:%d;", node.getStart(), s.getMd5Hash(), s.getIp(), s.getPort()));
        }
        return sb.toString();
    }

    public String getSerializedDataReadRange() {
        if(size()<3){
            return null;
        }
        StringBuilder sb = new StringBuilder();

        ListIterator<HashRingNode> iterator = this.listIterator();

        HashRingNode n = iterator.next();
        IOECSSocket s = n.getSocket();
        sb.append(String.format("%s,%s,%s:%d;", get(size()-2).getStart(), s.getMd5Hash(), s.getIp(), s.getPort()));

        n = iterator.next();
        s = n.getSocket();
        sb.append(String.format("%s,%s,%s:%d;", get(size()-1).getStart(), s.getMd5Hash(), s.getIp(), s.getPort()));

        ListIterator<HashRingNode> startIterator = this.listIterator();
        while(iterator.hasNext()){
            n = iterator.next();
            s = n.getSocket();
            sb.append(String.format("%s,%s,%s:%d;", startIterator.next().getStart(), s.getMd5Hash(), s.getIp(), s.getPort()));
        }
        return sb.toString();
    }
}
