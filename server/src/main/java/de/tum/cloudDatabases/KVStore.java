package de.tum.cloudDatabases;

import de.tum.cloudDatabases.cache.CacheMode;
import de.tum.cloudDatabases.cache.KVCache;
import de.tum.cloudDatabases.communication.KVMessage;
import de.tum.cloudDatabases.communication.ServerNeighbour;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * <h3>KVStore</h3>
 * KVStore is a class for storing and managing key-value pairs.
 * It allows for adding, retrieving, and deleting pairs from a local cache as well as disk space.
 * It can be used as an in-memory data structure as well as a file-based database.
 *
 * @author Eckert Leo
 * @since 2023-05-09
 */

public class KVStore {
    private final KVCache<String, String> localCache;
    private boolean isStopped;
    private boolean isLocked;
    private static final Logger logger = Logger.getLogger(KVServer.class.getName());

    // for actual disk storage
    private final String storeDirectory;
    private String startWrite;
    private String endWrite;

    private String startRead;
    private String endRead;

    // neighbors containing read block of own part
    private ServerNeighbour n1;
    private ServerNeighbour n2;

    private String allServers;
    private String allReadRanges;

    KVStore(String storeDirectory, int initialCacheCapacity) {
        this.localCache = new KVCache<>(initialCacheCapacity);
        this.storeDirectory = storeDirectory;
        this.isStopped = true;
        this.isLocked = false;
    }

    //Constructor for Tests with cache already given
    KVStore(String storeDirectory, KVCache<String, String> cache) {
        this.localCache = cache;
        this.storeDirectory = storeDirectory;
        this.isStopped = true;
        this.isLocked = false;
    }

    public KVWriter<String, String> getKVWriter() {
        return ((key, value) -> {
            File newFile = new File(storeDirectory + "/" + key);
            FileOutputStream outputStream;
            if (newFile.exists()) {
                // If the file already exists, update its contents
                outputStream = new FileOutputStream(newFile, false);
                outputStream.write(value.getBytes());
                outputStream.close();
                logger.info("Updated existing file for key: " + key);
            } else {
                // If the file does not exist, create a new file and write to it
                newFile.getParentFile().mkdirs();
                outputStream = new FileOutputStream(newFile);
                outputStream.write(value.getBytes());
                outputStream.close();

                logger.info("Created new file for key: " + key);
            }
        });
    }

    /**
     * Adds a key-value pair to the local cache and writes it to disk if it was added successfully.
     * If the key already existed in the cache, updates the file on disk with the new value.
     *
     * @param key   the key to add or update in the cache and disk file
     * @param value the value associated with the key
     * @return a KVMessage object indicating the status of the put operation (success, update, or error)
     */
    public synchronized KVMessage<String, String> put(String key, String value) {
        if (!isKeyInWriteRange(key)) {
            logger.log(Level.INFO, "Key {0} is not within the responsible range", key);
            return new KVMessage<>(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, key, null);
        }

        return putNotRange(key, value);
    }

    public synchronized KVMessage<String, String> put_read(String key, String value) {
        System.out.println("---------------------------");
        System.out.println(key);
        System.out.println("StartRead: " + this.startRead);
        System.out.println("EndWrite: " + this.endWrite);
        System.out.println(!isKeyInReadRange(key));
        System.out.println("---------------------------");
        if (!isKeyInReadRange(key)) {
            logger.log(Level.INFO, "Key {0} is not within the responsible read range", key);
            return new KVMessage<>(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, key, null);
        }

        return putNotRange(key, value);
    }

