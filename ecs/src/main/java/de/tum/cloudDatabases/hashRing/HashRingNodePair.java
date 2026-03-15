package de.tum.cloudDatabases.hashRing;

public class HashRingNodePair {

    public void setFirstNode(HashRingNode firstNode) {
        this.firstNode = firstNode;
    }

    public void setSecondNode(HashRingNode secondNode) {
        this.secondNode = secondNode;
    }

    private HashRingNode firstNode;
    private HashRingNode secondNode;

    public HashRingNodePair(HashRingNode firstNode, HashRingNode secondNode) {
        this.firstNode = firstNode;
        this.secondNode = secondNode;
    }

    public HashRingNodePair() {

    }

    public HashRingNode getFirstNode() {
        return firstNode;
    }

    public HashRingNode getSecondNode() {
        return secondNode;
    }
}
