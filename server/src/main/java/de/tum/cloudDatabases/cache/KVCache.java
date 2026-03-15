package de.tum.cloudDatabases.cache;

import de.tum.cloudDatabases.HashComparator;
import de.tum.cloudDatabases.KVObject;
import de.tum.cloudDatabases.KVServer;
import de.tum.cloudDatabases.KVWriter;
import de.tum.cloudDatabases.communication.KVMessage;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * <h3>KVCache</h3>
 * The KVCache class is a cache implementation that stores key-value pairs in memory.
 * It supports three eviction policies (FIFO, LFU, and LRU) and automatically evicts old or
 * less frequently used entries when the cache reaches its capacity. The class provides methods
 * to put and get values from the cache and to change the cache's capacity and eviction policy.
 *
 * @param <K> the type of the key
 * @param <V> the type of the value
 */
public class KVCache<K, V> {
    private Hashtable<K, CacheNode<K, V>> cache;
    private PriorityQueue<CacheNode<K, V>> priorityQueue;
    private int capacity;
    //to determine how long a file has been in the cache
    private int counter;
    private CacheMode mode;

    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    public KVCache(int capacity) {
        this.capacity = capacity;
        this.counter = 0;
        this.mode = CacheMode.FIFO;
        this.cache = new Hashtable<>();
        this.priorityQueue = new PriorityQueue<>(Comparator.comparingInt(CacheNode::getCounter));
    }

    public synchronized void setCapacity(int capacity) {
        this.capacity = capacity;
    }


    /**
     * Increases the number of accesses for the given cache node, and updates its last access time.
     * The method removes the node from the priority queue, updates its fields, and adds it back to the priority queue.
     *
     * @param node The cache node to update.
     */
    private synchronized void increaseAccesses(CacheNode<K, V> node) {
        priorityQueue.remove(node);
        node.setNumAccesses(node.getNumAccesses() + 1);
        node.setLastUsed(LocalDateTime.now());
        priorityQueue.offer(node);

        logger.info("Increased accesses for node: " + node);
    }

    /**
     * Puts a key-value pair in the cache.
     * If the key already exists, its value is updated and its access time and counter are updated.
     * If the key is new, a new cache node is created and added to the cache and priority queue.
     * If the cache is full, the least recently used, least frequently used, or oldest cache node is removed.
     *
     * @param key   The key to add to the cache.
     * @param value The value to associate with the key in the cache.
     * @return A KVMessage containing the status of the operation and the key-value pair involved.
     */
    public synchronized KVMessage<K, V> put(K key, V value, KVWriter<K, V> writer) throws IOException {
        // If the key already exists in the cache, update its value and access time
        if (cache.containsKey(key)) {
            CacheNode<K, V> node = cache.get(key);
            node.setValue(value);
            node.setCounter(counter);
            counter++;
            increaseAccesses(node);

            logger.info("Updated value for key in the cache: " + key);
            return new KVMessage<>(KVMessage.MessageStatus.PUT_UPDATE, key, value);
        }

        // If the cache is full, remove the least recently used, least frequently used, or oldest node
        if (cache.size() == capacity) {
            removeObject(writer);
        }

        // Create a new cache node and add it to the cache and priority queue
        CacheNode<K, V> newNode = new CacheNode<>(key, counter, LocalDateTime.now(), value);
        cache.put(key, newNode);
        priorityQueue.offer(newNode);
        counter++;

        logger.info("Added key-value pair to cache: " + key + " - " + value);

        // Return a KVMessage indicating the operation was successful and the key-value pair involved
        return new KVMessage<>(KVMessage.MessageStatus.PUT_SUCCESS, key, value);
    }


    /**
     * Retrieves the value associated with the given key from the cache.
     * If the cache does not contain the key, null is returned.
     * If the cache contains the key, the associated cache node is updated to reflect the access,
     * and the value associated with the key is returned.
     *
     * @param key The key of the value to retrieve from the cache.
     * @return A KVMessage object indicating the status of the get operation and the key-value pair
     * that was retrieved (if any)
     */
    public KVMessage<K, V> get(K key) {
        // Check if the cache contains the given key
        if (!cache.containsKey(key)) {
            // If the key is not in the cache, return a failure message

            logger.info("Key not found in cache: " + key);
            return new KVMessage<>(KVMessage.MessageStatus.GET_ERROR, key, null);
        }

        // If the key is in the cache, retrieve the corresponding cache node
        CacheNode<K, V> node = cache.get(key);
        // Increase the number of accesses for the retrieved node to reflect the cache hit
        increaseAccesses(node);

        logger.info("Retrieved value from cache for key: " + key);

        // Return a success message with the key and value of the retrieved entry
        return new KVMessage<>(KVMessage.MessageStatus.GET_SUCCESS, key, node.getValue());
    }


