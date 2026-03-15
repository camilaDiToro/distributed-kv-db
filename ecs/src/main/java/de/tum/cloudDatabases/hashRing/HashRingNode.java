package de.tum.cloudDatabases.hashRing;

import de.tum.cloudDatabases.communication.IOECSSocket;

import java.util.Arrays;
import java.util.Objects;

public class HashRingNode implements Comparable<HashRingNode> {

    private final IOECSSocket socket;
    private String start;

    public HashRingNode(IOECSSocket socket) {
        this.socket = socket;
    }

    public IOECSSocket getSocket() {
        return socket;
    }

    @Override
    public int compareTo(HashRingNode o) {
        return String.CASE_INSENSITIVE_ORDER.compare(this.socket.getMd5Hash(), o.socket.getMd5Hash());
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    @Override
    public String toString() {
        return "HashRingNode{" +
                "socket=" + socket +
                ", start='" + start + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        HashRingNode that = (HashRingNode) o;
        return socket.getMd5Hash().equals(that.socket.getMd5Hash());
    }

    @Override
    public int hashCode() {
        return Objects.hash(socket.getMd5Hash());
    }
}
