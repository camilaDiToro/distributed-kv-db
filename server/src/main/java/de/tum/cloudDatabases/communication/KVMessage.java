package de.tum.cloudDatabases.communication;

/**
 * Represents a key-value message with a status, a key, and a value.
 *
 * @param <K> The type of the key.
 * @param <V> The type of the value.
 */
public class KVMessage<K, V> {

    private MessageStatus messageStatus;

    public enum MessageStatus {
        PUT_SUCCESS,
        PUT_UPDATE,
        PUT_ERROR,
        GET_SUCCESS,
        GET_ERROR,
        DELETE_SUCCESS,
        DELETE_ERROR,
        ERROR,
        SERVER_NOT_RESPONSIBLE
    }

    private K key;
    private V value;

    public MessageStatus getMessageStatus() {
        return messageStatus;
    }

    public void setMessageStatus(MessageStatus messageStatus) {
        this.messageStatus = messageStatus;
    }

    public K getKey() {
        return key;
    }

    public V getValue() {
        return value;
    }

    public void setValue(V value) {
        this.value = value;
    }

    public void setKey(K key) {
        this.key = key;
    }

    /**
     * Returns a string representation of the key-value message, including its status, key, and value.
     *
     * @return A string representation of the key-value message.
     */
    @Override
    public String toString() {
        switch (messageStatus) {
            case PUT_SUCCESS -> {
                return String.format("put_success %s", key);
            }
            case PUT_UPDATE -> {
                return String.format("put_update %s", key);
            }
            case PUT_ERROR -> {
                return "put_error";
            }
            case GET_SUCCESS -> {
                return String.format("get_success %s %s", key, value);
            }
            case GET_ERROR -> {
                return String.format("get_error %s", key);
            }
            case DELETE_SUCCESS -> {
                return String.format("delete_success %s %s", key, value);
            }
            case DELETE_ERROR -> {
                return String.format("delete_error %s", key);
            }
            case ERROR -> {
                return String.format("error %s", value);
            }
            case SERVER_NOT_RESPONSIBLE -> {
                return "server_not_responsible";
            }
            default -> {
                return String.format("KVMessage{messageStatus=%s, key='%s', value='%s'}",
                        messageStatus, key, value);
            }
        }
    }

    public KVMessage(MessageStatus messageStatus, K key, V value) {
        this.messageStatus = messageStatus;
        this.key = key;
        this.value = value;
    }
}