    /**
     * Adds a key-value pair to the local cache and writes it to disk if it was added successfully.
     * If the key already existed in the cache, updates the file on disk with the new value.
     * It does not consider if the key is in range or not.
     *
     * @param key   the key to add or update in the cache and disk file
     * @param value the value associated with the key
     * @return a KVMessage object indicating the status of the put operation (success, update, or error)
     */
    public synchronized KVMessage<String, String> putNotRange(String key, String value) {
        KVWriter<String, String> writer = getKVWriter();
        KVMessage<String, String> message;
        try {
            message = localCache.put(key, value, writer);
            if (message.getMessageStatus() == KVMessage.MessageStatus.PUT_SUCCESS) {
                File file = new File(storeDirectory + "/" + key);
                if (file.exists()) {
                    logger.log(Level.INFO, "Key {0} already exists, changing message status to PUT_UPDATE", key);
                    message.setMessageStatus(KVMessage.MessageStatus.PUT_UPDATE);
                }
            }
            return message;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Error while writing to disk", e);
        }

        message = new KVMessage<>(KVMessage.MessageStatus.PUT_ERROR, null, null);
        logger.log(Level.WARNING, "Error adding key-value pair to the cache");
        return message;
    }


    /**
     * Retrieves the value associated with the specified key from the local cache or file system.
     *
     * @param key the key for which to retrieve the value
     * @return a KVMessage object containing the status of the get operation and the retrieved value (if successful)
     */
    public KVMessage<String, String> get(String key) {
        if (!isKeyInReadRange(key)) {
            logger.log(Level.INFO, "Key {0} is not within the responsible range", key);
            return new KVMessage<>(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, key, null);
        }

        KVMessage<String, String> message = localCache.get(key);

        if (message.getMessageStatus() == KVMessage.MessageStatus.GET_SUCCESS) {
            logger.log(Level.INFO, "Value retrieved from local cache for key: {0}", key);
            return message;
        } else {
            String value;
            File file = new File(storeDirectory + "/" + key);
            try {
                if (file.exists()) {
                    value = new String(Files.readAllBytes(file.toPath()));
                    localCache.put(key, value, getKVWriter());

                    message.setMessageStatus(KVMessage.MessageStatus.GET_SUCCESS);
                    message.setValue(value);

                    logger.log(Level.INFO, "Retrieved value from disk for key: {0}", key);
                    return message;
                }
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Error while reading from disk or writing to disk", e);
            }
        }

        logger.log(Level.WARNING, "Unable to retrieve value for key: {0}", key);

        message.setMessageStatus(KVMessage.MessageStatus.GET_ERROR);
        return message;
    }


    /**
     * Deletes a key-value pair from the store. If the key is not found in the store, the method returns a KVMessage with DELETE_ERROR status.
     *
     * @param key The key of the key-value pair to delete from the store.
     * @return A KVMessage containing the status of the operation and the key-value pair involved.
     * If the operation was successful, the status is DELETE_SUCCESS and the value is the deleted value.
     * If the operation failed, the status is DELETE_ERROR and the value is null.
     */
    public KVMessage<String, String> delete(String key) {
        if (!isKeyInWriteRange(key)) {
            logger.log(Level.INFO, "Key {0} is not within the responsible range", key);
            return new KVMessage<>(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, key, null);
        }
        return deleteNoRange(key);
    }

    /**
     * Deletes a key value pair in the read range
     *
     * @param key The key of the key-value pair to delete from the store.
     * @return A KVMessage containing the status of the operation and the key-value pair involved.
     * If the operation was successful, the status is DELETE_SUCCESS and the value is the deleted value.
     * If the operation failed, the status is DELETE_ERROR and the value is null.
     */
    public KVMessage<String, String> delete_read(String key) {
        if (!isKeyInReadRange(key)) {
            logger.log(Level.SEVERE, "WRONG NEIGHBOR! Key {0} is not within the responsible read range", key);
            return new KVMessage<>(KVMessage.MessageStatus.SERVER_NOT_RESPONSIBLE, key, null);
        }

        return deleteNoRange(key);
    }