    /**
     * Deletes a key-value pair from the cache. If the key exists in the cache, the corresponding
     * value is returned in a success message with status DELETE_SUCCESS. Otherwise, a failure message
     * with status DELETE_ERROR is returned.
     *
     * @param key the key of the entry to be deleted
     * @return a KVMessage object indicating the status of the delete operation and the key-value pair
     * that was deleted (if any)
     */
    public synchronized KVMessage<K, V> delete(K key) {
        try {
            logger.info("Deleting entry with key: " + key);

            // Remove the entry corresponding to the given key from the cache
            CacheNode<K, V> node = cache.remove(key);

            // If the entry was successfully removed from the cache, remove it from the priority queue as well
            if (node != null && priorityQueue.remove(node)) {
                logger.info("Entry deleted: " + node.getKey() + " - " + node.getValue());
                // Return a success message with the key and value of the deleted entry
                return new KVMessage<>(KVMessage.MessageStatus.DELETE_SUCCESS, key, node.getValue());
            }

            logger.warning("Entry not found or unable to delete: " + key);
            // If the entry was not found in the cache or was not removed from the priority queue, return a failure message
            return new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, key, null);
        } catch (Exception e) {
            // Log the error
            logger.log(Level.SEVERE, "Error occurred during delete operation", e);

            // Return a failure message indicating the error
            return new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, key, null);
        }
    }

    /**
     * Writes all files from cache to persistent storage
     */
    public void shutdownCache(KVWriter<K, V> writer) {
        while (!cache.isEmpty()) {
            removeObject(writer);
        }
    }

    /**
     * Removes the least recently used, least frequently used or oldest object from the cache,
     * based on the current cache eviction mode, and removes it from both the cache and the priority queue.
     *
     * @throws AssertionError if the priority queue is empty.
     */
    private synchronized void removeObject(KVWriter<K, V> writer) {
        if (priorityQueue.isEmpty()) {
            return;
        }
        try {
            CacheNode<K, V> node = priorityQueue.poll();
            logger.info("Removing object: " + node.getKey() + " - " + node.getValue());

            writer.write(node.getKey(), node.getValue());
            cache.remove(node.getKey());

            logger.info("Object removed successfully");
        } catch (AssertionError e) {
            logger.log(Level.SEVERE, "Priority queue is empty", e);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Error occurred while writing to file", e);
        }
    }

    /**
     * Sets the cache eviction mode to the given mode.
     * The cache can be operated in three modes: FIFO, LFU, and LRU.
     * The method creates a priority queue with a comparator based on the mode, to determine which element to evict when the cache is full.
     *
     * @param mode The cache mode to switch to: FIFO, LFU, or LRU.
     * @throws IllegalArgumentException if an invalid cache mode is specified.
     */
    public synchronized void setMode(CacheMode mode) {
        try {
            // Check if the specified mode is the same as the current mode
            if (this.mode == mode) {
                // If the mode is the same, there is no need to perform any action
                return;
            }

            logger.info("Switching cache mode to: " + mode);


            // Update the cache mode to the specified mode
            this.mode = mode;

            // Save the current contents of the priority queue to a list
            List<CacheNode<K, V>> queueItems = priorityQueue.stream().toList();

            // Create a new priority queue with a comparator based on the specified mode
            switch (mode) {
                case FIFO -> priorityQueue = new PriorityQueue<>(Comparator.comparingInt(CacheNode::getCounter));
                case LFU -> priorityQueue = new PriorityQueue<>(Comparator.comparingInt(CacheNode::getNumAccesses));
                case LRU -> priorityQueue = new PriorityQueue<>(Comparator.comparing(CacheNode::getLastUsed));
                default -> throw new IllegalArgumentException("Invalid cache mode specified: " + mode);
            }

            // Add all items from the saved list to the new priority queue
            priorityQueue.addAll(queueItems);

            logger.info("Cache mode switched successfully");

        } catch (IllegalArgumentException e) {
            logger.log(Level.SEVERE, "Invalid cache mode specified: " + mode, e);
        }
    }

    public void getNodesInRange(ArrayList<KVObject<K, V>> list, HashComparator<K> comparator) {
        list.addAll(cache.values().stream()
                .filter(value -> comparator.compare(value.getKey()))
                .map(value -> new KVObject<>(value.getKey(), value.getValue()))
                .toList());
    }

    public void getAllNodes(ArrayList<KVObject<K, V>> list) {
        list.addAll(cache.values().stream()
                .map(value -> new KVObject<>(value.getKey(), value.getValue()))
                .toList());
    }
}