    /**
     * Common part of delete and delete_read
     *
     * @param key
     * @return see delete and delete_read
     */
    private synchronized KVMessage<String, String> deleteNoRange(String key) {
        String value = null;
        File file = new File(storeDirectory + "/" + key);

        KVMessage<String, String> cacheMessage = localCache.delete(key);
        if (cacheMessage.getMessageStatus() == KVMessage.MessageStatus.DELETE_SUCCESS) {
            value = cacheMessage.getValue();
        } else {
            try {
                if (file.exists()) {
                    value = new String(Files.readAllBytes(file.toPath()));
                } else {
                    logger.warning("File does not exist for deletion: " + key);
                    return new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, key, null);
                }
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Error while reading from disk", e);
            }
        }

        if (!file.exists() || file.delete()) {
            logger.info("File deleted: " + key);

            localCache.delete(key);
            return new KVMessage<>(KVMessage.MessageStatus.DELETE_SUCCESS, key, value);
        }

        logger.warning("Unable to delete file: " + key);
        return new KVMessage<>(KVMessage.MessageStatus.DELETE_ERROR, key, null);
    }


    /**
     * Sets the eviction mode of the local cache to the given mode.
     *
     * @param mode The cache mode to switch to: FIFO, LFU, or LRU.
     * @throws IllegalArgumentException if an invalid cache mode is specified.
     */
    public synchronized void setCacheMode(CacheMode mode) {
        localCache.setMode(mode);
        logger.info("Cache mode set to: " + mode);
    }

    public void persistCache() throws IOException {
        localCache.shutdownCache(getKVWriter());
    }


    private boolean inRange(String key, String start) {
        if (start.compareTo(endWrite) < 0) {
            return start.compareTo(key) < 0 && endWrite.compareTo(key) >= 0;
        } else if (start.compareTo(endWrite) == 0) {
            return true;
        } else {
            return start.compareTo(key) < 0 || endWrite.compareTo(key) >= 0;
        }
    }

    private boolean isKeyInReadRange(String key) {
        if (startRead == null) {
            return inRange(key, startWrite);
        } else {
            return inRange(key, startRead);
        }
    }

    private boolean isKeyInWriteRange(String key) {
        return inRange(key, startWrite);
    }

    private HashComparator<String> getHashRingComparator(String newStart, String end) {

        if (newStart.compareTo(end) < 0) {
            return (key -> newStart.compareTo(key) >= 0 || end.compareTo(key) < 0);
        } else if (newStart.compareTo(end) == 0) {
            return (key -> false);
        } else { // end < start
            return (key -> !(newStart.compareTo(key) < 0 || end.compareTo(key) >= 0));
        }
    }

    private HashComparator<String> isInRange(String newStart, String end) {
        if (newStart.compareTo(end) < 0) {
            return (key -> newStart.compareTo(key) < 0 && end.compareTo(key) >= 0);
        } else if (newStart.compareTo(end) == 0) {
            return (key -> true);
        } else { // end < start
            return (key -> newStart.compareTo(key) < 0 || end.compareTo(key) >= 0);
        }
    }

    public ArrayList<KVObject<String, String>> getAllWriteRange() {
        ArrayList<KVObject<String, String>> outdatedValues = new ArrayList<>();

        // get cache values from oldStart to newStart
        HashComparator<String> comparator = isInRange(startWrite, endWrite);
        localCache.getNodesInRange(outdatedValues, comparator);
        List<String> outdatedHashes = outdatedValues.stream().map(KVObject::getKey).toList();

        // find values to pass onto the new server
        File dir = new File(storeDirectory + "/");
        File[] files = dir.listFiles();

        if (files != null) {
            for (File f : files) {
                if (!outdatedHashes.contains(f.getName())) {
                    if (comparator.compare(f.getName())) {
                        try {
                            outdatedValues.add(new KVObject<>(f.getName(), new String(Files.readAllBytes(f.toPath()))));
                        } catch (IOException e) {
                            logger.log(Level.SEVERE, "Error while reading from disk", e);
                        }
                    }
                }
            }
        }
        return outdatedValues;
    }

    public ArrayList<KVObject<String, String>> getAllInRange(String newStart, String end) {
        ArrayList<KVObject<String, String>> outdatedValues = new ArrayList<>();

        // get cache values from oldStart to newStart
        HashComparator<String> comparator = getHashRingComparator(newStart, end);
        localCache.getNodesInRange(outdatedValues, comparator);
        List<String> outdatedHashes = outdatedValues.stream().map(KVObject::getKey).toList();

        // find values to pass onto the new server
        File dir = new File(storeDirectory + "/");
        File[] files = dir.listFiles();

        if (files != null) {
            for (File f : files) {
                if (!outdatedHashes.contains(f.getName())) {
                    if (comparator.compare(f.getName())) {
                        try {
                            outdatedValues.add(new KVObject<>(f.getName(), new String(Files.readAllBytes(f.toPath()))));
                        } catch (IOException e) {
                            logger.log(Level.SEVERE, "Error while reading from disk", e);
                        }
                    }
                }
            }
        }

        return outdatedValues;
    }

    //called to pass on data to next server during controlled shutdown
    public ArrayList<KVObject<String, String>> getAllData() {
        ArrayList<KVObject<String, String>> allValues = new ArrayList<>();

        // get cache values
        //TODO: only cashes in write range
        localCache.getAllNodes(allValues);
        List<String> allHashes = allValues.stream().map(KVObject::getKey).toList();

        // find values to pass onto the new server
        File dir = new File(storeDirectory + "/");
        File[] files = dir.listFiles();

        //TODO: only files in write range
        if (files != null) {
            for (File f : files) {
                if (!allValues.contains(f.getName())) {
                    try {
                        allValues.add(new KVObject<>(f.getName(), new String(Files.readAllBytes(f.toPath()))));
                    } catch (IOException e) {
                        logger.log(Level.SEVERE, "Error while reading from disk", e);
                    }
                }
            }
        }

        return allValues;
    }

    /***
     * MS 4: remove everything outside read or write range to not store files that are not meant to be stored here
     */
    public void cleanup() {
        //delete everything outside range startRead until endwrite
        ArrayList<KVObject<String, String>> outdatedValues = new ArrayList<>();

        HashComparator<String> comparator = getHashRingComparator(startRead, endWrite);

        // find values to pass onto the new server
        File dir = new File(storeDirectory + "/");
        File[] files = dir.listFiles();

        if (files != null) {
            for (File f : files) {
                if (!comparator.compare(f.getName())) {
                    try {
                        Files.delete(f.toPath());
                    } catch (IOException e) {
                        logger.log(Level.SEVERE, "Error while reading from disk", e);
                    }
                }
            }
        }
    }


    public String getStartWrite() {
        return startWrite;
    }

    public void setStartWrite(String startWrite) {
        this.startWrite = startWrite;
    }

    public String getEndWrite() {
        return endWrite;
    }

    public void setEndWrite(String endWrite) {
        this.endWrite = endWrite;
    }

    public String getAllServers() {
        return allServers;
    }

    public void setAllServers(String allServers) {
        this.allServers = allServers;
    }

    public boolean isStopped() {
        return isStopped;
    }

    public void setStopped(boolean stopped) {
        isStopped = stopped;
    }

    public boolean isLocked() {
        return isLocked;
    }

    public void setLocked(boolean locked) {
        isLocked = locked;
    }

    public String getStartRead() {
        return startRead;
    }

    public void setStartRead(String startRead) {
        this.startRead = startRead;
    }

    public String getEndRead() {
        return endRead;
    }

    public void setEndRead(String endRead) {
        this.endRead = endRead;
    }

    public ServerNeighbour getN1() {
        return n1;
    }

    public void setN1(ServerNeighbour n1) {
        this.n1 = n1;
    }

    public ServerNeighbour getN2() {
        return n2;
    }

    public void setN2(ServerNeighbour n2) {
        this.n2 = n2;
    }

    public String getAllReadRanges() {
        return allReadRanges;
    }

    public void setAllReadRanges(String allReadRanges) {
        this.allReadRanges = allReadRanges;
    }
}
